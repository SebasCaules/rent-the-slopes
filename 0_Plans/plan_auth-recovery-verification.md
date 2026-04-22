# Plan — Forgot Password + Email Verification on Register

---

## Context

**What:** Add two auth-adjacent flows to Rent The Slopes:
1. **Email verification on register** — after `POST /register`, instead of auto-login, redirect the user to `/verify-email`, where they enter a 6-digit numeric code delivered by email. On success, mark the user `verified=true`, auto-login, and continue the existing post-register redirect flow.
2. **Forgot password** — add a link in `/login` that opens a modal with an email field. Submitting POSTs to `/forgot-password`, which sends an email with a one-time link `/reset-password?token=<uuid>` (token valid 1h, single-use). The reset page shows a new-password form; on success the password is updated and the user is redirected to `/login`.

**Entities affected:**
- `User` (existing) — add `verified` boolean column.
- New table `email_verification_codes` — 6-digit codes per user with expiration.
- New table `password_reset_tokens` — UUID tokens per user with expiration + used flag.

**Actors:** Anonymous visitor (register, forgot password, reset password, verify email). Already-authenticated users skip these flows (existing redirect-to-home pattern in `LoginController`).

**Business rules to respect:**
- Unverified users **cannot log in** (Spring Security `UserDetails.isEnabled()` returns `false`). Login failure shows a clear "please verify your email" message with a resend link.
- `POST /forgot-password` **must not leak** whether the email exists — always show the same "check your email" success message.
- Verification code: 6 numeric digits, **valid 15 minutes**, invalidated on success or when a new code is generated for the same user.
- Reset token: UUIDv4, **valid 1 hour**, single-use (set `used=true` after successful reset).
- Resend buttons (verify + forgot password) rate-limited server-side: one per 60s per user.
- Existing users in the DB must be set `verified=true` by the migration (else we lock everyone out).
- Guest-completion flow (`userService.completeGuestRegistration`) also triggers the verification flow — a guest becoming a full user is a fresh password setup and warrants verifying the email they claim.

**Risks / decisions (confirmed as defaults):**
- Unverified users are blocked from login via `UserDetails.isEnabled()`.
- Guest-completion requires verification (same treatment as new registration).
- Existing users: the migration sets `verified=TRUE` by default so nobody is locked out on rollout.

---

## FASE 1 — Models, Enums y Contracts

### 1.1 MODIFICAR `models/src/main/java/ar/edu/itba/paw/models/User.java`

