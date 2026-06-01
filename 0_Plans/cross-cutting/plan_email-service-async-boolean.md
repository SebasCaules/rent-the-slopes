# Plan — `EmailService`: `@Async void` → `@Async Boolean` + arreglo de leak async

**Tipo:** Refactor (cross-módulo: `service-contracts` + `services`)
**Motivación:** devolución cátedra (§2.1 TP1): tests con solo `assertDoesNotThrow` no validan
el comportamiento prometido. `docs/testing.md` / `PAW_Directives.md` §8: si un `void` necesita
test, cambiar la firma a `boolean` para poder assertar el retorno.

## Decisión de diseño (fijada por precedente del repo)

`ProductViewService.recordView` ya resolvió "`@Async` + necesito assertar el resultado":
**`@Async` + `Boolean` (boxed, no primitivo)**.

- El proxy JDK de `@Async` devuelve `null` al caller para tipos no-`Future`. Con `boolean`
  primitivo, el unboxing de `null` → `NullPointerException` / `AopInvocationException` en prod.
  Con `Boolean` boxed, el caller en prod **descarta el `null`** sin romper.
- En unit tests (instancia directa / `@InjectMocks`, **sin proxy**) el método corre sincrónico y
  el `Boolean` real es observable → se asertea.
- Contrato uniforme: `true` = mail despachado; `false` = validación fallida / fallo SMTP tragado
  por el borde `@Async`.

## Alcance

Los ~29 métodos `send*` de `EmailService` pasan de `void` → `Boolean`. Ningún caller cambia
(todos descartan el retorno: `RentServiceImpl`, `ReportServiceImpl`, `UserServiceImpl`,
`ProductServiceImpl`, `LocationServiceImpl`, `EmailVerificationServiceImpl`,
`PasswordResetServiceImpl`).

## Pasos

1. **`EmailService` (interface):** `void send*` → `Boolean send*`. Javadoc de clase explicando el
   contrato `@Async Boolean` (igual que `recordView`).
2. **`EmailServiceImpl`:**
   - Toda firma pública `void` → `Boolean`.
   - Happy path: `return send(...)`.
   - `catch (RuntimeException)`: agregar `return false;`.
   - **Arreglo del leak `@Async`** en los 8 métodos que dejan validación/lookup fuera del `try`
     (`sendAdminInvite`, `sendProductUnderReviewToProvider`, `sendProductReviewEndedToProvider`,
     `sendAdminQuestionToProvider`, `sendProviderResponseToAdmin`,
     `sendBulkReportsResolvedAdminBroadcast`, `sendLocationApproved`, `sendLocationRejected`):
     mover toda la validación **dentro** del `try` → si falla, `return false` en vez de propagar.
   - Helpers `sendReminderTo` / `sendExpiredTo`: devuelven `boolean` (`return send(...)`).
     `sendRentReminder` / `sendRentExpired`: agregan los dos resultados.
   - `send(...)` privado: `void` → `boolean` (`true` tras envío OK, `false` en
     `MessagingException` y en fallo SMTP).
3. **`EmailServiceImplTest`:** reescribir los 5 tests `assertDoesNotThrow` →
   `assertFalse` (validación fallida) / `assertTrue` (envío OK).

## Verificación

`mvn test -pl services -Dtest=EmailServiceImplTest` + `mvn compile` (callers sin cambios).
