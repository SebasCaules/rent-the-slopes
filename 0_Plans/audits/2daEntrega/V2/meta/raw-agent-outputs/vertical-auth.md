# Auditoría vertical — AUTH (Sprint 2 · 2daEntrega/V2 · commit 38f6d5f)

Scope: registro, login, verificación de email, password reset, role/admin bootstrap, deactivation, locale persistence. Cubre model → DAO → service → controller → validators → forms → JSPs → migraciones Flyway.

---

## HALLAZGO [S][1] — Email del usuario no se normaliza al crear cuenta (login imposible si el navegador conserva mayúsculas)

Severidad: ALTA
Archivo: services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:63-69

Código actual:
```java
@Override
@Transactional
public User createUser(final String name, final String surname, final String email, final String rawPassword) {
    final String hashedPassword = passwordEncoder.encode(rawPassword);
    final User created = userDao.createUser(name, surname, email, hashedPassword);
    LOGGER.info("User created id={} email={}", created.getId(), created.getEmail());
    return created;
}
```

Problema: `createUser` persiste el email tal como lo manda el formulario (sin `trim().toLowerCase()`). Sin embargo, `findByEmail(email)` (línea 84) sí normaliza con `email.trim().toLowerCase(Locale.ROOT)`. Resultado: si un usuario se registra con `John@Example.com`, el row queda con email `John@Example.com`, pero el `loadUserByUsername` durante el login pasa por `findByEmail` que lowercases la input y la consulta JPQL `WHERE u.email = :email` queda case-sensitive en PostgreSQL — no encuentra al usuario y `UsernameNotFoundException` se lanza. El usuario queda sin poder loguear. `registerOrLinkGuest` (línea 220) tampoco normaliza antes de llamar a `createUser`. Las únicas rutas que lo hacen son `verifyPassword` (135), `findByEmail` (84) y `inviteAdmin` (411).

Fix propuesto:
```java
public User createUser(final String name, final String surname, final String email, final String rawPassword) {
    final String normalizedEmail = email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    final String hashedPassword = passwordEncoder.encode(rawPassword);
    final User created = userDao.createUser(name, surname, normalizedEmail, hashedPassword);
    LOGGER.info("User created id={} email={}", created.getId(), created.getEmail());
    return created;
}
```
Y normalizar `email` también en `registerOrLinkGuest` antes de `findByEmail`/`createUser` para no escribir dos casas de la misma identidad.

Justificación:
- docs/anti-patterns.md §"Uso inconsistente de 'no existe'" — "Elegir una sola convención y mantenerla". La inconsistencia entre normalizar al leer y no normalizar al escribir cumple con el mismo principio: invariantes de identidad consistentes a lo largo del CRUD.
- docs/architecture.md §"Coding Style" — "[...] mutation surface should stay in the service layer". El service es quien normaliza, no se puede asumir que el form valida case.

---

## HALLAZGO [S][2] — `SecurityContextHolder` usado fuera de `webapp.auth` y `CurrentUserAdvice` (validators + interceptor)

Severidad: ALTA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java:24
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java:51
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java:60

Código actual:
```java
// CurrentPasswordMatchesValidator.java:20-29
public boolean isValid(final String raw, final ConstraintValidatorContext context) {
    if (raw == null || raw.isEmpty()) return true;
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
        return false;
    }
    return userService.verifyPassword(auth.getName(), raw);
}
```

Problema: `docs/security.md` lista explícitamente las únicas capas autorizadas a tocar `SecurityContextHolder`: `webapp.auth` y `CurrentUserAdvice`. Los validators y el interceptor (`webapp.validation.validators`, `webapp.interceptor`) no aparecen en la lista. La cátedra ha penalizado este patrón ("`SecurityContextHolder` sprinkled across controllers" / "en services") como inconsistencia / violación de capas. El validator debería recibir el `userId`/`email` por el form que valida (o por el service) en vez de leer el thread-local.

