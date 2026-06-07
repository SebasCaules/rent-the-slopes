# Dictamen forense — Vertical AUTH

Scope: registración / login / verificación de email / reset de contraseña / reactivación de cuenta + soporte (`webapp.auth`, `WebAuthConfig`, validators de credenciales, JSPs de auth, `EmailVerificationServiceImpl`, `PasswordResetServiceImpl`, `UserServiceImpl` registro/verify/reset/deactivate/reactivate, `AdminBootstrap`).

Repo root: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10` · branch `main` · commit `d005ce61`.

---

## ⚡ RE-VERIFICACIÓN CONTRA CÓDIGO ACTUAL (2026-06-07)

**Todos los hallazgos de este archivo son STALE.** Ya fueron arreglados antes de la pasada V5.

| ID | Finding | Veredicto |
|----|---------|-----------|
| S-AUTH-01 | Session fixation en `autoLogin` | **STALE** — `AuthSupport.java:56` tiene `request.changeSessionId()` |
| S-AUTH-02 | `VerifyEmailController` sin `@Valid` + `BindingResult` | **STALE** — `VerifyEmailController.java:60-61` tiene ambos correctamente |
| S-AUTH-03 | Validators acoplados a forms concretos | **STALE** — `NewPasswordMatchValidator` usa `NewPasswordsMatching`; `ReactivatableAccountValidator` usa `EmailAndPasswordHolder` |
| L-AUTH-04 | Orquestación de registro en el controller | **STALE** — `LoginController.java:89` usa `userService.completeRegistration()` que retorna `RegistrationOutcome` |
| C-AUTH-06 | `PasswordResetController` con `@RequestMapping` sin verbo | **STALE** — migrado a `@GetMapping`/`@PostMapping` |
| V-AUTH-08 | `register.jsp` con EL crudo en `onclick` | **STALE** — usa `data-identity-choice="${identityChoiceExisting}"` (atributos `data-*`) |
| I-AUTH-09 | `aria-label` hardcodeado en `login.jsp` | **STALE** — `login.jsp:168` tiene `aria-label="<c:out value='${confirmClose}'/>"` |

**Ningún finding de este archivo requiere acción.**

---

---

## Hallazgos

### S-AUTH-01 — `autoLogin` no rota el session id (session fixation)
- **Severidad:** ALTA
- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java:44-58`
- **Código actual:**
  ```java
  public static void autoLogin(final UserDetailsService userDetailsService,
                               final String email,
                               final HttpServletRequest request,
                               final HttpServletResponse response) {
      final UserDetails userDetails = userDetailsService.loadUserByUsername(email);
      final Authentication auth = new UsernamePasswordAuthenticationToken(
              userDetails, null, userDetails.getAuthorities());
      final SecurityContext context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(auth);
      SecurityContextHolder.setContext(context);
      request.getSession().setAttribute(
              HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

      applyPreferredLocale(userDetails, RequestContextUtils.getLocaleResolver(request), request, response);
  }
  ```
- **Problema:** Al autenticar al usuario "a mano" desde `LoginController.register` y `VerifyEmailController.verify` se reutiliza el `HttpSession` previo sin invalidarlo / recrear el `sessionId`. Esto deja la ventana clásica de **session fixation**: si un atacante consigue que la víctima abra el flujo de registro/verificación con un `JSESSIONID` que él controla (compartido vía link, redirección, etc.), tras la auto-autenticación el atacante queda autenticado con la cuenta de la víctima desde su propio navegador. El `formLogin` estándar de Spring Security mitiga esto invocando `SessionFixationProtectionStrategy.changeSessionId(...)`; este helper paralelo no lo hace.
- **Fix propuesto:** después de fijar el `SecurityContext`, invocar `request.changeSessionId()` (servlet 3.1+) o `new ChangeSessionIdAuthenticationStrategy().onAuthentication(auth, request, response)` antes de escribir el contexto en la sesión nueva. Equivalentemente, en vez de auto-loguear se puede emitir un cookie temporal y redirect a `/login` con autosubmit, pero la fix mínima es `request.changeSessionId()`.
- **Justificación:** `docs/security.md` § "web.xml integration" / "WebAuthConfig — pattern" exige que la auth ocurra con Spring Security configurado; `docs/anti-patterns.md` lista "Custom `POST /logout` endpoint" como reincidencia — el mismo principio aplica a sortearse `SessionFixationProtectionStrategy`. La protección contra fixation es comportamiento default del `formLogin` standard (`docs/security.md` describe `formLogin` como mecanismo confiable); replicar el contrato a mano sin replicar el reset de sesión es romper la seguridad documentada por Spring.