Add `verified` field. Preserve existing constructors as delegates for back-compat, add the canonical one with `verified`.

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
    private final boolean verified;   // NEW

    public User(Long id, String name, String surname, String email, String password,
                Long profilePictureId, String address, LocalTime availabilityTime, boolean verified) { ... }

    // Keep existing overloads, default verified=false for safety
    public boolean isVerified() { return verified; }
}
```

### 1.2 CREAR `models/.../models/EmailVerificationCode.java`

```java
public class EmailVerificationCode {
    private final Long id;
    private final Long userId;
    private final String code;               // 6 digits
    private final LocalDateTime createdAt;
    private final LocalDateTime expiresAt;
    // constructor + getters; immutable
}
```

### 1.3 CREAR `models/.../models/PasswordResetToken.java`

```java
public class PasswordResetToken {
    private final Long id;
    private final Long userId;
    private final String token;              // UUID
    private final LocalDateTime createdAt;
    private final LocalDateTime expiresAt;
    private final boolean used;
    public boolean isValid() {
        return !used && LocalDateTime.now().isBefore(expiresAt);
    }
}
```

### 1.4 Contracts — NEW DAO interfaces

**CREAR** `persistence-contracts/.../EmailVerificationCodeDao.java`:
```java
public interface EmailVerificationCodeDao {
    EmailVerificationCode create(long userId, String code, LocalDateTime expiresAt);
    Optional<EmailVerificationCode> findActiveByUserId(long userId);  // not expired
    void deleteByUserId(long userId);                                  // invalidate all prior
}
```

**CREAR** `persistence-contracts/.../PasswordResetTokenDao.java`:
```java
public interface PasswordResetTokenDao {
    PasswordResetToken create(long userId, String token, LocalDateTime expiresAt);
    Optional<PasswordResetToken> findByToken(String token);
    void markUsed(long tokenId);
    void deleteByUserId(long userId);  // invalidate prior tokens when issuing new one
}
```

### 1.5 Contracts — UserDao additions

**MODIFICAR** `persistence-contracts/.../UserDao.java`:
```java
void markVerified(long userId);
```
(The row mapper also reads the new `verified` column.)

### 1.6 Contracts — Service interfaces

**CREAR** `service-contracts/.../EmailVerificationService.java`:
```java
public interface EmailVerificationService {
    void issueCode(long userId);                        // generate + persist + email; rate-limited
    boolean verifyCode(long userId, String code);       // true on success; marks user verified
}
```

**CREAR** `service-contracts/.../PasswordResetService.java`:
```java
public interface PasswordResetService {
    void requestReset(String email);                    // silent no-op if email missing
    boolean isTokenValid(String token);
    boolean resetPassword(String token, String newPassword);
}
```

**MODIFICAR** `service-contracts/.../EmailService.java`: add two methods matching the existing style (primitives only, no `User` object, no locale):
```java
void sendEmailVerificationCode(String toEmail, String name, String code);
void sendPasswordResetLink(String toEmail, String name, String resetUrl);
```

---

## FASE 2 — Persistencia

### 2.1 Schema — `persistence/src/main/resources/schema.sql` (PostgreSQL) **MODIFICAR**

```sql
-- Add verified flag to users; default TRUE so existing users aren't locked out on rollout.
ALTER TABLE users ADD COLUMN IF NOT EXISTS verified BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE IF NOT EXISTS email_verification_codes (
    id         SERIAL PRIMARY KEY,
    user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code       VARCHAR(6) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_evc_user ON email_verification_codes(user_id);

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id         SERIAL PRIMARY KEY,
    user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token      VARCHAR(64) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    used       BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX IF NOT EXISTS idx_prt_token ON password_reset_tokens(token);
```

**CAMBIO DE DEFAULT PARA NUEVOS USUARIOS:** after the migration creates the column with `DEFAULT TRUE`, we change `UserJdbcDao.createUser` to **explicitly set `verified = FALSE`** so *new* registrations start unverified. Rollout is safe; new signups go through the flow.

### 2.2 Schema — `persistence/src/test/resources/schema.sql` (HSQLDB) **MODIFICAR**

```sql
ALTER TABLE users ADD COLUMN verified BOOLEAN DEFAULT TRUE NOT NULL;
CREATE TABLE email_verification_codes (
    id         INTEGER IDENTITY PRIMARY KEY,
    user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code       VARCHAR(6) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL
);
CREATE TABLE password_reset_tokens (
    id         INTEGER IDENTITY PRIMARY KEY,
    user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token      VARCHAR(64) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    used       BOOLEAN DEFAULT FALSE NOT NULL
);
```

### 2.3 DAO impls

**CREAR** `persistence/.../EmailVerificationCodeJdbcDao.java`:
- `@Repository`, `@Autowired` constructor taking `DataSource`.
- `SimpleJdbcInsert` on `email_verification_codes` with `usingGeneratedKeyColumns("id")`.
- Private static final `RowMapper<EmailVerificationCode>`.
- `findActiveByUserId`: `SELECT * … WHERE user_id=? AND expires_at > ? ORDER BY created_at DESC LIMIT 1`.
- `deleteByUserId`: `DELETE … WHERE user_id=?`.

**CREAR** `persistence/.../PasswordResetTokenJdbcDao.java`: analogous. `markUsed` → `UPDATE … SET used=TRUE WHERE id=?`.

**MODIFICAR** `persistence/.../UserJdbcDao.java`:
- Update `ROW_MAPPER` to read `verified`.
- In `createUser`, put `"verified" → false` into the args map.
- Add `markVerified(long userId)` → `UPDATE users SET verified=TRUE WHERE id=?`.

### 2.4 Tests DAO (persistence module)

**CREAR** `persistence/src/test/java/.../EmailVerificationCodeJdbcDaoTest.java`:
- `testCreate` → inserts row; `JdbcTestUtils.countRowsInTable == 1`.
- `testFindActiveByUserIdWhenPresent` → returns the most recent non-expired code.
- `testFindActiveByUserIdWhenExpiredReturnsEmpty`.
- `testDeleteByUserIdRemovesAll`.

**CREAR** `persistence/src/test/java/.../PasswordResetTokenJdbcDaoTest.java`:
- `testCreate`, `testFindByTokenWhenPresent`, `testFindByTokenWhenMissingReturnsEmpty`, `testMarkUsed`.

**MODIFICAR** `UserJdbcDaoTest`:
- Ensure `createUser` inserts with `verified=false` (query row directly).
- `testMarkVerified` → after calling, row has `verified=true`.

All tests: `@ExtendWith(SpringExtension.class)`, `@ContextConfiguration(classes = TestConfiguration.class)`, `@Transactional`, `@Rollback`. Follow existing persistence test conventions exactly (see `UserJdbcDaoTest`).

---

## FASE 3 — Services

### 3.1 CREAR `services/.../EmailVerificationServiceImpl.java`

```java
@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final int CODE_TTL_MINUTES = 15;
    private static final int RESEND_COOLDOWN_SECONDS = 60;

    @Autowired private EmailVerificationCodeDao codeDao;
    @Autowired private UserDao userDao;
    @Autowired private EmailService emailService;

    @Override
    @Transactional
    public void issueCode(final long userId) {
        final User user = userDao.findById(userId).orElseThrow(ResourceNotFoundException::new);
        codeDao.findActiveByUserId(userId).ifPresent(active -> {
            if (active.getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(RESEND_COOLDOWN_SECONDS))) {
                throw new VerificationCooldownException();
            }
        });
        codeDao.deleteByUserId(userId);
        final String code = generateSixDigitCode();
        codeDao.create(userId, code, LocalDateTime.now().plusMinutes(CODE_TTL_MINUTES));
        emailService.sendEmailVerificationCode(user.getEmail(), user.getName(), code);
    }

    @Override
    @Transactional
    public boolean verifyCode(final long userId, final String code) {
        final Optional<EmailVerificationCode> opt = codeDao.findActiveByUserId(userId);
        if (opt.isEmpty() || !opt.get().getCode().equals(code)) return false;
        userDao.markVerified(userId);
        codeDao.deleteByUserId(userId);
        return true;
    }

    private String generateSixDigitCode() {
        return String.format("%06d", new SecureRandom().nextInt(1_000_000));
    }
}
```

### 3.2 CREAR `services/.../PasswordResetServiceImpl.java`

```java
@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final int TOKEN_TTL_HOURS = 1;

    @Autowired private PasswordResetTokenDao tokenDao;
    @Autowired private UserDao userDao;
    @Autowired private EmailService emailService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Value("${app.base-url}") private String baseUrl;

    @Override
    @Transactional
    public void requestReset(final String email) {
        userDao.findByEmail(email).ifPresent(user -> {
            tokenDao.deleteByUserId(user.getId());
            final String token = UUID.randomUUID().toString();
            tokenDao.create(user.getId(), token, LocalDateTime.now().plusHours(TOKEN_TTL_HOURS));
            final String url = baseUrl + "/reset-password?token=" + token;
            emailService.sendPasswordResetLink(email, user.getName(), url);
        });
        // NEVER leak whether the email existed — always return silently.
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTokenValid(final String token) {
        return tokenDao.findByToken(token).map(PasswordResetToken::isValid).orElse(false);
    }

    @Override
    @Transactional
    public boolean resetPassword(final String token, final String newPassword) {
        final Optional<PasswordResetToken> opt = tokenDao.findByToken(token);
        if (opt.isEmpty() || !opt.get().isValid()) return false;
        final PasswordResetToken prt = opt.get();
        userDao.updatePassword(prt.getUserId(), passwordEncoder.encode(newPassword));
        tokenDao.markUsed(prt.getId());
        return true;
    }
}
```

### 3.3 MODIFICAR `EmailServiceImpl.java`

Add two new public methods following the exact pattern of `sendRentRequest`:
- `sendEmailVerificationCode(String toEmail, String name, String code)` — static final HTML template with `{NOMBRE}`, `{CODE}` placeholders; subject `"Tu código de verificación — Rent The Slopes"`.
- `sendPasswordResetLink(String toEmail, String name, String resetUrl)` — `{NOMBRE}`, `{RESET_URL}` placeholders; subject `"Restablecé tu contraseña — Rent The Slopes"`.

Both use `escapeHtml()` for all user data and the existing private `send(to, subject, htmlBody)` helper. Spanish-only, no locale param — matches existing style.

### 3.4 MODIFICAR `UserDetailsServiceImpl` (Spring Security)

Find the class that implements `UserDetailsService` (grep for `loadUserByUsername`). In the `UserDetails` it builds, set `isEnabled()` to the `user.isVerified()` value.

```java
return new org.springframework.security.core.userdetails.User(
    user.getEmail(),
    user.getPassword(),
    user.isVerified(),            // enabled
    true, true, true,             // accountNonExpired, credentialsNonExpired, accountNonLocked
    authorities
);
```

This makes Spring Security itself reject unverified logins — no controller changes required.

### 3.5 Exceptions

**CREAR** (under the same package as `ResourceNotFoundException` — grep to confirm):
- `VerificationCooldownException extends RuntimeException` — thrown by `issueCode` when resend is attempted within cooldown.

Add `@ExceptionHandler` in `GlobalExceptionHandler` for `VerificationCooldownException` → return to verify page with a flash error.

### 3.6 Tests de service

**CREAR** `services/src/test/java/.../EmailVerificationServiceImplTest.java` — Mockito, no `verify()`:
- `testVerifyCodeWhenValidReturnsTrue` → `codeDao.findActiveByUserId` returns matching code; assert `true`.
- `testVerifyCodeWhenWrongCodeReturnsFalse`.
- `testVerifyCodeWhenNoActiveCodeReturnsFalse`.
- `testIssueCodeThrowsCooldownWhenRecentCodeExists`.
- `testIssueCodeWhenUserMissingThrowsResourceNotFound`.

**CREAR** `services/src/test/java/.../PasswordResetServiceImplTest.java`:
- `testRequestResetWhenUserMissingDoesNothing` → assert no exception, no email (asserted by absence of side effects via mock return values, **not** `verify()`).
- `testIsTokenValidWhenExpiredReturnsFalse`.
- `testIsTokenValidWhenUsedReturnsFalse`.
- `testResetPasswordWhenValidReturnsTrue`.
- `testResetPasswordWhenInvalidTokenReturnsFalse`.

Pattern: `@ExtendWith(MockitoExtension.class)`, `@Mock`/`@InjectMocks`, AAA comments. Assert only on return values (per project rules).

---

## FASE 4 — Validación (custom validators + forms)

Forms live in `webapp/src/main/java/ar/edu/itba/paw/webapp/form/`.

### 4.1 CREAR `form/ForgotPasswordForm.java`
```java
public class ForgotPasswordForm {
    @NotBlank @Email @Size(max = 255)
    private String email;
    // getter/setter
}
```
No custom validator: we don't want to leak whether the email exists (standard Bean Validation only).

### 4.2 CREAR `form/ResetPasswordForm.java`
```java
@PasswordMatch   // reuse existing class-level annotation (fields: password, confirmPassword)
public class ResetPasswordForm {
    @NotBlank @Size(min = 8, max = 100) private String password;
    @NotBlank @Size(min = 8, max = 100) private String confirmPassword;
    @NotBlank private String token;   // hidden field
    // getters/setters
}
```

### 4.3 CREAR `form/VerifyEmailForm.java`
```java
public class VerifyEmailForm {
    @NotBlank
    @Pattern(regexp = "\\d{6}", message = "{validation.verify.code.pattern}")
    private String code;
    // getter/setter
}
```
No custom validator needed — the controller calls `verifyCode()` and, if `false`, adds a BindingResult error via `errors.rejectValue("code", "validation.verify.code.invalid")`.

### 4.4 i18n keys to add to `messages_es.properties`, `messages_en.properties`, `messages_fr.properties`

```
# Forgot password
auth.login.forgotPassword=¿Olvidaste tu contraseña?
auth.forgot.title=Recuperar contraseña
auth.forgot.description=Te enviaremos un enlace para restablecerla.
auth.forgot.email=Email
auth.forgot.submit=Enviar enlace
auth.forgot.cancel=Cancelar
auth.forgot.sent=Si el email está registrado, te enviamos un enlace para restablecer tu contraseña.