Fix propuesto: en `ChangePasswordForm`, agregar un campo `email` (poblado desde `loggedUser`) y validar contra ese, o cambiar a un validador a nivel form que delegue al `UserService` con el `userId` actual (resuelto vía `@ModelAttribute("loggedUser")` ya presente en el modelo). Para el interceptor, está justificado por su naturaleza (corre en el filter chain), pero idealmente debería leer del `Authentication` que ya tiene el `RequestContext` sin tocar el thread-local global; al menos el documento debería listarlo como excepción explícita.

Justificación:
- docs/security.md §"`SecurityContextHolder` — strict placement rule" — tabla:

  | Layer | Allowed? |
  | Controllers | NO |
  | Services | NO |
  | `webapp.auth` | YES |
  | `@ControllerAdvice` (`CurrentUserAdvice`) | YES |

- docs/anti-patterns.md §"Severidad: error conceptual grave" — "`SecurityContextHolder` en service o sprinkled across controllers" listado como anti-patrón.

---

## HALLAZGO [V][3] — XSS reflejado en el modal de conflicto de identidad (`register.jsp`)

Severidad: ALTA
Archivo: webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:127,147

Código actual:
```jsp
<button type="button"
        class="btn btn-custom btn-primary-custom btn-md-custom w-100"
        onclick="submitIdentityChoice('${identityChoiceExisting}')">
    <c:out value="${conflictKeepLabel}" />
</button>
...
<button type="button"
        class="btn btn-custom btn-primary-custom btn-md-custom w-100"
        onclick="submitIdentityChoice('${identityChoiceNew}')">
    <c:out value="${conflictKeepLabel}" />
</button>
```

Problema: aunque `${identityChoiceExisting}` y `${identityChoiceNew}` provienen del enum `IdentityChoice.getValue()` y son hoy literales seguros, viajan a un contexto de **JavaScript en atributo HTML** sin escape. Si en un futuro el enum se cambia o se reemplaza por un string externo, esto se convierte en una inyección de JS trivial. Más relevante en el mismo archivo: las líneas 119, 123, 139 y 143 imprimen `existingName` / `existingSurname` / `newName` / `newSurname` con `<c:out value="..."/>` (correcto) — pero esos cuatro valores fluyen como argumentos al `submitIdentityChoice` indirectamente si el modal se reordena. Hoy el riesgo concreto en la línea 127/147 es bajo (valor controlado), pero el patrón "EL inside JS string literal inside HTML attribute" es lo que `docs/views-and-jsp.md` prohíbe taxativamente.

Fix propuesto:
```jsp
<button type="button"
        class="btn btn-custom btn-primary-custom btn-md-custom w-100"
        data-identity-choice="<c:out value='${identityChoiceExisting}'/>"
        onclick="submitIdentityChoice(this.dataset.identityChoice)">
    <c:out value="${conflictKeepLabel}" />
</button>
```

Justificación:
- docs/views-and-jsp.md §"XSS — `<c:out>` obligatorio" — "Imprimir `${user.name}` o `${product.description}` directo permite a un atacante inyectar `<script>...`. Todo valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`." Y específicamente: "Esta regla aplica también a [...] atributos `title`" — y por extensión a atributos `onclick`.
- docs/anti-patterns.md §"Severidad: error conceptual grave" — "XSS — imprimir datos de usuario sin `<c:out>`".

---

## HALLAZGO [L][4] — Duplicación de validadores `@PasswordMatch` (hardcodeado a `RegisterForm`) y `@PasswordsMatch` (genérico)

Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/PasswordMatch.java:14
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordMatchValidator.java:9
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/PasswordsMatch.java:14
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordsMatchValidator.java:9

Código actual:
```java
// PasswordMatchValidator — hardcodeado a RegisterForm
public class PasswordMatchValidator implements ConstraintValidator<PasswordMatch, RegisterForm> {

// PasswordsMatchValidator — reutilizable vía BeanWrapperImpl
public class PasswordsMatchValidator implements ConstraintValidator<PasswordsMatch, Object> {
```

Y `RegisterForm` usa `@PasswordMatch` (hardcodeado) mientras `ResetPasswordForm` ya usa `@PasswordsMatch` (genérico). Resultado: dos anotaciones casi idénticas (mismo mensaje `validation.register.confirmPassword.mismatch`), una hardcodeada a `RegisterForm`, otra genérica. La hardcoded reimplementa el matcher que la cátedra señala explícitamente como "decoupling de validators a forms específicos".

