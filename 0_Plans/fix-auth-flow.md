# Plan — Fix Auth Flow (Forgot Password + Email Verification)

> Reparación de la feature ya entregada en [[plan_auth-recovery-verification]]. Alinear con [[Devolución TP1 — Referencia 15 Grupos]] §8/§17/§19, [[concepts/aop-transactions]], [[concepts/spring-security]], [[analyses/errores-comunes-tp1]].
>
> Este documento **solo planifica**. No hay que implementar hasta que el usuario valide las preguntas abiertas y dé go.

---

## 0. Contexto (qué hay hoy y qué cambia)

La feature existe y compila — se verificó leyendo el código real en `webapp/`, `services/`, `persistence/`. Diferencias respecto al plan original y a la sección "Implementación final" del plan viejo:

| Área | Estado actual | Qué cambia con este plan |
|------|--------------|--------------------------|
| Código de verificación | 6 dígitos en tabla `email_verification_codes`, validado vía `POST /verify-email` con form | UUID en columna `users.verification_token`, validado vía `GET /verify-email?token=…` |
| Token de reset | UUID en tabla `password_reset_tokens` | UUID en columnas `users.reset_token` + `users.reset_token_expiration` |
| Tablas auxiliares | `email_verification_codes`, `password_reset_tokens` | **Ambas eliminadas.** Todo inline en `users` |
| Modelos | `EmailVerificationCode`, `PasswordResetToken` | **Ambos eliminados** |
| Flag de verificado | `users.verified` (ya existe) | se mantiene |
| i18n de emails | Locale del request inyectado en controller → servicio → `EmailService` | Locale resuelto desde `users.preferred_language` (fallback = default `es`) |
| Thread model de email | Síncrono, dentro de `@Transactional` del service caller | `@Async` en métodos públicos de `EmailServiceImpl`; `@EnableAsync` en la `@Configuration`; los mails **nunca** se envían dentro de una transacción abierta |
| Success POST verify/reset | Devuelven la misma vista con `verifySuccess` / `resetSuccess` | `redirect:` con flash attribute (PRG), modal + countdown rendereado en la página destino |
| Identificación del usuario a verificar | `pendingVerificationUserId` en sesión + `email` query param opcional | **Solo** `?token=<uuid>`. Se elimina el attribute de sesión por completo |
| Guest-completion | Se marca `verified=false` y se fuerza flow | Queda `verified=true`, sin re-verificación |
| `VerifyEmailForm` / `EmailVerificationCode` | Existen | **Se eliminan** |
| `markUnverified` | En `UserDao`/`UserServiceImpl`/`UserJdbcDao` | Se elimina (no queda ningún caller) |

### Riesgos / decisiones abiertas

Decisiones cerradas (ver §11): TTL del verification token = **24 h**; `preferred_language` para existentes = **NULL** (se resuelve al default `es`); resend sin sesión = **email en URL** (`/verify-email/sent?email=X`); tokens activos al momento del deploy = **no migrar** (resend cubre); cambios de idioma en-flight = **no se persisten** (solo el del registro).

---

## 1. Fortalezas que deben sobrevivir

| # | Fortaleza | Cómo se preserva después del cambio |
|---|-----------|-------------------------------------|
| 1 | `UserDetails.isEnabled() = user.isVerified()` → `DisabledException` | `UserDetailsServiceImpl` **no se toca**. Sigue construyendo el `AuthUser` con `isEnabled = user.isVerified()`. El bloqueo sigue declarativo en Spring Security ([[concepts/spring-security]]). |
| 2 | Tests sin `Mockito.verify()` ni `spy()` | Todos los tests nuevos/modificados siguen asertando sobre return values o `JdbcTestUtils.countRowsInTable`. Ver fase 2 y 3. ([[sources/devolucion-tp1-referencia-15-grupos]] §270, [[concepts/testing-practices]]) |
| 3 | No-info-leak en `forgot-password` (+ nuevo resend de verificación) | `PasswordResetService.requestReset` sigue silencioso si el email no existe. El nuevo resend de verification imita el mismo patrón: si no encuentra user, no hace nada y devuelve la misma flash neutra. |
| 4 | `PasswordResetService.resetPassword(token, newPassword)` sin `userId` | La firma **no cambia**. El token sigue cargando la identidad. ([[sources/devolucion-tp1-referencia-15-grupos]] §483) |
| 5 | `@Transactional(readOnly=true)` para lecturas, `@Transactional` para escrituras, `EmailServiceImpl` sin `@Transactional` | `EmailServiceImpl` **nunca** lleva `@Transactional` (ni de clase ni de método) — solo `@Async` en los métodos públicos. Los `@Transactional` de los services caller se mantienen, pero reordenan: primero persisten token, después disparan el async send (ver §4.3). ([[Devolución TP1 — Referencia 15 Grupos]] §19, [[concepts/aop-transactions]]) |
| 6 | `AuthSupport` como único home de `autoLogin` / `sanitizeInternalUrl` | Se reutiliza sin duplicación. `VerifyEmailController` sigue llamando `AuthSupport.autoLogin` antes del `redirect:/`. |
| 7 | Migración sin lockear existentes | `ALTER TABLE users` pone `verified=TRUE` por default y `verification_token=NULL`. `createUser` inserta `verified=false` + token inmediato para nuevos. |
| 8 | `ExceptionMappingAuthenticationFailureHandler` mapeando `DisabledException` | `WebAuthConfig.loginFailureHandler` **no se toca**. El mapping `DisabledException → /login?error=unverified` sobrevive. |
| 9 | Resend cooldown de 60 s | `EmailVerificationServiceImpl.issueCode(...)` mantiene la guarda: compara `createdAt` del token activo; tira `VerificationCooldownException` si está dentro del cooldown. Solo cambia dónde vive `createdAt` (ahora en `users.verification_token_issued_at` en lugar de tabla aparte — ver §3.1). |
| 10 | `@PasswordMatch` reutilizable a nivel clase | Se verifica que la anotación actual en `webapp/validation/annotations/PasswordMatch.java` no esté hardcodeada al form de cambio de contraseña. Si lo está, se refactoriza **dentro de este plan** (riesgo G14 — [[Devolución TP1 — Referencia 15 Grupos]] §555). Action item en fase 4. |

---

## 2. Cambios por módulo Maven

Orden: **models → persistence-contracts → persistence → service-contracts → services → webapp**. Cada fase debe compilar y testear sola antes de pasar a la siguiente.

---

## FASE 1 — `models` (domain + DTO)

### 1.1 MODIFICAR `models/src/main/java/ar/edu/itba/paw/models/User.java`

Agregar cuatro campos nuevos **finales** (modelo inmutable): `verificationToken`, `verificationTokenExpiration`, `resetToken`, `resetTokenExpiration` (todos `String` + `LocalDateTime` según corresponda), más `preferredLanguage` (`String`, BCP-47 tag). El campo `verified` ya existe.