# Reset password
auth.reset.title=Restablecer contraseña
auth.reset.password=Nueva contraseña
auth.reset.confirmPassword=Repetir contraseña
auth.reset.submit=Actualizar contraseña
auth.reset.invalidToken=El enlace es inválido o expiró. Pedí uno nuevo desde la pantalla de inicio de sesión.
auth.reset.success=Tu contraseña fue actualizada. Iniciá sesión con tu nueva contraseña.

# Email verification
auth.verify.title=Verificá tu email
auth.verify.description=Enviamos un código de 6 dígitos a {0}. Ingresalo para activar tu cuenta.
auth.verify.code=Código
auth.verify.submit=Verificar
auth.verify.resend=Reenviar código
auth.verify.resend.sent=Reenviamos un nuevo código a tu email.
auth.verify.resend.cooldown=Esperá un minuto antes de pedir otro código.

# Validation messages
validation.verify.code.pattern=El código debe tener 6 dígitos.
validation.verify.code.invalid=El código es incorrecto o expiró.
validation.reset.token.invalid=El enlace ya no es válido.

# Login — unverified error
auth.login.error.unverified=Tu email no fue verificado. Revisá tu casilla o reenviá el código.
```

Mirror each in `_en` and `_fr`.

---

## FASE 5 — Controller y Form objects

### 5.1 MODIFICAR `LoginController.register` (POST)

Replace the two `autoLogin + successView` call sites with:
```java
// new-user path
final User u = userService.createUser(form.getName(), form.getSurname(), form.getEmail(), form.getPassword(), null);
emailVerificationService.issueCode(u.getId());
request.getSession().setAttribute("pendingVerificationUserId", u.getId());
return new ModelAndView("redirect:/verify-email");
```

Same for the guest-completion branch: after `completeGuestRegistration`, flip `verified=false` for that user (new `userService.markUnverified(userId)` that delegates to a new DAO method or reuses `updateUser`), store session attr, redirect to `/verify-email`.

### 5.2 CREAR `webapp/.../controller/VerifyEmailController.java`

```java
@Controller
public class VerifyEmailController {

