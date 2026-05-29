# [S1] Hijack de invite-admin → escalación a `ROLE_ADMIN` — CRÍTICA

> Auditor: General Audit V2. Severidad: **CRÍTICA**. Tiempo estimado: 4-5 h.
> Dependencias: ninguna. Bloquea entrega.

---

## 1. ANÁLISIS DE FALLA

Cualquier usuario externo que adivine o conozca el email de un admin invitado se puede registrar vía `POST /register` y queda **logueado como `ROLE_ADMIN`** automáticamente. El email de invitación no contiene token de un solo uso; la única "barrera" es saber el email. Esto es escalación de privilegios remota, sin autenticación previa, que el corrector marca como bloqueante.

**Cadena de exploit confirmada (re-leyendo el código):**

1. Admin actual: `userService.inviteAdmin(actorUserId, "victim@itba.edu.ar", inviteLocale)` (`UserServiceImpl.java:407`).
2. `UserJpaDao.createInvitedAdmin` persiste un user stub con `role=ADMIN, verified=false, password=null` (`UserJpaDao.java:44-55`).
3. Spring envía email de invitación. **No hay token único.**
4. Atacante hace `POST /register` con `email=victim@itba.edu.ar` + cualquier password.
5. `UserServiceImpl.registerOrLinkGuest` (línea 217) encuentra el stub (`findByEmail(email).isPresent()`) → entra a "linkear guest".
6. `completeGuestRegistration(...)` setea password (línea 241).
7. `userDao.markVerified(user.getId())` se llama **incondicionalmente** (línea 242).
8. `LoginController.register` (línea 80) ve `user.isVerified() == true` → `AuthSupport.autoLogin(...)` autentica.
9. Atacante queda como `ROLE_ADMIN` en `SecurityContext`. Acceso completo a `/admin/**`.

Citas justificadoras:
- `docs/security.md` §"Spring Security & Ownership" — verificar role no es suficiente; la integridad del rol depende de cómo se asigna.
- `docs/anti-patterns.md` — escalación remota = CRÍTICA.
- `wiki/concepts/spring-security.md` — patrón canónico de invite es token-based.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java:44-55`
```java
public User createInvitedAdmin(final String email) {
    final User user = User.builder()
            .name("").surname("").email(email)
            .password(null).verified(false)
            .role(UserRole.ADMIN)          // ← admin desde el stub
            .build();
    em.persist(user);
    return user;
}
```

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:213-244`
```java
@Override
@Transactional
public User registerOrLinkGuest(final String name, final String surname,
                                final String email, final String rawPassword,
                                final String identityChoice) {
    final Optional<User> existing = findByEmail(email);
    if (existing.isEmpty()) {
        return createUser(...);
    }
    // ⚠️ Atacante entra acá si el email del invited admin es conocido
    final User user = existing.get();
    // ... identity choice logic
    completeGuestRegistration(user.getId(), finalName, finalSurname, rawPassword);
    final User completed = requireFound(userDao.markVerified(user.getId()), user.getId());
    return completed;
}
```

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:80-89`
```java
if (!user.isVerified()) {
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    emailVerificationService.issueToken(user.getId());
    return new ModelAndView("redirect:/verify-email/sent?email=...");
}
AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);
return new ModelAndView("redirect:/");
```

## 3. OBJETIVOS DE INTERVENCIÓN

1. `createInvitedAdmin` persiste con **`role=USER`** (no `ADMIN`) y un **invite token único** con expiración.
2. La promoción a `ADMIN` solo ocurre cuando el invitado **acepta la invitación con el token** (vía `GET/POST /admin-invite/accept?token=...`).
3. `registerOrLinkGuest` **rechaza** registrar (devuelve error) si el user existente tiene `invitedAsAdmin=true` y el flujo no es el de aceptación de invitación.
4. Migration: nueva tabla o nuevas columnas en `users` (`invited_as_admin`, `invite_token`, `invite_token_expires_at`).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Migration `V31__admin_invite_token.sql`

Archivo: `persistence/src/main/resources/db/migration/V31__admin_invite_token.sql`

```sql
ALTER TABLE users
    ADD COLUMN invited_as_admin BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN admin_invite_token VARCHAR(128),
    ADD COLUMN admin_invite_expires_at TIMESTAMP;

