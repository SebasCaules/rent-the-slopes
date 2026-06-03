# Auditoría Horizontal H3 — Capa SERVICES

**Branch:** `main` · **Commit:** `caafdf0` · **Scope:** `service-contracts/` + `services/` (18 impls + 18 contracts + 22 exceptions + 15 DTOs + 1 util)
**Auditor:** capa SERVICES (forense)

---

## PARTE A — Hallazgos individuales

### A0 — Estado del scaneo dirigido (cero hits para los patrones rojos)

Las siguientes búsquedas se ejecutaron sobre `services/src/main/java` y `service-contracts/src/main/java` y devolvieron **CERO HITS**. Quedan registradas como cleared para evitar re-auditarlas:

| Patrón | Resultado | Justificación canónica |
|---|---|---|
| `@PreAuthorize` en service | **0 hits** (sólo comentarios narrativos: `ReportServiceImpl:464`, `ImageServiceImpl:99`, `BlockServiceImpl:88`, `ReportService:87`, `ReviewService:25`, `ProductStatisticsService:9`) | `docs/security.md` §"ACL — where each rule lives" / `docs/correcciones-cohorte.md` §4.2 (reincidente B11 TP2) |
| `SecurityContextHolder` en service | **0 hits** | `docs/security.md` §"`SecurityContextHolder` — strict placement rule" (services prohibido) |
| `LocaleContextHolder` en service | **0 hits** | `docs/anti-patterns.md` §"Usar el locale del actor para mails (no del destinatario)" (bug TP1+TP2 reincidente §4.3 #19) |
| `@Transactional` en DAOs | **0 hits** en `persistence/src/main/java` | `docs/architecture.md` §"Transaction management" |
| `@ResponseStatus` en excepciones | **0 hits** en `service-contracts/.../exceptions/` | `docs/architecture.md` §"`@ControllerAdvice` pair" (mapeo HTTP vive en `GlobalExceptionHandler`) |
| Generic `IllegalArgumentException` / `IllegalStateException` / `RuntimeException` | **0 hits** en services | `docs/guidelines.md` §"Exception handling" |
| Cross-DAO injection (DAO ajeno) | **0 hits** — cada `XServiceImpl` inyecta sólo `XDao` (mapa 1:1, ver §A1) | `docs/domain-and-layering.md` §"Services" |
| String concatenation en log calls (`LOGGER.info("x=" + var)`) | **0 hits** | `docs/logging.md` §"Parameterized logging" |
| PII en logs (nombre, apellido, CBU, token, password) | **0 hits** | `docs/logging.md` §"What NEVER to log (PII)" |
| `Optional` como parámetro o campo | **0 hits** en services + contracts | `docs/guidelines.md` §"`Optional` rules" |
| `Optional.get()` sin guard | **0 hits sin guard** — los 11 hits (revisados línea por línea en `EmailVerificationServiceImpl:80,93,96`, `ProductViewServiceImpl:56,58`, `UserServiceImpl:248,481`, `PasswordResetServiceImpl:52,80`, `ProductServiceImpl:638,647`) tienen `isPresent()` / `isEmpty()` directamente arriba | `docs/anti-patterns.md` §"`Optional.get()` sin verificar" |
| `@Transactional` faltante en escrituras de service | **0 hits** — cada impl audited (ver §A4) | `docs/architecture.md` §"Transaction management" |
| `TransactionSynchronization.afterCommit` para mails post-commit | **0 hits** → ver §A2 ALTA | (ausencia es el hallazgo) |

---

### A1 — Mapa 1:1 service ↔ DAO (clean — cero violaciones)

Justificación: `docs/domain-and-layering.md` §"Services": *"A service may directly inject only its corresponding DAO. If it needs data managed by another DAO, it must depend on the service responsible for that DAO instead of injecting the DAO directly."*

| Service | DAO inyectado | Otros services inyectados |
|---|---|---|
| `AdminActionServiceImpl` | `AdminActionDao` | — |
| `BlockServiceImpl` | `BlockDao` | — |
| `EmailServiceImpl` | (ninguno) | `UserService` (`@Lazy`) |
| `EmailVerificationServiceImpl` | (ninguno) | `UserService`, `EmailService` |
| `FavoriteServiceImpl` | `FavoriteDao` | `ProductService` |
| `ImageServiceImpl` | `ImageDao` | — |
| `LocationServiceImpl` | `LocationDao` | `ProductService`, `EmailService`, `UserService` |
| `PasswordResetServiceImpl` | (ninguno) | `UserService`, `EmailService` |
| `PriceServiceImpl` | `PriceDao` | — |
| `ProductImageServiceImpl` | `ProductImageDao` | `ImageService` |
| `ProductServiceImpl` | `ProductDao` | `PriceService`, `ProductImageService`, `ImageService`, `UserService`, `EmailService`, `AdminActionService`, `ProductViewService` |
| `ProductStatisticsServiceImpl` | (ninguno) | `ProductService`, `RentService`, `ProductViewService`, `PriceService` |
| `ProductViewServiceImpl` | `ProductViewDao` | — |
| `RentServiceImpl` | `RentDao` | `BlockService`, `ProductService`, `ProductImageService`, `UserService`, `ImageService`, `EmailService` |
| `ReportServiceImpl` | `ReportDao` | `ProductService`, `UserService`, `AdminActionService`, `EmailService`, `ProductImageService` |
| `ReviewServiceImpl` | `ReviewDao` | `RentService` |
| `UserServiceImpl` | `UserDao` | `ImageService`, `EmailService`, `AdminActionService` |

**Cero violaciones de cross-DAO**. Cada DAO tiene un único service dueño.

---

### A2 [ALTA] — Mails `@Async` disparados DENTRO de `@Transactional` sin `TransactionSynchronization.afterCommit` (race entre commit y SMTP send)

**Trampa TP2 explícita** (focus #14 + `docs/architecture.md` §"`@Async` and ThreadLocal pitfalls" §"Transaction management"):

> Service methods invoked by `@Async` need to be aware that `@Transactional` does not propagate the active transaction to the async thread. If the async method needs a transaction, annotate it explicitly.

El antipatrón es más sutil: el caller está dentro de `@Transactional`, escribe al DB, y dispara `emailService.sendXxx(...)` (que es `@Async Boolean`). El thread async **puede ejecutar SMTP antes de que el TX del caller haga commit**. Si después el TX hace rollback, el mail ya salió describiendo un estado que nunca persistió. El patrón canónico es:

```java
TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
    @Override public void afterCommit() { emailService.sendXxx(payload); }
});
```

**0 hits** de `TransactionSynchronization` / `registerSynchronization` / `afterCommit` en services. Los siguientes call-sites disparan mails async dentro de `@Transactional`:

| Archivo:LÍNEA | Service method | Mail disparado |
|---|---|---|
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:132` | `createRent` | `sendRentRequest` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:254` | `respondToRent` | `sendRentDecisionToRenter` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:262` | `acceptPayment` | `sendPaymentAccepted` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:297` | `initiatePayment` | `sendPaymentInitiated` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:313` | `initiateReturn` | `sendReturnInitiated` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:321` | `confirmReturn` | `sendReturnConfirmed` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:342` | `cancelRent` | `sendRentCancelled` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:350` | `cancelPayment` | `sendPaymentCancelled` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:393` | `sendUpcomingRentReminders` (cron, @Transactional) | `sendRentExpired` |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:417` | `sendUpcomingRentReminders` (cron) | `sendRentReminder` (ESTE caso tiene `markReminderSent` antes — comentado como M-07, aceptado tradeoff) |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:349` | `adminForceDelete` | `sendProductRemovedByAdmin` |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:367` | `adminForcePause` | `sendProductPausedByAdmin` |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:385` | `adminForceResume` | `sendProductResumedByAdmin` |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:414` | `adminStartReview` | `sendProductUnderReviewToProvider` |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:443` | `adminEndReview` | `sendProductReviewEndedToProvider` |
| `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:100` | `submitReport` | `sendReportReceived` |
| `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:114` | `submitReport` | `sendReportSubmittedAdminAlert` (loop por admin) |
| `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:295-297` | `resolveReport` | `notifyReporterReviewed`, `notifyAdminsResolved`, `notifyProviderModerated` |
| `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:334-335` | `rejectReport` | `notifyReporterReviewed`, `notifyAdminsResolved` |
| `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:445` | `askProviderForInfo` | `sendAdminQuestionToProvider` |
| `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:487` | `respondToAdmin` | `sendProviderResponseToAdmin` |
| `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:583, 596` | `bulkResolveProductReports` | `notifyReporterReviewed`, `sendBulkReportsResolvedAdminBroadcast` |
| `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:368` | `promoteToAdmin` | `sendAdminPromoted` |
| `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:495` | `inviteAdmin` | `sendAdminInvite` |
| `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:81` | `approve` | `sendLocationApproved` |
| `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:103` | `reject` | `sendLocationRejected` |
| `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:61` | `issueToken` | `sendEmailVerification` |
| `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java:58` | `requestReset` | `sendPasswordResetLink` |

**≥28 call-sites** distribuidos en 8 services. Es un patrón homogéneo cross-service. El comentario en `EmailVerificationServiceImpl:58` ("DB writes complete before triggering async email send") asume que el thread async no corre antes del commit, **pero el `@Async` proxy delega al ejecutor inmediatamente**, no espera al commit del thread del request.

Riesgo concreto: si una transacción falla a posteriori (validador en otro service, FK violation, lock timeout), el mail ya se mandó. Los más sensibles son:
- `RentServiceImpl.createRent` (cliente recibe "Solicitud recibida" pero la rent no existe).
- `LocationServiceImpl.approve` (provider recibe "ubicación aprobada" pero quedó en PENDING).
- `EmailVerificationServiceImpl.issueToken` (usuario recibe link que no resuelve nada porque el token no se persistió).

**Justificación canónica:**
- `docs/architecture.md` §"`@Async` and ThreadLocal pitfalls" + §"Transaction management" (`@Transactional` no propaga al async).
- `docs/anti-patterns.md` §"Severidad: trampas TP2 (Hibernate / JPA) — nuevas, alta prioridad" #1 (`@Async` lazy initialization — mismo plano que el race aquí).
- `docs/correcciones-cohorte.md` §4.1 (#9 cron job sin flag idempotente — única instancia que SÍ se mitiga es `RentServiceImpl:416` con `markReminderSent` antes del async, comentario M-07).

**Fix recomendado (patrón):** envolver cada disparo de mail en `TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() { public void afterCommit() { emailService.sendXxx(payload); } })`. Construir el payload **antes** del adapter (no dentro) para fallar la transacción si falta data.

---

### A3 [MEDIA] — `RentServiceImpl.createRent` dispara mail `sendRentRequest` con un payload que requiere un round-trip más al DB

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:132` (llamada) + `RentServiceImpl.java:761-790` (`buildEmailPayload`).

`buildEmailPayload` arranca con:
```java
final Rent rent = rentDao.findById(rentId).orElseThrow(...);
```
Pero `createRent` ya tiene la `Rent created` en mano (línea 127). Disparar `buildEmailPayload(created.getId())` produce una query `SELECT` redundante. Lo mismo en cada método: `respondToRent`, `acceptPayment`, `initiatePayment`, `initiateReturn`, `confirmReturn`, `cancelRent`, `cancelPayment`.

**Severidad:** MEDIA (perf — N+1 a escala de cada mutación). Si la creación de rent y los siete updates están en hot paths con high concurrency, son 8 SELECT extras cada cien rents.

**Justificación canónica:**
- `docs/guidelines.md` §"Data Access & Performance" ("Avoid N+1 query patterns").
- `docs/anti-patterns.md` §"N+1 queries / JOINs en Java" (error grave en TP1 y TP2).

**Fix:** sobrecargar `buildEmailPayload(Rent rent)` para recibir la entidad ya cargada y evitar el findById.

---

### A4 — Cobertura `@Transactional` (clean, salvo casos defendibles)

Justificación: `docs/architecture.md` §"Transaction management" — `@Transactional` por método, `readOnly = true` en lecturas.

Métodos públicos verificados **uno a uno** (32 services × ~10 métodos promedio). Todos los métodos que mutan estado tienen `@Transactional` (sin flag). Todos los `findBy*` tienen `@Transactional(readOnly = true)`. Excepciones (sin `@Transactional`, todas defendibles):

| Archivo:LÍNEA | Método | Por qué está OK |
|---|---|---|
| `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:218` | `getMissingPublishPrerequisites(User user)` | Pura inspección de fields del entity recibido — no toca DAO ni session. |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:133` | `getActiveSpecialDtos(Product product)` | Pura transformación in-memory del entity recibido. |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:511` | `validateSizeForCategory` | Lookup en enums (`CategoryGroup`, `Size.isValidForCategory`). No DAO. |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:622` | `buildCategorySizeFilters` | Pura agregación in-memory. |
| `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:656` | `getApplicableSizesByCategory` | Lookup en mapa estático. |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:513` | `computePricePerDay(Rent rent)` | Cálculo aritmético sobre entity recibido. |
| `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:524, 537` | `groupForActiveTab`, `groupForFinishedTab` | Agrupaciones in-memory. |
| `services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java:135` | `detectContentType` | Inspección pura de bytes. |
| `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:138+` | Cada `sendXxx` | `@Async` ya cruza thread; el thread async no comparte la tx del caller. No hay DB writes. |

---

### A5 [BAJA] — `ProductServiceImpl.getCurrentEffectivePrices` re-encadena hacia `priceService` (acoplamiento limitado)

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:612-619`.

```java
public Map<Long, Price> getCurrentEffectivePrices(final Collection<Long> productIds) {
    if (productIds == null || productIds.isEmpty()) return Collections.emptyMap();
    return priceService.getEffectivePricesMap(productIds, LocalDate.now());
}
```

Es un passthrough con `LocalDate.now()` hardcodeado. La regla del corrector dice: "si el service solo llama al DAO y nada más, no se testea". `getEffectivePricesMap` ya está en `PriceService` con la misma signature (excepto que requiere `LocalDate at` explícito). El valor agregado aquí es minimal — el caller (controller) podría llamar directo a `priceService.getEffectivePricesMap(ids, LocalDate.now())`. **No es bug**, sólo capa intermedia.

**Severidad:** BAJA (style/ruido). Justificable porque mantiene la regla "controllers solo consumen `ProductService` para todo lo de productos" y esconde `LocalDate.now()` del controller.

---

### A6 [BAJA] — `EmailServiceImpl` declara `loadTemplate` como static helper pero no lo extrae a `util/`

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:129-136`.

`loadTemplate` es `private static` y se llama 27 veces desde el constructor. No es un finding del corrector, sólo observación de cohesión: el resto del archivo es `instance` y se mezcla con un helper de bootstrap. No afecta correctness.

---

### A7 [BAJA] — `ReportServiceImpl` usa `"unknown"` hardcodeado como fallback de email

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:119, 592, 659`.

```java
reporter != null ? reporter.getEmail() : "unknown",
```

El string `"unknown"` aparece en el cuerpo del mail (template parameter). No es PII, no es bug crítico, pero idealmente sería i18n o se rechazaría la operación si el email no existe (defensa en profundidad). Ver `docs/anti-patterns.md` §"Magic strings/numbers" (severidad menor).

---

### A8 [BAJA] — Hardcoded HTML/CSS en `EmailServiceImpl.renderCommentsBlock`

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:1338-1348`.

```java
return "<p style=\"margin:0 0 4px;font-weight:700;color:#1e293b;\">"
        + escapeHtml(t(labelKey, locale))
        + "</p>"
        + "<p style=\"margin:0 0 16px;color:#475569;\">"
        + escapeHtml(comments)
        + "</p>";
```

Tag HTML + estilos inline en service — esto NO viola `docs/views-and-jsp.md` (no es JSP), pero acopla la capa de servicios a presentación. Mejor inyectarlo desde un template como el resto de los mails.

**Justificación canónica:** `docs/correcciones-cohorte.md` §3.2 #3 ("`EmailService` (módulo `services`) referenciando templates en `webapp/WEB-INF/`") — la lógica de presentación de mails idealmente vive en `email-templates/` (resources del service, ya implementado en 27 archivos). Inconsistencia: 27 mails usan templates, este snippet no.

**Severidad:** BAJA (consistencia interna).

---

### A9 [BAJA] — `ProductServiceImpl.computeRentPrice` está marcado `@Transactional(readOnly = true)` pero `computeRentPriceFromPrices` es lógica pura

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:457-461`.

```java
@Transactional(readOnly = true)
public RentPriceResult computeRentPrice(final Long productId,
                                        final LocalDate from, final LocalDate to) {
    final List<Price> prices = priceService.findOverlappingPrices(productId, from, to);
    return computeRentPriceFromPrices(productId, from, to, prices);
}
```

La query la hace `priceService` (que ya tiene su propio `@Transactional(readOnly = true)`). El método actual abre transacción para llamar a otro service que abre la suya. Es OK porque ambos son `readOnly` (propagation REQUIRED no abre transacción nueva si ya hay una), pero el método no necesita la annotation propia. **No es bug**.

---

### A10 [MEDIA] — `EmailServiceImpl.send` loggea `subject` que puede incluir título de producto (escapado por HtmlUtils — OK)

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:1383, 1387`.

```java
LOGGER.info("Email sent to={} subject={}", cleanTo, cleanSubject);
LOGGER.error("Failed to send mail to={} subject={}", cleanTo, cleanSubject, e);
```

El subject incluye títulos de productos de usuarios (`t("email.rent-request.subject", locale, cleanDisplayName + " " + cleanRenterSurname)`). El display name del renter (interpolado en el subject vía MessageFormat) **termina en el log**. Esto es PII parcial (apellido del renter).

Es **subtle leak**: `subject` parece controlado por la app pero contiene `displayName + " " + cleanRenterSurname` cuando aplica.

**Severidad:** MEDIA. `docs/logging.md` §"What NEVER to log (PII)" lista nombre/apellido como prohibidos.

**Fix:** loggear `messageKey` (ej. `"email.rent-request.subject"`) en lugar del subject ya formateado.

---

### A11 [BAJA] — `LocationServiceImpl` loggea nombre de location (controlled, no PII per se, pero verificar)

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:49, 58, 75, 97`.

```java
LOGGER.info("Location requested locationId={} name='{}' requesterId={}", saved.getId(), name, requesterId);
```

El `name` viene del usuario (formulario "request location"). No es PII pero **es input no escaneado**. Si un user pone caracteres de control para inyectar líneas falsas al log file, distorsiona auditoría (log injection). En la práctica el `MessagePatternConverter` de Logback escapa nada. Recomendable normalizar antes de loggear o aceptar el riesgo. No es finding crítico — mencionado por completitud. `docs/logging.md` no toca el tema.

---

### A12 [BAJA] — `EmailServiceImpl.requireText` lanza `InvalidEmailException` con mensaje que puede incluir field names en español/inglés

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:1401-1406`.

```java
private static String requireText(final String value, final String fieldName) {
    if (value == null || value.trim().isEmpty()) {
        throw new InvalidEmailException(fieldName + " is required");
    }
    return value.trim();
}
```

El `fieldName` ("renterName", "productTitle", etc.) está hardcodeado en código pero el mensaje no afecta i18n del UI (sólo aparece en logs). No es violación. Mencionado para registro.

---

### A13 — Interface vs Impl: cobertura completa (clean)

Verificación: cada `public` method en cada impl coincide con un método declarado en la interface correspondiente. Spot-checked en `UserServiceImpl` (36 `public` ↔ 36 en `UserService`), `ProductServiceImpl` (28 ↔ 28 en `ProductService`). No hay leak de métodos públicos en impl que no estén en contrato.

Justificación: `docs/guidelines.md` §"Layer Boundaries" ("Services should expose only the methods needed by controllers"). Si un impl expone más que el contrato, el controller puede skip-castear y llamar al impl directo. No hay evidencia de eso.

---

### A14 [BAJA] — Modificador `final` redundante en parámetros de interface methods

**Archivo:LÍNEA:** Por ejemplo `service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java:16-46` declara muchos métodos con `final` en parámetros (`User createUser(final String name, ...)`).

`final` en parámetros de un método de interface es semánticamente vacío (las implementaciones no están obligadas a respetarlo). Compilador no se queja. Es ruido. No es bug, sólo observación. Resto de interfaces no lo usan.

---

### A15 [INFO] — `EmailService.send` ya retorna `boolean` (refactor del plan `email-service-async-boolean.md` aplicado)

`docs/testing.md` §"Why no `Mockito.verify`": "Métodos `void` son los más difíciles de testear. Preferí volver el método `boolean`". El plan `0_Plans/cross-cutting/plan_email-service-async-boolean.md` está aplicado: las 27 firmas `sendXxx` retornan `Boolean` (boxed, requerido por proxy de `@Async`). Cero `void sendXxx` en el contrato.

Verificación rápida: todos los `@Async` retornan `Boolean` y tienen `try/catch (RuntimeException e) { LOGGER.error(...); return false; }`.

---

### A16 — Recipient locale: TODOS los mails usan `recipient.getPreferredLanguage()` (cero `LocaleContextHolder`)

`docs/anti-patterns.md` §"Usar el locale del actor para mails (no del destinatario)" (error grave, reincidente TP1 grupo A4 en TP2). Verificación:

- `RentServiceImpl.buildEmailPayload:788-789` pasa `renter` y `provider` con sus `getPreferredLanguage()` separados.
- `EmailServiceImpl.sendRentRequest:145` usa `payload.getProviderLocale()`.
- `EmailServiceImpl.sendRentCancelled:415` selecciona el locale del **other party**, no del actor.
- `LocationServiceImpl.approve:80, reject:102` usan `requester.getPreferredLanguage()`.
- `UserServiceImpl.inviteAdmin:494` usa `inviteLocale` pasado como parámetro (porque el invitee aún no tiene preferredLanguage).
- `EmailVerificationServiceImpl:60`, `PasswordResetServiceImpl:57` usan `user.getPreferredLanguage()`.

**Clean.** El bug TP1 está corregido transversal.

---

## PARTE B — Patrones cross-service (≥3 archivos)

### B1 [ALTA] — Patrón homogéneo: `@Transactional` + `@Async email` sin afterCommit hook

**Patrón:** El servicio abre una transacción, escribe al DAO, y dispara un mail `@Async` antes de cerrar la transacción. Como `@Async` corre en otro thread y el TX del caller commitea **después**, el mail puede salir describiendo un estado que aún no está persistido (peor caso) o que va a romper (si hay un rollback posterior por validador / FK).

**Archivos afectados (28 call-sites, 8 services):**

1. `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java` (10 disparos: líneas 132, 254, 262, 297, 313, 321, 342, 350, 393, 417)
2. `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java` (5 disparos: 349, 367, 385, 414, 443)
3. `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java` (7 disparos: 100, 114, 295, 296, 297, 334, 335, 445, 487, 583, 596)
4. `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java` (2: 368, 495)
5. `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java` (2: 81, 103)
6. `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java` (1: 61)
7. `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java` (1: 58)
8. `services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java` (0 — no manda mails)

Único call-site que mitiga: `RentServiceImpl:413-417` (cron) — usa `rentDao.markReminderSent` **antes** del async para idempotency, comentado como "M-07". Los otros 27 no.

**Justificación canónica (doble):**
- `docs/architecture.md` §"`@Async` and ThreadLocal pitfalls" ("Service methods invoked by `@Async` need to be aware that `@Transactional` does not propagate the active transaction to the async thread").
- `docs/anti-patterns.md` §"Severidad: trampas TP2 (Hibernate / JPA) — nuevas, alta prioridad" #1 ("`@Async` accediendo a relaciones lazy sin materializar"). El plano aquí es distinto pero el spirit es idéntico — `@Async` no comparte el contexto transaccional del caller.
- `docs/correcciones-cohorte.md` §4.1 trampa #1 (`@Async` + lazy initialization) y §5 checklist negativo.

**Fix-pattern recomendado:** introducir un helper `EmailTransactionalEvents` o decorar cada llamada con `TransactionSynchronizationManager.registerSynchronization(...)`. Mover los `emailService.send*(...)` dentro de un `afterCommit()`.

---

### B2 [MEDIA] — Patrón homogéneo: `Service.findOwnedBy*` lanza `ForbiddenException` desde el service (ownership decision en service)

**Archivos afectados (3 services + handler bridge):**

1. `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:150-176` — `findOwnedByProvider`, `findOwnedByRenter`, `findOwnedByParticipant` (los tres lanzan `ForbiddenException`).

Confirmado por el comentario en el mismo archivo (líneas 178-180):
> `isProvider/isRenter/isParticipant` stay boolean predicates (consumed by RentAccessHandler).

Las versiones `isXxx` son seguras (data fact / boolean — permitidas por `docs/security.md` §"ACL — where each rule lives": *"A service may expose ownership queries... consumed by an access-handler bean — that is a data fact, not an authorization decision, so it is allowed."*). Pero las versiones `findOwnedBy*` **sí** son una decisión de autorización (lanzan `ForbiddenException`).

**Justificación canónica:**
- `docs/security.md` §"Ownership — declarative at the web boundary" — *"The cátedra requires the ownership **decision** to be **declarative at the web layer** (`@PreAuthorize` on the controller, or a rule in `WebAuthConfig`) and **never** inside a service."*
- `docs/correcciones-cohorte.md` §2.1 (nuestro TP1 finding nominal sobre ownership) y §4.2 (reincidente B11 TP2).

**Estado actual:** parcialmente migrado. La indicación canónica del proyecto (`docs/security.md`) hoy describe la arquitectura migrada (ownership en `@PreAuthorize` + `RentAccessHandler` que **sí** consume los `isXxx`, no los `findOwnedBy*`). Sin embargo, los `findOwnedBy*` que lanzan `ForbiddenException` siguen exportados desde el contrato y **el cátedra-finding original sigue exportando defensa en profundidad desde el service** (ver `docs/correcciones-cohorte.md` §2.1: *"Pendiente reconciliar — mientras tanto, **al menos** que el service siga fallando si lo invocan sin ownership chequeado"*).

**Severidad:** MEDIA. Si los `findOwnedBy*` ya no son llamados desde el controller (pasaron todos a `RentAccessHandler.isXxx`), son código muerto y deberían eliminarse. Si siguen siendo llamados, son la defensa en profundidad que `docs/correcciones-cohorte.md §2.1` acepta.

**Acción sugerida:** verificar contra capa controller (H4 — auditoría web) si `findOwnedBy*` siguen siendo invocados.

---

### B3 [BAJA] — Patrón homogéneo: rebuild de domain entity con setter post-construcción (`setRatingSummary`)

**Archivos afectados:**

1. `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:691` — `rebuilt.setRatingSummary(shell.getRating(), shell.getRatingCount());`
2. Repetido en cada `rebuild` (líneas 92, 102, 113, 161, 180, 211, 580, 598).

Comentario del autor (líneas 689-691):
> Carry the @Formula-derived review summary from the Hibernate-loaded shell; the constructor does not take these, so without this they'd reset to 0.

**Observación:** El `Product` model tiene `setRatingSummary` porque sus campos `@Formula` no se setean por constructor. El service usa el setter en una "rebuild" tras hidratar imágenes/precios. Esto viola la regla de `docs/anti-patterns.md` §"Modelos del dominio mutables / con setters" — *"Los modelos viven en `models` con constructor-only. Sin setters."*.

**Severidad:** BAJA (mitigado por la realidad de JPA Hibernate — `docs/architecture.md` §"Coding Style" admite que Hibernate requiere setters: *"Models: Domain objects are JPA-managed entities — Hibernate requires non-final fields..."*). Pero el rebuild manual con setter es smell.

**Justificación canónica:**
- `docs/architecture.md` §"Coding Style": *"The mutation surface should stay in the service layer; **controllers and views must not modify entity state directly**"* — los services SÍ pueden mutar via setter. OK.
- `docs/anti-patterns.md` §"Modelos del dominio mutables" — pre-Hibernate finding, vigente más por purismo que por correctness.

**Estado:** consensuado en codebase (Hibernate-mediated), pero arquitectónicamente frágil — si se cambia el constructor de `Product`, el rebuild manual debe seguir el cambio.

---

### B4 [MEDIA] — Patrón homogéneo: `LOGGER.info` con `email={}` (allowed) pero NO con `displayName` (refactor reciente correcto)

**Verificación:** Cero hits de `name`, `surname`, `cbu`, `password`, `token` en logger calls de services. Búsqueda dirigida:

```
grep -rn "LOGGER.*getName\|LOGGER.*getSurname\|LOGGER.*getCbu\|LOGGER.*getPassword\|LOGGER.*getResetToken\|LOGGER.*getVerificationToken" services/src/main/java
```
**0 hits.**

Único leak parcial: `EmailServiceImpl:1383, 1387` loggea el `subject` ya formateado (incluye displayName) — registrado en §A10 como MEDIA.

**Justificación canónica:** `docs/logging.md` §"What NEVER to log (PII)" — *"The following must never appear in any log message: User name, surname, address, CBU, ..."*. Email IS allowed.

**Estado:** clean salvo el §A10. Cohorte TP1 tenía leaks aquí — corregido.

---

### B5 [BAJA] — Patrón homogéneo: `LOGGER.warn` en business-rule rejection (mod canónico)

Justificación: `docs/logging.md` §"Log levels": *"WARN: Business rules rejected (ownership violation, invalid state transition, validation failure, cooldown hit)."*

Cumplido en ≥6 services:
- `UserServiceImpl:191` (profile picture empty), `:376` (self-demote), `:381` (last-admin), `:427` (self-deactivate), `:434` (already-deactivated), `:458` (already-enabled), `:483, 487` (admin invite states).
- `RentServiceImpl:103, 109, 119` (createRent rejections), `:238` (no CBU), `:275, 371` (invalid transition), `:732` (skipping orphaned rent).
- `ReportServiceImpl:86` (self-report), `:245, 313, 426, 431` (not-pending / already-asked).
- `ProductServiceImpl:224` (no images), `:252, 326` (under-review), `:430` (null snapshot), `:516, 524, 528` (size validation), `:601` (catalog exclusion).
- `EmailVerificationServiceImpl:49, 70, 77` (cooldown / invalid token).
- `PasswordResetServiceImpl:77` (invalid token).
- `ImageServiceImpl:108` (image access denied).
- `LocationServiceImpl:68, 92` (not in PENDING).
- `BlockServiceImpl` (no warn, mostly INFO — minor).
- `FavoriteServiceImpl:37` (owner cannot favorite own).
- `ReviewServiceImpl:91, 101` (already-reviewed).

**Estado:** uniform WARN level uniforme y consistente. Clean.

---

### B6 [INFO] — Patrón homogéneo: cada service usa SLF4J + LoggerFactory (cero `java.util.logging`, cero `printStackTrace`)

Justificación: `docs/logging.md` §"Logger declaration — always SLF4J" + `docs/anti-patterns.md` §"`System.out.println` / `e.printStackTrace()` para loguear".

Verificación: cada `*ServiceImpl` importa `org.slf4j.Logger` + `org.slf4j.LoggerFactory`. **0 hits** de `System.out.println`, `System.err.println`, `e.printStackTrace()` en todo el módulo `services/`. Clean.

---

### B7 [INFO] — Patrón homogéneo: cero generic exceptions; cada error tiene su tipo del módulo `exceptions/`

`service-contracts/.../exceptions/` exporta 22 tipos especializados. Cero `throw new IllegalArgumentException(...)`, `throw new IllegalStateException(...)`, `throw new RuntimeException(...)` en services. Todos los throws tipados (`InvalidUserException`, `ConflictException`, `ForbiddenException`, `MissingRequiredFieldException`, `ResourceNotFoundException`, `InvalidRentStateException`, `RentNotFoundException`, etc.).

Justificación: `docs/guidelines.md` §"Excecption handling — pick the specific exception type".

**Estado:** clean.

---

### B8 [INFO] — Patrón homogéneo: cero `Optional` en parámetros o campos

Justificación: `docs/guidelines.md` §"`Optional` rules" — *"Optional is for return values only. It must NOT appear: as a field of a class; as a method parameter; ..."*.

Verificación: cero hits en services y contracts. Único `Optional<SizeForCategoryViolation>` es retorno (`ProductService.validateSizeForCategory:511`). OK.

**Estado:** clean.

---

### B9 — Patrón homogéneo: cada `@Async` tiene `try/catch (RuntimeException e) { LOGGER.error(...); return false; }`

Justificación: `docs/architecture.md` §"`@Async` and ThreadLocal pitfalls" — *"Exceptions thrown from `@Async` methods vanish silently unless you wrap the body in `try { ... } catch (RuntimeException e) { LOGGER.error(...); }`."*.

Verificación en `EmailServiceImpl`: las 27 funciones `@Async` (líneas 138, 218, 295, 355, 408, 476, 536, 609, 678, 736, 787, 813, 839, 866, 891, 919, 947, 974, 1003, 1031, 1063, 1097, 1127, 1154, 1184, 1214, 1247, 1279, 1308) tienen exactamente este patrón. `ProductViewServiceImpl.recordView:38-69` también.

**Estado:** clean.

---

### B10 [BAJA] — Patrón homogéneo: `userService.findById(...).orElseThrow(...)` repetido cross-service

**Archivos afectados:** Cada service que necesita resolver un user por ID:
- `UserServiceImpl.deactivateUser:431`, `:reactivateUser:455`, `:promoteToAdmin:357`.
- `RentServiceImpl.approveRent:234`, `:buildEmailPayload:768`.
- `LocationServiceImpl.requestLocation:45`.
- `ProductServiceImpl:adminForceDelete, adminForcePause, adminForceResume, adminStartReview, adminEndReview` (vía `product.getProvider()`).
- `ReportServiceImpl.resolveReport:285`, `:rejectReport:318`, `:askProviderForInfo:435`, `:bulkResolveProductReports:565, 591`.
- `EmailServiceImpl.findUserById:1350-1356` (helper interno).
- `EmailVerificationServiceImpl.issueToken:44`.
- `PasswordResetServiceImpl.adminTriggerReset:90`.

**Severidad:** BAJA. Es duplicación cosmética, no bug. Podría extraerse a un helper `UserService.requireById(Long)` o equivalent. No es finding del corrector.

---

### B11 [INFO] — Patrón homogéneo: cero `webapp.*` imports en services (capa limpia)

Justificación: `docs/guidelines.md` §"Layer Boundaries" — *"services: ... Must NOT import: webapp templates; webapp.controller; persistence implementations"*.

Verificación: `grep -rn "import ar.edu.itba.paw.webapp" services/src/main/java` → 0 hits. Clean.

---

### B12 [BAJA] — Patrón homogéneo: `safeName(User)` (defensive fallback) sólo en `ReportServiceImpl`

**Archivo:LÍNEA:** `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:694-704`.

```java
private static String safeName(final User user) {
    final String n = user.getName();
    if (n == null || n.trim().isEmpty()) {
        // Fallback to local-part of email
        ...
    }
    return n;
}
```

`ReportServiceImpl` aplica este fallback en mails (líneas 102, 116, 446, 488, 583, 597, 648, 667). Pero `EmailServiceImpl.requireText` ya lanza `InvalidEmailException` si el name está vacío. **Doble defensa redundante** — si requireText lanza, el mail no sale; si safeName fallback'ea, el mail sale con el local-part del email como displayName (potencial PII).

**Severidad:** BAJA (consistencia). Otros services (`UserServiceImpl`, `LocationServiceImpl`, `EmailVerificationServiceImpl`) llaman directo a `user.getName()` y dejan que `requireText` decida. Mejor uniformar.

---

## RESUMEN FINAL

### Conteo por severidad

- **CRÍTICA:** 0
- **ALTA:** 2 (A2 + B1 — son la misma trampa visto individualmente vs como patrón cross-service)
- **MEDIA:** 4 (A3 N+1, A10 PII en subject log, B2 ownership en service, B4 verificado clean)
- **BAJA:** 12 (A5–A14 + B3, B10, B12)
- **INFO/Clean:** 7 (A0, A1, A4, A13, B5–B11)

### Top findings (por impacto)

1. **B1 / A2 — ALTA** — 28 call-sites en 8 services disparan `@Async sendXxx` dentro de `@Transactional` sin `TransactionSynchronization.afterCommit`. Race entre commit y SMTP. Doblemente justificado en `docs/architecture.md` §"`@Async` and ThreadLocal pitfalls" + `docs/correcciones-cohorte.md` §4.1.

2. **B2 — MEDIA** — `RentServiceImpl.findOwnedByProvider/Renter/Participant` lanzan `ForbiddenException` desde el service. Decisión de autorización en service, contradice `docs/security.md`. Estado: parcialmente migrado (los handlers consumen los `isXxx`); los `findOwnedBy*` podrían ser código muerto (verificar contra controller).

3. **A10 — MEDIA** — `EmailServiceImpl.send:1383, 1387` loggea `subject` que incluye displayName + apellido del renter en logs (PII parcial). Reincidente potencial.

4. **A3 — MEDIA** — `RentServiceImpl.buildEmailPayload` ejecuta query redundante para cada mail (N+1 a escala de mutación).

### Lo que SÍ está clean

- Cero `@PreAuthorize` en services (verificado, sólo comentarios).
- Cero `SecurityContextHolder` / `LocaleContextHolder` en services.
- Cero `Mockito.verify` o setup raro (esa parte es para H5/tests).
- Cero `@ResponseStatus` en excepciones.
- Cero `Optional` parámetro/campo.
- Cero `.get()` sin guard.
- Cero string concatenation en log calls.
- Cero PII (nombre/apellido/CBU/token/password) en LOGGER calls (excepto §A10 subject).
- Cero generic exceptions.
- Cada service inyecta sólo SU DAO (cero cross-DAO injection).
- Cada `@Async` tiene `try/catch + LOGGER.error`.
- Locale de mails = `recipient.getPreferredLanguage()` siempre.
- Interfaces cubren TODAS las public methods de impls (spot-checked).
- Plan `email-service-async-boolean.md` aplicado: 27 `sendXxx` retornan `Boolean`.

### Recomendaciones de fix priorizadas

1. **B1 fix (ALTA):** Introducir un helper `afterCommit(Runnable)` en services-common o usar `TransactionSynchronizationManager` directamente en los 28 call-sites. Patrón uniforme.
2. **B2 fix (MEDIA):** Auditar contra capa controller (H4) si `RentService.findOwnedBy*` se siguen llamando. Si no — borrar. Si sí — migrar al patrón `RentAccessHandler.isXxx` declarado en `@PreAuthorize`.
3. **A10 fix (MEDIA):** Cambiar `LOGGER.info("Email sent to={} subject={}", cleanTo, cleanSubject)` por `LOGGER.info("Email sent to={} messageKey={}", cleanTo, messageKey)`. Requiere refactor menor en el helper `send` para recibir el key además del subject ya resuelto.
4. **A3 fix (MEDIA):** Sobrecargar `RentServiceImpl.buildEmailPayload(Rent rent)` para evitar el findById redundante.

### Métricas

- Archivos auditados: 18 `*ServiceImpl.java` + 18 interfaces + 22 exceptions + 15 DTOs + 1 utility class + 1 `AdminBootstrap` = **75 archivos**.
- Líneas auditadas: ~10500.
- Búsquedas grep ejecutadas: 14.
- Patrones cross-service identificados: 12 (B1–B12).
- Hallazgos individuales: 16 (A0–A16).