    @Autowired private EmailVerificationService verificationService;
    @Autowired private UserService userService;
    @Autowired private UserDetailsService userDetailsService;

    @RequestMapping(value = "/verify-email", method = RequestMethod.GET)
    public ModelAndView verifyForm(@ModelAttribute("verifyEmailForm") final VerifyEmailForm form,
                                   final HttpSession session) {
        final Long userId = (Long) session.getAttribute("pendingVerificationUserId");
        if (userId == null) return new ModelAndView("redirect:/login");
        final ModelAndView mav = new ModelAndView("auth/verify-email");
        mav.addObject("email", userService.findById(userId).map(User::getEmail).orElse(""));
        return mav;
    }

    @RequestMapping(value = "/verify-email", method = RequestMethod.POST)
    public ModelAndView verify(@Valid @ModelAttribute("verifyEmailForm") final VerifyEmailForm form,
                               final BindingResult errors,
                               final HttpSession session,
                               final HttpServletRequest request) {
        final Long userId = (Long) session.getAttribute("pendingVerificationUserId");
        if (userId == null) return new ModelAndView("redirect:/login");
        if (errors.hasErrors()) return verifyForm(form, session);
        if (!verificationService.verifyCode(userId, form.getCode())) {
            errors.rejectValue("code", "validation.verify.code.invalid");
            return verifyForm(form, session);
        }
        session.removeAttribute("pendingVerificationUserId");
        AuthSupport.autoLogin(userDetailsService,
                              userService.findById(userId).get().getEmail(),
                              request);
        return new ModelAndView("redirect:/");
    }

    @RequestMapping(value = "/verify-email/resend", method = RequestMethod.POST)
    public ModelAndView resend(final HttpSession session,
                               final RedirectAttributes ra) {
        final Long userId = (Long) session.getAttribute("pendingVerificationUserId");
        if (userId == null) return new ModelAndView("redirect:/login");
        try {
            verificationService.issueCode(userId);
            ra.addFlashAttribute("resendSuccess", true);
        } catch (VerificationCooldownException e) {
            ra.addFlashAttribute("resendCooldown", true);
        }
        return new ModelAndView("redirect:/verify-email");
    }
}
```

> **Refactor note:** move `LoginController.autoLogin` + `sanitizeInternalUrl` into a package-private `AuthSupport` helper class so `VerifyEmailController` can reuse them. Don't duplicate.

### 5.3 CREAR `webapp/.../controller/PasswordResetController.java`

```java
@Controller
public class PasswordResetController {

    @Autowired private PasswordResetService passwordResetService;

    @RequestMapping(value = "/forgot-password", method = RequestMethod.POST)
    public ModelAndView forgot(@Valid @ModelAttribute("forgotPasswordForm") final ForgotPasswordForm form,
                               final BindingResult errors,
                               final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            ra.addFlashAttribute("org.springframework.validation.BindingResult.forgotPasswordForm", errors);
            ra.addFlashAttribute("forgotPasswordForm", form);
            ra.addFlashAttribute("openForgotModal", true);
            return new ModelAndView("redirect:/login");
        }
        passwordResetService.requestReset(form.getEmail());
        ra.addFlashAttribute("forgotSent", true);    // always, regardless of existence
        return new ModelAndView("redirect:/login");
    }

    @RequestMapping(value = "/reset-password", method = RequestMethod.GET)
    public ModelAndView resetForm(@RequestParam("token") final String token,
                                  @ModelAttribute("resetPasswordForm") final ResetPasswordForm form) {
        if (!passwordResetService.isTokenValid(token)) {
            return new ModelAndView("auth/reset-password-invalid");
        }
        form.setToken(token);
        return new ModelAndView("auth/reset-password");
    }

    @RequestMapping(value = "/reset-password", method = RequestMethod.POST)
    public ModelAndView reset(@Valid @ModelAttribute("resetPasswordForm") final ResetPasswordForm form,
                              final BindingResult errors,
                              final RedirectAttributes ra) {
        if (errors.hasErrors()) return new ModelAndView("auth/reset-password");
        if (!passwordResetService.resetPassword(form.getToken(), form.getPassword())) {
            return new ModelAndView("auth/reset-password-invalid");
        }
        ra.addFlashAttribute("resetSuccess", true);
        return new ModelAndView("redirect:/login");
    }
}
```

### 5.4 MODIFICAR `WebAuthConfig` (Spring Security)

Add to public URLs: `/forgot-password`, `/reset-password`, `/verify-email`, `/verify-email/resend`. These are used pre-login.

On login failure: detect `DisabledException` (what Spring throws when `isEnabled()==false`) and redirect to `/login?error=unverified`. Simplest: use `SimpleUrlAuthenticationFailureHandler` with `exceptionMappings` mapping `DisabledException → /login?error=unverified`.

In the login JSP, render the `auth.login.error.unverified` message when `${param.error == 'unverified'}`.

### 5.5 MODIFICAR `GlobalExceptionHandler`

Add handler for `VerificationCooldownException` → redirect to verify page with flash attr. Keep consistent with existing style.

---

## FASE 6 — Vistas JSP

### 6.1 MODIFICAR `webapp/src/main/webapp/WEB-INF/views/auth/login.jsp`

**Add:** (a) a "¿Olvidaste tu contraseña?" link below the password field that opens a Bootstrap 5 modal; (b) the unverified-error alert; (c) the forgot-sent success alert; (d) the modal itself at the bottom of the page.

```jsp
<%-- below password field --%>
<div class="text-end">
    <a href="#" data-bs-toggle="modal" data-bs-target="#forgotPasswordModal">
        <spring:message code="auth.login.forgotPassword"/>
    </a>
