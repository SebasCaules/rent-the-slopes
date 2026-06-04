# Plan R2 — Guard global: cuentas deshabilitadas NO reciben mails

> **Tipo:** Refactor (defensa cross-cutting de `EmailService`)
> **Carpeta:** `0_Plans/cross-cutting/`
> **Fecha:** 2026-06-03
> **Plan maestro:** [`../moderation/plan_account-lifecycle-and-admin-invites.md`](../moderation/plan_account-lifecycle-and-admin-invites.md)
> **Hallazgos cubiertos:** R2 (regla nueva derivada del audit); colateral A-INV2 (mail "te promovimos" a banned).
> **Sin schema migration.** Solo `services/EmailServiceImpl.java` + tests.

---

## 0. Síntoma reportado

El usuario reportó: *"un usuario desactivado que todavía tiene ROLE_ADMIN sigue recibiendo notificaciones de admin"*. La regla deseada es **dura**: una cuenta `enabled=false` no debe recibir ningún mail no-relevante, incluyendo notificaciones admin que su rol nominal le habilitaría.

Cobertura colateral: A-INV2 (`inviteAdmin` promueve a un banned + le manda mail "te promovimos") queda mitigado en este plan vía el guard de email (R5 lo cierra con un guard explícito en `inviteAdmin`).

---

## 1. Estado actual del email — mapeo de flows

`EmailServiceImpl` tiene **33 métodos públicos** `@Async`, agrupados así por **cómo resuelven al destinatario**:

### Tipo A — recibe `Long userId/providerId/requesterId`

| Método | Resuelve User vía | Destinatario logueable |
|---|---|---|
| `sendAdminPromoted(Long userId, Locale)` | `findUserById` | sí |
| `sendProductRemovedByAdmin(Long providerId, ...)` | `findUserById` | sí |
| `sendProductPausedByAdmin(Long providerId, ...)` | `findUserById` | sí |
| `sendProductResumedByAdmin(Long providerId, ...)` | `findUserById` | sí |
| `sendProductUnderReviewToProvider(Long providerId, ...)` | `findUserById` | sí |
| `sendProductReviewEndedToProvider(Long providerId, ...)` | `findUserById` | sí |
| `sendLocationApproved(Long requesterId, ...)` | `findUserById` | sí |
| `sendLocationRejected(Long requesterId, ...)` | `findUserById` | sí |

Estos 8 ya tienen el `User` cargado dentro del método → guard de **1 LoC**: `if (!user.isEnabled()) { LOGGER.warn(...); return false; }`.

### Tipo B — recibe `RentEmailPayload` (con `User renter`, `User provider` materializados)

| Método | Destinatario(s) |
|---|---|
| `sendRentRequest` | provider |
| `sendRentDecisionToRenter` | renter |
| `sendPaymentInitiated` | provider |
| `sendPaymentAccepted` | renter |
| `sendRentCancelled` | renter OR provider (según `cancelledByProvider`) |
| `sendPaymentCancelled` | provider |
| `sendRentReminder` | **renter AND provider** (dual) |
| `sendReturnReminder` | **renter AND provider** (dual) |
| `sendReturnLate` | **renter AND provider** (dual) |
| `sendRentExpired` | **renter AND provider** (dual) |
| `sendReturnInitiated` | (revisar — payload-based) |
| `sendReturnConfirmed` | (revisar — payload-based) |

Tienen el `User` ya materializado → guard sobre `user.isEnabled()` directo. Para los dual-recipient: si un lado disabled, omitir SOLO ese lado, mantener el otro.

### Tipo C — recibe `String email` (sin user previamente resuelto)

