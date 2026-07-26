# Plan R3 — Reset / verify-email no disparables sobre cuentas deshabilitadas

> **Tipo:** Bug Fix (defensa cross-service)
> **Carpeta:** `0_Plans/auth/`
> **Fecha:** 2026-06-03
> **Plan maestro:** [`../moderation/plan_account-lifecycle-and-admin-invites.md`](../moderation/plan_account-lifecycle-and-admin-invites.md)
> **Depende de:** R2 (helper de email + guard ya filtrando el mail efectivamente; R3 cierra el lado del **token issue**).
> **Sin schema migration.**

---

## 0. Síntoma reportado

El usuario reportó: *"un usuario desactivado no debería poder resetear contraseña ni disparar flujos que le manden mail"*. Hoy hay dos vectores activos:

1. `POST /forgot-password` con email de cuenta `enabled=false` → `PasswordResetServiceImpl.requestReset` busca al user, ve `Optional.of(user)` (sin filtrar `enabled`), emite un token nuevo (`setResetToken`), graba en BD y dispara `sendPasswordResetLink` (R2 lo silenciaría a nivel email, pero **el token ya quedó emitido**: si el atacante tiene acceso al inbox, igual puede usarlo si después la cuenta se reactiva).
2. `POST /verify-email/resend` con email de cuenta `enabled=false` pero `verified=false` (caso del stub fallido) → `EmailVerificationServiceImpl.resendByEmail` emite un token nuevo. R2 silencia el mail, pero el token igual queda.

R3 cierra ambos vectores en el **service** (donde nace el token), garantizando que ni siquiera se emita. Esto también ahorra writes a BD innecesarios.

---

## 1. Decisiones de diseño

### 1.1 Anti-enumeración preservada

Hoy `requestReset` para un email **inexistente** retorna `Optional.empty()` y loguea `INFO "Password reset requested for unknown email (suppressed)"`. El controller upstream muestra el flash neutro "si el email existe, te mandamos un link" (es el patrón anti-enumeración estándar). Si retornamos `Optional.empty()` también para **email existente pero disabled**, la respuesta al cliente es indistinguible → anti-enumeración intacta.

→ **Aceptado: retornar `Optional.empty()` silenciosamente.**

### 1.2 Mismo patrón para `resendByEmail`

`EmailVerificationServiceImpl.resendByEmail` ya tiene precedente: para `Optional.empty()` y para `isVerified()=true` retorna `Optional.empty()` sin emitir token. Extender el filter con `&& user.isEnabled()`.

### 1.3 `adminTriggerReset` — comportamiento bajo cuenta disabled

`PasswordResetServiceImpl.adminTriggerReset` llama internamente `requestReset(target.getEmail())`. Con el cambio de 3.1, eso será no-op silencioso para el target disabled. El admin verá el flash success (`adminPasswordResetSentForUserId`) sin que el mail salga. → Aceptable: el admin "intentó" pero el sistema rechazó por estado. Documentar.

→ **Decisión:** no agregar feedback "user is disabled" para no complicar la UX admin. El operador puede ver en `/admin/users` que el badge dice "Disabled" antes de apretar Reset. Si en una iteración futura el equipo lo quiere, se agrega un check explícito en `adminTriggerReset` que retorne `Optional.empty()` y un flash distinto al admin.

### 1.4 Por qué no en el guard de email

R2 (el guard en `EmailServiceImpl`) bloquea el envío del mail pero **no impide el side effect de emitir/persistir el token**. Si la cuenta se reactiva después y el atacante guardó el link viejo en su histórico, lo podría usar dentro del TTL. R3 cierra ese vector en el origen: el token no se emite. Defensa en profundidad: incluso si R2 falla, R3 ya impidió el daño.

---

## 2. Fases

### Fase 3.1 — `PasswordResetServiceImpl.requestReset` rechaza disabled