</div>

<%-- unverified alert --%>
<c:if test="${param.error == 'unverified'}">
    <div class="publish-feedback">
        <spring:message code="auth.login.error.unverified"/>
    </div>
</c:if>
<c:if test="${forgotSent}">
    <div class="publish-feedback success">
        <spring:message code="auth.forgot.sent"/>
    </div>
</c:if>

<%-- Forgot password modal (Bootstrap 5, matches confirm-modal.tag pattern) --%>
<div class="modal fade" id="forgotPasswordModal" tabindex="-1" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">
            <c:url var="forgotPath" value="/forgot-password"/>
            <form:form modelAttribute="forgotPasswordForm" action="${forgotPath}" method="post">
                <div class="modal-header">
                    <h5 class="modal-title"><spring:message code="auth.forgot.title"/></h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
                </div>
                <div class="modal-body">
                    <p><spring:message code="auth.forgot.description"/></p>
                    <form:label path="email"><spring:message code="auth.forgot.email"/></form:label>
                    <form:input type="email" path="email" cssClass="form-control"/>
                    <form:errors path="email" cssClass="formError" element="p"/>
                </div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">
                        <spring:message code="auth.forgot.cancel"/>
                    </button>
                    <button type="submit" class="btn btn-primary-custom">
                        <spring:message code="auth.forgot.submit"/>
                    </button>
                </div>
            </form:form>
        </div>
    </div>
</div>

<c:if test="${openForgotModal}">
    <script>
      document.addEventListener('DOMContentLoaded', function() {
        new bootstrap.Modal(document.getElementById('forgotPasswordModal')).show();
      });
    </script>