```java
public class User {
    private final Long id;
    private final String name;
    private final String surname;
    private final String email;
    private final String password;
    private final Long profilePictureId;
    private final String address;
    private final LocalTime availabilityTime;
    private final boolean verified;
    private final String verificationToken;                 // NEW — null si ya verificado
    private final LocalDateTime verificationTokenExpiration;// NEW
    private final String resetToken;                        // NEW — null si no hay reset pendiente
    private final LocalDateTime resetTokenExpiration;       // NEW
    private final String preferredLanguage;                 // NEW — ej "es", "en", "fr". null → default del app

    // Constructor canónico (todos los campos).
    // + un único constructor de conveniencia para tests que rellena los campos nuevos con null y preferredLanguage con null.

    // getters (sin setters)
}
```

**Rompe:** todos los `new User(...)` del código actual. Hay que actualizarlos (en DAOs principalmente: `UserJdbcDao.ROW_MAPPER`, `UserJdbcDao.createUser`). En tests: los constructores usados en mocks de `UserServiceImplTest`, `EmailVerificationServiceImplTest`, `PasswordResetServiceImplTest` (hay ~15 call-sites). Usar el constructor de conveniencia donde sólo importa id/email/name/password.

### 1.2 ELIMINAR `models/src/main/java/ar/edu/itba/paw/models/EmailVerificationCode.java`

Ya no se usa. Soportaba el código de 6 dígitos con timestamps; esa funcionalidad pasa a columnas de `users`.

### 1.3 ELIMINAR `models/src/main/java/ar/edu/itba/paw/models/PasswordResetToken.java`

Idem — el token inline no necesita un VO. La validez (`isValid`) se vuelve un helper estático o un método chico en `User`:

```java
// En User.java
public boolean hasValidVerificationToken() {
    return verificationToken != null
        && verificationTokenExpiration != null
        && LocalDateTime.now().isBefore(verificationTokenExpiration);
}

public boolean hasValidResetToken() {
    return resetToken != null
        && resetTokenExpiration != null
        && LocalDateTime.now().isBefore(resetTokenExpiration);
}
```

> Esto reemplaza `PasswordResetToken.isValid()` y `EmailVerificationCode.isValid()`. Los services los consumen (fase 3).

### 1.4 `RegistrationResult.java` — sin cambios

Ya existe y no toca los campos nuevos.

---

## FASE 2 — `persistence-contracts`

### 2.1 ELIMINAR `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/EmailVerificationCodeDao.java`
### 2.2 ELIMINAR `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PasswordResetTokenDao.java`

### 2.3 MODIFICAR `persistence-contracts/.../UserDao.java`

Agregar métodos para gestionar tokens inline. Mantener un DAO por tabla ([[sources/devolucion-tp1-referencia-15-grupos]] §561) — como ahora los tokens viven en `users`, todas las queries van acá.

```java
public interface UserDao {
    // ... métodos existentes

    // --- Verification token inline ---
    void setVerificationToken(long userId, String token, LocalDateTime expiresAt, LocalDateTime issuedAt);
    Optional<User> findByVerificationToken(String token);
    Optional<LocalDateTime> findVerificationTokenIssuedAt(long userId); // para cooldown
    void clearVerificationToken(long userId);
    void markVerified(long userId);  // ya existe → ahora además limpia token y expiración

    // --- Reset token inline ---
    void setResetToken(long userId, String token, LocalDateTime expiresAt);
    Optional<User> findByResetToken(String token);
    void clearResetToken(long userId);

    // --- preferredLanguage ---
    void updatePreferredLanguage(long userId, String bcp47Tag);
}
```

**Borrar** `markUnverified` — ya no se usa después de que guest-completion deja de re-verificar (§G).

**Razón de "dos pares de columnas" en lugar de uno compartido:**
- Los dos tokens conviven durante flujos independientes (un usuario puede estar recién registrado y pedir reset antes de verificar — edge case, pero lícito).
- TTL distintos: 24h para verification vs 1h para reset.
- Un único `token_expiration_date` compartido nos forzaría a decidir cuál token "posee" el timestamp — ambigüedad que el corrector puede objetar.
- Costo: dos columnas extra de TIMESTAMP = nulo si no se usan. Aceptable.

> El `issued_at` del verification token es distinto de la expiración — lo usamos para el cooldown de resend. Mantenerlo separado evita engañar con `expiresAt - TTL` (que asume TTL inmutable).

### 2.4 Archivo a tocar, resumen

| Archivo | Acción |
|--------|--------|
| `persistence-contracts/.../UserDao.java` | MODIFICAR (agregar métodos, eliminar `markUnverified`) |
| `persistence-contracts/.../EmailVerificationCodeDao.java` | **ELIMINAR** |
| `persistence-contracts/.../PasswordResetTokenDao.java` | **ELIMINAR** |

---

## FASE 3 — `persistence` (schema + DAO impl + tests)

### 3.1 Schema — PostgreSQL

**CREAR** `persistence/src/main/resources/db/migration/V5__auth_inline_tokens_and_language.sql`:

```sql
-- Inline verification token
ALTER TABLE users ADD COLUMN IF NOT EXISTS verification_token VARCHAR(64);
ALTER TABLE users ADD COLUMN IF NOT EXISTS verification_token_expiration TIMESTAMP;
ALTER TABLE users ADD COLUMN IF NOT EXISTS verification_token_issued_at TIMESTAMP;

-- Inline reset token
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_token VARCHAR(64);
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_token_expiration TIMESTAMP;

-- Preferred language
ALTER TABLE users ADD COLUMN IF NOT EXISTS preferred_language VARCHAR(10);

-- Lookup indexes: tokens se consultan por valor (paths /verify-email?token=X y /reset-password?token=X)
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_verification_token ON users(verification_token) WHERE verification_token IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_reset_token        ON users(reset_token)        WHERE reset_token        IS NOT NULL;

-- Backfill: usuarios existentes no necesitan idioma explícito (fallback app default = es)
-- Se deja NULL a propósito. El EmailService resuelve NULL → app default locale.

-- Dropear tablas auxiliares (datos transitorios; perder codes/tokens pendientes es aceptable
-- porque son de corto plazo: 15 min / 1 h).
DROP TABLE IF EXISTS email_verification_codes;
DROP TABLE IF EXISTS password_reset_tokens;
```

> ⚠️ **Decisión del DROP (cerrada)**: no se migran tokens activos. Los usuarios no verificados recién registrados tendrán que pedir resend después del deploy. Aceptable porque el window es de 15 min (verification) / 1h (reset) y no hay datos de negocio en juego.

### 3.2 Schema — HSQLDB (tests)

**MODIFICAR** `persistence/src/test/resources/schema.sql`:

```sql
-- users: agregar columnas nuevas al CREATE existente
CREATE TABLE IF NOT EXISTS users (
    id INTEGER GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    surname VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password VARCHAR(255),
    profile_picture_id INTEGER,
    address VARCHAR(200),
    availability_time TIME,
    verified BOOLEAN NOT NULL DEFAULT TRUE,
    verification_token VARCHAR(64),
    verification_token_expiration TIMESTAMP,
    verification_token_issued_at TIMESTAMP,
    reset_token VARCHAR(64),
    reset_token_expiration TIMESTAMP,
    preferred_language VARCHAR(10)
);

-- eliminar CREATE TABLE email_verification_codes
-- eliminar CREATE TABLE password_reset_tokens
```

Ambos schemas (main + test) deben tener las mismas columnas para que la suite de tests compile y los SQL queries de DAO sean equivalentes.

### 3.3 `UserJdbcDao.java` — modificar

- `SELECT_USER_COLUMNS` ahora incluye `verification_token, verification_token_expiration, verification_token_issued_at, reset_token, reset_token_expiration, preferred_language`.
- `USER_ROW_MAPPER` reads those six extra columns.
- `createUser` ya inserta `verified=false`. Agregar: `verification_token = UUID + issued_at=now + expiration=now+TTL`. Dos opciones:
  - **(A)** Generar el token en el service y pasarlo explícito al DAO. **Preferida** — mantiene el DAO tonto (sólo JDBC), consistente con el principio "el DAO no hace lógica".
  - (B) Generar en el DAO. No.

Entonces `createUser` **no** emite el token, solo persiste `verified=false` y columnas nulas. El service (`UserServiceImpl.createUser`) llama después a `userDao.setVerificationToken(...)` dentro de la misma transacción. Esto queda igual para la rama nueva y para el caller en `LoginController.register`.

> Alternativa: cambiar la firma de `createUser` para recibir el verification token como parámetro. Evaluar en revisión — preferible **no tocar la firma pública del DAO** para no romper otros callers. Mejor un método aparte `setVerificationToken`.

- `markVerified(userId)`: ahora es `UPDATE users SET verified = TRUE, verification_token = NULL, verification_token_expiration = NULL, verification_token_issued_at = NULL WHERE id = ?`. Operación atómica — si se marca verified, el token ya no sirve.
- `setVerificationToken(userId, token, expiresAt, issuedAt)`: `UPDATE users SET verification_token = ?, verification_token_expiration = ?, verification_token_issued_at = ? WHERE id = ?`.
- `findByVerificationToken(token)`: `SELECT ... FROM users WHERE verification_token = ?` + `ROW_MAPPER`. Null-safe: el query acepta el token; si no existe → `Optional.empty()`.
- `findVerificationTokenIssuedAt(userId)`: `SELECT verification_token_issued_at FROM users WHERE id = ?`. Útil para cooldown sin cargar el User entero.
- `clearVerificationToken(userId)`: `UPDATE users SET verification_token = NULL, verification_token_expiration = NULL, verification_token_issued_at = NULL WHERE id = ?`.
- `setResetToken` / `findByResetToken` / `clearResetToken`: análogos con las columnas `reset_token*`.
- `updatePreferredLanguage(userId, tag)`: `UPDATE users SET preferred_language = ? WHERE id = ?`.
- **Borrar** `markUnverified` (su único caller era `UserServiceImpl.registerOrLinkGuest` → desaparece en §6).

### 3.4 ELIMINAR `persistence/.../EmailVerificationCodeJdbcDao.java` y su test
### 3.5 ELIMINAR `persistence/.../PasswordResetTokenJdbcDao.java` y su test

### 3.6 Tests de DAO

**MODIFICAR** `persistence/src/test/java/.../UserJdbcDaoTest.java`:

Mantener los tests existentes; agregar:

| Test | Descripción | Assert |
|------|-------------|--------|
| `testSetVerificationTokenPersistsColumns` | llama al DAO; query directa | `jdbcTemplate.queryForObject("SELECT verification_token FROM users WHERE id=?", …)` == token |
| `testFindByVerificationTokenWhenPresent` | inserta user con token, `findByVerificationToken(token)` → `Optional.present`, mismo id | |
| `testFindByVerificationTokenWhenMissingReturnsEmpty` | token desconocido → `Optional.empty()` | |
| `testMarkVerifiedClearsToken` | user con token → `markVerified` → query row: `verified=true`, `verification_token=null`, `verification_token_expiration=null` | |
| `testClearVerificationTokenSetsColumnsToNull` | idem sin tocar verified | |
| `testSetResetTokenPersistsColumns`, `testFindByResetTokenWhenPresent`, `testFindByResetTokenWhenMissing`, `testClearResetToken` | análogos al verification token | |
| `testUpdatePreferredLanguagePersists` | set "en" → query column → "en" | |

**ELIMINAR** los tests de `EmailVerificationCodeJdbcDaoTest` y `PasswordResetTokenJdbcDaoTest`.

Todos los tests siguen la convención actual: `@ExtendWith(SpringExtension.class) + @ContextConfiguration(classes = TestConfiguration.class) + @Transactional + @Rollback`, assert via `JdbcTestUtils.countRowsInTable` para contar estado y `jdbcTemplate.queryForObject(...)` cuando se quiere leer una columna específica. **Sin `Mockito.verify`.**

---

## FASE 4 — `service-contracts`

### 4.1 MODIFICAR `service-contracts/.../EmailVerificationService.java`

```java
public interface EmailVerificationService {
    /**
     * Emite (o reemite, respetando cooldown) un verification token para el user.
     * Persiste token en users, luego dispara el email @Async.
     * Tira VerificationCooldownException si hace < 60 s desde el último issued_at.
     */
    void issueToken(long userId);

    /**
     * Verifica por token. Si es válido y no expiró:
     *   - marca user verified=true
     *   - limpia el token
     *   - retorna el User actualizado (para que el controller pueda autoLogin)
     * Si no: Optional.empty().
     */
    Optional<User> verifyByToken(String token);

    /**
     * Resend sin sesión: el usuario pega su email, y si existe + no está verificado,
     * se reemite. Silencioso si el email no existe (no-info-leak).
     * Respeta cooldown igual que issueToken.
     */
    void resendByEmail(String email);
}
```

**Borrar** `issueCode(userId, locale)`, `verifyCode(userId, code)`, `resolvePendingUserId(sessionUserId, emailHint)` — todos obsoletos.

> El `Locale` **sale** de la interfaz. El service lee `user.preferredLanguage` y resuelve el `Locale` internamente. El controller ya no tiene que pasar el locale — lo seteamos al momento del registro (fase 6).

### 4.2 MODIFICAR `service-contracts/.../PasswordResetService.java`