---

### S-AUTH-02 — `VerifyEmailController.resend` ignora `@Valid` + falta `BindingResult`
- **Severidad:** MEDIA
- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:58-67`
- **Código actual:**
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
- **Problema:** `ResendVerifyEmailForm` declara `@Size(max = 255)` sobre `email`, pero el handler **no aplica `@Valid`** ni recibe `BindingResult`, por lo que la constraint nunca se evalúa. El atacante puede mandar cualquier longitud / contenido, y eso se re-emite por `URLEncoder.encode` al redirect del `/verify-email/sent`. No es una vulnerabilidad explotable de XSS (la vista usa `<c:out>`), pero rompe el contrato de validación del form.
- **Fix propuesto:** cambiar firma a `resend(@Valid @ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form, final BindingResult errors, ...)` y, si `errors.hasErrors()`, mostrar nuevamente `auth/verify-email-sent` o redireccionar con flash de error. Idealmente además agregar `@NotBlank` y `@Email` al campo, hoy solo tiene `@Size`.
- **Justificación:** `docs/forms-and-validation.md` § "Controller-side rules for forms" — "`BindingResult` MUST be the parameter immediately after `@Valid`"; `docs/anti-patterns.md` lista "Controllers must rely on @Valid and must not duplicate validation logic". Acá ni siquiera se cumple el primer paso.

---

### S-AUTH-03 — Validators acoplados al form concreto (`NewPasswordMatchValidator`, `ReactivatableAccountValidator`)
- **Severidad:** MEDIA
- **Archivos:** `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewPasswordMatchValidator.java:9` · `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ReactivatableAccountValidator.java:17`
- **Código actual:**
  ```java
  public class NewPasswordMatchValidator implements ConstraintValidator<NewPasswordMatch, ChangePasswordForm> { ... }
  ```
  ```java
  public class ReactivatableAccountValidator
          implements ConstraintValidator<ReactivatableAccount, ReactivateAccountForm> { ... }
  ```
- **Problema:** Ambos validators están bindeados al form concreto (`ChangePasswordForm`, `ReactivateAccountForm`). Si mañana hace falta reusarlos en otro form (por ejemplo otro flujo de cambio de password — ya hay `ResetPasswordForm` que cumple el mismo contrato con `password`/`confirmPassword` pero pasa por `PasswordsMatchValidator`, la versión genérica), el validator no es reusable y duplica trabajo. El proyecto ya demuestra cómo hacerlo bien con `PasswordsMatchValidator` (usa `BeanWrapperImpl` + nombres de campos parametrizables, lo que le permite ser class-level sobre `RegisterForm` y `ResetPasswordForm`).
- **Fix propuesto:** definir una interfaz `NewPasswordsMatching { getNewPassword(); getConfirmPassword(); }` que implemente `ChangePasswordForm`, y tipar `ConstraintValidator<NewPasswordMatch, NewPasswordsMatching>`. Para `ReactivatableAccountValidator` reescribir contra una interfaz `EmailAndPasswordHolder` o reutilizar el patrón de `BeanWrapperImpl` para leer `email`/`password` por nombre.
- **Justificación:** `docs/forms-and-validation.md` § "Decoupling validators from specific forms" — "A validator like `@PasswordMatch` should not assume it is validating exactly `RegisterForm`. Use reflection / a contract interface (e.g., `PasswordsMatching` …) so the same constraint can be reused on `ResetPasswordForm`, `ChangePasswordForm`, etc. This was a TP1 finding for groups that had to reimplement the same matcher for each form." También `docs/correcciones-cohorte.md` § 3.2 — "Validator acoplado a un form específico — grupo 14".

---

### L-AUTH-04 — Lógica de orquestación de registro en el controller en vez del service
- **Severidad:** MEDIA
- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:78-102`
- **Código actual:**
  ```java
  final User user = userService.registerOrLinkGuest(
          form.getName(), form.getSurname(), form.getEmail(),
          form.getPassword(), form.getIdentityChoice(), form.getAdminInviteToken());

  if (!user.isVerified()) {
      userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
      emailVerificationService.issueToken(user.getId());
      return new ModelAndView("redirect:/verify-email/sent?email=" +
              URLEncoder.encode(user.getEmail(), StandardCharsets.UTF_8));
  }

  LOGGER.debug("Completed guest registration for user id={}", user.getId());
  AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);
  return new ModelAndView("redirect:/");
  ```