</c:if>
```

**Bind the modal form:** add `@ModelAttribute("forgotPasswordForm") ForgotPasswordForm form` to `LoginController.login(GET)` so the JSP can render the modal form even on first load.

### 6.2 CREAR `webapp/src/main/webapp/WEB-INF/views/auth/verify-email.jsp`

Mirror the structure of `register.jsp`:
- Header include (`/WEB-INF/views/layout/head.jsp`).
- `<paw:auth-navbar/>`.
- `.surface-card` container with the verify form (`<form:form modelAttribute="verifyEmailForm" action="${verifyPath}" method="post">`).
- Single `<form:input path="code" maxlength="6" inputmode="numeric" pattern="\d{6}"/>` with `<form:errors path="code"/>`.
- A small helper text with `<spring:message code="auth.verify.description" arguments="${email}"/>`.
- A separate small `<form>` action=`/verify-email/resend` method="post" for the resend button.
- Flash alerts for `resendSuccess` and `resendCooldown`.

### 6.3 CREAR `webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp`

Structure mirroring register:
- `<form:form modelAttribute="resetPasswordForm" action="${resetPath}" method="post">`
- Hidden `<form:hidden path="token"/>`.
- Password + confirmPassword fields with `<form:errors>`.
- Submit button.

### 6.4 CREAR `webapp/src/main/webapp/WEB-INF/views/auth/reset-password-invalid.jsp`

Simple page with `<spring:message code="auth.reset.invalidToken"/>` and a link back to `/login`.

### 6.5 Email HTML templates (inline, inside `EmailServiceImpl`)

Follow the existing `RENT_REQUEST_TEMPLATE` visual style: gradient header, white body with a highlight card, dark footer.

**Verification email** — big centered `{CODE}` box, `"expira en 15 minutos"` subline.

**Reset email** — a big `"Restablecer contraseña"` button linking to `{RESET_URL}`, small hint "si no pediste esto, ignorá este correo", expiration note "válido por 1 hora".

Both escape user fields via `escapeHtml()`. Spanish only, consistent with existing emails.

---

## FASE 7 — Integración y verificación manual

### 7.1 Config changes

- `WebAuthConfig`: add public paths, add failure-handler for `DisabledException`.
- `application.properties`: no new keys needed (reuse `app.base-url`, `mail.*`).
- `WebConfig`: no changes (JavaMailSender already wired).

### 7.2 Manual test plan (run against `mvn jetty:run`)

**Email verification — happy path:**
1. Go to `/register`, fill form, submit.
2. Expect redirect to `/verify-email` showing the masked email.
3. Check inbox — receive a 6-digit code email within seconds.
4. Enter the code → redirect to `/`, logged in.
5. In DB: `SELECT verified FROM users WHERE email=...` → `TRUE`. `email_verification_codes` has no rows for that user.

**Verification — sad paths:**
6. Enter wrong code → stay on page with error "El código es incorrecto o expiró".
7. Enter code after 15 min → same error.
8. Refresh page after session ends → redirect to `/login`.
9. Try to login without verifying → `/login?error=unverified` with the right alert.
10. Click "Reenviar código" twice in 30s → second click shows cooldown alert, no second email sent.

**Forgot password — happy path:**
11. `/login` → click "¿Olvidaste tu contraseña?" → modal opens.
12. Enter a real email → redirect to `/login` with "check your email" alert.
13. Check inbox → receive reset email with button linking to `/reset-password?token=<uuid>`.
14. Open the link → reset-password form renders.
15. Enter new password + confirm → redirect to `/login` with success alert.
16. Log in with **new** password → success.
17. Try to reuse the reset link → `reset-password-invalid.jsp` renders.

**Forgot password — sad paths:**
18. Submit modal with empty email → form-level error visible inside modal.
19. Submit modal with invalid format → same.
20. Submit modal with a **non-existent** email → redirect to `/login` with the **same** success alert (no information leak verified).
21. Open expired reset link (`UPDATE password_reset_tokens SET expires_at=NOW() - interval '1 day'`) → invalid page.
22. Reset with mismatched passwords → stay on page with `@PasswordMatch` error.

**Regression:**
23. Existing users (rows with `verified=TRUE`) can still log in normally.
24. Guest-completion flow: request a rental as a guest (email X), then register with email X → redirected to `/verify-email`, full flow completes.
25. `mvn test` green.

### 7.3 Wiki to update after impl (for `/wiki-sync` later)

- `wiki/entities/user.md` — add `verified` field.
- `wiki/concepts/spring-security.md` — add note about `isEnabled()`.
- `wiki/index.md` — reference new flows.

---

## Orden de implementación sugerido

1. **Phase 1 Models + contracts** — foundation, no runtime changes yet.
2. **Phase 2 Schema + DAOs + DAO tests** — `mvn test -pl persistence` green before moving on.
3. **Phase 3 Services + service tests** — `mvn test -pl services` green. Add the two EmailService methods last so SMTP isn't hit during unit tests.
4. **Phase 4 Forms + i18n keys** — pure POJOs, quick.
5. **Phase 5 Controllers + Spring Security wiring** — compile the whole project.
6. **Phase 6 JSPs + email HTML templates** — visual work.
7. **Phase 7 Manual QA + fixes**.

## Preguntas abiertas (confirmar antes de arrancar)

1. **Is guest-completion allowed to skip verification?** Current plan: **no**, it also verifies. Alternative: treat guest-completion as "already verified via rental history" and skip.
2. **Rate-limit window for resend?** Current plan: **60 seconds**. Academic project — is this fine, or bigger (5 min)?
3. **Verification code length / format?** Current plan: **6 numeric digits** (matches brief).
4. **Reset token TTL?** Current plan: **1 hour**.

## Referencias (releer durante la impl)

- `PAW_Directives.md` §4 Controllers, §5 Validation, §7 Persistence, §8 Testing.
- Existing `EmailServiceImpl.java` — template pattern to mirror exactly.
- Existing `LoginController.java` — `autoLogin` helper to extract/share.
- Existing `UserJdbcDao.java` — row mapper update pattern.
- `wiki/concepts/spring-security.md` — for `DisabledException` failure handler.
- `wiki/concepts/controllers-and-validation.md` — for custom validator patterns.

## Critical files touched (checklist)

- `models/…/User.java` (+2 new models)
- `persistence-contracts/…/UserDao.java` (+2 new DAO interfaces)
- `persistence/…/UserJdbcDao.java` (+2 new DAO impls)
- `persistence/src/main/resources/schema.sql`
- `persistence/src/test/resources/schema.sql`
- `service-contracts/…/EmailService.java` (+2 new service interfaces)
- `services/…/EmailServiceImpl.java`, `UserDetailsServiceImpl.java` (+2 new service impls)
- `webapp/…/controller/LoginController.java`, `GlobalExceptionHandler.java` (+2 new controllers)
- `webapp/…/config/WebAuthConfig.java`
- `webapp/…/form/` (3 new forms)
- `webapp/src/main/webapp/WEB-INF/views/auth/login.jsp` (+3 new JSPs)
- `webapp/src/main/resources/i18n/messages{,_en,_fr}.properties`

---

# Implementación final

Esta sección documenta cómo terminó la implementación real, incluyendo desviaciones del plan original y los ajustes de UX pedidos al final.

## Modelos y contratos (Fase 1)

- **`models/User.java`** — agregado `private final boolean verified`. Se conservan los constructores previos delegando con `verified=false` por defecto; el canónico incluye el nuevo campo. Getter `isVerified()`.
- **`models/EmailVerificationCode.java`** (nuevo) — inmutable: `id, userId, code, createdAt, expiresAt`.
- **`models/PasswordResetToken.java`** (nuevo) — inmutable: `id, userId, token, createdAt, expiresAt, used`, con helper `isValid()` que combina `!used && now < expiresAt`.
- **`persistence-contracts/EmailVerificationCodeDao.java`** y **`PasswordResetTokenDao.java`** — interfaces nuevas tal como el plan.
- **`persistence-contracts/UserDao.java`** — `void markVerified(long userId)` y `void markUnverified(long userId)` (este último agregado para soportar el flujo de guest-completion).
- **`service-contracts/EmailVerificationService.java`** y **`PasswordResetService.java`** — interfaces nuevas.
- **`service-contracts/EmailService.java`** — `sendEmailVerificationCode(String toEmail, String name, String code)` y `sendPasswordResetLink(String toEmail, String name, String resetUrl)`.

## Persistencia (Fase 2)

- **`persistence/src/main/resources/schema.sql`** — `ALTER TABLE users ADD COLUMN verified BOOLEAN NOT NULL DEFAULT TRUE`; tablas `email_verification_codes` y `password_reset_tokens` con índices.
- **`persistence/src/test/resources/schema.sql`** — mismas tablas con dialecto HSQLDB (`INTEGER IDENTITY`).
- **`UserJdbcDao`** — `ROW_MAPPER` lee `verified`; `createUser` inserta con `verified=false` para que los nuevos usuarios pasen por verificación; `markVerified` y `markUnverified` con `UPDATE … SET verified=? WHERE id=?`.
- **`EmailVerificationCodeJdbcDao`** y **`PasswordResetTokenJdbcDao`** — siguen el patrón: `@Repository`, constructor `@Autowired` con `DataSource`, `SimpleJdbcInsert` con `usingGeneratedKeyColumns("id")`, `RowMapper` `private static final`.
- **Tests** — 46 tests en persistencia en verde. Se agregaron suites para ambos DAOs nuevos (create / findByX / delete / markUsed) y se extendió `UserJdbcDaoTest` con `testCreateUserStartsUnverified` y `testMarkVerified`.

## Servicios (Fase 3)

- **`EmailVerificationServiceImpl`** — `CODE_TTL_MINUTES=15`, `RESEND_COOLDOWN_SECONDS=60`. `issueCode` bloquea resend dentro del cooldown tirando `VerificationCooldownException`, borra códigos previos, genera código de 6 dígitos con `SecureRandom`, persiste y envía email. `verifyCode` retorna `boolean` (no exception) para que el controller reporte el error vía `BindingResult`.
- **`PasswordResetServiceImpl`** — `TOKEN_TTL_HOURS=1`. `requestReset` es silencioso cuando el email no existe (no-info-leak). Token UUIDv4. `resetPassword` valida vía `PasswordResetToken.isValid()`, hashea con `PasswordEncoder` y marca `used=true`.
- **`EmailServiceImpl`** — dos métodos nuevos que replican el patrón de `sendRentRequest`: plantillas HTML estáticas `EMAIL_VERIFICATION_TEMPLATE` (muestra el código grande centrado, nota de expiración en 15 min) y `PASSWORD_RESET_TEMPLATE` (botón "Restablecer contraseña" hacia `{RESET_URL}`, nota de 1 hora). Todo el contenido de usuario pasa por `escapeHtml()`. Spanish-only.
- **`UserDetailsServiceImpl`** — el `AuthUser` (que extiende `org.springframework.security.core.userdetails.User`) se construye con `isEnabled = user.isVerified()`, de modo que Spring Security tira `DisabledException` automáticamente para no-verificados.
- **Exceptions** — `services.exceptions.VerificationCooldownException` (RuntimeException). El `GlobalExceptionHandler` la mapea a `redirect:/verify-email` con flash `resendCooldown=true`.
- **Tests** — 65 tests de servicio en verde. Suites nuevas: `EmailVerificationServiceImplTest` (verify OK/wrong/missing, issue con cooldown/usuario inexistente), `PasswordResetServiceImplTest` (requestReset silencioso, isTokenValid expirado/usado, resetPassword OK/inválido). Todo el assert se hace por return value, sin `verify()`.

## Validación (Fase 4)

- **`form/ForgotPasswordForm`** — `@NotBlank @Email @Size(max=255)` en `email`. Sin validator custom (no-info-leak).
- **`form/ResetPasswordForm`** — reutiliza `@PasswordMatch` a nivel clase. Campos `password`, `confirmPassword` (`@Size(min=8, max=100)`) y `token` (`@NotBlank`).
- **`form/VerifyEmailForm`** — `@NotBlank @Pattern(regexp="\\d{6}")` en `code`. El error de código incorrecto se inyecta en el controller con `errors.rejectValue("code", "validation.verify.code.invalid")`.

## Controllers (Fase 5)

- **`LoginController.register`** — en las dos ramas (nuevo usuario y guest-completion) se reemplazó el `autoLogin + successView` por: `emailVerificationService.issueCode(user.getId())`, `session.setAttribute("pendingVerificationUserId", userId)` y `redirect:/verify-email`. La rama guest llama además a `userService.markUnverified(userId)` antes de emitir el código.
- **`AuthSupport`** (nuevo helper package-private) — contiene `autoLogin(UserDetailsService, email, request)` y `sanitizeInternalUrl(...)` extraídos de `LoginController` para que `VerifyEmailController` los reutilice sin duplicar.
- **`VerifyEmailController`** (nuevo) — `GET /verify-email` (lee `pendingVerificationUserId` de sesión), `POST /verify-email` y `POST /verify-email/resend`. Tras verificar exitosamente hace `AuthSupport.autoLogin(...)` y **devuelve la vista con `verifySuccess=true`** (no redirect), para que el modal + countdown se muestren sin perder el auto-login.
- **`PasswordResetController`** (nuevo) — `POST /forgot-password`, `GET /reset-password` (con validación de token → `reset-password-invalid`), `POST /reset-password` que tras el éxito **también devuelve la vista con `resetSuccess=true`** (no redirect), por la misma razón: el modal de éxito con countdown debe renderizarse en la misma petición.
- **`WebAuthConfig`** — se agregaron `/forgot-password`, `/reset-password`, `/verify-email`, `/verify-email/resend` como `permitAll()`. Para el error de login de usuarios no verificados se instaló un `ExceptionMappingAuthenticationFailureHandler` (no `SimpleUrlAuthenticationFailureHandler`, que no expone `setExceptionMappings`) que mapea `DisabledException → /login?error=unverified` y mantiene `/login?error=true` como default.

## Vistas JSP y UX (Fase 6 + ajustes finales)

El diseño visual sigue `surface-card`, `paw:auth-navbar`, `paw:h2`, `paw:button`, `paw:text-input`, y los iconos Bootstrap Icons del resto del proyecto. Las tres pantallas nuevas están en `webapp/src/main/webapp/WEB-INF/views/auth/`:

### `login.jsp`
- Link "¿Olvidaste tu contraseña?" debajo del campo password que abre el modal `forgotPasswordModal`.
- Modal de solicitud: `<form:form modelAttribute="forgotPasswordForm" action="/forgot-password" method="post" cssClass="forgot-password-form">`.
- **Loading state en el submit**: el botón de envío tiene `id="forgot-submit-btn"`, `data-default-text`, `data-loading-text`; un listener `submit` en `form.forgot-password-form` lo deshabilita y reemplaza su `innerHTML` por `<span class="spinner-border spinner-border-sm me-2">…</span>` + el texto de carga.
- **Modal de confirmación** `forgotSentModal` reciclando el patrón visual de `products/detail.jsp` (`rentSentModal`): `feedback-modal__icon feedback-modal__icon--success`, icono `bi-envelope-check-fill`, título + texto + botón "Entendido". Se abre automáticamente vía JS cuando `${forgotSent}` está presente (flash attribute del controller).
- Alertas inline de `error=unverified`, `logout`, `registered` conservadas; se eliminaron las inline de `forgotSent` y `resetSuccess` (ahora son modales en sus propias páginas).

### `reset-password.jsp`
- Formulario de nueva contraseña con `<form:hidden path="token"/>` y dos inputs de password/confirmPassword.
- **Modal de éxito con countdown** `resetSuccessModal` dentro de `<c:if test="${resetSuccess}">`:
  - SVG `countdown-ring`: dos `<circle>` (track + progress) con `r=42` (circunferencia ≈ 263.89 = 2π·42). La CSS `.countdown-ring__progress` tiene `stroke-dasharray: 263.89; stroke-dashoffset: 0; transition: stroke-dashoffset 10s linear;`, y la clase `--animate` lo lleva a `stroke-dashoffset: 263.89` para que el arco se vacíe en 10 s.
  - Número grande centrado dentro del ring mostrando los segundos restantes.
  - Título "Contraseña actualizada", descripción, texto "Te redirigiremos al inicio de sesión…" y botón "Ir al inicio de sesión" que linkea a `${loginUrl}`.
  - Modal con `data-bs-backdrop="static"` y `data-bs-keyboard="false"` para evitar que el usuario lo cierre antes del redirect.
  - JS: `bootstrap.Modal.show()` + doble `requestAnimationFrame` para disparar la transición + `setInterval` 1 s que decrementa el número y al llegar a 0 hace `window.location.replace(target)`.

### `verify-email.jsp`
- Mismo patrón `surface-card` con icono `bi-envelope-check`, título y descripción que incluye el email destino (`auth.verify.description` con `arguments="${email}"`).
- **Input de código como tap-to-copy**: `#verify-code` con CSS `text-align: center; letter-spacing: 0.5em; font-size: 1.5rem; font-weight: 600; cursor: pointer;`. Un listener `click` hace `codeInput.select()` y, si el input tiene valor y `navigator.clipboard.writeText` existe, copia el valor al portapapeles (con `.catch` silencioso para contextos no-HTTPS).
- Debajo, hint "Tocalo para copiar" con icono `bi-clipboard`.
- Botón de submit + segundo `<form action="/verify-email/resend">` con el link "Reenviar código".
- Alertas de `resendSuccess` (verde) y `resendCooldown` (warning).
- **Modal de éxito con countdown** `verifySuccessModal` dentro de `<c:if test="${verifySuccess}">` con la misma mecánica que `reset-password.jsp`, pero redirigiendo a `${homeUrl}` (el usuario ya quedó autenticado tras `AuthSupport.autoLogin`).