Fix propuesto: borrar `PasswordMatch.java` + `PasswordMatchValidator.java` y reemplazar `@PasswordMatch` en `RegisterForm` por `@PasswordsMatch`.

Justificación:
- docs/forms-and-validation.md §"Decoupling validators from specific forms" — "Un validator como `@PasswordMatch` no debería asumir que está validando exactamente `RegisterForm`. Usar reflection / una interfaz contrato (e.g., `PasswordsMatching` con `getPassword()` / `getConfirmPassword()`) para que el mismo constraint pueda reusarse en `ResetPasswordForm`, `ChangePasswordForm`, etc. Esto fue un finding del TP1 para grupos que tuvieron que reimplementar el matcher para cada form."
- docs/forms-and-validation.md §"Current validators inventory" — la tabla lista `@PasswordMatch` con `PasswordMatchValidator` validando "passwords are equal (class-level)" — no documenta el `@PasswordsMatch` paralelo; eso evidencia que la duplicación es accidental y que `@PasswordsMatch` es la versión que sobrevive.

---

## HALLAZGO [C][5] — `ResendVerifyEmailForm` sin `@NotBlank` ni `@Email` y `VerifyEmailController.resend` sin `@Valid`/`BindingResult`

Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResendVerifyEmailForm.java:5-12
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:57-66

Código actual:
```java
// ResendVerifyEmailForm.java
public class ResendVerifyEmailForm {
    @Size(max = 255)
    private String email;
    ...
}

// VerifyEmailController.resend
@RequestMapping(value = "/verify-email/resend", method = RequestMethod.POST)
public ModelAndView resend(@ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form,
                           final RedirectAttributes ra) {
    final String email = form.getEmail() == null ? "" : form.getEmail().trim();
    ...
    verificationService.resendByEmail(email);
    ra.addFlashAttribute("resendSent", true);
    return new ModelAndView("redirect:/verify-email/sent?email=" + URLEncoder.encode(email, StandardCharsets.UTF_8));
}
```

Problema: a) `ResendVerifyEmailForm` solo aplica `@Size(max=255)` — falta `@NotBlank` y `@Email`, por lo que el controller acepta strings arbitrarios y los repropaga al `?email=` del redirect. b) el handler no usa `@Valid` ni `BindingResult` — se confía en el service para silenciosamente ignorar emails inválidos (`findByEmail` devuelve `Optional.empty`). c) Como mejora defensiva: si la cátedra valida que el form binding respeta JSR-303, este endpoint queda fuera de la convención del resto.

Fix propuesto:
```java
public class ResendVerifyEmailForm {
    @NotBlank
    @Email
    @Size(max = 255)
    private String email;
}

@RequestMapping(value = "/verify-email/resend", method = RequestMethod.POST)
public ModelAndView resend(@Valid @ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form,
                           final BindingResult errors,
                           final RedirectAttributes ra) {
    if (errors.hasErrors()) {
        return new ModelAndView("redirect:/verify-email/sent");
    }
    ...
}
```

Justificación:
- docs/forms-and-validation.md §"Where to validate" — "All input validation belongs in **Form classes**. Use standard `javax.validation` annotations wherever possible (`@NotBlank`, `@Email`, `@Size`, etc.)."
- docs/forms-and-validation.md §"Controller-side rules for forms" — "`BindingResult` MUST be the parameter immediately after `@Valid`".

---

## HALLAZGO [S][6] — `LoginController.register` actualiza `preferredLanguage` desde el `LocaleContextHolder` del actor, no del destinatario (corner-case)

Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:80-89

Código actual:
```java
if (!user.isVerified()) {
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    emailVerificationService.issueToken(user.getId());
    return new ModelAndView("redirect:/verify-email/sent?email=" + ...);
}
```