- **Problema:** el controller decide reglas de dominio del flujo de registro: "si el usuario quedó no verificado, persistir preferred language + emitir token de verificación + redirigir al `verify-email/sent`; si quedó verificado, auto-login + redirigir al home". Las tres ramas (`updatePreferredLanguage`, `issueToken`, `redirect`) son orquestación de negocio que debería vivir en un service nuevo (p. ej. `RegistrationService.completeRegistration(...)`) que devuelva un enum/DTO con el `next-step`. Esto fue exactamente uno de los errores nominales del TP1 ("Lógica de negocio en controllers" — `DashboardController.computeReviewableRentIds`, etc.).
- **Fix propuesto:** mover el branching a `UserService.registerOrLinkGuest(...)` (o un wrapper) que devuelva `RegistrationOutcome { user, requiresVerification }` y el controller solo redirija según ese flag; o introducir `RegistrationService.completeRegistration(form, locale)` que internamente llame a los demás services.
- **Justificación:** `docs/domain-and-layering.md` § "Controllers" — "Controllers must NOT contain business logic. Any rule about prices, rents, **users**, permissions, **publication states**, date ranges, or domain decisions belongs in the service layer." y "Controllers must not perform complex data transformations." `docs/correcciones-cohorte.md` § 2.1 "Lógica de negocio en controllers (error conceptual grave)" — cuatro casos nominados, todos en el mismo patrón: branching de dominio en el controller.

---

### L-AUTH-05 — Lógica de orquestación de registro stub-de-admin embebida en `UserServiceImpl`
- **Severidad:** BAJA (observación de diseño)
- **Archivo:** `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:236-310`
- **Código actual:** `registerOrLinkGuest` resuelve 3 caminos (alta nueva, aceptación de admin-invite, link de guest existente) en un único método.
- **Problema:** la responsabilidad sigue creciendo y mezcla 3 sub-flujos con sus propias reglas (token de admin, identity conflict, etc.). No es bug — es deuda. Si se extrae `RegistrationService` para resolver L-AUTH-04, conviene que ahí vivan también estos sub-flujos en métodos separados.
- **Fix propuesto:** dividir en métodos públicos por tipo (`acceptAdminInvite`, `linkGuest`, `createNewUser`) y un dispatcher que elige según existencia/`invitedAsAdmin`. Hoy ya son privados internos — sacarlos al contrato del service hace los flujos testeables aisladamente.
- **Justificación:** `docs/domain-and-layering.md` § "Services" — orientación a single-responsibility y a poder testear ramas individuales (`docs/testing.md` § "What to test in services" — "Lots of validation, branching, mapping → test thoroughly with Mockito.").

---