| Método | Caller |
|---|---|
| `sendEmailVerification(String toEmail, String name, String verifyUrl, Locale, int)` | `EmailVerificationServiceImpl` (al registrarse o resend) |
| `sendPasswordResetLink(String toEmail, ...)` | `PasswordResetServiceImpl` |
| `sendAdminInvite(String toEmail, String registerUrl, Locale)` | `UserServiceImpl.inviteAdmin` (stub recién creado) |
| `sendAdminQuestionToProvider(String providerEmail, String providerName, ...)` | `ReportServiceImpl` |
| `sendProviderResponseToAdmin(String adminEmail, ...)` | `ReportServiceImpl` |
| `sendBulkReportsResolvedAdminBroadcast(String adminEmail, ...)` | `ReportServiceImpl` (broadcast) |
| `sendReportReceived(String reporterEmail, ...)` | `ReportServiceImpl` |
| `sendReportSubmittedAdminAlert(String adminEmail, ...)` | `ReportServiceImpl` |
| `sendReportResolvedAdminBroadcast(String adminEmail, ...)` | `ReportServiceImpl` |
| `sendReportReviewedToReporter(String reporterEmail, ...)` | `ReportServiceImpl` |
| `sendProductModeratedToProvider(String providerEmail, ...)` | `ReportServiceImpl` |

Para este grupo, el guard requiere un **lookup**: `userService.findByEmail(email)` → si presente y `!enabled` → no enviar. **Si no está en BD** (e.g., `sendAdminInvite` a un email que apenas se acaba de stubear, o un mail a alguien externo) → enviar normal. Excepción importante: el stub recién creado por `inviteAdmin` SÍ está en BD con `enabled=true` por default, así que pasa el guard correctamente.

### Cobertura por upstream filtering — flujos broadcast

Los flows `notifyAdminsResolved` y similares en `ReportServiceImpl` ya usan `findEnabledByRole(ADMIN)` o `findEnabledByRoleExcept(ADMIN, ...)` (verificado en `UserServiceImpl:411-419`). **Esos ya filtran `enabled=TRUE` en el JOIN/WHERE de la query**. Resultado: el broadcast nunca recorre admins disabled. → R2 ya está cubierto para broadcasts; el guard de email es **defensa en profundidad**.

---

## 2. Decisión de diseño

### D1 (del plan maestro): guard en cada método público vs. en `send()` central

**Elegida: A (guard por método)** con un helper privado en `EmailServiceImpl`:

```java
/**
 * Returns true if the recipient address can be safely emailed. False (with WARN log) if the email
 * maps to a user with enabled=false: disabled accounts must not receive mail. Returns true if the
 * email does NOT exist in users (genuine external recipient — e.g. brand-new admin invite stub
 * lookup happens before the row exists).
 *
 * Single source of truth for the "don't mail disabled accounts" rule (R2). Each public @Async
 * method calls this once after requireText, before the heavy template work.
 */
private boolean isRecipientEnabled(final String email) {
    if (email == null || email.isBlank()) return false;
    final Optional<User> maybeUser = userService.findByEmail(email);
    if (maybeUser.isEmpty()) return true;       // not a known user — external or pre-stub
    if (maybeUser.get().isEnabled()) return true;
    LOGGER.warn("Email suppressed: recipient is disabled email={}", email);
    return false;
}
```

**Por qué no B (chequeo único en `send()`):** `send()` es transporte puro (toma `to`/`subject`/`htmlBody` ya armados); meter ahí un lookup mezcla concerns y obligaría a hacer el lookup tarde (después de armar el HTML, lo cual es desperdicio). El guard al inicio de cada método público corta antes de cualquier trabajo.

**Por qué no C (`EmailRecipientPolicy` bean):** overkill. El patrón A se puede refactorizar a C en una segunda iteración si aparecen otros call-sites o un segundo `EmailService` (que no se prevé).

### Estado actual de `userService.findByEmail` en `EmailServiceImpl`

`userService` ya está inyectado (líneas 45 + 83 del archivo, `@Lazy` para romper el ciclo). El helper `findUserById` existente lo usa. → cero infraestructura nueva.

---

## 3. Fases

### Fase 2.1 — Auditar y documentar el mapeo

