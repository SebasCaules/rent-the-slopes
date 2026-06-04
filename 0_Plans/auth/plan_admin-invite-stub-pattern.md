# Plan R5 — Invitación a admin como patrón stub-row con guards

> **Tipo:** Bug Fix + Refactor
> **Carpeta:** `0_Plans/auth/`
> **Fecha:** 2026-06-03
> **Plan maestro:** [`../moderation/plan_account-lifecycle-and-admin-invites.md`](../moderation/plan_account-lifecycle-and-admin-invites.md)
> **Hallazgos cubiertos:** A-INV2, M-PROMO1, M-INV2, B-INV1, B-INV4
> **Sin schema migration.** Solo `UserServiceImpl` + validators + form + i18n + tests.

---

## 0. Síntoma y deseo del usuario

El usuario describió el comportamiento deseado:

> *"Igual que cuando se migró de sprint1 a sprint2 donde los usuarios existían en la tabla con TODOS los campos null y al registrarse se UPDATEaba esa fila. El invite a admin debe: (a) crear/reusar una fila de usuario en estado 'invitado/incompleto' (sin password, `invitedAsAdmin=true`, con token de invitación), (b) impedir que ese email se registre por el `/register` público, (c) el alta real se completa SOLO siguiendo el link del mail → un form que UPDATEa la fila existente (setea password/nombre/etc.) y finaliza el otorgamiento de `ROLE_ADMIN`."*

**Buena noticia:** el patrón **ya existe**. Específicamente:

- `UserJpaDao.createInvitedAdmin(email, token, expiresAt)` ya crea la fila stub con `name=""`, `surname=""`, `password=null`, `verified=false`, `role=USER`, `invitedAsAdmin=true`, `adminInviteToken=...`, `adminInviteExpiresAt=...`, `enabled=true` (default).
- `UserDetailsService:38-41` ya rechaza login con `UsernameNotFoundException` si `password == null/empty`. → El stub no puede loguearse aunque tenga email registrado.
- `acceptAdminInvite` (privado en `UserServiceImpl:262-280`) ya hace el "UPDATE": valida token, llama `completeGuestRegistration` (que setea name/surname/password vía `User.updateProfile`), marca verified, updatea role a ADMIN, consume el invite. Es exactamente el patrón sprint1→sprint2.
- `LoginController.registerForm` line 67-74 ya pre-puebla email + token desde query params del link del mail (`?email=...&token=...`).

**Lo que falta** son los **guards** y la **UX correcta del rechazo**:

1. (A-INV2) `inviteAdmin` no chequea si el target `enabled=false` antes de promoverlo.
2. (M-PROMO1) `promoteToAdmin` directo no chequea `enabled`.
3. (B-INV4) Re-invitar a un email **ya invitado** (stub con token vivo) llama `promoteToAdmin` y deja el stub con `role=ADMIN`+`invitedAsAdmin=true`+`adminInviteToken` (estado inconsistente). Falta una rama "reissue" para stubs.
4. (M-INV2) Cuando un usuario invitado intenta registrarse via `/register` sin usar el link, hoy llega a `acceptAdminInvite` y tira `InvalidAdminInviteTokenException` (HTTP 410 genérico). UX confusa: el usuario no sabe que tiene un mail con el link.
5. (B-INV1) `InviteAdminForm.setEmail` no normaliza a lowercase → el flash UI muestra mayúsculas y el persistido es lowercase, inconsistencia cosmética.

---

## 1. Decisiones de diseño

### 1.1 D4 — Re-invitar a un stub: token nuevo + invalidar viejo (Opción B del plan maestro)

**Elegida: B (token nuevo).** Razones:
- Más seguro: el viejo deja de servir aunque el atacante lo haya capturado.
- Coherente con el patrón `setVerificationToken` que ya genera UUID en cada invocación.
- TTL renovado (7 días desde la nueva re-invitación).

> El usuario lo confirma vía el plan maestro §5 D4. Si elige A, ajustar el paso 5.3 trivialmente.

### 1.2 D5 — Mensaje del validator al detectar stub admin-invite (Opción B del plan maestro)

**Elegida: B (UX explícito).** Mensaje: "Esta cuenta fue invitada como administrador. Revisá tu mail para activar tu invitación.". El usuario ya conoce el email (acaba de tipearlo); revelar que está invitado no le da info al atacante que no podría inferir intentando dos veces. Pero ayuda mucho al usuario legítimo.