```java
public interface PasswordResetService {
    void requestReset(String email);       // silencioso si no existe
    boolean isTokenValid(String token);
    boolean resetPassword(String token, String newPassword);
}
```

**Borrar** el parámetro `Locale` en `requestReset`. Mismo motivo que arriba: el locale ahora sale del `User` destino.

### 4.3 MODIFICAR `service-contracts/.../EmailService.java`

Las firmas actuales ya reciben `Locale`. **No cambian**, pero cambia *quién* les pasa el Locale: ya no es el controller, sino los services que consultaron `user.preferredLanguage`.

```java
public interface EmailService {
    void sendRentRequest(...);              // sin cambios
    void sendRentDecisionToRenter(...);     // sin cambios

    // el verification token ahora va en la URL del botón, no como código
    void sendEmailVerification(String toEmail, String name, String verifyUrl, Locale locale);

    void sendPasswordResetLink(String toEmail, String name, String resetUrl, Locale locale);
}
```

**Renombrar** `sendEmailVerificationCode` → `sendEmailVerification` (ya no hay "code", va una URL). **Cambiar** el tercer parámetro de `code` a `verifyUrl`.

### 4.4 MODIFICAR `service-contracts/.../UserService.java`

- Agregar `void updatePreferredLanguage(long userId, String bcp47Tag);` (se llama desde el controller de registro pasando `LocaleContextHolder.getLocale()` — *solo para registro inicial*). Cambios posteriores vía `LocaleChangeInterceptor` **no se persisten** (decisión cerrada — §11).
- **Borrar** `void markUnverified(long userId)`.

### 4.5 `service-contracts/.../exceptions/VerificationCooldownException.java` — se mantiene

---

## FASE 5 — `services` (impl)

### 5.1 `EmailServiceImpl.java`

**Anotaciones:**
- Clase: `@Service` (ya tiene). **Quitar** cualquier `@Transactional` (no hay actualmente, verificarlo durante impl — [[Devolución TP1 — Referencia 15 Grupos]] §19).
- Métodos públicos: `@Async` en **todos** (`sendRentRequest`, `sendRentDecisionToRenter`, `sendEmailVerification`, `sendPasswordResetLink`). Consistente con [[Devolución TP1 — Referencia 15 Grupos]] §17 (G6, G10).

```java
@Service
public class EmailServiceImpl implements EmailService {

    @Async
    @Override
    public void sendEmailVerification(String toEmail, String name, String verifyUrl, Locale locale) { ... }

    @Async
    @Override
    public void sendPasswordResetLink(String toEmail, String name, String resetUrl, Locale locale) { ... }

    @Async
    @Override
    public void sendRentRequest(...) { ... }

    @Async
    @Override
    public void sendRentDecisionToRenter(...) { ... }
}
```

**Interno:**
- `EMAIL_VERIFICATION_TEMPLATE` — eliminar el bloque `{CODE}` + "Tu código de verificación". Reemplazar por un sub-bloque con el botón "Verificar mi cuenta" que linkea a `{VERIFY_URL}`. El resto de los textos (title, greeting, expires, ignore, copyright, CTA) sigue saliendo de `messageSource` con keys `email.verify.*`. Revisar keys obsoletas en §7.
- `sendEmailVerification` **recibe ya armada la URL** (el service caller la construye a partir de `baseUrl` + token). Esto evita duplicar lógica de URL building en dos lugares.
- Fallback: si `locale == null`, usar `Locale.forLanguageTag("es")` como default (ya existe ese patrón).

**Política de fallos del email (`@Async` = fire-and-forget):**
Si `mailSender.send(...)` tira excepción:
1. Log nivel ERROR con `toEmail`, `subject`, root cause (no loggear el body entero por PII).
2. **No reintentar** (ni propagar). El token ya está persistido; el usuario puede usar el resend.
3. Documentar explícitamente esta política como comentario en el método `send(...)`.

> **No reintentar** es la decisión consciente: agregar reintentos requiere un retry config (Spring Retry o cola), sobredimensiona un proyecto académico. El resend cubre el caso de fallo silencioso. Si el corrector objeta, podemos agregar después.

### 5.2 `EmailVerificationServiceImpl.java`

```java
@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final int TOKEN_TTL_HOURS = 24;
    private static final int RESEND_COOLDOWN_SECONDS = 60;

    private final UserDao userDao;
    private final EmailService emailService;
    private final String baseUrl;

    @Autowired
    public EmailVerificationServiceImpl(UserDao userDao, EmailService emailService,
                                        @Value("${app.base-url}") String baseUrl) { ... }

    @Override
    @Transactional
    public void issueToken(final long userId) {
        // 1. find user or throw ResourceNotFoundException
        final User user = userDao.findById(userId).orElseThrow(ResourceNotFoundException::new);

        // 2. enforce cooldown usando issued_at inline
        userDao.findVerificationTokenIssuedAt(userId).ifPresent(issuedAt -> {
            if (issuedAt.isAfter(LocalDateTime.now().minusSeconds(RESEND_COOLDOWN_SECONDS))) {
                throw new VerificationCooldownException();
            }
        });

        // 3. persistir nuevo token
        final String token = UUID.randomUUID().toString();
        final LocalDateTime now = LocalDateTime.now();
        userDao.setVerificationToken(userId, token, now.plusHours(TOKEN_TTL_HOURS), now);

        // 4. armar URL y disparar mail @Async (resuelto FUERA del @Transactional real
        //    en la práctica, porque @Async hace que send() retorne inmediatamente y el
        //    envío ocurre en otro thread, fuera de la transacción del caller). Ver nota.
        final String verifyUrl = buildVerifyUrl(token);
        final Locale locale = resolveLocale(user);
        emailService.sendEmailVerification(user.getEmail(), user.getName(), verifyUrl, locale);
    }

    @Override
    @Transactional
    public Optional<User> verifyByToken(final String token) {
        if (token == null || token.isEmpty()) return Optional.empty();
        return userDao.findByVerificationToken(token)
                .filter(User::hasValidVerificationToken)
                .map(u -> {
                    userDao.markVerified(u.getId()); // atómico: verified=true + clear token
                    return userDao.findById(u.getId()).orElseThrow();
                });
    }

    @Override
    @Transactional
    public void resendByEmail(final String email) {
        if (email == null) return;
        userDao.findByEmail(email.trim().toLowerCase(Locale.ROOT)).ifPresent(user -> {
            if (user.isVerified()) return; // no-info-leak: silencioso
            try {
                issueToken(user.getId()); // reutiliza cooldown y reemisión
            } catch (VerificationCooldownException ignored) {
                // Cooldown: silencioso. El usuario ve el mismo mensaje neutro.
            }
        });
    }

    private Locale resolveLocale(User user) {
        if (user.getPreferredLanguage() == null || user.getPreferredLanguage().isEmpty())
            return Locale.forLanguageTag("es");
        return Locale.forLanguageTag(user.getPreferredLanguage());
    }

    private String buildVerifyUrl(String token) {
        final String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + "/verify-email?token=" + token;
    }
}
```