CREATE UNIQUE INDEX uk_users_admin_invite_token ON users (admin_invite_token)
    WHERE admin_invite_token IS NOT NULL;
```

También actualizar `persistence/src/test/resources/schema.sql` con el mismo schema en sintaxis HSQLDB.

### Paso 4.2 — `User` model

`models/src/main/java/ar/edu/itba/paw/models/User.java`

Agregar fields `invitedAsAdmin`, `adminInviteToken`, `adminInviteExpiresAt`. Agregar al `Builder`. Getters (sin `setX` público para los token fields — la mutación se hace por DAO).

### Paso 4.3 — `UserJpaDao.createInvitedAdmin`

ANTES:
```java
public User createInvitedAdmin(final String email) {
    final User user = User.builder()
            .name("").surname("").email(email)
            .password(null).verified(false)
            .role(UserRole.ADMIN)
            .build();
    em.persist(user);
    return user;
}
```

DESPUÉS:
```java
public User createInvitedAdmin(final String email, final String inviteToken,
                               final LocalDateTime expiresAt) {
    final User user = User.builder()
            .name("").surname("").email(email)
            .password(null).verified(false)
            .role(UserRole.USER)                  // ← NO admin todavía
            .invitedAsAdmin(true)
            .adminInviteToken(inviteToken)
            .adminInviteExpiresAt(expiresAt)
            .build();
    em.persist(user);
    return user;
}

public Optional<User> findByAdminInviteToken(final String token) {
    return em.createQuery(
            "FROM User u WHERE u.adminInviteToken = :t AND u.adminInviteExpiresAt > :now",
            User.class)
        .setParameter("t", token)
        .setParameter("now", LocalDateTime.now())
        .getResultList().stream().findFirst();
}

public User consumeAdminInvite(final Long userId) {
    final User u = em.find(User.class, userId);
    u.setAdminInviteToken(null);
    u.setAdminInviteExpiresAt(null);
    return u;
}
```

Agregar las firmas a `UserDao` (interfaz en `persistence-contracts`).

### Paso 4.4 — `UserService.acceptAdminInvite`

`service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java`

```java
/** Completa el registro de un admin invitado, validando token y promoviendo a ADMIN. */
User acceptAdminInvite(String inviteToken, String name, String surname, String rawPassword);
```

`services/.../UserServiceImpl.java`:
```java
@Override
@Transactional
public User acceptAdminInvite(final String inviteToken, final String name,
                              final String surname, final String rawPassword) {
    final User user = userDao.findByAdminInviteToken(inviteToken)
            .orElseThrow(() -> new InvalidInviteTokenException("Invalid or expired token"));
    completeGuestRegistration(user.getId(), name.trim(), surname.trim(), rawPassword);
    userDao.markVerified(user.getId());
    userDao.updateRole(user.getId(), UserRole.ADMIN);     // ← promoción
    userDao.consumeAdminInvite(user.getId());
    LOGGER.info("Admin invite accepted userId={} email={}", user.getId(), user.getEmail());
    return userDao.findById(user.getId()).orElseThrow();
}
```

### Paso 4.5 — `registerOrLinkGuest` rechaza usuarios invited

`services/.../UserServiceImpl.java:213`:

```java
@Override
@Transactional
public User registerOrLinkGuest(final String name, final String surname,
                                final String email, final String rawPassword,
                                final String identityChoice) {
    final Optional<User> existing = findByEmail(email);
    if (existing.isPresent() && existing.get().isInvitedAsAdmin()) {
        LOGGER.warn("Rejected register attempt on admin-invite stub email={}", email);
        throw new InvalidUserException("This email is reserved. Please use your invitation link.");
    }
    if (existing.isEmpty()) {
        return createUser(name.trim(), surname.trim(), email, rawPassword);
    }
    // ... el resto del flujo normal de guest linking
}
```

### Paso 4.6 — Controller `AdminInviteController`

`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminInviteController.java` — nuevo controller con:
- `GET /admin-invite/accept?token=...` — render form con email read-only, fields name/surname/password.
- `POST /admin-invite/accept` — recibe `AcceptInviteForm` con `@Valid`, llama `userService.acceptAdminInvite(...)`, auto-login.

### Paso 4.7 — Email de invitación incluye link con token

`EmailServiceImpl.sendAdminInvite(...)` — construir URL con `${app.base-url}/admin-invite/accept?token=...` y mandar al recipient.

### Paso 4.8 — Vistas JSP

`webapp/src/main/webapp/WEB-INF/views/admin-invite/accept.jsp` — form con `<form:form>`, `<c:out>` del email, `<spring:message>` para textos. Agregar keys i18n en los 3 bundles.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 1. createInvitedAdmin ya no setea role=ADMIN
grep -A 10 "createInvitedAdmin" persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java | grep "UserRole.ADMIN"
# (esperado: 0 matches)

# 2. registerOrLinkGuest rechaza invited
grep -A 5 "invitedAsAdmin" services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java
# (esperado: rama de rechazo presente)

# 3. Tests pasan
mvn test -pl services -Dtest=UserServiceImplTest
mvn test -pl persistence -Dtest=UserJpaDaoTest
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Admin invita `victim@x.com`, atacante hace `POST /register` con ese email | ✅ atacante queda como ADMIN | ❌ rechazado con mensaje "use your invitation link" |
| 2 | Victim recibe email, click en link, completa form | (no funciona — sin endpoint) | ✅ queda registrado como ADMIN |
| 3 | Token expirado, click en link | (n/a) | ❌ mensaje "Invalid or expired token" |
| 4 | Token de un solo uso, reuso | (n/a) | ❌ token consumido, mensaje "Invalid" |

### 5.3 Tests a agregar

`services/src/test/java/.../UserServiceImplTest.java`:
```java
@Test
public void testRegisterOrLinkGuestWhenEmailIsInvitedAdminThrowsInvalidUser() { ... }