> Si la cátedra lo discute como riesgo de enumeración, defendemos como diseño UX. Si el usuario prefiere A, ajustar el mensaje a genérico `{validation.register.email.alreadyUsed}` y omitir 5.4.

### 1.3 R5 NO toca `acceptAdminInvite`

El método ya hace exactamente lo que el usuario pidió: UPDATE de la fila stub con name/surname/password/verified/role=ADMIN, consume el token. **No cambiar.** Lo único que falta es que el rechazo del path "registrarse sin token" sea **más explícito** (5.4).

### 1.4 Single source of truth para guard `enabled` en promote

`promoteToAdmin` recibe llamadas desde:
1. `inviteAdmin` (cuando el email existe y no es admin todavía).
2. `AdminController.promote` directo (HTTP `POST /admin/users/{id}/promote`).
3. `AdminBootstrap.promoteIfConfigured` (con actor=0L, idempotente).

El guard `enabled` debe vivir en `promoteToAdmin` (no en cada caller) para defense in depth. `inviteAdmin` agrega su propio guard antes (más friendly UX), pero `promoteToAdmin` también defiende. → **Doble guard intencional.**

Para `AdminBootstrap`: ¿qué pasa si el bootstrap email apunta a un user deshabilitado? Hoy `promoteIfConfigured` llama directo `promoteToAdmin(0L, user.getId())`. Con el guard nuevo, esto tira `ConflictException` y crashea el bootstrap (no es catched). → **Caso edge:** envolver el call en `AdminBootstrap` con try/catch + log WARN ("bootstrap target is disabled — skipping promote"). El bootstrap NO debe interferir con el arranque del servidor.

---

## 2. Fases

### Fase 5.1 — `inviteAdmin` chequea `enabled` (A-INV2)

**Objetivo:** rechazar la invitación con `ConflictException` si el target existe y `enabled=false`.

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`

**Cambios (líneas 537-557 actuales):**

```java
@Override
@Transactional
public AdminInviteResult inviteAdmin(final Long actorUserId, final String email, final Locale inviteLocale) {
    if (email == null) {
        throw new InvalidUserException("email is required");
    }
    final String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
    if (normalizedEmail.isEmpty()) {
        throw new InvalidUserException("email is required");
    }
    final Optional<User> existing = userDao.findByEmail(normalizedEmail);
    if (existing.isPresent()) {
        final User user = existing.get();
        // R5 guard (A-INV2): never invite a disabled account to admin. The mail would be sent
        // to a banned user who cannot log in and the audit log entry would be misleading.
        if (!user.isEnabled()) {
            LOGGER.warn("Admin invite rejected actor={} target={} reason=user-disabled",
                    actorUserId, user.getId());
            throw new ConflictException("Cannot invite a disabled user as admin");
        }
        if (user.getRole() == UserRole.ADMIN) {
            LOGGER.info("Admin invite no-op (already admin) actor={} target={}", actorUserId, user.getId());
            return AdminInviteResult.ALREADY_ADMIN;
        }
        // Stub re-invite (B-INV4): if this is a previously invited stub (no password yet), reissue
        // the token + resend the mail instead of promoting through promoteToAdmin (which would
        // corrupt the stub by setting role=ADMIN while invitedAsAdmin=true + adminInviteToken
        // remained).
        if (user.isInvitedAsAdmin() && (user.getPassword() == null || user.getPassword().isEmpty())) {
            return reissueAdminInviteForStub(actorUserId, user, inviteLocale);
        }
        promoteToAdmin(actorUserId, user.getId());
        LOGGER.info("Admin invite promoted existing user actor={} target={}", actorUserId, user.getId());
        return AdminInviteResult.PROMOTED;
    }
    final String token = java.util.UUID.randomUUID().toString();
    final LocalDateTime expiresAt = LocalDateTime.now().plusDays(ADMIN_INVITE_TTL_DAYS);
    final User invited = userDao.createInvitedAdmin(normalizedEmail, token, expiresAt);
    final String acceptUrl = buildAdminInviteUrl(token, normalizedEmail);
    final Locale resolvedLocale = inviteLocale != null ? inviteLocale : LocaleUtils.DEFAULT_LOCALE;
    emailService.sendAdminInvite(normalizedEmail, acceptUrl, resolvedLocale);
    LOGGER.info("Admin invite created stub user actor={} invitedId={} expiresAt={}",
            actorUserId, invited.getId(), expiresAt);
    return AdminInviteResult.INVITED;
}
```

**Verifica:**
- Como admin A, invitar a un email cuyo user está `enabled=false` → `ConflictException` → `GlobalExceptionHandler` retorna 400.
- Log: contiene "Admin invite rejected ... reason=user-disabled".

**Tests:** Fase 5.7.

**Estimación:** S.

**Depends on:** ninguno.

---

### Fase 5.2 — `promoteToAdmin` chequea `enabled` (M-PROMO1)

**Objetivo:** defense in depth: cualquier llamada a `promoteToAdmin` (incluyendo el endpoint directo `POST /admin/users/{id}/promote`) rechaza si target disabled.

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`

