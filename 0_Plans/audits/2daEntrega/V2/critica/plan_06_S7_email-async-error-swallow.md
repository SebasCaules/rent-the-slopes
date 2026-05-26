# [S7] `EmailServiceImpl`: 20 métodos `@Async` con `try/catch` solo en `send()` interno — CRÍTICA

> Auditor: General Audit V2. Severidad: **CRÍTICA**. Tiempo estimado: 2-3 h.
> Dependencias: cierra mejor después de I1-I3 (i18n keys faltantes) para evitar agregar `try/catch` que no captura nada real.

---

## 1. ANÁLISIS DE FALLA

20 de los ~28 métodos `@Async` de `EmailServiceImpl` (`EmailServiceImpl.java:125-700`) tienen `try/catch (MessagingException)` solo en el `send()` interno (~línea 1100). Todo el código previo:
- `payload.getRenter()` / `payload.getProduct()` — pueden disparar `LazyInitializationException` en thread async (sin sesión Hibernate).
- `requireText` — puede tirar `IllegalArgumentException` (campo nulo después de proxy unboxing).
- `t(code, locale, args)` — `NoSuchMessageException` si la key falta (caso real cubierto por I1, I2, I3).
- `payload.getRenter().getName()` — lazy access.

Cualquier RuntimeException se propaga al pool de `@Async` y muere ahí silenciosamente. El mail no se envía, no hay log, nadie se entera hasta que el destinatario reclama.

`docs/architecture.md` §"@Async and ThreadLocal pitfalls":
> *"Exceptions thrown from `@Async` methods vanish silently unless you wrap the body in `try { ... } catch (RuntimeException e) { LOGGER.error("...", e); }`. Especially important for SMTP / IO calls."*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java` (ejemplo representativo):
```java
@Async
public void sendRentRequestEmail(RentEmailPayload payload,
                                 Locale renterLocale, Locale providerLocale) {
    final String renterName = requireText(payload.getRenter().getName(), "renterName");  // ⚠️
    final String productTitle = requireText(payload.getProduct().getTitle(), "title");   // ⚠️
    final String subject = t("email.rent-request.subject", providerLocale);              // ⚠️ si key falta
    final String body = buildBody(...);
    send(payload.getProvider().getEmail(), subject, body);                                // ✅ try/catch
}

private void send(String to, String subject, String body) {
    try {
        final MimeMessage mm = mailSender.createMimeMessage();
        // ...
        mailSender.send(mm);
    } catch (MessagingException e) {
        LOGGER.error("SMTP send failed to={} subject=\"{}\"", to, subject, e);
        return;     // ← solo este path se loggea
    }
}
```

Solo 8 métodos (admin-invite, location-approved/rejected, los 4 de report + product-moderated) wrappean el body entero.

## 3. OBJETIVOS DE INTERVENCIÓN

1. Wrappear el cuerpo entero de cada uno de los 20 métodos `@Async` afectados con `try/catch (RuntimeException e) { LOGGER.error("...", e); }`.
2. Estandarizar el patrón con un helper privado `runAsyncSend(label, identifier, work)`.
3. Después del fix de I1-I3 (keys faltantes), agregar test que valide que un payload con campos nulos no propaga (loggea + retorna).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Helper `runAsyncSend`

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java` — agregar:

```java
private void runAsyncSend(final String label, final Long contextId, final Runnable work) {
    try {
        work.run();
    } catch (final RuntimeException e) {
        LOGGER.error("Email failed label={} contextId={}", label, contextId, e);
    }
}
```

### Paso 4.2 — Wrappear cada `@Async` afectado

Para cada uno de los 20 métodos, refactorizar:

ANTES:
```java
@Async
public void sendRentRequestEmail(RentEmailPayload payload,
                                 Locale renterLocale, Locale providerLocale) {
    final String renterName = requireText(payload.getRenter().getName(), "renterName");
    // ... prep ...
    send(payload.getProvider().getEmail(), subject, body);
}
```

DESPUÉS:
```java
@Async
public void sendRentRequestEmail(RentEmailPayload payload,
                                 Locale renterLocale, Locale providerLocale) {
    runAsyncSend("sendRentRequestEmail", payload.getRentId(), () -> {
        final String renterName = requireText(payload.getRenter().getName(), "renterName");
        // ... prep ...
        send(payload.getProvider().getEmail(), subject, body);
    });
}
```

Lista de métodos a refactorizar (basada en grep — verificar):
- `sendRentRequestEmail`
- `sendRentApproved` / `sendRentRejected`
- `sendRentCancelled`
- `sendRentPaymentXxx` (4 variantes)
- `sendReturnXxx` (3 variantes)
- `sendReviewLeftEmail`
- `sendUpcomingRentReminder`
- `sendVerificationEmail` / `sendVerificationReminder`
- `sendPasswordResetEmail`
- (y los que ya estaban bien — no hace falta tocar)

### Paso 4.3 — Validar que `t()` siempre cae en el catch

`t(code, locale, args)` delega a `MessageSource.getMessage`. Si la key falta y no hay default, tira `NoSuchMessageException` (RuntimeException). Verificar que el catch lo atrapa.

Alternativa más robusta: dar siempre un default text para subjects:
```java
private String t(String code, Locale locale, Object... args) {
    return messageSource.getMessage(code, args, "[Email subject missing: " + code + "]", locale);
}
```
Pero el corrector exige que los mails que se mandan tengan subject correcto, así que mejor cerrar I1-I3 primero.

### Paso 4.4 — `send()` puede tirar más que `MessagingException`

Verificar que el catch de `send()` cubra también `MailException` (Spring) y `RuntimeException` general. Si no, el `runAsyncSend` outer ya lo captura — OK.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 1. Cada @Async tiene runAsyncSend o try/catch a nivel método
grep -B 2 -A 30 "@Async" services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java | grep -c "runAsyncSend\|try {"
# (esperado: igual al número de @Async)

# 2. Tests pasan
mvn test -pl services
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Crear rent con producto con título nulo | mail desaparece silencioso | ERROR log con stacktrace |
| 2 | Borrar key `email.rent-request.subject` del bundle | mail desaparece silencioso | ERROR log con `NoSuchMessageException` |
| 3 | SMTP host inválido | ERROR log (ya funcionaba) | ERROR log (mismo) |

### 5.3 Tests a agregar

```java
// EmailServiceImplTest
@Test
public void testSendRentRequestEmailWhenPayloadMissingFieldsLogsAndReturns() {
    // Construir payload con campos nulos
    // verificar que no se propaga RuntimeException
    // verificar que el método retorna sin error
}

@Test
public void testSendRentRequestEmailWhenI18nKeyMissingLogsAndReturns() {
    // Mockear MessageSource para tirar NoSuchMessageException
    // verificar que el método retorna sin propagar
}
```

## 6. RIESGOS Y EDGE CASES

- **El catch silencia errores reales.** El log a ERROR es crítico — sin él, los problemas se vuelven invisibles. Confirmar que `logback.xml` deja pasar ERROR.
- **`@Async` proxy:** `runAsyncSend` debe estar en el mismo bean. No hay problema porque es un private helper.
- **Race con I1-I3:** si las keys siguen faltando, el catch los capturará pero los mails seguirán sin enviarse. Cerrar I1-I3 en paralelo.

## 7. DEFINICIÓN DE HECHO

- [ ] Helper `runAsyncSend` agregado.
- [ ] Los 20 métodos `@Async` refactorizados.
- [ ] 2 tests de catch path agregados.
- [ ] `mvn test` verde.
- [ ] Pruebas manuales 1-2 muestran ERROR log en lugar de silencio.
