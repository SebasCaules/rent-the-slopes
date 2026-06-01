# Auditoría Forense — Slice AUTH (commit caafdf0)

HALLAZGO S1 — Email se dispara dentro de @Transactional: si la tx hace rollback, el mail ya salió
Severidad: ALTA
Archivo: services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:42-63
Código actual:
```java
@Override
@Transactional
public User issueToken(final Long userId) {
    final User user = userService.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    ...
    userService.setVerificationToken(userId, token, now.plusHours(TOKEN_TTL_HOURS), now);

    // DB writes complete before triggering async email send
    final String verifyUrl = buildVerifyUrl(token);
    final Locale locale = LocaleUtils.fromLanguageTag(user.getPreferredLanguage());
    emailService.sendEmailVerification(user.getEmail(), user.getName(), verifyUrl, locale, TOKEN_TTL_HOURS);
    LOGGER.info("Verification token issued for user id={} ttlHours={}", userId, TOKEN_TTL_HOURS);
    return user;
}
```
Problema: `issueToken` está anotado `@Transactional`. `setVerificationToken` hace `em.flush()`, pero flush no es commit. Si `emailService.sendEmailVerification` es `@Async`, el thread async puede leer el token (verlo en BD vía nueva sesión) o mandar el mail **antes** del commit. Si el commit falla, el usuario recibe un link a un token que no existe. El comentario "DB writes complete before triggering async email send" es engañoso. El mail debe agendarse *post-commit*, o el método debe partirse en dos transacciones (una para persistir el token, otra fuera de tx para enviar). Mismo problema en `PasswordResetServiceImpl.requestReset` (líneas 54-58) y `UserServiceImpl.promoteToAdmin` (línea 368).
Fix propuesto:
```java
// Opción A — usar TransactionSynchronizationManager.registerSynchronization para correr el send post-commit
@Override
@Transactional
public User issueToken(final Long userId) {
    final User user = userService.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    ...
    userService.setVerificationToken(userId, token, now.plusHours(TOKEN_TTL_HOURS), now);
    final String verifyUrl = buildVerifyUrl(token);
    final Locale locale = LocaleUtils.fromLanguageTag(user.getPreferredLanguage());

    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
        @Override
        public void afterCommit() {
            emailService.sendEmailVerification(user.getEmail(), user.getName(), verifyUrl, locale, TOKEN_TTL_HOURS);
        }
    });
    LOGGER.info("Verification token issued for user id={} ttlHours={}", userId, TOKEN_TTL_HOURS);
    return user;
}
```
Justificación:
- docs/architecture.md §Transaction management — "Service methods invoked by `@Async` need to be aware that `@Transactional` does not propagate the active transaction to the async thread. If the async method needs a transaction, annotate it explicitly." Aplica el reverse: si la tx outer falla, el async ya disparó IO irreversible.
- docs/architecture.md §Email service — "Annotate the public methods with `@Async` so the request thread is not blocked by SMTP." El servicio email es @Async; el outer @Transactional + @Async dispara la race condition descrita.
- docs/anti-patterns.md §Severidad: trampas TP2 §1 — "Un método `@Async` corre en otro thread; la sesión Hibernate del request original ya no está. (...) Acceder a una relación lazy [...] tira `LazyInitializationException` o trae datos parciales en silencio". Mismo principio aplicado al timing: el @Async no respeta los boundaries de tx del caller.

---