Problema: en el flujo de "guest registration linked to existing user", la cuenta `existing` posiblemente ya tenía un `preferredLanguage` (por ejemplo el invitee admin que recibió un mail). El nuevo POST `/register` sobreescribe ese language con `locale.toLanguageTag()` del actor (el navegador del que se registra, que es el mismo invitee, así que matchea en este caso particular). El problema real: el bloque sólo corre cuando `!user.isVerified()`, y `registerOrLinkGuest` solo deja `isVerified=false` en el path `existing.isEmpty()` (línea 219-221 de UserServiceImpl) — es decir, usuarios nuevos. Para el caso nuevo, está OK. Pero al combinarse con el HALLAZGO[S][1] (email no normalizado), un usuario que se registra con email en mayúsculas puede generar un user con email no canonizado y locale del request del actor — confunde el debugging.

Fix propuesto: extraer la decisión de "qué locale persistir" al service, junto con el resto de la lógica de registro:
```java
// En UserServiceImpl.createUser (o un nuevo overload que recibe el locale)
public User createUser(String name, String surname, String email, String rawPassword, Locale locale) {
    ...
    user.setPreferredLanguage(locale != null ? locale.toLanguageTag() : "es");
    ...
}
```

Justificación:
- docs/domain-and-layering.md §"Controllers" — "Controllers must not contain business logic. Any rule about prices, rents, users, permissions, publication states, date ranges, or domain decisions belongs in the service layer." La decisión "qué locale del request se persiste en `users.preferred_language` durante el registro" es lógica de negocio (afecta los mails futuros).

---

## HALLAZGO [C][7] — Loggers en `LoginController` y `VerifyEmailController` usan `DEBUG` para eventos que son `INFO` por contrato (regresión vs `docs/logging.md`)

Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:87
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:51,61
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java:43

Código actual:
```java
// LoginController.java:87
LOGGER.debug("Completed guest registration for user id={}", user.getId());

// VerifyEmailController.java:51
LOGGER.debug("Email verified for user id={}", user.getId());

// VerifyEmailController.java:61
LOGGER.debug("Verification resend requested for email={}", email);

// PasswordResetController.java:43
LOGGER.debug("Password reset requested for email={}", form.getEmail());
```

Problema: la sección "When to add a logger" y "Log levels" de `docs/logging.md` indica explícitamente que mutaciones, transiciones de estado y emisión de tokens deben loggearse a `INFO` ("Successful mutations, state transitions, scheduled jobs starting/finishing, emails sent, tokens issued. The default for 'something happened that an admin would want to see in the file.'"). En producción `ar.edu.itba.*` está en `INFO`, así que estos eventos quedan invisibles. Los services equivalentes (UserServiceImpl, EmailVerificationServiceImpl, PasswordResetServiceImpl) sí usan `INFO`, así que la regla está bien aplicada en services pero el controller no aporta. Si se decide loguear en el controller, debe ser `INFO`. Si no, no loguear (el service ya cubre el evento).

Fix propuesto: eliminar los `LOGGER.debug(...)` redundantes en los controllers (ya están cubiertos por el log de service). Si por alguna razón se quiere correlacionar la request HTTP con el efecto, hacer `LOGGER.info(...)`.

Justificación:
- docs/logging.md §"Log levels" — tabla: `INFO` para "Successful mutations, state transitions, scheduled jobs starting/finishing, emails sent, tokens issued." `DEBUG` para "Verbose tracing only useful in dev. Keep these rare — most events should be `INFO` or above."
- docs/anti-patterns.md §"Severidad: error conceptual grave" — "Loguear a nivel `DEBUG` o `INFO` en producción". Esto es la otra cara: si se elige `DEBUG`, el evento desaparece en prod; si el evento es importante (`INFO`), no usar `DEBUG`.

---

## HALLAZGO [C][8] — `UserDetailsService` (custom) name-clash con la interfaz `org.springframework.security.core.userdetails.UserDetailsService`

Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java:18
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:13,35
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:9,29
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:22,41

Código actual:
```java
// webapp.auth.UserDetailsService extends org.springframework.security.core.userdetails.UserDetailsService
public class UserDetailsService implements org.springframework.security.core.userdetails.UserDetailsService {

// LoginController.java
import org.springframework.security.core.userdetails.UserDetailsService;
...
private final UserDetailsService userDetailsService;
```