**Cambios (líneas 357-371 actuales):**

```java
@Override
@Transactional
public boolean promoteToAdmin(final Long actorUserId, final Long targetUserId) {
    final User user = userDao.findById(targetUserId)
            .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
    // R5 guard (M-PROMO1): never promote a disabled account. This catches the direct
    // POST /admin/users/{id}/promote endpoint; inviteAdmin already guards earlier.
    if (!user.isEnabled()) {
        LOGGER.warn("Admin action rejected actor={} action=PROMOTE target={} reason=user-disabled",
                actorUserId, targetUserId);
        throw new ConflictException("Cannot promote a disabled user");
    }
    if (user.getRole() == UserRole.ADMIN) {
        return false;
    }
    userDao.updateRole(targetUserId, UserRole.ADMIN);
    LOGGER.info("Admin action actor={} action=PROMOTE target={}", actorUserId, targetUserId);
    if (actorUserId != null && actorUserId > 0L) {
        adminActionService.log(actorUserId, AdminActionType.USER_PROMOTED,
                AdminActionTargetType.USER, targetUserId, null);
    }
    emailService.sendAdminPromoted(user.getId(), LocaleUtils.fromLanguageTag(user.getPreferredLanguage()));
    return true;
}
```

**Verifica:**
- POST `/admin/users/{id}/promote` con `id` de un user disabled → 400 (`ConflictException`).

**Estimación:** S.

**Depends on:** ninguno.

---

### Fase 5.3 — Helper `reissueAdminInviteForStub` (B-INV4)

**Objetivo:** método privado que, dado un stub existente (`invitedAsAdmin=true`, sin password), emite un token nuevo, extiende expiración y reenvía el mail.

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/UserDao.java` (método nuevo, ver abajo)
- `persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java` (implementación)
- `models/src/main/java/ar/edu/itba/paw/models/User.java` (método de dominio nuevo)

**Cambios en `User` (dominio):**

```java
/**
 * Reissues the admin-invite token cluster (token + expiration) on a stub user. Used to refresh
 * an existing admin invite when the operator re-invites the same email — invalidates the
 * previous token (D4 decision) so a captured link no longer works.
 */
public void reissueAdminInvite(final String token, final LocalDateTime expiresAt) {
    this.adminInviteToken = token;
    this.adminInviteExpiresAt = expiresAt;
    // invitedAsAdmin stays true (it's a stub) — only the token/expiration are refreshed.
}
```

**Cambios en `UserDao` contract:**

```java
/**
 * Refreshes the admin-invite token + expiration on an existing stub user. Returns the updated
 * user. Used by inviteAdmin when re-inviting an email whose previous invite token is still in
 * the DB.
 */