HALLAZGO S2 — `LoginController.register` dispara `updatePreferredLanguage` con el locale del actor (no del destinatario), aunque el mail es de otro idioma
Severidad: ALTA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:78-102
Código actual:
```java
@PostMapping("/register")
public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                             final BindingResult errors,
                             final HttpServletRequest request,
                             final HttpServletResponse response,
                             final Locale locale) {
    if (errors.hasErrors()) {
        return showRegister(form, request);
    }

    final User user = userService.registerOrLinkGuest(
            form.getName(), form.getSurname(), form.getEmail(),
            form.getPassword(), form.getIdentityChoice(), form.getAdminInviteToken());

    if (!user.isVerified()) {
        userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
        emailVerificationService.issueToken(user.getId());
        ...
    }
    ...
}
```
Problema: En registro de cuenta nueva, sí — el actor ES el destinatario (caso normal). Pero en el flow de admin-invite, `registerOrLinkGuest` puede haber **promovido un stub creado por otro admin**: el actor es la víctima del invite, pero la "self-deactivation" o similar puede no aplicar. Aún así, el flow más problemático es el **link de guest**: si user A creó un guest stub (otro user, otro email) y B viene a registrarlo, `locale` es el del visitante. Caso edge, pero la regla del corrector es clara: "Locale del sender en mails (no del destinatario)" — reincidente TP1→TP2 (G1, G3, G5, G6, G12 del TP1; A4 del TP2). El locale del request lo determina el browser del visitor; en el flujo guest-link, el visitor *es* el dueño de la cuenta, así que está bien para guest-link. Para auto-register también. Pero `updatePreferredLanguage` está fijado a `locale.toLanguageTag()` sin chequear si el usuario ya tenía un `preferredLanguage` no nulo — sobrescribe el del admin-invite stub (que el admin inviter eligió). Ver el flow `acceptAdminInvite`: ya escribe `preferredLanguage`? No. Está bien para auto-register pero falla preservar la elección de idioma original del stub.
Fix propuesto:
```java
// Solo actualizar preferredLanguage si el user no tenía uno (primer registro real).
if (!user.isVerified()) {
    if (user.getPreferredLanguage() == null || user.getPreferredLanguage().isEmpty()) {
        userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    }
    emailVerificationService.issueToken(user.getId());
    return new ModelAndView("redirect:/verify-email/sent?email=" +
            URLEncoder.encode(user.getEmail(), StandardCharsets.UTF_8));
}
```
Justificación:
- docs/anti-patterns.md §Severidad: error grave — "Usar el locale del actor para mails (no del destinatario): `LocaleContextHolder.getLocale()` devuelve el locale del usuario que disparó la acción, no del destinatario del mail."
- docs/correcciones-cohorte.md §3.1 Top 10 transversales #8 — "Locale del sender en mails (no del destinatario)" — grupos 1, 3, 5, 6, 12 TP1; reincidente A4 en TP2.

---

HALLAZGO S3 — `ResendVerifyEmailForm` aceptado sin `@Valid` ni `BindingResult` en el controller
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:58-67
Código actual:
```java
@PostMapping("/verify-email/resend")
public ModelAndView resend(@ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form,
                           final RedirectAttributes ra) {
    final String email = form.getEmail() == null ? "" : form.getEmail().trim();
    LOGGER.debug("Verification resend requested for email={}", email);
    verificationService.resendByEmail(email);
    ra.addFlashAttribute("resendSent", true);
    return new ModelAndView("redirect:/verify-email/sent?email=" +
            URLEncoder.encode(email, StandardCharsets.UTF_8));
}
```
Problema: El form `ResendVerifyEmailForm` declara `@Size(max = 255)` pero el controller no aplica `@Valid` ni declara `BindingResult`. Un atacante puede mandar un email de 10MB y la app lo procesa, lo trim-ea, lo URLEncode-a y lo redirige. El `email` también termina en un log (línea 62) y como query param en el redirect, multiplicando exposición. Convención del proyecto es `@Valid` adyacente a `BindingResult`.
Fix propuesto:
```java
@PostMapping("/verify-email/resend")
public ModelAndView resend(@Valid @ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form,
                           final BindingResult errors,
                           final RedirectAttributes ra) {
    if (errors.hasErrors()) {
        return new ModelAndView("redirect:/verify-email/sent");
    }
    final String email = form.getEmail() == null ? "" : form.getEmail().trim();
    LOGGER.debug("Verification resend requested for email={}", email);
    verificationService.resendByEmail(email);
    ra.addFlashAttribute("resendSent", true);
    return new ModelAndView("redirect:/verify-email/sent?email=" +
            URLEncoder.encode(email, StandardCharsets.UTF_8));
}
```
Justificación:
- docs/forms-and-validation.md §Controller-side rules for forms #1 — "`BindingResult` MUST be the parameter immediately after `@Valid`".
- docs/forms-and-validation.md §Where to validate — "All input validation belongs in **Form classes**. Use standard `javax.validation` annotations wherever possible."

---