> **Async dentro de @Transactional — nota crítica:** `@Async` spawning de un nuevo thread hace que la llamada a `emailService.sendEmailVerification(...)` retorne inmediatamente. El thread del caller sigue dentro del `@Transactional`, y el email-thread corre en paralelo. Si la transacción *falla* después del `send()` (ej: otra query que tira excepción), el email ya salió → inconsistencia. Para evitarlo, el `emailService.send*()` es siempre la **última** operación dentro del método — todos los pasos de BD se hacen antes. En `issueToken` ya está en ese orden (persistir → mail). Documentar esto explícitamente con un comentario.

### 5.3 `PasswordResetServiceImpl.java`

```java
@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final int TOKEN_TTL_HOURS = 1;

    private final UserDao userDao;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final String baseUrl;

    @Override
    @Transactional
    public void requestReset(final String email) {
        if (email == null) return;
        final String normalized = email.trim().toLowerCase(Locale.ROOT);
        userDao.findByEmail(normalized).ifPresent(user -> {
            final String token = UUID.randomUUID().toString();
            userDao.setResetToken(user.getId(), token, LocalDateTime.now().plusHours(TOKEN_TTL_HOURS));
            final String url = buildResetUrl(token);
            final Locale locale = resolveLocale(user);
            emailService.sendPasswordResetLink(user.getEmail(), user.getName(), url, locale);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTokenValid(final String token) {
        return userDao.findByResetToken(token)
                .map(User::hasValidResetToken)
                .orElse(false);
    }

    @Override
    @Transactional
    public boolean resetPassword(final String token, final String newPassword) {
        final Optional<User> opt = userDao.findByResetToken(token).filter(User::hasValidResetToken);
        if (opt.isEmpty()) return false;
        final User u = opt.get();
        userDao.updatePassword(u.getId(), passwordEncoder.encode(newPassword));
        userDao.clearResetToken(u.getId());  // "single-use" — tras reset, limpiar
        return true;
    }
}
```

### 5.4 `UserServiceImpl.java`

- Método nuevo `updatePreferredLanguage(long userId, String bcp47)` — delega al DAO.
- En `registerOrLinkGuest`, **rama de guest-completion**: eliminar `markUnverified(user.getId())`. El guest ya tiene `verified=true` (o se fuerza a `true` si por algún motivo era `false`). Decisión: no se toca — si era `true`, queda `true`; si era `false` por algún edge case previo, también queda `false`. **O** se hace `markVerified` para cubrir edge cases de datos sucios. **Preferida**: `markVerified`, para garantizar que después del registro completo, no pueda quedar no-verificado.
  - Razón: si un guest completa el registro, recorrió el flow completo con email real (la rental pasó) — tratar como "ya probó que el email es de él".
- Método `markUnverified` — **eliminar** por completo (interface + impl + DAO + schema ya no lo necesita).
- `UserServiceImpl.createUser` — después del `userDao.createUser(...)`, llamar a `emailVerificationService.issueToken(user.getId())` para emitir el token inicial.
  - ⚠️ Esto crea una **dependencia circular potencial**: `UserService → EmailVerificationService → UserDao`, y `EmailVerificationService` necesita `UserService`? **No**, sólo necesita `UserDao`. OK, no hay ciclo. Spring resuelve el grafo normalmente.
  - Alternativa: mantener la emisión en `LoginController.register` (como hoy). **Preferida** (más simple, controller orquesta) — el servicio solo se encarga de su responsabilidad.

### 5.5 Configuración de `@Async`

**Decisión:** agregar `@EnableAsync` a `WebConfig.java` (la `@Configuration` con `@ComponentScan` que ya levanta `services`). **No crear una configuración separada** — `WebConfig` es el único `@Configuration` que monta los beans de services en la jerarquía root. Agregar una clase separada duplicaría `@ComponentScan` y correríamos el riesgo de que `@Async` no se aplique a los beans ya creados por otro `@Configuration`.

```java
@EnableWebMvc
@EnableTransactionManagement
@EnableAsync   // ← NEW
@ComponentScan({...})
@Configuration
public class WebConfig implements WebMvcConfigurer { ... }
```

Agregar un `TaskExecutor` explícito en lugar del default de Spring (que es `SimpleAsyncTaskExecutor` — crea un thread por tarea, sin pool, malo en prod). Mejor:

```java
@Bean(name = "taskExecutor")
public TaskExecutor taskExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(4);
    executor.setQueueCapacity(50);
    executor.setThreadNamePrefix("email-async-");
    executor.initialize();
    return executor;
}
```

Riesgo: si el pool se satura (>50 emails encolados), se rechazan con `RejectedExecutionException`. Para un proyecto académico con tráfico mínimo, 2–4 threads es suficiente. Documentarlo.

### 5.6 Tests de service (Mockito — sin `verify()` ni `spy()`)

**MODIFICAR** `services/src/test/java/.../EmailVerificationServiceImplTest.java`:

| Test | Escenario | Assert |
|------|-----------|--------|
| `testIssueTokenPersistsAndSendsMail` | user exists, no prior issued_at → llama `issueToken` | mock `userDao.findVerificationTokenIssuedAt` devuelve `Optional.empty()`; se espera que no tire excepción. Como no podemos usar `verify()`, montamos un argument captor implícito: `Mockito.when(userDao.findByVerificationToken(anyString())).thenReturn(Optional.of(expectedUser))` — dejando que el flow real pase el token que generó. Si hace falta, **añadimos un test de integración** en la siguiente capa. |
| `testIssueTokenThrowsCooldown` | `findVerificationTokenIssuedAt` devuelve `Optional.of(LocalDateTime.now().minusSeconds(10))` → `assertThrows(VerificationCooldownException.class, ...)` | |
| `testIssueTokenWhenUserMissingThrows` | `userDao.findById` → empty → `assertThrows(ResourceNotFoundException.class, ...)` | |
| `testVerifyByTokenWhenValidReturnsUser` | `userDao.findByVerificationToken` devuelve user con `verificationTokenExpiration=now().plusHours(1)`. `markVerified` stub no-op; `findById` devuelve user final con `verified=true`. Assert: `result.isPresent() && result.get().isVerified()`. | |
| `testVerifyByTokenWhenExpiredReturnsEmpty` | user con `verificationTokenExpiration=now().minusMinutes(1)` → empty | |
| `testVerifyByTokenWhenUnknownReturnsEmpty` | `findByVerificationToken` → empty → empty | |
| `testResendByEmailSilentOnUnknownEmail` | `findByEmail` → empty → no exception, no side effects observables (el único observable sería el mail; como no hay `verify()`, confiamos en que no se llame ningún mock restricted). | |
| `testResendByEmailSilentOnVerifiedUser` | user `verified=true` → early return | |