@Test
public void testAcceptAdminInviteWhenTokenIsValidPromotesToAdmin() { ... }

@Test
public void testAcceptAdminInviteWhenTokenIsExpiredThrowsInvalidInviteToken() { ... }

@Test
public void testAcceptAdminInviteWhenTokenIsAlreadyConsumedThrowsInvalidInviteToken() { ... }
```

`persistence/src/test/java/.../UserJpaDaoTest.java`:
```java
@Test
public void testCreateInvitedAdminPersistsStubWithUserRoleAndToken() { ... }

@Test
public void testFindByAdminInviteTokenWhenValidReturnsUser() { ... }

@Test
public void testFindByAdminInviteTokenWhenExpiredReturnsEmpty() { ... }
```

## 6. RIESGOS Y EDGE CASES

- **Cambio breaking de API:** `inviteAdmin` cambia su firma (devuelve `AdminInviteResult` con el token incluido para que el sender lo use). Verificar todos los callers.
- **Datos existentes:** si hay admins invited en producción con la versión vieja, hay que migrar manualmente (probablemente cero en este estado del proyecto).
- **Locale del email:** el email del invite necesita el locale del invitee (que no se conoce hasta que se loguea por primera vez). Usar locale del admin actor como fallback, igual que la implementación actual.
- **Coordinación con A12:** una vez aplicado este fix, el endpoint `/admin-invite/accept` debe estar configurado en `WebAuthConfig` como `permitAll()` antes de `/admin/**`.

## 7. DEFINICIÓN DE HECHO

- [ ] Migration `V31__admin_invite_token.sql` aplicada y `test/schema.sql` actualizado.
- [ ] `User` model con fields nuevos + builder + getters.
- [ ] `UserJpaDao.createInvitedAdmin` firma nueva con `inviteToken` + `expiresAt`.
- [ ] `UserJpaDao.findByAdminInviteToken` + `consumeAdminInvite` implementados.
- [ ] `UserService.acceptAdminInvite` implementado.
- [ ] `registerOrLinkGuest` rechaza si `invitedAsAdmin=true`.
- [ ] `AdminInviteController` con `GET` + `POST /admin-invite/accept`.
- [ ] JSP de acceptance form + i18n keys en es/en/fr.
- [ ] `EmailServiceImpl.sendAdminInvite` con link y token.
- [ ] `WebAuthConfig` permitAll para `/admin-invite/**` antes que `/admin/**`.
- [ ] 7 tests nuevos pasan.
- [ ] `mvn clean compile` y `mvn test` verde.
- [ ] Pruebas manuales 1-4 pasan.