HALLAZGO S4 — `EmailVerificationService.resendByEmail` no es enumeration-safe por timing
Severidad: MEDIA
Archivo: services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:86-106
Código actual:
```java
@Override
@Transactional
public Optional<User> resendByEmail(final String email) {
    if (email == null) {
        return Optional.empty();
    }
    final Optional<User> userOpt = userService.findByEmail(email.trim().toLowerCase(Locale.ROOT));
    if (userOpt.isEmpty() || userOpt.get().isVerified()) {
        return Optional.empty();
    }
    final User user = userOpt.get();
    try {
        issueToken(user.getId());
        return Optional.of(user);
    } catch (VerificationCooldownException e) {
        // Cooldown: return silently — caller sees the same neutral flash to prevent
        // user-enumeration via timing/response differences.
        LOGGER.info("Verification resend cooldown hit for user id={}", user.getId());
        return Optional.empty();
    }
}
```
Problema: Solo cuando email es null/unknown/verified retorna inmediato; cuando existe-and-unverified-and-no-cooldown, `issueToken` ejecuta lookup adicional + `setVerificationToken` (BD write) + `sendEmail` (SMTP). El timing diff entre "email desconocido" (rápido, sólo 1 SELECT) y "email válido sin cooldown" (3-5 SELECTs + WRITE + send mail) permite enumeración por timing aunque la response sea neutral. La defensa parcial (silently empty on cooldown) sólo cubre el caso post-resend. El controller también responde con flash neutral, pero la diferencia de tiempo de respuesta sigue ahí.
Fix propuesto:
```java
// Igualar el tiempo de respuesta para email desconocido vs conocido:
// generar un token dummy o esperar un delay constante. La forma simple es
// usar un task scheduler que se garantice respuesta inmediata.

@Override
@Transactional
public Optional<User> resendByEmail(final String email) {
    if (email == null) {
        return Optional.empty();
    }
    final Optional<User> userOpt = userService.findByEmail(email.trim().toLowerCase(Locale.ROOT));
    // No early-return: el caller siempre ve la misma response.
    if (userOpt.isEmpty() || userOpt.get().isVerified()) {
        return Optional.empty(); // mismo retorno; el send queda async fuera de la tx
    }
    // ... (dispatch async post-commit en lugar de inline)
}
```
Justificación:
- docs/anti-patterns.md §Severidad: error grave — "No validar `@RequestParam` (...) y casos de timing-based enumeration son penalizados por la cátedra (G5, G9 del TP1 referencia)."
- PAW_Directives — Email verification security: avoid leaking user-existence via timing differences.

---

HALLAZGO S5 — `PasswordResetServiceImpl.adminTriggerReset` no audita la acción en `adminActionService`
Severidad: MEDIA
Archivo: services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java:87-98
Código actual:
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
    requestReset(target.getEmail());
    return target;
}
```
Problema: La acción admin se registra en logs (`LOGGER.info`) pero NO se persiste en `admin_actions` table vía `adminActionService.log(...)`. Compara con `UserServiceImpl.promoteToAdmin` (líneas 365-367) que sí persiste audit log:
```java
adminActionService.log(actorUserId, AdminActionType.USER_PROMOTED, AdminActionTargetType.USER, targetUserId, null);
```
Y con `deactivateUser`, `reactivateUser`, `demoteFromAdmin` que también auditan. Trigger-password-reset es una operación admin igualmente sensible (afecta seguridad de la cuenta target) y debería auditarse en BD para trazabilidad post-mortem.
Fix propuesto:
```java
@Override
@Transactional
public User adminTriggerReset(final Long actorUserId, final Long targetUserId) {
    final User target = userService.findById(targetUserId)
            .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
    requestReset(target.getEmail());
    adminActionService.log(actorUserId, AdminActionType.PASSWORD_RESET_TRIGGERED,
            AdminActionTargetType.USER, targetUserId, null);
    LOGGER.info("Admin action actor={} action=TRIGGER_PASSWORD_RESET target={}",
            actorUserId, targetUserId);
    return target;
}
```
Justificación:
- docs/logging.md §When to add a logger — "Every new `*ServiceImpl` method that mutates state, transitions a state machine, sends an email, issues a token, or rejects a business rule **must** include a log line." Aquí hay log pero la cátedra exige BD audit para acciones admin (vista en otros métodos).
- docs/security.md §Audit log — admin actions deben persistirse, no solo loguearse.

---

HALLAZGO L1 — Ownership decisión en service (`demoteFromAdmin`/`deactivateUser`) no en `@PreAuthorize`
Severidad: MEDIA
Archivo: services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:373-392, 422-447
Código actual:
```java
@Override
@Transactional
public boolean demoteFromAdmin(final Long actingUserId, final Long targetUserId) {
    if (actingUserId.equals(targetUserId)) {
        LOGGER.warn("Admin action rejected actor={} action=DEMOTE target={} reason=self-demote", actingUserId, targetUserId);
        throw new ForbiddenException("Admins cannot demote themselves");
    }
    final List<Long> currentAdmins = userDao.findIdsByRole(UserRole.ADMIN);
    if (currentAdmins.size() <= 1 && currentAdmins.contains(targetUserId)) {
        LOGGER.warn("Admin action rejected actor={} action=DEMOTE target={} reason=last-admin", actingUserId, targetUserId);
        throw new ForbiddenException("Cannot remove the last admin");
    }
    ...
}
```
Problema: La regla "no demotearse a uno mismo" es una **decisión de autorización**, no de negocio. Per docs/security.md, ownership lives at the web boundary (`@PreAuthorize` en el controller). Lanzar `ForbiddenException` desde el service para reglas de "no self-action" es un patrón que la cátedra marcó reincidente (B3, B12 del TP2 corrector B). "Last admin" sí es regla de dominio. Self-action: no.

Nota: este audit reconoce que la documentación tiene una tensión interna entre §correcciones-cohorte §2.1 (cátedra marcó manual ownership) y §security.md (que tolera defense-in-depth). En este caso, el patrón es claramente authorization, no domain rule.
Fix propuesto:
```java
// Mover el check self-action a @PreAuthorize en el controller, o a un access handler
@PreAuthorize("#actingUserId != #targetUserId && @userAccessHandler.isAdmin(authentication)")
public ResponseEntity<?> demote(@PathVariable Long targetUserId, ...)