**Objetivo:** chequear `user.isEnabled()` después de `findByEmail`. Si `false`, retornar `Optional.empty()` con log `INFO`. NO emitir token, NO disparar mail.

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`

**Cambios (líneas 47-61 actuales):**

```java
@Override
@Transactional
public Optional<User> requestReset(final String email) {
    if (email == null) {
        return Optional.empty();
    }
    final String normalized = email.trim().toLowerCase(Locale.ROOT);
    final Optional<User> userOpt = userService.findByEmail(normalized);
    if (userOpt.isEmpty()) {
        // Do not log the email to avoid user-enumeration via logs.
        LOGGER.info("Password reset requested for unknown email (suppressed)");
        return Optional.empty();
    }
    final User user = userOpt.get();
    // R3 guard: a disabled account must not receive reset links. Mirror the unknown-email
    // path (silent Optional.empty + INFO log) so anti-enumeration is preserved.
    if (!user.isEnabled()) {
        LOGGER.info("Password reset requested for disabled account (suppressed) userId={}", user.getId());
        return Optional.empty();
    }
    final String token = UUID.randomUUID().toString();
    userService.setResetToken(user.getId(), token, LocalDateTime.now().plusHours(TOKEN_TTL_HOURS));
    // DB write completes before triggering async email send
    final String url = buildResetUrl(token);
    final Locale locale = LocaleUtils.fromLanguageTag(user.getPreferredLanguage());
    emailService.sendPasswordResetLink(user.getEmail(), user.getName(), url, locale);
    LOGGER.info("Password reset token issued for user id={} ttlHours={}", user.getId(), TOKEN_TTL_HOURS);
    return Optional.of(user);
}
```

**Verifica:**
- `psql`: `UPDATE users SET enabled=FALSE, deactivation_source='ADMIN' WHERE id=X;`
- POST `/forgot-password` con el email de X → flash "si el email existe…".
- `psql`: `SELECT reset_token, reset_token_expiration FROM users WHERE id=X` → ambos `NULL` (no se emitió token).
- Log: contiene "Password reset requested for disabled account (suppressed) userId=X".

**Tests:**

- `services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java` — agregar:
  - `testRequestResetWhenUserDisabledReturnsEmpty` → mock `userService.findByEmail` retorna `Optional.of(disabledUser)`; assert `result.isEmpty()`; sin `Mockito.verify`. (No podemos assertar que `setResetToken` NO se llamó sin `verify`, pero **podemos** verificarlo indirectamente: si `setResetToken` se hubiera llamado, el mock no tiene stub → o tira NPE o retorna null, lo cual implica un branch que no debería ejecutarse. La forma robusta: mock `userService.setResetToken` con `Mockito.lenient()...` y la otra ruta no debería entrar. **Compatible con la regla "sin verify":** lenient stubs no son verify.)

**Estimación:** S.

**Depends on:** ninguno.

---

### Fase 3.2 — `EmailVerificationServiceImpl.resendByEmail` rechaza disabled

**Objetivo:** extender el filter actual (`isVerified()`) con `isEnabled()`.

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java`

**Cambios (líneas 87-106 actuales):**

```java
@Override
@Transactional
public Optional<User> resendByEmail(final String email) {
    if (email == null) {
        return Optional.empty();
    }
    final Optional<User> userOpt = userService.findByEmail(email.trim().toLowerCase(Locale.ROOT));
    if (userOpt.isEmpty() || userOpt.get().isVerified() || !userOpt.get().isEnabled()) {
        // R3 guard: disabled accounts skip resend silently (same anti-enumeration flash as
        // unknown / already-verified branches).
        return Optional.empty();
    }
    final User user = userOpt.get();
    try {
        issueToken(user.getId());
        return Optional.of(user);
    } catch (VerificationCooldownException e) {
        LOGGER.info("Verification resend cooldown hit for user id={}", user.getId());
        return Optional.empty();
    }
}
```

**Verifica:** misma idea que 3.1 con `verification_token` en lugar de `reset_token`.

**Tests:**

- `services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java` — agregar:
  - `testResendByEmailWhenUserDisabledReturnsEmpty`.

**Estimación:** S.

**Depends on:** ninguno.

---

### Fase 3.3 — `issueToken` (interno) decisión sobre disabled

**Objetivo:** decidir si `issueToken(Long userId)` (método interno usado por `LoginController` justo después del `registerOrLinkGuest`) también debe rechazar disabled.

**Análisis:** `issueToken` se invoca **una vez** desde `LoginController:94` post-registración, cuando el user **acaba de ser creado** (default `enabled=true`). No es alcanzable hoy con un user disabled vía el path público. Vector único: `EmailVerificationServiceImpl.resendByEmail` → ya cubierto por 3.2. Conclusión: `issueToken` no necesita el guard interno; el guard vive en `resendByEmail` (el único punto de entrada de potencial abuso).