**Objetivo:** producir la tabla del §1 dentro del código como javadoc/comentario header de `EmailServiceImpl`, para que el próximo dev entienda **por qué** cada método tiene el guard.

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java`

**Cambios:**
- Agregar comentario header arriba del primer `@Async`:

```java
// =================================================================================
// R2 guard: cuentas deshabilitadas NO reciben mails.
// Cada método público invoca isRecipientEnabled(email) o user.isEnabled() inmediatamente
// después de requireText, y aborta con WARN si el destinatario está deshabilitado.
// Para flows dual-recipient (rent-reminder, return-reminder, return-late, rent-expired)
// el guard se aplica POR DESTINATARIO en sendReminderTo/sendReturnReminderTo/etc.
// Detalle del mapeo: 0_Plans/cross-cutting/plan_email-disabled-recipient-guard.md §1
// =================================================================================
```

**Estimación:** S.

**Depends on:** ninguno.

---

### Fase 2.2 — Helper `isRecipientEnabled`

**Objetivo:** introducir el helper privado descripto en §2.

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java`

**Cambios:**
- Agregar el método justo después de `findUserById` (linea ~1666).
- Importar `Optional` (ya está).
- Verificar que `userService` ya está disponible (sí — inyectado `@Lazy`).

**Estimación:** S.

**Depends on:** Fase 2.1 (cosmético, no técnico).

---

### Fase 2.3 — Insertar guard en métodos Tipo C (recibe String email)

**Objetivo:** llamar `isRecipientEnabled(cleanEmail)` al inicio de cada uno de los 11 métodos Tipo C; si retorna false, `return false` con WARN.

**Patrón canónico:**

```java
@Async
@Override
public Boolean sendEmailVerification(final String toEmail, final String name,
                                     final String verifyUrl, final Locale locale, final int ttlHours) {
    try {
        final String cleanTo = requireText(toEmail, "toEmail");
        if (!isRecipientEnabled(cleanTo)) return false;
        // ... rest ...
    }
    // ... catches ...
}
```

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java` (todos los métodos Tipo C listados en §1).

**Estimación:** M (11 métodos × ~2 LoC + verificación visual).

**Depends on:** Fase 2.2.

---

### Fase 2.4 — Insertar guard en métodos Tipo A (recibe userId)

**Objetivo:** después del `findUserById`, si `!user.isEnabled()` → WARN + `return false`.

**Patrón canónico:**

```java
@Async
@Override
public Boolean sendAdminPromoted(final Long userId, final Locale locale) {
    try {
        final User user = findUserById(userId, "userId");
        if (!user.isEnabled()) {
            LOGGER.warn("Email suppressed: recipient is disabled userId={}", userId);
            return false;
        }
        // ... rest ...
    }
}
```

**Archivos:** mismo `EmailServiceImpl.java`, todos los métodos Tipo A.

**Estimación:** M (8 métodos × 2 LoC).

**Depends on:** Fase 2.2.

---

### Fase 2.5 — Guard en métodos Tipo B (RentEmailPayload single-recipient)

**Objetivo:** check `recipient.isEnabled()` después de extraer `renter`/`provider` del payload.

**Métodos single-recipient (Tipo B parte 1):**
- `sendRentRequest` (provider)
- `sendRentDecisionToRenter` (renter)
- `sendPaymentInitiated` (provider)
- `sendPaymentAccepted` (renter)
- `sendRentCancelled` (renter OR provider)
- `sendPaymentCancelled` (provider)
- `sendReturnInitiated` / `sendReturnConfirmed` (revisar destinatario)

Patrón:
```java
final User provider = payload.getProvider();
if (!provider.isEnabled()) {
    LOGGER.warn("Email suppressed: provider is disabled rentId={}", payload.getRentId());
    return false;
}
```

**Archivos:** `EmailServiceImpl.java`.

**Estimación:** M.

**Depends on:** Fase 2.2.

---

### Fase 2.6 — Guard en métodos Tipo B (RentEmailPayload dual-recipient)

**Objetivo:** para los 4 dual-recipient (`sendRentReminder`, `sendReturnReminder`, `sendReturnLate`, `sendRentExpired`), aplicar el guard **por destinatario**: si renter `enabled=false`, omitir SOLO la mitad renter, mantener la mitad provider (y viceversa).

**Patrón:** mover el check al helper `sendReminderTo` / `sendReturnReminderTo` / `sendReturnLateTo` / `sendExpiredTo`:

```java
private boolean sendReminderTo(final String toEmail, final String recipientName, ...) {
    if (!isRecipientEnabled(toEmail)) return false;
    // ... rest of the build + send ...
}
```

> Como `isRecipientEnabled` ya hace `findByEmail`, no hace falta inyectar el `User` desde el caller — el guard usa el `toEmail` ya extraído.

El método público no cambia la semántica del return: hoy retorna `renterNotified && providerNotified`. Si uno de los lados ahora retorna `false` por el guard, el método público retorna `false` (correcto: "no se mandó a ambos").

> **Comportamiento aceptable:** la semántica del retorno del método público sigue siendo "ambos lados notificados". El test debe assertar que el guard cubre el caso "renter enabled + provider disabled → retorna false (porque provider no fue notificado), pero renter SÍ recibió el mail".

**Archivos:** `EmailServiceImpl.java` — los 4 helpers `sendXxxTo`.

**Estimación:** M.

**Depends on:** Fases 2.2 + 2.5.

---

### Fase 2.7 — (Opcional, deferred) Refactor a `EmailRecipientPolicy`

**Estado:** no implementar ahora. Dejar comentario `// TODO(R2 follow-up): extract to EmailRecipientPolicy if a second EmailService implementation appears.`