User refreshAdminInvite(Long userId, String inviteToken, LocalDateTime expiresAt);
```

**Implementación en `UserJpaDao`:**

```java
@Override
public User refreshAdminInvite(final Long userId, final String inviteToken,
                               final LocalDateTime expiresAt) {
    final User user = em.find(User.class, userId);
    if (user == null) {
        throw new ResourceNotFoundException("user " + userId + " not found");
    }
    user.reissueAdminInvite(inviteToken, expiresAt);
    // dirty checking + tx commit persist the changes.
    return user;
}
```

**Cambios en `UserServiceImpl`** (nuevo método privado):

```java
private AdminInviteResult reissueAdminInviteForStub(final Long actorUserId, final User stub,
                                                    final Locale inviteLocale) {
    final String token = java.util.UUID.randomUUID().toString();
    final LocalDateTime expiresAt = LocalDateTime.now().plusDays(ADMIN_INVITE_TTL_DAYS);
    final User refreshed = userDao.refreshAdminInvite(stub.getId(), token, expiresAt);
    final String acceptUrl = buildAdminInviteUrl(token, refreshed.getEmail());
    final Locale resolvedLocale = inviteLocale != null ? inviteLocale : LocaleUtils.DEFAULT_LOCALE;
    emailService.sendAdminInvite(refreshed.getEmail(), acceptUrl, resolvedLocale);
    LOGGER.info("Admin invite reissued actor={} stubUserId={} expiresAt={}",
            actorUserId, refreshed.getId(), expiresAt);
    return AdminInviteResult.INVITED;
}
```

**Schema migration:** **NO requerida** — solo `UPDATE` sobre columnas existentes.

**Test schema parity:** N/A.

**Verifica:**
- Invitar al mismo email dos veces. La primera crea el stub. La segunda re-emite token y manda mail.
- `psql`: el `admin_invite_token` cambió entre las dos invitaciones. El viejo no resuelve en `findByAdminInviteToken` (porque sólo busca por `token = :t`, y el viejo ya no está).
- Si el invitado guardó el primer link, intentar registrarse con él → `acceptAdminInvite` falla porque el token no matchea con el persistido. Tira `InvalidAdminInviteTokenException`. ✅ Comportamiento deseado.

**Tests:** Fase 5.7.

**Estimación:** M (toca dao + persistence-contract + service + model).

**Depends on:** Fase 5.1 (porque 5.1 introduce el call-site).

---

### Fase 5.4 — Mensaje específico del validator para stub admin-invite (M-INV2)

**Objetivo:** cuando `NewUserValidator` detecta que el email apunta a un stub admin-invite vivo, mostrar mensaje específico "revisá tu mail" en lugar del genérico.

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java`
- `webapp/src/main/resources/i18n/messages*.properties` (4 archivos)

**Cambios en `NewUserValidator`:**

```java
@Component
public class NewUserValidator implements ConstraintValidator<NewUser, String> {

    @Autowired
    private UserService userService;

    @Override
    public boolean isValid(final String email, final ConstraintValidatorContext context) {
        if (email == null || email.isBlank()) {
            return true; // @NotBlank handles missing fields
        }
        final Optional<User> maybe = userService.findByEmail(email);
        if (maybe.isEmpty()) {
            return true;
        }
        final User user = maybe.get();
        final boolean hasNoPassword = user.getPassword() == null || user.getPassword().isEmpty();
        if (!hasNoPassword) {
            // Real registered account — fail with the default message ("email already used").
            return false;
        }
        // The email belongs to a stub. Two flavors: guest (legacy) or admin-invite.
        if (user.isInvitedAsAdmin()) {
            // R5 M-INV2: tell the user "your invite is waiting in your inbox" instead of the
            // generic "email already used". UX-first; the email is already known to the typer.
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("{validation.register.email.adminInvitePending}")
                    .addPropertyNode("email")
                    .addConstraintViolation();
            return false;
        }
        // Guest stub (host-created without password): allow registration (linkExistingGuest flow).
        return true;
    }
}
```

**i18n keys nuevas:**

`messages.properties` (default es):
```properties
validation.register.email.adminInvitePending=Esta cuenta fue invitada como administrador. Revisá tu casilla de mail y abrí el link de la invitación para activarla.
```

`messages_en.properties`:
```properties
validation.register.email.adminInvitePending=This account was invited as an administrator. Check your inbox and open the invitation link to activate it.
```

`messages_fr.properties`:
```properties
validation.register.email.adminInvitePending=Ce compte a été invité comme administrateur. Vérifiez votre boîte de réception et ouvrez le lien d'invitation pour l'activer.
```

`messages_es.properties`: heredar (vacío permitido).

**Verifica:**
- Como admin A, invitar a `nuevo@x.com` (no existe en BD) → stub creado.
- Sin clickear el link, ir a `/register` y tipear `nuevo@x.com` + name + password.
- Resultado: el form muestra error inline en `email`: "Esta cuenta fue invitada como administrador...".

**Tests:** Fase 5.7.

**Estimación:** S.

**Depends on:** ninguno (independiente de las fases anteriores).

---

### Fase 5.5 — Normalizar email en `InviteAdminForm` (B-INV1)

**Objetivo:** lowercase + trim en el setter del form, para que el flash UI y los logs coincidan con lo persistido.

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/InviteAdminForm.java`

**Cambios:**

```java
public class InviteAdminForm {

    @NotBlank
    @Email
    @Size(max = 255)
    private String email;