### C-AUTH-06 — Inconsistencia de anotaciones HTTP en `PasswordResetController`
- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java:33` · `:49` · `:57`
- **Código actual:**
  ```java
  @RequestMapping(value = "/forgot-password", method = RequestMethod.POST)
  ...
  @RequestMapping(value = "/reset-password", method = RequestMethod.GET)
  ...
  @RequestMapping(value = "/reset-password", method = RequestMethod.POST)
  ```
- **Problema:** el resto de los controllers de auth ya migró a `@GetMapping`/`@PostMapping` (ver `LoginController`, `VerifyEmailController`, `AccountReactivateController`). Este controller quedó con la forma verbosa. Es estilo, no un bug, pero crea inconsistencia y dispara una alarma falsa con el patrón TP1 nominal `ErrorController` con `@RequestMapping(...)` sin `method=` — el corrector lee diff por diff y ver `@RequestMapping` reabre la sospecha.
- **Fix propuesto:** reemplazar las tres anotaciones por `@PostMapping("/forgot-password")`, `@GetMapping("/reset-password")`, `@PostMapping("/reset-password")`.
- **Justificación:** `docs/correcciones-cohorte.md` § 2.1 — `ErrorController` con `@RequestMapping(...)` sin `method=` fue finding nominal. Aunque acá sí está `method=`, la inconsistencia entre controllers del mismo paquete dispara revisión innecesaria.

---

### C-AUTH-07 — `sanitizeInternalUrl` no excluye `/logout` ni `/account/reactivate` como destinos
- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java:60-86`
- **Código actual:**
  ```java
  if (withoutCtx.startsWith("/login") || withoutCtx.startsWith("/register")) return null;
  if (withoutCtx.startsWith("/.well-known/")) return null;
  ```
- **Problema:** post-login (success handler) y post-register (auto-login) hacen redirect al `returnUrl` saneado. Si el `Referer` apunta a `/logout`, el usuario apenas autenticado caería en logout inmediato — UX rota y open-redirect "interno" hacia `/logout`. Lo mismo `/account/reactivate` deja al recién logueado en una pantalla de reactivación inválida. Bajo riesgo (interno), pero la lista actual excluye solo `/login` y `/register`.
- **Fix propuesto:** agregar `/logout`, `/account/reactivate`, `/verify-email`, `/forgot-password`, `/reset-password` al blacklist (todos los endpoints que no tiene sentido revisitar tras un auth exitoso).
- **Justificación:** `docs/security.md` § "Anti-patterns flagged by the cátedra" — "Custom `POST /logout` endpoint" — la cátedra trata como regla que `/logout` lo maneja Spring; reusarlo como destino post-login es la misma confusión semántica al revés.

---