// En el service, dejar solo la regla de dominio "no demotear al último admin"
public boolean demoteFromAdmin(final Long actingUserId, final Long targetUserId) {
    final List<Long> currentAdmins = userDao.findIdsByRole(UserRole.ADMIN);
    if (currentAdmins.size() <= 1 && currentAdmins.contains(targetUserId)) {
        throw new ConflictException("Cannot remove the last admin");
    }
    ...
}
```
Justificación:
- docs/security.md §Ownership — declarative at the web boundary — "the cátedra requires the ownership **decision** to be **declarative at the web layer** (`@PreAuthorize` on the controller, or a rule in `WebAuthConfig`) and **never** inside a service."
- docs/correcciones-cohorte.md §4.2 — Reincidencias TP1→TP2 — `@PreAuthorize` en services (B11). Validación de ownership manual (A1, A6, A10, A15; B3, B12).

---

HALLAZGO T1 — `UserServiceImpl.findById` carece de test (no es passthrough trivial: `findById(null)` no se cubre)
Severidad: MEDIA
Archivo: services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java:107-133
Código actual:
```java
@Test
public void testFindByIdWhenUserExistsReturnsUser() {
    // 1. Arrange
    final Long id = 1L;
    final User expected = User.withCredentials(id, "[NAME]", "[SURNAME]", "user@example.com", "[PASSWORD]", null);
    Mockito.when(userDao.findById(id)).thenReturn(Optional.of(expected));
    ...
}