Problema: la clase del paquete `webapp.auth` se llama `UserDetailsService` — exactamente el mismo nombre que la interfaz de Spring Security. Los archivos consumidores (LoginController, VerifyEmailController, WebAuthConfig) importan la interfaz de Spring Security con el mismo nombre simple, así que cuesta leer si se está inyectando la interfaz Spring (que puede resolver a otra implementación) o la clase concreta del proyecto. Es bug-prone si en el futuro se agrega otra impl. Convención del proyecto: las clases que extienden tipos del framework deberían tener prefijos (`AppUserDetailsService` / `PawUserDetailsService`).

Fix propuesto: renombrar `webapp.auth.UserDetailsService` a `webapp.auth.PawUserDetailsService` (o similar). En los consumidores, inyectar por tipo de interfaz (`org.springframework.security.core.userdetails.UserDetailsService`) — Spring resuelve a la única implementación.

Justificación:
- docs/guidelines.md §"Naming conventions" — "Pick one language for identifiers (Spanish or English) and stick to it. Mixing them in the same interface is a graded error." Aplica también: no reutilizar nombres del framework sin un prefijo del dominio para evitar ambigüedad.
- docs/anti-patterns.md §"Spring stereotype incorrecto" — el estereotipo y el nombre indican el rol semántico; reutilizar el mismo nombre de la interfaz es confuso.

---

## HALLAZGO [C][9] — `LoginController` inyecta `UserDetailsService` para hacer auto-login después del registro — acopla controller al detalle de la sesión

Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:35,88
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:29,52
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java:37-51

Código actual:
```java
// LoginController.java
private final UserDetailsService userDetailsService;
...
AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);
```

Problema: el patrón "auto-login después de POST /register" obliga al controller a recibir `UserDetailsService` + manipular la sesión HTTP (vía `AuthSupport`). Esto puede ser razonable en un Spring 5 sin Boot, pero `AuthSupport.autoLogin` está implementado en el paquete `webapp.controller` (no `webapp.auth`) — debería estar en `webapp.auth`. Además, sería más simple emitir un redirect a `/login?registered` y dejar que el usuario loguee normalmente (especialmente cuando `isVerified=false` ni siquiera se hace autoLogin). Para verificación de email también se hace autoLogin, lo que mezcla "verificación del token" con "creación de sesión" — dos efectos en un solo endpoint.

Fix propuesto: mover `AuthSupport` al paquete `webapp.auth` (es donde docs/security.md autoriza `SecurityContextHolder`). Considerar si el autoLogin es realmente necesario o si redirigir a `/login` con un flash es suficiente.

Justificación:
- docs/security.md §"`SecurityContextHolder` — strict placement rule" — "webapp.auth package | YES (e.g., the success handler, custom filters)". `AuthSupport.autoLogin` manipula `SecurityContextHolder.setContext(...)`, así que pertenece a `webapp.auth`, no a `webapp.controller`.

---

## HALLAZGO [S][10] — `WebAuthConfig` permite `/verify-email/resend` como `permitAll` sin chequear si el caller está autenticado o anónimo

Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:80

Código actual:
```java
.requestMatchers("/verify-email", "/verify-email/sent", "/verify-email/resend").permitAll()
```

Problema: `verify-email/resend` no rate-limita y permite a cualquier anónimo gatillar el envío de un mail a un email arbitrario que esté en la DB. El service implementa cooldown de 60s por usuario (`EmailVerificationServiceImpl.RESEND_COOLDOWN_SECONDS`), lo que mitiga spam por usuario. Pero un atacante puede iterar `?email=victim1@x,victim2@x...` y disparar mails a cualquier usuario no verificado. Cooldown por usuario no bloquea esto. Spring rate limiting no está activado.

Fix propuesto: implementar rate-limit por IP en el filter o bucket-based en el service (e.g., usar `Bucket4j` con `@Value("${app.verify-email.rate-limit}")`). Alternativamente, requerir que el caller envíe el token recibido por mail anteriormente.