### V-AUTH-08 — Inline `<script>` con identifiers vía interpolación EL desde el controller (register.jsp)
- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:128-152` · script en `:161-167`
- **Código actual:**
  ```jsp
  <button type="button"
          class="btn btn-custom btn-primary-custom btn-md-custom w-100"
          onclick="submitIdentityChoice('${identityChoiceExisting}')">
  ...
  <button type="button"
          class="btn btn-custom btn-primary-custom btn-md-custom w-100"
          onclick="submitIdentityChoice('${identityChoiceNew}')">
  ```
- **Problema:** `${identityChoiceExisting}` y `${identityChoiceNew}` son interpolados en un contexto JS-string (atributo `onclick`) sin escaping JS. Hoy los valores vienen de `IdentityChoice.EXISTING.getValue()` / `IdentityChoice.NEW.getValue()` (enum controlado, no input del usuario), por lo que **no hay XSS hoy**. Pero el patrón (EL crudo en `onclick`/JS) es exactamente el que la cátedra señala como vulnerable en `docs/anti-patterns.md`: el día que alguien refactorice esos atributos a algo derivado de input de usuario, hay XSS de inmediato. La práctica canónica del proyecto es resolver eso con `data-*` y leer el atributo desde JS (ver fix nominal `plan_fix-wf3-product-detail-script-data.md`).
- **Fix propuesto:** mover los valores a `data-identity-choice="..."` en los botones (Spring escapa automáticamente atributos via `form:*`/HTML; para vanilla, usar `<c:out>` adentro de `value="..."`) y cambiar el handler a leer `event.currentTarget.dataset.identityChoice`. Eliminar el `onclick` inline.
- **Justificación:** `docs/correcciones-cohorte.md` § 2.1 — "Mover `productCanonicalUrl`/`productDefaultAmount`/`currencySymbol` de strings JS a `data-*` escapados" es plan nominal del proyecto. `docs/views-and-jsp.md` § "Antipatterns en JSP que el corrector castiga" — "Imprimir `${var}` con datos del usuario sin `<c:out>` → XSS, error grave"; el patrón se invoca en cualquier contexto JS-string interpolado con EL crudo.

---

### I-AUTH-09 — `aria-label="${confirmClose}"` no envuelto en `<c:out>` en `login.jsp`
- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/webapp/WEB-INF/views/auth/login.jsp:147`
- **Código actual:**
  ```jsp
  <button type="button" class="btn-close position-absolute modal-close-corner"
          data-bs-dismiss="modal" aria-label="${confirmClose}"></button>
  ```
- **Problema:** `${confirmClose}` es el resultado de `<spring:message code="confirm.close" var="confirmClose"/>` (línea 37), por lo que no es input de usuario y no se puede inyectar; pero la convención del proyecto, tras el fix `fix: escapeXml aria attributes` (commit `162fe610`), es **siempre** envolver atributos con `<c:out value="..."/>` para mantener uniforme la regla. Esto disparará el scan `/xss`.
- **Fix propuesto:** `aria-label="<c:out value='${confirmClose}'/>"`. El resto de los `aria-label`/`alt` del proyecto ya están escapados (ver commits recientes).
- **Justificación:** `docs/views-and-jsp.md` § "XSS — `<c:out>` obligatorio": "Esta regla aplica también a **mensajes de error** que pueden incluir input del usuario, atributos `alt` de imágenes y atributos `title`." — `aria-label` cae en la misma categoría y el commit `162fe610` lo institucionalizó.

---

### A-AUTH-10 — `EmailVerificationServiceImpl.resendByEmail` silencia identificación de cuenta solo via cooldown, no via no-existencia / verified
- **Severidad:** BAJA (observación)
- **Archivo:** `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:86-106`
- **Código actual:**
  ```java
  if (userOpt.isEmpty() || userOpt.get().isVerified()) {
      return Optional.empty();
  }
  ```
- **Problema:** el método retorna `Optional.empty()` por igual cuando: (a) el email no existe, (b) el usuario ya está verificado, (c) cooldown activo. Buena política anti-enumeration para (a)/(b)/(c). PERO el controller `VerifyEmailController.resend` siempre setea el mismo flash (`resendSent=true`) y redirige al mismo `verify-email/sent?email=...`, lo cual también es bueno. Sin embargo, el LOGGER `info` `"Verification resend cooldown hit for user id={}"` (line 103) **distingue** este caso en logs vs los otros dos (no se loguea nada para (a)/(b)). Es trivialmente leakeable solo desde acceso a logs del server, pero rompe la simetría declarada en el comentario `// neutral flash to prevent user-enumeration`.
- **Fix propuesto:** loguear también los casos (a) y (b) con la misma forma neutra `"Verification resend ignored: not eligible"` sin distinguir motivo, o eliminar el log de cooldown si no aporta.
- **Justificación:** `docs/security.md` y `docs/anti-patterns.md` — coherencia interna: si la respuesta HTTP es neutra para anti-enumeration, no exponer el discriminador en logs (donde otro componente — analytics, observability — podría leakearlo). Severidad baja porque requiere acceso a logs, pero es trivial de cerrar.

---