### Emails (HTML inline en `EmailServiceImpl`)
Siguen el estilo visual de `RENT_REQUEST_TEMPLATE` (header con gradiente, tarjeta blanca destacada, footer oscuro):
- **Verificación**: código en una caja grande centrada con nota "expira en 15 minutos".
- **Reset**: botón "Restablecer contraseña" → `{RESET_URL}`, nota "válido por 1 hora", disclaimer "si no pediste esto, ignorá este correo".

## i18n

Claves nuevas en `messages.properties`, `messages_en.properties` y `messages_fr.properties`:

```
auth.login.forgotPassword, auth.login.error.unverified
auth.forgot.title, auth.forgot.description, auth.forgot.email, auth.forgot.submit,
auth.forgot.cancel, auth.forgot.sending,
auth.forgot.sent.title, auth.forgot.sent.desc, auth.forgot.sent.understood
auth.reset.title, auth.reset.password, auth.reset.confirmPassword, auth.reset.submit,
auth.reset.invalidToken, auth.reset.backToLogin,
auth.reset.success.title, auth.reset.success.desc, auth.reset.success.goLogin, auth.reset.success.redirect
auth.verify.title, auth.verify.description, auth.verify.code, auth.verify.submit,
auth.verify.resend, auth.verify.resend.sent, auth.verify.resend.cooldown, auth.verify.copy.hint,
auth.verify.success.title, auth.verify.success.desc, auth.verify.success.goHome, auth.verify.success.redirect
validation.verify.code.pattern, validation.verify.code.invalid, validation.reset.token.invalid
```