**Depends on:** N/A.

---

### Fase 2.8 — Tests Mockito

**Objetivo:** cubrir los nuevos paths.

**Archivos:**
- `services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java` (crear si no existe; verificar primero — `EmailServiceImpl` tiene mucha lógica de templates que normalmente no se testea en service tests según `docs/testing.md`, pero el guard `isRecipientEnabled` SÍ es lógica de negocio que justifica test).

> **Sobre testear `EmailServiceImpl`:** `docs/testing.md` dice "test services con lógica de negocio". Hoy el cuerpo de los métodos es 90% template-building (rendering); los nuevos guards son lógica de negocio real. Justificable testear SÓLO el guard (no el template). Si crear el test class duplica setup, una alternativa válida es **no testear** y depender de la integración manual + el smoke test del plan maestro. La cátedra no penaliza ausencia de test si el método es "pasamanos".

**Cobertura mínima propuesta:**

1. `sendAdminPromoted(userId)` con user `enabled=true` → retorna `true` (mailSender mockeado para devolver OK), assert sobre retorno.
2. `sendAdminPromoted(userId)` con user `enabled=false` → retorna `false`. Mock `userService.findById` para devolver el user disabled.
3. `sendPasswordResetLink(email, ...)` con `userService.findByEmail` devolviendo `Optional.empty()` (email externo) → retorna `true` (mailSender mockeado OK).
4. `sendPasswordResetLink(email, ...)` con user `enabled=false` → retorna `false`.
5. `sendRentReminder(payload)` con renter disabled + provider enabled → retorna `false` (porque no es ambos), pero el mock de `mailSender.send` se invoca con la dirección del provider. → este test toca `mailSender.send` directamente, lo cual cae en territorio de "verify call" pero es necesario para probar la semántica dual.

**Reglas estrictas:**
- `@ExtendWith(MockitoExtension.class)` + `@InjectMocks EmailServiceImpl emailService` + `@Mock JavaMailSender mailSender`, `@Mock MessageSource messageSource`, `@Mock UserService userService`.
- AAA estructura con comentarios.
- **Sin `Mockito.verify`** — assertar sobre `Boolean` retorno. Para el caso dual (test 5), `verify` está prohibido por `docs/testing.md`; aceptar como limitación y rotar el assert a "el método retorna `false` (semántica del dual)" + integración manual para validar que el mail al provider sí salió.
- `JavaMailSender.send(...)` mockeado para no lanzar (default behavior basta).
- `MessageSource.getMessage(...)` mockeado con `Mockito.anyString()` para no romper el rendering.

**Estimación:** M.

**Depends on:** Fases 2.3–2.6.

---

## 4. Listado explícito — flujos que deben silenciarse para `enabled=false`

(Pre-implementación, para el usuario verifique que no falta ninguno.)