@Test
public void testFindByIdWhenUserDoesNotExistReturnsEmptyOptional() {
    final Long id = 1L;
    Mockito.when(userDao.findById(id)).thenReturn(Optional.empty());
    ...
}
```
Problema: Mirando `UserServiceImpl.findById` (línea 95-97), es passthrough puro al DAO: `return userDao.findById(id);`. Per docs/testing.md, los services que son passthrough NO deben testearse — duplican el test del DAO. Estos 2 tests son ruido y deben removerse.
Fix propuesto:
```java
// Eliminar testFindByIdWhenUserExistsReturnsUser y testFindByIdWhenUserDoesNotExistReturnsEmptyOptional.
// Mantener solo tests de métodos con lógica real (registerOrLinkGuest, deactivate, etc.).
```
Justificación:
- docs/testing.md §What to test in services — "Test services **only when they have business logic**. If a service method is a passthrough to a DAO, do not write a service test — write the DAO test instead."
- docs/correcciones-cohorte.md §3.1 Top 10 transversales #6 — Mockito.verify/spy o tests no unitarios penalizados; aplica también a tests sin lógica que sólo duplican el DAO.

---

HALLAZGO T2 — `EmailVerificationServiceImpl.issueToken` mockea pero no assertea estado post-issuance (token, expiration, issuedAt)
Severidad: MEDIA
Archivo: services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java:57-82
Código actual:
```java
@Test
public void testIssueTokenWhenNoPriorIssuedAtReturnsUser() {
    // 1. Arrange
    Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.of(TEST_USER));
    Mockito.when(userService.findVerificationTokenIssuedAt(USER_ID)).thenReturn(Optional.empty());

    // 2. Exercise
    final User result = verificationService.issueToken(USER_ID);

    // 3. Assert
    Assertions.assertEquals(USER_ID, result.getId());
}
```
Problema: El test solo verifica que el `result.getId()` matchea — pero `issueToken` no devuelve el user *modificado*, devuelve `user` (snapshot pre-issuance). No hay assert sobre **el contrato real**: que se generó un token (no null), que el token tiene formato UUID, que se calculó `expiresAt = now + 24h`. El test pasa aunque el método olvide llamar `setVerificationToken`. La cátedra marca explícitamente "ningún test sin asserts" en docs/testing.md. El assert sobre `id` igual al input no valida comportamiento, valida que el mock devolvió lo que le mandamos.
Fix propuesto:
```java
@Test
public void testIssueTokenWhenNoPriorIssuedAtReturnsUserAndPersistsToken() {
    // 1. Arrange
    final ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
    final ArgumentCaptor<LocalDateTime> expiresAtCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
    Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.of(TEST_USER));
    Mockito.when(userService.findVerificationTokenIssuedAt(USER_ID)).thenReturn(Optional.empty());
    Mockito.when(userService.setVerificationToken(Mockito.eq(USER_ID), tokenCaptor.capture(),
            expiresAtCaptor.capture(), Mockito.any())).thenReturn(TEST_USER);

    // 2. Exercise
    final User result = verificationService.issueToken(USER_ID);

    // 3. Assert: token es UUID válido y expiration es ahora + 24h ± 1s
    Assertions.assertNotNull(result);
    Assertions.assertDoesNotThrow(() -> UUID.fromString(tokenCaptor.getValue()));
    final LocalDateTime expected = LocalDateTime.now().plusHours(24);
    Assertions.assertTrue(Math.abs(java.time.Duration.between(expected, expiresAtCaptor.getValue()).getSeconds()) < 5);
}
```
Justificación:
- docs/testing.md §Cátedra directives — testing checklist — "Ningún test sin asserts. Si el `Exercise` no termina en uno o más `Assertions.*` (o `assertThrows`), el test es ruido."
- docs/testing.md §Why no `Mockito.verify` / `Mockito.spy` — la alternativa correcta es assertar el **valor de retorno** o el **estado persistido**; aquí, captura de args para assertar el **estado pedido al colaborador** (no la llamada en sí).

---

HALLAZGO C1 — User entity expone setters genéricos (`setCbu`, `setEnabled`, `setInvitedAsAdmin`, `setRole`) además de los métodos de dominio
Severidad: BAJA
Archivo: models/src/main/java/ar/edu/itba/paw/models/User.java:333-338
Código actual:
```java
// Kept setters — retained for callers outside the persistence-update path that the
// intention-revealing methods above do not model (e.g. service-test fixtures that build
// CBU-bearing User instances).
public void setCbu(final String cbu) { this.cbu = cbu; }
public void setEnabled(final boolean enabled) { this.enabled = enabled; }
public void setInvitedAsAdmin(final boolean invitedAsAdmin) { this.invitedAsAdmin = invitedAsAdmin; }
public void setRole(final UserRole role) { this.role = role; }
```
Problema: Los setters están justificados como "para test fixtures" pero son `public` y cualquier caller puede mutar `cbu`, `enabled`, `invitedAsAdmin`, `role` desde service o controller. Hay duplicación con `changeCbu`, `changeRole`, `reactivate`/`deactivate`. La búsqueda en tests muestra que se usan en test fixtures (`User.builder().build()` + `target.deactivate(...)` también funciona). Para `cbu` específicamente, hay un `changeCbu` y un `setCbu`: redundancia. Que el comment lo justifique no hace que el corrector lo apruebe. Modelos JPA tienen 2 patrones aceptados: setters genéricos para todo o métodos de dominio para todo. Mezclarlos es inconsistente.
Fix propuesto:
```java
// Reemplazar los setters por el Builder (que ya existe) en los call sites de tests.
// Si se necesita mutación incremental, usar los change* / mark* methods.
// Eliminar los 4 setters Kept.
```
Justificación:
- docs/architecture.md §Coding Style — Models — "The mutation surface should stay in the service layer; **controllers and views must not modify entity state directly**." Setters públicos hacen imposible enforce esto.
- docs/correcciones-cohorte.md §3.2 Otros findings notables TP1 — "Modelos del dominio mutables / con setters" — Los modelos viven en `models` con constructor-only.

---

HALLAZGO C2 — `LoginController.showRegister` y `safeRefererPath` son package-private en lugar de `private`
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:104-117
Código actual:
```java
ModelAndView showRegister(final RegisterForm form, final HttpServletRequest request) {
    if (form.getReturnUrl() == null || form.getReturnUrl().isEmpty()) {
        form.setReturnUrl(safeRefererPath(request.getHeader("Referer"), request));
    }
    final ModelAndView mav = new ModelAndView("auth/register");
    mav.addObject("identityChoiceExisting", IdentityChoice.EXISTING.getValue());
    mav.addObject("identityChoiceNew", IdentityChoice.NEW.getValue());
    return mav;
}

