# [A1] 16/30 métodos `@Async` de `EmailServiceImpl` sin try/catch de cuerpo completo — ALTA

> Auditor: General Audit V4. Severidad: **ALTA**. Tiempo estimado: 1.5 h (mecánico, 16 lugares).
> = V2 S7, persiste.

---

## 1. ANÁLISIS DE FALLA

Spring ejecuta los métodos `@Async` en otro thread. Las excepciones que lanzan **no se propagan al caller** y desaparecen silenciosamente salvo que el cuerpo completo se envuelva en `try/catch (RuntimeException) { LOGGER.error(...) }`.

De los 30 métodos `@Async` de `EmailServiceImpl`, solo 14 lo hacen. Los otros 16 (`sendRentRequest:137`, `sendAdminPromoted:756`, `sendProductRemovedByAdmin:802`, `sendProductPausedByAdmin:823`, etc.) solo protegen el `send()` SMTP interno (línea ~1248). El cuerpo previo — `requireText(...)`, `validateDateFormat(...)`, `findUserById(...)` (que pega a la BD) — corre fuera del try. Un `InvalidEmailException` (porque falta una key i18n o un campo viene null) o un `ResourceNotFoundException` (de `findUserById`) en el thread async se pierde sin log. El usuario nunca recibe el mail y nadie se entera.

`sendAdminInvite:783-797` lo hace bien (envuelve TODO el cuerpo). La inconsistencia confirma que es un descuido, no una decisión.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java` — patrón incorrecto (mayoría):
```java
@Async
public void sendRentRequest(final RentEmailPayload payload, ...) {
    final String name = requireText(payload.getRenterName(), ...);   // puede tirar fuera del try
    final String dates = validateDateFormat(...);                    // idem
    // ... arma el cuerpo ...
    send(to, subject, body);   // solo ESTO está protegido internamente
}
```
Patrón correcto (`sendAdminInvite:783-797`):
```java
@Async
public void sendAdminInvite(...) {
    try {
        // cuerpo completo
        send(...);
    } catch (final RuntimeException e) {
        LOGGER.error("Failed to send admin invite email to recipient={}", recipientEmail, e);
    }
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

Uniformar los 16 métodos `@Async` que no envuelven el cuerpo completo, siguiendo el patrón de `sendAdminInvite`. Sin PII en el log (solo email/ids, nunca nombre/apellido — ver S3).

## 4. PASOS DE REFACTORIZACIÓN

Para cada uno de los 16 métodos `@Async` sin try/catch de cuerpo completo:
ANTES:
```java
@Async
public void sendXxx(...) {
    <cuerpo>
    send(to, subject, body);
}
```
DESPUÉS:
```java
@Async
public void sendXxx(...) {
    try {
        <cuerpo>
        send(to, subject, body);
    } catch (final RuntimeException e) {
        LOGGER.error("Failed to send Xxx email to recipient={} rentId={}", to, rentId, e);
    }
}
```

Identificarlos con: `grep -n "@Async" EmailServiceImpl.java` y cruzar contra los que ya tienen `catch (final RuntimeException`.

**Learn by Doing:** El mensaje de log de error de cada método (qué identificadores incluir: `recipient`, `rentId`, `productId`, `reportId`...) es una decisión de qué contexto necesita el operador para diagnosticar el fallo SMTP, respetando la regla de PII. Implementá los mensajes en los 16 catch (buscá `TODO(human)` si dejás uno de ejemplo).

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos
```bash
# todos los @Async deben tener un catch (final RuntimeException) en su cuerpo
grep -c "@Async" services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java
grep -c "catch (final RuntimeException" services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java
# los dos números deben coincidir (o el de catch ≥ el de @Async)
mvn test -pl services -Dtest=EmailServiceImplTest
```

### 5.2 Verificar PII
Confirmar que ningún `LOGGER.error` nuevo incluya `getName()`/`getSurname()`/`getAddress()`/`getCbu()`/tokens (ver docs/logging.md §PII).

## 6. RIESGOS Y EDGE CASES
- No tragar la excepción sin loguear (eso sería peor). El `LOGGER.error(..., e)` con el throwable como último arg es obligatorio.
- No re-lanzar dentro del `@Async` (no sirve de nada, el caller ya retornó).

## 7. DEFINICIÓN DE HECHO
- [ ] Los 30 métodos `@Async` envuelven el cuerpo completo en try/catch + `LOGGER.error`.
- [ ] Ningún log nuevo contiene PII.
- [ ] `mvn test` pasa.