| Flow | Destinatario(s) | Silenciar si destinatario disabled |
|---|---|---|
| Rent request (provider) | provider | ✅ |
| Rent decision (renter) | renter | ✅ |
| Payment initiated (provider) | provider | ✅ |
| Payment accepted (renter) | renter | ✅ |
| Rent cancelled (renter or provider, según actor) | otro lado | ✅ |
| Payment cancelled (provider) | provider | ✅ |
| Rent reminder (dual) | renter + provider | ✅ por destinatario |
| Return reminder (dual) | renter + provider | ✅ por destinatario |
| Return late (dual) | renter + provider | ✅ por destinatario |
| Rent expired (dual) | renter + provider | ✅ por destinatario |
| Return initiated | (revisar) | ✅ |
| Return confirmed | (revisar) | ✅ |
| Email verification | user nuevo (recién creado, enabled=true por default) | ✅ (por defensa; raro que aplique) |
| Password reset | user existente | ✅ (cubre R3 parcialmente) |
| Admin promoted | user promovido | ✅ (cierra A-INV2 colateral) |
| Admin invite (stub) | email externo | ✅ — pero el stub recién creado tiene `enabled=true`, así que pasa el guard correctamente. R5 cierra el caso "re-invitar a disabled" con `ConflictException` antes de llegar acá. |
| Product removed by admin (provider) | provider | ✅ |
| Product paused by admin (provider) | provider | ✅ |
| Product resumed by admin (provider) | provider | ✅ |
| Product under review (provider) | provider | ✅ |
| Product review ended (provider) | provider | ✅ |
| Admin question to provider | provider | ✅ |
| Provider response to admin | admin | ✅ |
| Bulk reports resolved admin broadcast | admins | ya pre-filtrado por `findEnabledByRoleExcept(ADMIN)` — el guard es DiD. ✅ |
| Report received (reporter) | reporter | ✅ |
| Report submitted admin alert | admins | pre-filtrado por `findEnabledByRole(ADMIN)`. ✅ DiD. |
| Report resolved admin broadcast | admins | ídem. ✅ DiD. |
| Report reviewed reporter | reporter | ✅ |
| Product moderated to provider | provider | ✅ |
| Location approved (requester) | requester | ✅ |
| Location rejected (requester) | requester | ✅ |

**Total: 33 flows × 1 LoC guard ≈ 33 cambios mecánicos en un solo archivo.**

---

## 5. Checklist pre-PR

- [ ] Comentario header explicativo en `EmailServiceImpl`.
- [ ] Helper privado `isRecipientEnabled(String)` agregado.
- [ ] Cada uno de los 33 métodos `@Async` tiene el guard al inicio (verificación visual: grep `isRecipientEnabled\|isEnabled` debería aparecer al menos 33 veces sumando los dos patrones).
- [ ] Los 4 dual-recipient (`sendReminderTo`, `sendReturnReminderTo`, `sendReturnLateTo`, `sendExpiredTo`) tienen el guard en el helper, no en el público.
- [ ] Tests Mockito cubren happy / disabled / external-recipient / dual-recipient.
- [ ] `mvn test` pasa.
- [ ] Smoke manual: deshabilitar un admin desde el panel y disparar bulk-resolve → el admin no recibe el broadcast (verificar log INFO "Email suppressed").

---

## 6. Cross-references

- Audit: [`audits/ad-hoc/admin-panel-and-deactivation-audit.md`](../audits/ad-hoc/admin-panel-and-deactivation-audit.md) — A-INV2 (colateral).
- Plan maestro: [`moderation/plan_account-lifecycle-and-admin-invites.md`](../moderation/plan_account-lifecycle-and-admin-invites.md).
- Convenciones aplicadas: [`docs/architecture.md`](../../docs/architecture.md) (`@Async` + `try/catch`), [`docs/logging.md`](../../docs/logging.md) (`WARN` para business reject), [`docs/testing.md`](../../docs/testing.md) (sin `verify`), [`docs/correcciones-cohorte.md`](../../docs/correcciones-cohorte.md) (anti-pattern "mandar mails a destinatarios que no pueden actuar").

---

**FIN DEL PLAN R2.**