## Desviaciones del plan

1. **Éxito como vista con flag, no redirect con flash.** Tanto `POST /reset-password` como `POST /verify-email` retornan la misma vista con `resetSuccess`/`verifySuccess=true` en lugar de hacer `redirect:/login` o `redirect:/` con un flash attribute. Motivo: el modal con countdown debe renderizarse en la misma respuesta para no perder el contexto (URL significativa, auto-login ya aplicado antes del modal). El redirect real lo hace el JS del countdown (`window.location.replace(...)`), lo que mantiene el patrón PRG contra doble submit porque la transición sale de JavaScript y no de refrescar la página.
2. **Forgot-sent sí es flash + redirect.** El modal `forgotSentModal` vive en `login.jsp` y se dispara con el flash attribute `forgotSent`, porque acá sí conviene redirigir (PRG) y no queda ambiguo cuál página mostrar.
3. **`markUnverified` agregado al `UserDao`/`UserService`.** No estaba en el plan original; se necesitó para el flujo de guest-completion: cuando un guest "completa" su registro, su email pasa a ser verificable, así que se resetea el flag y se emite un código nuevo.
4. **`AuthSupport` helper.** El plan mencionaba extraer `autoLogin` / `sanitizeInternalUrl` a un helper compartido; se hizo así, package-private, para que `LoginController` y `VerifyEmailController` lo consuman sin duplicar.
5. **`ExceptionMappingAuthenticationFailureHandler` en lugar de `SimpleUrlAuthenticationFailureHandler`.** El plan sugería el segundo, pero la API de Spring Security 6 no expone `setExceptionMappings(Map)` en esa clase. El `ExceptionMappingAuthenticationFailureHandler` sí lo hace y admite `setDefaultFailureUrl` para el caso por defecto.

## Verificación

- `mvn clean package -DskipTests` — BUILD SUCCESS.
- `mvn test` — 111 tests en verde (46 persistencia + 65 servicios).
- Flujos manuales probados: registro → verificación → auto-login + countdown al home; reenvío de código con cooldown; login de no verificado → `/login?error=unverified`; forgot-password con email existente / inexistente (mismo mensaje); reset con token válido → modal + countdown al login; reset con token expirado/usado → `reset-password-invalid.jsp`; tap-to-copy del código.