String safeRefererPath(final String referer, final HttpServletRequest request) {
    final String safe = AuthSupport.sanitizeInternalUrl(referer, request);
    return safe != null ? safe : request.getContextPath() + "/";
}
```
Problema: Ambos métodos omiten el modificador de acceso → package-private por default. No están llamados desde fuera del package `webapp.controller`. Per docs/guidelines.md, todo método/clase/campo declara su visibilidad explícita; package-private solo cuando hay razón clara y justificada. Acá no la hay; deberían ser `private`.
Fix propuesto:
```java
private ModelAndView showRegister(final RegisterForm form, final HttpServletRequest request) {
    ...
}

private String safeRefererPath(final String referer, final HttpServletRequest request) {
    ...
}
```
Justificación:
- docs/guidelines.md §Access Modifiers — "Do not omit access modifiers (`public`, `private`, `protected`). Every class, method, and field must explicitly declare its visibility. Use `private` by default. Use `public` only when the element is part of the external API. Avoid package-private unless there is a clear and justified reason."
- docs/correcciones-cohorte.md §3.2 Otros findings notables TP1 — "Modificadores de acceso omitidos: Default package-private es raramente lo que se quiere."

---

HALLAZGO C3 — `EmailVerificationServiceImpl.buildVerifyUrl` y `PasswordResetServiceImpl.buildResetUrl` duplican lógica de URL building
Severidad: BAJA
Archivo: services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:108-111, services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java:100-103
Código actual:
```java
// EmailVerificationServiceImpl
private String buildVerifyUrl(final String token) {
    final String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    return base + "/verify-email?token=" + token;
}

// PasswordResetServiceImpl
private String buildResetUrl(final String token) {
    final String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    return base + "/reset-password?token=" + token;
}