→ **Sin cambios en `issueToken`.** Documentar la decisión con un comentario:

```java
@Override
@Transactional
public User issueToken(final Long userId) {
    // No enabled guard here: this is called immediately after registerOrLinkGuest with a
    // freshly-created user (enabled=true by default). Resend paths go through resendByEmail
    // which has the R3 guard.
    final User user = userService.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    // ... rest unchanged ...
}
```

**Estimación:** S.

**Depends on:** Fase 3.2.

---

### Fase 3.4 — `adminTriggerReset` — documentar comportamiento

**Objetivo:** dejar comentario explicando que para users disabled el método es no-op silencioso (vía la guard de 3.1).

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`

**Cambios:**

```java
@Override
@Transactional
public User adminTriggerReset(final Long actorUserId, final Long targetUserId) {
    final User target = userService.findById(targetUserId)
            .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
    LOGGER.info("Admin action actor={} action=TRIGGER_PASSWORD_RESET target={}",
            actorUserId, targetUserId);
    // Reuse the same reset flow the user would trigger via "Forgot password".
    // The user picks their own new password — admin never sees or sets it.
    // Note: if the target is disabled, requestReset is a silent no-op (R3 guard).
    // The admin still sees the "reset sent" flash; in practice the admin can read the
    // Disabled badge in /admin/users before clicking, so this is acceptable UX.
    requestReset(target.getEmail());
    return target;
}
```

**Estimación:** S.

**Depends on:** Fase 3.1.

---

### Fase 3.5 — Tests adicionales (auditoría)

**Objetivo:** garantizar que los tests existentes de `PasswordResetServiceImpl` y `EmailVerificationServiceImpl` siguen pasando con los nuevos branches.

**Archivos:**
- `services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`
- `services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java`

**Cambios:**
- Verificar que los tests happy path (`requestReset` con user enabled) siguen mockeando `userService.findByEmail` con un user `enabled=true` (default del builder). Si el builder default es `enabled=true`, no hay regresión.
- Agregar el test "disabled returns empty" en cada archivo (descripto en 3.1 y 3.2).
- AAA structure, sin verify.

**Estimación:** S.

**Depends on:** Fases 3.1 + 3.2.

---

## 3. Checklist pre-PR

- [ ] `PasswordResetServiceImpl.requestReset` chequea `isEnabled` y retorna `Optional.empty()` silenciosamente.
- [ ] `EmailVerificationServiceImpl.resendByEmail` extiende el filter con `isEnabled()`.
- [ ] `issueToken` queda sin cambios + comentario explicativo.
- [ ] `adminTriggerReset` queda sin cambios + comentario explicativo.
- [ ] Tests unitarios para los dos nuevos branches.
- [ ] `mvn test` pasa.
- [ ] Smoke manual: desactivar un user → `/forgot-password` con su email → flash genérico, BD sin token nuevo, log "suppressed".

---

## 4. Listado explícito — flujos cerrados por R3

| Flujo | Vector | Estado tras R3 |
|---|---|---|
| `/forgot-password` POST | usuario disabled pide reset | Silenciado: no token, no mail. |
| `/verify-email/resend` POST | usuario disabled pide resend | Silenciado: no token, no mail. |
| `/admin/users/{id}/reset-password` POST | admin pide reset sobre user disabled | Flash success al admin (UX), pero internamente no token ni mail. |
| `/register` POST | usuario crea cuenta nueva y la verificación arranca | No afectado — el user acaba de nacer con `enabled=true`. |
| Cualquier registro/login normal | normal | No afectado. |

---

## 5. Cross-references

- Audit: [`audits/ad-hoc/admin-panel-and-deactivation-audit.md`](../audits/ad-hoc/admin-panel-and-deactivation-audit.md) (no hallazgo directo; regla derivada del brief del usuario).
- Plan maestro: [`moderation/plan_account-lifecycle-and-admin-invites.md`](../moderation/plan_account-lifecycle-and-admin-invites.md).
- Plan R2: [`cross-cutting/plan_email-disabled-recipient-guard.md`](../cross-cutting/plan_email-disabled-recipient-guard.md).
- Convenciones: [`docs/security.md`](../../docs/security.md) (anti-enumeración), [`docs/testing.md`](../../docs/testing.md) (sin verify), [`docs/logging.md`](../../docs/logging.md) (INFO para business reject).

---

**FIN DEL PLAN R3.**