> Para los tests de `issueToken` y `resend` que dependen de side effects del mock, aprovechamos que los mocks **no configurados explícitamente devuelven default** (`null`/`Optional.empty()`/`false`). Si alguien llama un método no-stubbed del mock, el test no falla, pero tampoco valida la llamada. Es aceptable por la regla "sin `verify()`". La cobertura robusta de ese lado se hace en el test de DAO (fase 3) que valida que `setVerificationToken` efectivamente persiste.

**MODIFICAR** `services/src/test/java/.../PasswordResetServiceImplTest.java`: análogo.

**MODIFICAR** `services/src/test/java/.../EmailServiceImplTest.java` (si existe): verificar que con `@Async` en los métodos, los tests unitarios siguen pasando — Mockito sobre `JavaMailSender` no se entera del thread (el test llama al método y verifica comportamiento sincrónicamente; `@Async` solo activa en contexto Spring, no en un test unitario puro con `@InjectMocks`). Si hay un test que ahora falla porque espera el mensaje sincrónicamente, ajustar.

---

## FASE 6 — `webapp` (controllers, forms, security, views)

### 6.1 `LoginController.java`

**MODIFICAR** `POST /register`:

```java
@RequestMapping(value = "/register", method = RequestMethod.POST)
public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                             final BindingResult errors,
                             final HttpServletRequest request,
                             final Locale locale) {
    if (errors.hasErrors()) return showRegister(form, request);

    final RegistrationResult result = userService.registerOrLinkGuest(
            form.getName(), form.getSurname(), form.getEmail(),
            form.getPassword(), form.getIdentityChoice());

    if (result.getStatus() == RegistrationResult.Status.IDENTITY_CONFLICT) {
        // sin cambios
    }

    final User user = result.getUser();

    // Guardar el locale del request como preferred_language (solo en el registro inicial).
    if (result.getStatus() == RegistrationResult.Status.CREATED) {
        userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
        emailVerificationService.issueToken(user.getId());
        // NO setear pendingVerificationUserId — ya no se usa
        // Mostrar una vista "chequeá tu casilla" (o redirect a /verify-email sin token, si se mantiene la JSP de fallback)
        return new ModelAndView("redirect:/verify-email/sent?email=" + URLEncoder.encode(user.getEmail(), UTF_8));
    }

    // Guest-completion: NO emitir token. NO markUnverified. Auto-login + redirect al home.
    AuthSupport.autoLogin(userDetailsService, user.getEmail(), request);
    return new ModelAndView("redirect:/");
}
```

> **Nota G (guest skip):** el caso `COMPLETED_GUEST` ya no dispara verificación. El usuario queda autenticado inmediatamente y va al home. El service debe garantizar que `registerOrLinkGuest` devuelva al user con `verified=true` tras completar (ver §5.4).

### 6.2 `VerifyEmailController.java` — rewrite

Pasa a ser puramente por token. Elimina `POST /verify-email` y el form. `GET /verify-email?token=<uuid>` hace todo:

```java
@Controller
public class VerifyEmailController {

    private final EmailVerificationService verificationService;
    private final UserDetailsService userDetailsService;

    @Autowired
    public VerifyEmailController(EmailVerificationService verificationService,
                                 UserDetailsService userDetailsService) { ... }

    /**
     * Landing sin token: "revisá tu casilla". No requiere sesión ni nada.
     * Se usa como destino del redirect post-registro (/verify-email/sent?email=...).
     */
    @RequestMapping(value = "/verify-email/sent", method = RequestMethod.GET)
    public ModelAndView sentLanding(@RequestParam(value = "email", required = false) final String email) {
        final ModelAndView mav = new ModelAndView("auth/verify-email-sent");
        mav.addObject("email", email);
        return mav;
    }

    /**
     * GET /verify-email?token=<uuid> — verifica y auto-loguea. PRG hacia /.
     */
    @RequestMapping(value = "/verify-email", method = RequestMethod.GET)
    public ModelAndView verify(@RequestParam(value = "token", required = false) final String token,
                               final HttpServletRequest request,
                               final RedirectAttributes ra) {
        if (token == null || token.isEmpty()) {
            // Sin token: landing neutro. Podría redirigir a /login.
            return new ModelAndView("auth/verify-email-invalid");
        }
        final Optional<User> opt = verificationService.verifyByToken(token);
        if (opt.isEmpty()) {
            return new ModelAndView("auth/verify-email-invalid");
        }
        AuthSupport.autoLogin(userDetailsService, opt.get().getEmail(), request);
        ra.addFlashAttribute("verifySuccess", true);
        return new ModelAndView("redirect:/"); // PRG a home con flash
    }

    /**
     * POST /verify-email/resend — sin sesión, recibe email del form.
     * Silencioso si no existe o si user ya verified.
     * UX: el email viene pre-llenado desde /verify-email/sent?email=X (decisión cerrada — §11).
     */
    @RequestMapping(value = "/verify-email/resend", method = RequestMethod.POST)
    public ModelAndView resend(@RequestParam("email") final String email,
                               final RedirectAttributes ra) {
        verificationService.resendByEmail(email);
        ra.addFlashAttribute("resendSent", true); // flash neutro: siempre muestra lo mismo
        return new ModelAndView("redirect:/verify-email/sent?email=" + URLEncoder.encode(email, UTF_8));
    }
}
```

**Cambios clave:**
- Sin sesión, sin `pendingVerificationUserId` → cross-device OK.
- `GET /verify-email?token=...` **siempre** PRG a `/` (si válido) o muestra vista de fallback (si inválido).
- La landing `/verify-email/sent` es el "revisá tu casilla" — sin info sensible, pública.
- Resend recibe el email en un form simple. No revela si existe.

### 6.3 `PasswordResetController.java`

**MODIFICAR** `POST /reset-password`:

```java
@RequestMapping(value = "/reset-password", method = RequestMethod.POST)
public ModelAndView reset(@Valid @ModelAttribute("resetPasswordForm") final ResetPasswordForm form,
                          final BindingResult errors,
                          final RedirectAttributes ra) {
    if (errors.hasErrors()) return new ModelAndView("auth/reset-password");
    if (!passwordResetService.resetPassword(form.getToken(), form.getPassword())) {
        return new ModelAndView("auth/reset-password-invalid");
    }
    ra.addFlashAttribute("resetSuccess", true);
    return new ModelAndView("redirect:/login"); // PRG con flash
}
```

El caller a `requestReset` ya no pasa locale:

```java
@RequestMapping(value = "/forgot-password", method = RequestMethod.POST)
public ModelAndView forgot(@Valid @ModelAttribute("forgotPasswordForm") final ForgotPasswordForm form,
                           final BindingResult errors,
                           final RedirectAttributes ra) {
    if (errors.hasErrors()) {
        final ModelAndView mav = new ModelAndView("auth/login");
        mav.addObject("loginForm", new LoginForm());
        mav.addObject("openForgotModal", true);
        return mav;
    }
    passwordResetService.requestReset(form.getEmail()); // sin locale; el service lo deriva de user
    ra.addFlashAttribute("forgotSent", true);
    return new ModelAndView("redirect:/login");
}
```

### 6.4 Forms

**ELIMINAR** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/VerifyEmailForm.java` — el nuevo flow no tiene form de verificación (el token viene por GET).

**Sin cambios** en `ForgotPasswordForm` y `ResetPasswordForm`.

**Riesgo `@PasswordMatch`** (fortaleza #10): verificar que la anotación NO esté hardcodeada al form de cambio de contraseña. Chequeo: `grep @PasswordMatch` en `webapp/`; si el validator inspecciona solo `ChangePasswordForm.password/confirmPassword`, refactorizar a reflection sobre los dos nombres de campo. Ya se usa en `ResetPasswordForm` (según plan viejo) — si funciona, bien; si no, refactor aquí.

### 6.5 `WebAuthConfig.java`

Pequeño ajuste: agregar `/verify-email/sent` a la lista de `permitAll()`:

```java
.requestMatchers("/forgot-password", "/reset-password").permitAll()
.requestMatchers("/verify-email", "/verify-email/sent", "/verify-email/resend").permitAll()
```

**No tocar** `loginFailureHandler()` — el mapping de `DisabledException` se conserva.

### 6.6 `GlobalExceptionHandler.java`

Si existe handler para `VerificationCooldownException` que rediriga a la vieja vista de código, simplificar: ahora la excepción solo puede ocurrir en el flow de registro inicial (no debería pasar si es la primera vez — se tira si ya hay un token emitido hace menos de 60 s, lo cual solo pasaría en un caso muy raro de doble-submit). Tratarla como `400` con un mensaje genérico, o redirect a `/verify-email/sent` con flash `resendCooldown`.

### 6.7 Vistas JSP

**ELIMINAR:**
- `webapp/src/main/webapp/WEB-INF/views/auth/verify-email.jsp` (la vista actual con form de código).

**CREAR:**
- `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp` — landing "revisá tu casilla". Muestra el `email` (con `<c:out>`), explica que el link llega por mail, botón de reenvío (form POST a `/verify-email/resend` con hidden `email`). Alerta `resendSent` (flash) siempre neutra.
- `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-invalid.jsp` — "link inválido o expirado; solicitá uno nuevo" con link a `/verify-email/sent?email=...` o a `/login`.

**MODIFICAR:**
- `webapp/src/main/webapp/WEB-INF/views/index.jsp` (landing home) — renderizar modal + countdown `verifySuccessModal` dentro de `<c:if test="${verifySuccess}">` (el flash attribute viene del redirect). Este modal hoy vive en `verify-email.jsp`; se migra al home porque es donde el PRG lo deja. Countdown JS lleva a `/` (que ya es donde está) → se puede simplificar: solo un toast o alert temporal en vez de modal con countdown de redirect. Alternativa: conservar el modal con mensaje de bienvenida y botón "Comenzar".
- `webapp/src/main/webapp/WEB-INF/views/auth/login.jsp` — renderizar `resetSuccessModal` bajo `<c:if test="${resetSuccess}">` (flash desde `POST /reset-password`). Mismo pattern que el `forgotSentModal` actual. El modal con countdown ya no va — como el PRG ya trajo al user a `/login`, no hay "destino final" más allá; convertir a un simple alert / toast "Contraseña actualizada, iniciá sesión con tu nueva clave".

**NO MODIFICAR:**
- `auth/reset-password.jsp` — ya no renderiza el success modal (el éxito ahora hace redirect). Revisar si el template sigue referenciando `${resetSuccess}` en algún sitio; limpiar si sí.

### 6.8 i18n

**Claves a ELIMINAR** (ya no aplican):
- `auth.verify.code`, `auth.verify.submit` (no hay form de código)
- `auth.verify.resend.sent` (se unifica con `auth.verify.sent` para la landing)
- `auth.verify.resend.cooldown` (si el cooldown ya no es user-visible en el flow)
- `auth.verify.copy.hint` (no hay input)
- `validation.verify.code.pattern`, `validation.verify.code.invalid` (sin form)
- `email.verify.codeLabel`, `email.verify.expires` (el email no muestra código; muestra botón + expiración en texto libre)
- `email.verify.closedPage` (no hay página a "retomar" — todo pasa por el link)

**Claves a AGREGAR**:
- `auth.verifySent.title` — "¡Revisá tu casilla!"
- `auth.verifySent.desc` — "Te enviamos un enlace de verificación a {0}. Tocá el botón del email para activar tu cuenta."
- `auth.verifySent.resend` — "¿No te llegó? Reenviar"
- `auth.verifySent.resendSent` — "Si el email está registrado, te enviamos un nuevo enlace."
- `auth.verifyInvalid.title` — "Link inválido o expirado"
- `auth.verifyInvalid.desc` — "El enlace ya no sirve. Pedí uno nuevo desde la pantalla de inicio de sesión."
- `auth.verifySuccess.home.title` — "¡Email verificado!"
- `auth.verifySuccess.home.desc` — "Tu cuenta está activa. ¡Bienvenido/a!"
- `email.verify.body.intro` — "Hola {0}, activá tu cuenta tocando el botón:"
- `email.verify.body.expires` — "El enlace expira en {0} horas." (parameterizada con TTL)
- `email.verify.body.ignore` — "Si no creaste una cuenta, ignorá este email."

**Sincronizar las tres locales**: `messages.properties` (es), `messages_en.properties` (en), `messages_fr.properties` (fr).

---

## FASE 7 — Verificación

### 7.1 Checklist manual (browser, `mvn jetty:run`)

**Happy paths:**
1. Registrar con email X en `es` → redirect a `/verify-email/sent?email=X` con mensaje "revisá tu casilla".
2. Abrir el mail (en `es`), tocar el botón → `GET /verify-email?token=<uuid>` → auto-logueado, redirect a `/`, modal de bienvenida visible (flash `verifySuccess`).
3. Mismo flow pero en browser distinto (otro device sin sesión) → mismo resultado (cross-device funciona).
4. Forgot password: `/login` → modal → email válido → "chequeá tu casilla" flash en `/login`.
5. Abrir el mail de reset, tocar el botón → `/reset-password?token=<uuid>` → form con hidden token → new password + confirm → redirect a `/login` con flash `resetSuccess`.
6. Login con la nueva contraseña → home.
7. Guest-completion: registrar un rent como guest → registrar con el mismo email → auto-login al home (sin pasar por `/verify-email/sent`).

**Sad paths:**
8. Click en link de verificación expirado → `/verify-email-invalid.jsp` con "pedí uno nuevo".
9. Click en link de verificación ya usado → `/verify-email-invalid.jsp` (el token quedó null en DB).
10. Login con email no-verificado → `/login?error=unverified`.
11. Resend dentro del cooldown (60 s) → mismo mensaje neutro "si está registrado, te enviamos uno nuevo" (sin leak).
12. Resend con email no-registrado → mismo mensaje neutro.
13. Reset con token inválido → `/reset-password-invalid.jsp`.
14. Reset con passwords que no coinciden → form con error `@PasswordMatch`.
15. Forgot con email no-registrado → mismo flash "chequeá tu casilla" (sin leak).

**Regresiones:**
16. Usuarios existentes (fila con `verified=TRUE` tras la migración) siguen logueándose.
17. `mvn test` → todos en verde.
18. `mvn clean package` → build success.
19. Envío del mail no bloquea la request del registro: cronometrar con curl — registro debería responder < 200ms aun si SMTP está lento (gracias a `@Async`).
20. i18n: registrar con locale `en` (cambiando cookie `lang=en`) → mail llega en inglés. Con `lang=fr` → francés. Sin cookie → español.

### 7.2 Verificación de preservación de fortalezas

Ejecutar el checklist de la tabla §1: cada ítem debe seguir pasando tras todos los cambios.

---

## 8. Archivos a borrar (lista explícita)

| Archivo | Razón |
|---------|-------|
| `models/.../models/EmailVerificationCode.java` | Reemplazado por columnas inline |
| `models/.../models/PasswordResetToken.java` | Reemplazado por columnas inline |
| `persistence-contracts/.../persistence/EmailVerificationCodeDao.java` | Ídem |
| `persistence-contracts/.../persistence/PasswordResetTokenDao.java` | Ídem |
| `persistence/.../persistence/EmailVerificationCodeJdbcDao.java` | Ídem |
| `persistence/.../persistence/PasswordResetTokenJdbcDao.java` | Ídem |
| `persistence/src/test/java/.../EmailVerificationCodeJdbcDaoTest.java` | Ídem |
| `persistence/src/test/java/.../PasswordResetTokenJdbcDaoTest.java` | Ídem |
| `webapp/.../form/VerifyEmailForm.java` | Sin form (solo GET por token) |
| `webapp/src/main/webapp/WEB-INF/views/auth/verify-email.jsp` | Vista obsoleta del form de código |

Schema: el `V5__auth_inline_tokens_and_language.sql` dropea `email_verification_codes` y `password_reset_tokens`.

---

## 9. Orden de implementación sugerido

1. **Fase 1 (models)** — crear campos nuevos en `User`, borrar `EmailVerificationCode` + `PasswordResetToken`, actualizar constructores. Compile check.
2. **Fase 2 (persistence-contracts)** — firmas nuevas en `UserDao`, borrar interfaces antiguas. Compile check — a este punto fallan los DAO impls.
3. **Fase 3 (persistence impl + schema)** — `V5__...sql` para Flyway, update `test/resources/schema.sql`, `UserJdbcDao` con métodos nuevos, borrar los dos JDBC DAOs viejos. **Correr `mvn test -pl persistence`** — debe quedar verde antes de continuar.
4. **Fase 4 (service-contracts)** — firmas nuevas en `EmailVerificationService`, `PasswordResetService`, `UserService`, `EmailService`.
5. **Fase 5 (service impl)** — reescribir `EmailVerificationServiceImpl` + `PasswordResetServiceImpl` con tokens inline, `@Async` en `EmailServiceImpl`, `@EnableAsync` + `TaskExecutor` en `WebConfig`. **Correr `mvn test -pl services`**.
6. **Fase 6 (webapp)** — controllers (`LoginController`, `VerifyEmailController`, `PasswordResetController`), `WebAuthConfig`, vistas JSP, i18n. Borrar `VerifyEmailForm`.
7. **Fase 7 (manual QA)** — `mvn jetty:run` + checklist §7.1. Smoke-test con SMTP real.

---

## 10. Referencias wiki

- [[sources/devolucion-tp1-referencia-15-grupos]] — §8 (i18n destinatario), §17 (emails síncronos), §19 (`@Async` + `@Transactional`), §483 (PasswordResetService sin userId).
- [[concepts/aop-transactions]] — proxy restrictions, `@Transactional` placement.
- [[concepts/spring-security]] — `UserDetails.isEnabled`, `DisabledException`, failure handler.
- [[concepts/testing-practices]] — sin `Mockito.verify`, assert sobre return + estado de DB.
- [[concepts/controllers-and-validation]] — PRG, `@Valid` + `BindingResult`, flash attributes.
- [[analyses/errores-comunes-tp1]] — §1 (XSS), §179 (locale destinatario).
- [[plan_auth-recovery-verification]] — plan original, útil para comparar.

---

## 11. Decisiones cerradas

Todas las preguntas que habían quedado abiertas se resolvieron antes de implementar. Este plan se construye sobre las siguientes decisiones:

### 11.1 TTL del verification token → **24 horas**

Ventana de explotación acotada; balance conservador hacia seguridad. Reflejado en `EmailVerificationServiceImpl.TOKEN_TTL_HOURS = 24` (§5.1). La copia del email (`email.verify.body.expires`) se parametriza con el TTL en horas.

### 11.2 UX del resend sin sesión → **email en URL de la pantalla 'sent'**

`GET /verify-email/sent?email=X` muestra "revisá tu casilla"; el form de resend hace `POST /verify-email/resend` con ese email pre-llenado → 1 click. El email ya salió al SMTP; la URL del cliente no suma info-leak. El service sigue silencioso si el email no existe o el user ya está verificado.

### 11.3 Migración de tokens activos al deploy → **no migrar**

Al dropear `email_verification_codes` y `password_reset_tokens`, los in-flight se pierden. Window máximo: 15 min (verify) / 1 h (reset). El user pide resend si cae justo en el deploy. Evita SQL extra y no afecta datos de negocio.

### 11.4 `preferred_language` para usuarios existentes → **NULL**

La migración no hace UPDATE masivo. `EmailService` resuelve `null` → default `es` (lo mismo que haría un UPDATE a `'es'`, pero sin ruido).

### 11.5 Persistencia del idioma en-flight → **solo al registrarse**

`preferred_language` se setea una única vez en `POST /register` desde `LocaleContextHolder.getLocale()`. Cambios posteriores vía `LocaleChangeInterceptor` (`?lang=en`) **no** se escriben en DB — los mails siguen saliendo en el idioma del registro. Si la cátedra lo pide, se agrega un listener en un plan aparte.