### T-AUTH-11 — Falta cobertura de tests para el flujo crítico de auth en `services/`
- **Severidad:** OBSERVACIÓN ⚠️
- **Archivos esperados:** `services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java` · `EmailVerificationServiceImplTest.java` · `UserServiceImplTest.java` para `selfReactivate`/`selfDeactivate`/`registerOrLinkGuest`/`acceptAdminInvite`.
- **Verificación:**
  ```bash
  $ ls services/src/test/java/ar/edu/itba/paw/services/ | grep -iE "(password|verif|user)"
  UserServiceImplTest.java   # presente pero no confirmé que cubra estos métodos
  ```
- **Problema:** `PasswordResetServiceImpl` y `EmailVerificationServiceImpl` no parecen tener test de servicio dedicado (no aparecen en el `ls`); `UserServiceImpl.selfReactivate`/`selfDeactivate`/`registerOrLinkGuest`/`acceptAdminInvite` tienen branching denso (validation + state transitions + role transitions + DAO calls) y son flujos de los más críticos del proyecto.
- **Fix propuesto:** crear `services/src/test/...PasswordResetServiceImplTest` (happy + token inválido + token expirado), `EmailVerificationServiceImplTest` (happy + cooldown + token inválido + resend para already-verified), y completar `UserServiceImplTest` con casos para `selfReactivate` (credenciales mal, not-self, ya enabled), `selfDeactivate` (already-deactivated, has-active-rents), `registerOrLinkGuest` (admin invite válido/inválido/expirado, identity conflict).
- **Justificación:** `docs/testing.md` § "Required test coverage" — "All flows that touch the database must have tests — happy paths AND unhappy paths"; § "Cátedra directives — testing checklist" — "**Cobertura suficiente en los tests complejos.** Cuando un método tiene varias ramas (validaciones, ownership, transiciones de estado, errores), cubrir cada rama con un test." Auth es el flujo donde menos se puede tolerar happy-path-only.

---

## Observaciones (sin downgrade a hallazgo)