Justificación:
- docs/security.md §"Anti-patterns flagged by the cátedra" — implícito en "user-enumeration via timing/response differences" (el service ya hace ese esfuerzo en `resendByEmail`). El rate-limit completa la mitigación.
- docs/anti-patterns.md §"Severidad: error grave" — "Hardcodear URLs en código" — no es exactamente el mismo issue, pero la misma sección habla de la importancia de pensar producción.

---

## ⚠️ Observación O1 — `AuthSupport.autoLogin` escribe el SecurityContext directamente al `HttpSessionSecurityContextRepository` sin invalidar sesión previa

Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java:37-51

Tras registro o tras verify-email, se hace `request.getSession().setAttribute(SPRING_SECURITY_CONTEXT_KEY, context)`. No se llama a `request.getSession().invalidate()` antes para prevenir session fixation. En el contexto del proyecto (Spring 5 + Tomcat) y con `csrf().disable()`, no es explotable trivialmente, pero es una buena práctica. Marcado como observación.

---

## ⚠️ Observación O2 — `EmailVerificationServiceImpl.issueToken` envía mail dentro del `@Transactional`

Archivo: services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:55-60

El método tiene `@Transactional`. Después del `setVerificationToken` (escritura), invoca `emailService.sendEmailVerification(...)` que es `@Async`. Como `@Async` corre en otro thread, no propaga la transacción, así que no hay rollback si la SMTP falla — pero la transacción del thread caller sigue abierta mientras se "encola" la llamada async (cosa rápida en la práctica). El service de mail está bien diseñado, así que esto es solo observación.

---

## ⚠️ Observación O3 — `AdminBootstrap.promoteIfConfigured` corre incluso cuando el email configurado es de un usuario `enabled=false`

Archivo: services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java:37-44

`findByEmail(bootstrapEmail).ifPresentOrElse(user -> promoteToAdmin(0L, user.getId()), ...)` no chequea `user.isEnabled()`. Si el admin bootstrap apunta a un usuario desactivado por error (o por reset), el rol cambia a ADMIN pero el usuario sigue desactivado. La cátedra probablemente no penaliza, pero es contraintuitivo. Observación.

---

## ⚠️ Observación O4 — `User.equals` compara solo por `id`

Archivo: models/src/main/java/ar/edu/itba/paw/models/User.java:200-205

`User.equals()` compara solo por `id`. Dos `User` con `id=null` son iguales — eso causa problemas en `HashSet<User>` para entities transient. Hibernate-OK porque normalmente comparás entities persistidos. Observación porque no es scope crítico de auth.

---

## RESUMEN

- **Total: 10 hallazgos** (0 CRÍTICOS · 3 ALTOS · 3 MEDIOS · 4 BAJOS)
- **Observaciones (⚠️): 4**

### Archivos limpios (sin hallazgos)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java` (salvo HALLAZGO[C][7])
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/LoginForm.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RegisterForm.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ForgotPasswordForm.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResetPasswordForm.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/InviteAdminForm.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ChangePasswordForm.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/NewPasswordMatch.java` + `NewPasswordMatchValidator.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/NewUser.java` + `NewUserValidator.java`
- `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`
- `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java`
- `services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java` (salvo observación O3)
- `webapp/src/main/webapp/WEB-INF/views/auth/login.jsp`
- `webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp`
- `webapp/src/main/webapp/WEB-INF/views/auth/reset-password-invalid.jsp`
- `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp`
- `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-invalid.jsp`
- Migraciones `V5__auth_inline_tokens_and_language.sql`, `V18__add_user_roles.sql`, `V19__replace_user_roles_table_with_users_role_column.sql`, `V24__add_user_deactivation_columns.sql`

### Archivos con issues
- `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java` — [S][1]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java` — [S][2]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java` — [S][2]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java` — [S][2]
- `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp` — [V][3]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/PasswordMatch.java` + `PasswordMatchValidator.java` — [L][4]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RegisterForm.java` — [L][4] (uso de `@PasswordMatch` en lugar de `@PasswordsMatch`)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResendVerifyEmailForm.java` — [C][5]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java` — [C][5], [C][7]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java` — [S][6], [C][7], [C][9]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java` — [C][7]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java` — [C][8]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java` — [C][9]
- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java` — [S][10]