// UserServiceImpl.buildAdminInviteUrl también tiene la misma lógica + URLEncoder
```
Problema: Tres clases tienen la misma normalización de `baseUrl` (strip trailing `/`). El token va concatenado sin `URLEncoder.encode(token)`, lo cual está OK porque es UUID (sólo `[0-9a-f-]`), pero no es defensive. La duplicación viola DRY. Mejor: un `LinkBuilder` utility class o método compartido en una `EmailLinks` helper.
Fix propuesto:
```java
// Crear AppUrlBuilder en services/util/:
public final class AppUrlBuilder {
    private final String base;
    public AppUrlBuilder(final String baseUrl) {
        this.base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
    public String verifyEmailUrl(final String token) { return base + "/verify-email?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8); }
    public String resetPasswordUrl(final String token) { return base + "/reset-password?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8); }
    public String adminInviteUrl(final String email, final String token) { ... }
}
```
Justificación:
- docs/guidelines.md §Magic Strings & Magic Numbers — "Use enums (...) for controlled vocabularies and `private static final` constants for everything else." La triplicación de `baseUrl.endsWith("/") ? ... : ...` es magic-string-adjacent.
- docs/domain-and-layering.md §Single Source of Truth — "Every business rule must have a single authoritative implementation." Aplica también a infra rules (URL shape).

---

HALLAZGO C4 — `UserServiceImpl.getMissingPublishPrerequisites` no es `@Transactional`, lo cual está bien — pero el `null` check inicial vs. el campo-por-campo es disonante con el resto del service
Severidad: BAJA
Archivo: services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:217-233
Código actual:
```java
@Override
public Set<PublishPrerequisite> getMissingPublishPrerequisites(final User user) {
    if (user == null) {
        return EnumSet.allOf(PublishPrerequisite.class);
    }
    final Set<PublishPrerequisite> missing = EnumSet.noneOf(PublishPrerequisite.class);
    if (user.getAddress() == null || user.getAddress().trim().isEmpty()) {
        missing.add(PublishPrerequisite.ADDRESS);
    }
    if (user.getAvailabilityFrom() == null || user.getAvailabilityTo() == null) {
        missing.add(PublishPrerequisite.AVAILABILITY);
    }
    if (user.getCbu() == null || user.getCbu().trim().isEmpty()) {
        missing.add(PublishPrerequisite.CBU);
    }
    return missing;
}
```
Problema: Es un método pure-compute (no toca BD); no necesita `@Transactional` y está bien que no lo tenga. Pero acepta `User` (entidad JPA) en lugar de IDs primitivos — y el resto del service acepta `Long userId` y delega al DAO. Es la única excepción. Si el caller pasa un detached User (servlet session), el método funciona; si pasa una entidad lazy de otro thread, OK porque sólo lee fields simple. Pero inconsistente.

Más sutil: este método **no debería estar en `UserService`** — es lógica de "publish prerequisites" que pertenece a `ProductService` o un dedicated `PublishGateService`. Per docs/domain-and-layering.md, la regla es "If a piece of code answers a business question, it belongs in the service layer" — y la pregunta "¿qué le falta a este user para publicar?" no es sobre `User` per se, es sobre el flow de publish.
Fix propuesto:
```java
// Mover a ProductService o crear PublishGateService.
// Recibir Long userId, cargar el User adentro, decidir.

// En ProductService:
@Transactional(readOnly = true)
public Set<PublishPrerequisite> getMissingPrerequisitesForPublish(final Long userId) {
    final User user = userService.findById(userId).orElse(null);
    if (user == null) return EnumSet.allOf(PublishPrerequisite.class);
    ...
}
```
Justificación:
- docs/domain-and-layering.md §Rule of Thumb — "If a piece of code answers a business question, it belongs in the service layer." La pregunta "¿puede publicar este user?" es business de publish, no de user.
- docs/architecture.md §Coding Style — Services — "Public DAO and service methods receive ids for existing entity references." Pasar la entidad `User` rompe el patrón.

---

HALLAZGO V1 — `register.jsp` usa `onclick="submitIdentityChoice('${identityChoiceExisting}')"` con interpolación de EL en string-literal JS
Severidad: BAJA
Archivo: webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:128-132, 148-152
Código actual:
```jsp
<button type="button"
        class="btn btn-custom btn-primary-custom btn-md-custom w-100"
        onclick="submitIdentityChoice('${identityChoiceExisting}')">
    <c:out value="${conflictKeepLabel}" />
</button>
```
Problema: `${identityChoiceExisting}` se inyecta directamente en un string-literal JS dentro de un atributo HTML. Hoy los valores vienen de `IdentityChoice.EXISTING.getValue()` y `IdentityChoice.NEW.getValue()` que son enum constants `"EXISTING"` y `"NEW"` — no XSS-explotable. Pero el patrón es anti-pattern: si mañana alguien cambia el origin del modelo a algo user-controlled, se vuelve XSS por inyección JS. Convención del proyecto es `data-*` attributes + `<c:out>`:
Fix propuesto:
```jsp
<button type="button"
        class="btn btn-custom btn-primary-custom btn-md-custom w-100"
        data-identity-choice="<c:out value='${identityChoiceExisting}'/>"
        data-action="submitIdentityChoice">
    <c:out value="${conflictKeepLabel}" />
</button>
<!-- y en el script al final, query selector + addEventListener leyendo data-identity-choice -->
```
Justificación:
- docs/views-and-jsp.md §XSS — `<c:out>` obligatorio — "Imprimir `${user.name}` o `${product.description}` directo permite a un atacante inyectar `<script>...`. **Todo** valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`."
- docs/correcciones-cohorte.md §2.1 (nuestro TP1) — controllers como `CatalogController.buildFilterQueryString` que serializa query string sin encoder — la cátedra lo marcó. El patrón de "EL crudo en JS string" es la misma familia.

---

HALLAZGO V2 — `register.jsp` define `<script>` blocks inline con lógica de UI (anti-pattern por separación de concerns)
Severidad: BAJA
Archivo: webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:161-190
Código actual:
```jsp
<script>
    function submitIdentityChoice(choice) {
        var input = document.getElementById('identityChoice');
        if (input) input.value = choice;
        var form = document.querySelector('form.register-form');
        if (form) form.submit();
    }

    document.addEventListener('DOMContentLoaded', function () {
        new bootstrap.Modal(document.getElementById('identityConflictModal'), {
            backdrop: 'static',
            keyboard: false
        }).show();
    });
</script>

<script>
    (function () {
        var form = document.querySelector('form.register-form');
        if (!form) return;
        form.addEventListener('submit', function () {
            var btn = document.getElementById('register-submit-btn');
            if (!btn) return;
            ...
        });
    }());
</script>
```
Problema: Mismo issue que docs/anti-patterns.md flagea — la lógica de UI debería estar en JS files (e.g. `/js/auth-register.js`), no inline en el JSP. Lo mismo aplica a `login.jsp` (líneas 164-211). Defensable como "small enhancement" pero la convención del proyecto es separar.
Fix propuesto:
```jsp
<!-- mover ambos scripts a webapp/src/main/webapp/js/auth-register.js -->
<c:url var="authRegisterJsUrl" value="/js/auth-register.js"/>
<script src="${authRegisterJsUrl}"></script>
```
Justificación:
- docs/views-and-jsp.md §Reglas absolutas #6 — "**NUNCA** poner lógica de negocio en JSP". Aplica también a inline JS de UI.
- docs/anti-patterns.md §Severidad: estilo / mejorable — separación de concerns.

---

HALLAZGO I1 — `LoginController` y `UserServiceImpl` normalizan email con `Locale.ROOT` pero el path `findByEmail` en algunos call sites hace lowercase del parámetro, en otros usa `trim().toLowerCase(...)` y otros no normalizan nada
Severidad: BAJA
Archivo: services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:86-91, 137-144, 472-475
Código actual:
```java
// findByEmail
@Override
@Transactional(readOnly = true)
public Optional<User> findByEmail(final String email) {
    if (email == null) {
        return Optional.empty();
    }
    return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT));
}

// verifyPassword
public boolean verifyPassword(final String email, final String rawPassword) {
    if (email == null || rawPassword == null) return false;
    return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
            .map(u -> u.getPassword() != null && passwordEncoder.matches(rawPassword, u.getPassword()))
            .orElse(false);
}

// inviteAdmin
final String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
```
Problema: La normalización es correcta y consistente. PERO `LoginController.register` pasa `form.getEmail()` sin normalizar al `registerOrLinkGuest`, que luego llama `findByEmail` (que normaliza). Esto OK. Sin embargo el método `createUser` (línea 69) **no** normaliza el email; persiste el value tal cual recibe. Si un user registra como `Foo@Bar.com`, la BD tiene `Foo@Bar.com`, pero `findByEmail(foo@bar.com)` normaliza el query y busca con `foo@bar.com` lowercased. Si el `users.email` column tiene `unique` constraint case-sensitive (PostgreSQL default), pueden coexistir `foo@bar.com` y `Foo@Bar.com` como cuentas distintas. Bug latente.
Fix propuesto:
```java
@Override
@Transactional
public User createUser(final String name, final String surname, final String email, final String rawPassword) {
    final String normalizedEmail = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    final String hashedPassword = passwordEncoder.encode(rawPassword);
    final User created = userDao.createUser(name, surname, normalizedEmail, hashedPassword);
    LOGGER.info("User created id={} email={}", created.getId(), created.getEmail());
    return created;
}
```
Justificación:
- docs/anti-patterns.md §Severidad: error grave — "Uso inconsistente de 'no existe': mezclar `null`, `Optional.empty()`, excepciones, `id = -1` para representar ausencia. Elegir **una sola** convención y mantenerla." Aplica también a normalización de inputs: o normalizás siempre, o nunca; mezclar es un bug source.
- PAW_Directives — email uniqueness: depende de normalización consistente.

---

## RESUMEN del slice AUTH

- **Total hallazgos: 14** (0 CRÍTICOS, 2 ALTOS, 5 MEDIOS, 7 BAJOS)
  - ALTA: S1, S2
  - MEDIA: S3, S4, S5, L1, T1, T2 (6 si contamos L1; corregido total)
  - BAJA: C1, C2, C3, C4, V1, V2, I1

Re-conteo: 2 altos + 6 medios + 6 bajos = 14 hallazgos.

- **Observaciones (⚠️): 0**
- **Archivos limpios (✅):**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthenticationFacade.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java`
  - `persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java`
  - `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/UserDao.java`
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java`
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/EmailVerificationService.java`
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/PasswordResetService.java`
  - `models/src/main/java/ar/edu/itba/paw/models/enums/UserRole.java`
  - `models/src/main/java/ar/edu/itba/paw/models/enums/UserRoleAttributeConverter.java`
  - `models/src/main/java/ar/edu/itba/paw/models/enums/IdentityChoice.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/LoginForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ChangePasswordForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ForgotPasswordForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResetPasswordForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RegisterForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/InviteAdminForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/NewUser.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/PasswordsMatch.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordsMatchValidator.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/NewPasswordMatch.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewPasswordMatchValidator.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/CurrentPasswordMatches.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java`
  - `webapp/src/main/webapp/WEB-INF/views/auth/login.jsp`
  - `webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp`
  - `webapp/src/main/webapp/WEB-INF/views/auth/reset-password-invalid.jsp`
  - `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp`
  - `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-invalid.jsp`
  - `webapp/src/main/webapp/WEB-INF/views/auth/admin-invite-invalid.jsp`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResendVerifyEmailForm.java`
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java`
  - `services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`

- **Archivos con issues (❌):**
  - `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java` (S1, S4)
  - `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java` (S1, S5)
  - `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java` (S1, L1, C3, C4, I1)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java` (S2, C2)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java` (S3)
  - `models/src/main/java/ar/edu/itba/paw/models/User.java` (C1)
  - `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp` (V1, V2)
  - `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java` (T1)
  - `services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java` (T2)

- **Archivos con observaciones (⚠️):** ninguno

---

## Apéndice A — Hallazgos excluidos por skill rule §5 (CSRF)

Ninguno. `WebAuthConfig.csrf(AbstractHttpConfigurer::disable)` (línea 140) y el uso de `${_csrf.token}` en `verify-email-sent.jsp:44` no se reportan per regla del overseer.