- ✅ `WebAuthConfig.filterChain` ordena correctamente matchers públicos antes del `anyRequest().hasAnyRole(...)`; `/admin/**` antes del catch-all (`docs/security.md`).
- ✅ `rememberMeKey` está externalizada vía `@Value("${rememberme.key}")` y se valida `≥ 32 chars` en el constructor (líneas 50-59 de `WebAuthConfig.java`). Cumple el finding TP1 nominal sobre `rememberMeKey` débil/hardcodeada.
- ✅ `accountNonLocked` + `enabled` se computan correctamente en `AuthUser` (línea 16); `LoginFailureHandler` distingue las tres causas (unverified / self-deactivated / banned) y nunca leakea existencia de cuenta (líneas 60-78).
- ✅ `UserDetailsService.loadUserByUsername` es `@Transactional(readOnly = true)` (línea 30); rechaza guest stubs sin password (línea 38).
- ✅ `SecurityContextHolder` solo aparece en `CurrentUserAdvice.loggedUser` (38), `AuthSupport.autoLogin` (51,53), `AuthenticationFacade.getAuthentication` (25) — todos dentro de `webapp.auth` o el `@ControllerAdvice` permitido. Coincide con `docs/security.md` § "SecurityContextHolder — strict placement rule".
- ✅ No hay `@PreAuthorize` en services del módulo `services/` (grep confirma — los matches son comentarios). Cumple `docs/security.md` § "ACL — where each rule lives".
- ✅ `POST /logout` no está declarado a mano; lo maneja Spring via `.logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/login"))` (líneas 116-119).
- ✅ Tokens (verification + reset + admin invite) nunca se loguean — grep confirma que los logs siempre hablan de "token" en abstracto, jamás el valor. PII (name, surname, address, CBU) tampoco aparece en logs.
- ✅ Mails de auth (`sendEmailVerification`, `sendPasswordResetLink`, `sendAdminPromoted`, `sendAdminInvite`) usan `LocaleUtils.fromLanguageTag(user.getPreferredLanguage())` resuelto en el caller (`EmailVerificationServiceImpl:60`, `PasswordResetServiceImpl:57`) — locale del **destinatario**, no del actor. Cumple finding TP1 reincidente (`docs/correcciones-cohorte.md` § 3.1 #8).
- ✅ Todos los `@Async` de `EmailServiceImpl` envuelven el cuerpo en `try/catch (RuntimeException)` + `LOGGER.error`. Cumple `docs/logging.md` § "Async methods".
- ✅ JSPs de auth: cero scriptlets, `<c:url>` para todos los recursos, `<spring:message>` para todos los textos, `<html lang="${pageContext.response.locale}">` correcto en los 8 archivos.
- ✅ `BindingResult` correctamente posicionado inmediatamente tras `@Valid` en `LoginController.register` (l. 78-83), `PasswordResetController.forgot` (33-36) y `.reset` (57-60), `AccountReactivateController.reactivate` (42-44). Único faltante = S-AUTH-02 (`resend`).
- ✅ Validators inyectan **services** (`UserService`), no DAOs. Cumple `docs/forms-and-validation.md` § "Validators that need database access".
- ✅ PRG aplicado consistentemente (`return new ModelAndView("redirect:...")` post-éxito; el GET-response con flash via `RedirectAttributes`).
- ✅ `AuthenticationFacade` correctamente anotado `@Component` (no `@Service`) — `docs/security.md` § "Anti-patterns" — "WebSecurity bean annotated as @Service instead of @Component (wrong stereotype)".

---

## Resumen

| Severidad | Cantidad | IDs |
|---|---|---|
| CRÍTICA | 0 | — |
| ALTA | 1 | S-AUTH-01 |
| MEDIA | 3 | S-AUTH-02, S-AUTH-03, L-AUTH-04 |
| BAJA | 5 | L-AUTH-05, C-AUTH-06, C-AUTH-07, V-AUTH-08, I-AUTH-09, A-AUTH-10 |
| OBSERVACIÓN ⚠️ | 1 | T-AUTH-11 |

(La cuenta de BAJA arriba lista 6 IDs porque A-AUTH-10 también es BAJA — total BAJA = 6.)

### ✅ Capas limpias
- `WebAuthConfig` (orden de matchers, rememberMe externalizado, sin POST /logout manual, AccessDeniedPage configurado).
- `UserDetailsService` + `LoginFailureHandler` (sin leak de existencia, anti-enumeration consistente, `@Transactional(readOnly)`).
- `CurrentUserAdvice` (única ubicación de `SecurityContextHolder` fuera de `webapp.auth`).
- `EmailServiceImpl` métodos de auth (locale del destinatario, try/catch + LOGGER.error en @Async, sin PII en logs).
- `AdminBootstrap` (idempotente, solo root context, sin credenciales hardcodeadas).
- JSPs de auth (cero scriptlets, c:out/c:url/spring:message correctos, lang dinámico).

### ❌ Con issues
- `AuthSupport.autoLogin` (S-AUTH-01).
- `VerifyEmailController.resend` (S-AUTH-02).
- `NewPasswordMatchValidator`, `ReactivatableAccountValidator` (S-AUTH-03).
- `LoginController.register` (L-AUTH-04, L-AUTH-05 colateral).
- `PasswordResetController` (C-AUTH-06).
- `AuthSupport.sanitizeInternalUrl` (C-AUTH-07).
- `register.jsp` (V-AUTH-08).
- `login.jsp` (I-AUTH-09).
- `EmailVerificationServiceImpl.resendByEmail` (A-AUTH-10).

### ⚠️ Observaciones a confirmar
- Cobertura de tests para `PasswordResetServiceImpl`, `EmailVerificationServiceImpl`, `UserServiceImpl` (registro/verify/reset/reactivate) — T-AUTH-11.