    public String getEmail() { return email; }
    public void setEmail(final String email) {
        // Persist with the same normalization the service applies (UserServiceImpl.inviteAdmin
        // trim+toLowerCase). Keeps the flash UI ("we invited X") consistent with the DB row.
        this.email = email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
```

**Verifica:**
- Invitar `Foo@Bar.COM` → el flash `adminInvitePromotedEmail` muestra `foo@bar.com`.

**Tests:** N/A (la regla es de presentación). Verificación manual.

**Estimación:** S.

**Depends on:** ninguno.

---

### Fase 5.6 — Hard reject público del registro sin token (verificar)

**Objetivo:** confirmar que `acceptAdminInvite` ya tira `InvalidAdminInviteTokenException` (HTTP 410) cuando el `RegisterForm.adminInviteToken` está vacío o no matchea, y que el usuario invitado NUNCA queda registrado por error.

**Archivos:** ninguno (verificación). Si después de la verificación se ve que el path no cubre algún edge, abrir un sub-issue.

**Verifica:**
- Stub admin existe en BD: `email=invited@x.com`, `invited_as_admin=true`, `password=NULL`, `admin_invite_token=ABC`.
- POST `/register` con `email=invited@x.com`, `adminInviteToken=` (vacío) → `acceptAdminInvite` line 264-271 tira `InvalidAdminInviteTokenException` → `GlobalExceptionHandler` muestra `auth/admin-invite-invalid` (HTTP 410).
- POST `/register` con `email=invited@x.com`, `adminInviteToken=DEF` (token wrong) → mismo path → mismo resultado.
- POST `/register` con `email=invited@x.com`, `adminInviteToken=ABC` (correcto) → `completeGuestRegistration` UPDATE + `markVerified` + `updateRole(ADMIN)` + `consumeAdminInvite`. Login funciona.

Si la verificación pasa, fase cerrada.

**Tests:** ya cubierto por tests existentes de `acceptAdminInvite` (verificar que existen). Si no, agregar un test del path negativo en `UserServiceImplTest` (Mockito).

**Estimación:** S.

**Depends on:** Fase 5.4 (para que la pre-validación del form sea friendly antes de llegar al service).

---

### Fase 5.7 — Tests

**Objetivo:** cobertura unitaria de los nuevos guards.

**Archivos:**
- `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java`

**Tests propuestos (services, Mockito, sin verify):**

| Test | Mock setup | Assert |
|---|---|---|
| `testInviteAdminWhenTargetDisabledThrowsConflict` | `userDao.findByEmail` retorna user `enabled=false` | `assertThrows(ConflictException.class, () -> service.inviteAdmin(...))` |
| `testInviteAdminWhenStubExistsReissuesToken` | `userDao.findByEmail` retorna user `invitedAsAdmin=true, password=null, enabled=true`; `userDao.refreshAdminInvite` retorna user refrescado | result == `AdminInviteResult.INVITED` |
| `testInviteAdminWhenAlreadyAdminReturnsAlreadyAdmin` | `userDao.findByEmail` retorna user `role=ADMIN, enabled=true` | result == `AdminInviteResult.ALREADY_ADMIN` |
| `testInviteAdminWhenUserExistsAndNotAdminPromotes` | `userDao.findByEmail` retorna user con password, `role=USER, enabled=true`; mocks de `promoteToAdmin` | result == `AdminInviteResult.PROMOTED` |
| `testInviteAdminWhenEmailNotFoundCreatesStub` | `userDao.findByEmail` retorna empty; `userDao.createInvitedAdmin` retorna stub | result == `AdminInviteResult.INVITED` |
| `testPromoteToAdminWhenTargetDisabledThrowsConflict` | `userDao.findById` retorna user `enabled=false` | `assertThrows(ConflictException.class, ...)` |
| `testPromoteToAdminWhenAlreadyAdminReturnsFalse` | user enabled, role=ADMIN | result == false |
| `testPromoteToAdminWhenNotAdminReturnsTrue` | user enabled, role=USER; mocks de `updateRole`, `adminActionService.log`, `emailService.sendAdminPromoted` | result == true |

**Tests propuestos (persistence, populator-driven):**

| Test | Setup | Assert |
|---|---|---|
| `testRefreshAdminInviteWhenStubExists` | populator: stub con `admin_invite_token='ABC'`, `admin_invite_expires_at='2026-01-01'` | tras `refreshAdminInvite(stubId, 'XYZ', now+7d)`: `JdbcTestUtils.countRowsInTableWhere(USERS_TABLE, "id=" + stubId + " AND admin_invite_token='XYZ' AND admin_invite_expires_at > CURRENT_TIMESTAMP")` == 1 |
| `testRefreshAdminInviteWhenUserDoesNotExistThrows` | non-existent id | `assertThrows(ResourceNotFoundException.class, ...)` |

**Estimación:** M (8 service tests + 2 DAO tests + populator fixture si falta).

**Depends on:** Fases 5.1–5.4.

---

## 3. Checklist pre-PR

- [ ] `inviteAdmin` rechaza disabled (`ConflictException`).
- [ ] `inviteAdmin` re-invita stub vivo con `reissueAdminInviteForStub` en vez de promotear.
- [ ] `promoteToAdmin` rechaza disabled (`ConflictException`).
- [ ] `UserDao.refreshAdminInvite` agregado (interface + impl + tests).
- [ ] `User.reissueAdminInvite` método de dominio agregado.
- [ ] `NewUserValidator` detecta stub admin-invite y muestra mensaje específico.
- [ ] 1 key nueva en `messages*.properties` (es heredando default + en + fr).
- [ ] `InviteAdminForm.setEmail` normaliza trim+lowercase.
- [ ] `AdminBootstrap.promoteIfConfigured` envuelve `promoteToAdmin` en try/catch para no crashear el arranque si el bootstrap email está disabled.
- [ ] Tests Mockito (UserServiceImpl) cubren los 8 paths.
- [ ] Tests persistencia (UserJpaDao) cubren `refreshAdminInvite` happy + unhappy.
- [ ] `mvn test` pasa.
- [ ] Smoke manual completo: (a) invitar email nuevo → stub creado + mail enviado; (b) re-invitar mismo email → token nuevo + mail nuevo; (c) intentar `/register` sin token → mensaje "revisá tu mail"; (d) usar link viejo (post-reissue) → `InvalidAdminInviteTokenException` → vista 410; (e) usar link nuevo → registro completo + role=ADMIN.

---

## 4. Cambio extra: `AdminBootstrap` resiliente a target disabled

**Decisión 1.4 implicada:** envolver el `promoteToAdmin` del bootstrap en try/catch.

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java`

**Cambios:**

```java
@EventListener
public void promoteIfConfigured(final ContextRefreshedEvent event) {
    if (event.getApplicationContext().getParent() != null) {
        return;
    }
    if (bootstrapEmail == null || bootstrapEmail.trim().isEmpty()) {
        LOGGER.info("Admin bootstrap skipped (admin.bootstrap.email not configured)");
        return;
    }
    userService.findByEmail(bootstrapEmail).ifPresentOrElse(
            user -> {
                try {
                    userService.promoteToAdmin(0L, user.getId());
                    LOGGER.info("Admin bootstrap promoted userId={}", user.getId());
                } catch (final ConflictException ex) {
                    // Target may be disabled (admin-banned earlier, or never enabled). Don't
                    // crash the bootstrap — log and continue. Operator can fix manually.
                    LOGGER.warn("Admin bootstrap skipped userId={} reason={}", user.getId(), ex.getMessage());
                }
            },
            () -> LOGGER.warn("Admin bootstrap email not found in users table: {}", bootstrapEmail)
    );
}
```

**Estimación:** S.

**Depends on:** Fase 5.2 (porque introduce el ConflictException).

---

## 5. Cross-references

- Audit: [`audits/ad-hoc/admin-panel-and-deactivation-audit.md`](../audits/ad-hoc/admin-panel-and-deactivation-audit.md) — A-INV2, M-PROMO1, M-INV2, B-INV1, B-INV4, B-BOOT1 (extra).
- Plan maestro: [`moderation/plan_account-lifecycle-and-admin-invites.md`](../moderation/plan_account-lifecycle-and-admin-invites.md).
- Plan original admin: [`auth/plan_admin-role.md`](plan_admin-role.md).
- Convenciones: [`docs/forms-and-validation.md`](../../docs/forms-and-validation.md) (validators con services, custom message via `addPropertyNode`), [`docs/architecture.md`](../../docs/architecture.md) (`@Transactional` services, single DAO per table), [`docs/testing.md`](../../docs/testing.md) (sin `verify`, AAA, populator-driven reads), [`docs/security.md`](../../docs/security.md) (defense in depth).

---

**FIN DEL PLAN R5.**
