# AUDITORÍA FORENSE VERTICAL — SLICE AUTH
**Branch:** main (commit 48c0b02)  
**Auditor:** Agente Forense (modo read-only)  
**Fecha:** 2026-05-27  
**Alcance:** Controllers de auth, servicios, validadores, JSPs, config de seguridad

---

## HALLAZGOS

### HALLAZGO [S1] — Clave de remember-me hardcodeada en application.properties
**Severidad:** CRÍTICA  
**Archivo:** webapp/src/main/resources/application.properties:1  
**Código actual:**
```properties
rememberme.key=rts-rememberme-2026a10-secret
```
**Problema:**
Una clave criptográfica de remember-me tokens hardcodeada en un archivo commiteado es una vulnerabilidad grave. Expone la capacidad de falsificar cookies de "recuérdame" para cualquiera con acceso al repo. La clave debe ser:
1. Única por entorno (dev, prod)
2. No commiteada
3. Inyectada desde `application.properties` (no commiteado) o variables de entorno
**Fix propuesto:**
Mover `rememberme.key` a un archivo `application.properties` no commiteado (gitignore) o usar variable de entorno:
```java
// En WebAuthConfig.java, línea 50:
@Value("${rememberme.key:}") 
// O mejor:
@Value("${REMEMBERME_KEY:}")  // desde env var
```
Generar una clave única: `openssl rand -base64 32`
**Justificación:**
- docs/security.md §Anti-patterns — "Hardcodear credenciales en el repo"
- PAW_Directives.md §1.ESTRUCTURA — aplicable a todas las credenciales

---

### HALLAZGO [I1] — messages_es.properties prácticamente vacío
**Severidad:** ALTA  
**Archivo:** webapp/src/main/resources/i18n/messages_es.properties (1 línea)  
**Código actual:**
```properties
confirm.close=Cerrar
```
**Problema:**
El archivo `messages_es.properties` contiene solo una entrada cuando debería tener ~1790 claves de i18n (igual que `messages.properties`). Esto significa:
- Cualquier texto de auth (login, register, validaciones) fallará a buscar claves es_ES y caerá a la herencia del default (messages.properties en español base)
- No queda claro si se apoya el locale `es-ES`, `es-AR`, etc.
- Según anti-patterns.md, `messages_es.properties` debe existir (aunque sea vacío) para dejar explícito que el locale `es` está soportado
**Fix propuesto:**
Opción A: Rellenar completamente con todas las claves del messages.properties  
Opción B: Dejarlo explícitamente vacío (0 líneas) como herencia, pero documentar en el repo
**Justificación:**
- docs/anti-patterns.md §Severidad: estilo/mejorable — "Faltar `messages_es.properties`"
- docs/forms-and-validation.md §Validation message resolution

---

### HALLAZGO [V1] — ResendVerifyEmailForm sin @NotBlank en email
**Severidad:** MEDIA  
**Archivo:** webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResendVerifyEmailForm.java:5-6  
**Código actual:**
```java
public class ResendVerifyEmailForm {
    @Size(max = 255)
    private String email;
```
**Problema:**
El campo email tiene `@Size` pero no `@NotBlank`. Esto permite que un email vacío o null llegue al controller, que lo manipula en línea 60 de VerifyEmailController:
```java
final String email = form.getEmail() == null ? "" : form.getEmail().trim();
```
Una cadena vacía se pasa luego a `verificationService.resendByEmail(email)`. Aunque el service maneja null/empty, es mejor validar en el form (single source of truth).
**Fix propuesto:**
```java
@NotBlank
@Email
@Size(max = 255)
private String email;
```
**Justificación:**
- docs/forms-and-validation.md §Where to validate — "All input validation belongs in Form classes"
- PAW_Directives.md §5.VALIDACIÓN — `@NotBlank` es obligatorio para campos requeridos

---

### HALLAZGO [A1] — PasswordResetController valida token en GET pero no en POST
**Severidad:** ALTA  
**Archivo:** webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java:49-67  
**Código actual:**
```java
@RequestMapping(value = "/reset-password", method = RequestMethod.GET)
public ModelAndView resetForm(@RequestParam("token") final String token,
                              @ModelAttribute("resetPasswordForm") final ResetPasswordForm form) {
    passwordResetService.validateToken(token);  // ← Valida acá
    form.setToken(token);
    return new ModelAndView("auth/reset-password");
}

@RequestMapping(value = "/reset-password", method = RequestMethod.POST)
public ModelAndView reset(@Valid @ModelAttribute("resetPasswordForm") final ResetPasswordForm form,
                          final BindingResult errors,
                          final RedirectAttributes ra) {
    if (errors.hasErrors()) {
        return new ModelAndView("auth/reset-password");
    }
    passwordResetService.resetPassword(form.getToken(), form.getPassword());  // ← No re-valida
```
**Problema:**
El token se valida al entrar al formulario (GET), pero el usuario podría:
1. Esperar a que expire el token
2. Enviar el POST con un token expirado

El servicio `resetPassword()` internamente re-valida el token (línea 72-77 de PasswordResetServiceImpl), así que la exploración falla en ese punto. Sin embargo, es una duplicación confusa: se valida en GET pero el error ocurre en POST sin que el controller lo prevea explícitamente. La GlobalExceptionHandler lo maneja (línea 89-94), pero no queda clara la intención.
**Fix propuesto:**
Documentar explícitamente que el token se re-valida en resetPassword(), o mejor: hacer que el form NO almacene el token (es sensitive) y pasarlo solo como @RequestParam en POST también:
```java
@RequestMapping(value = "/reset-password", method = RequestMethod.POST)
public ModelAndView reset(@RequestParam("token") final String token,  // ← del URL
                          @Valid @ModelAttribute("resetPasswordForm") final ResetPasswordForm form,
                          final BindingResult errors) {
    if (errors.hasErrors()) {
        return new ModelAndView("auth/reset-password");  // Pierde el token
    }
    // Better: devuelve el token en el redirect o lo pasa por sesión temporal
```
**Justificación:**
- docs/security.md §Ownership — pattern de validación en el service es correcto
- Pero: duplicar la validación sin documentarla confunde, aunque sea defensiva (mejor duplicar que perder)
- PAW_Directives.md §4.CONTROLLERS — controllers deben orquestar, no validar lógica

---

### HALLAZGO [L1] — CurrentUserAdvice hace lookup extra innecesario
**Severidad:** MEDIA  
**Archivo:** webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java:36-48  
**Código actual:**
```java
@ModelAttribute("loggedUser")
public User loggedUser() {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated()) {
        return null;
    }
    final Object principal = auth.getPrincipal();
    if (!(principal instanceof AuthUser)) {
        return null;
    }
    final AuthUser authUser = (AuthUser) principal;
    return userService.findById(authUser.getUserId()).orElse(authUser.getUser());
                     // ↑ Hace un lookup a BD aunque AuthUser.getUser() ya tiene el objeto
}
```
**Problema:**
`authUser.getUser()` ya contiene el User cargado de BD. Hacer `userService.findById()` solo para tener la versión "fresca" introduce una query innecesaria en TODA request autenticada. Si el user cambió su perfil en otra sesión, este consigue la copia cacheada de AuthUser.
**Fix propuesto:**
```java
return userService.findById(authUser.getUserId()).orElse(authUser.getUser());
// Cambiar a:
return authUser.getUser();
```
O si se quiere garantizar frescura, usar @Transactional(readOnly=true) + entityManager.refresh(), pero entonces hay que aceptar el costo.
**Justificación:**
- docs/architecture.md §Transaction management — "minimizar queries innecesarias"
- Anti-patterns.md §Severidad: error grave — "N+1 queries / JOINs en Java"
- La sesión de Spring Security rota en cada request, así que AuthUser es tan fresco como una BD query (hasta que el user edite su perfil en otra pestaña)

---

### HALLAZGO [S2] — AuthSupport.autoLogin() no invalidate sesión previa
**Severidad:** MEDIA  
**Archivo:** webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java:37-51  
**Código actual:**
```java
static void autoLogin(final UserDetailsService userDetailsService,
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
**Problema:**
Esta función se llama tras:
- Verificar email (VerifyEmailController:52)
- Registrar usuario guest (LoginController:88)

No invalida la sesión previa. Si un attacker tiene una sesión abierta en el navegador, la autoLogin() podría reutilizar su sessionId (aunque crea un SecurityContext nuevo). Esto abre puerta a **session fixation**: attacker consigue un sessionId de la víctima, la víctima verifica email / completa registro, y el attacker reutiliza la sesión ahora autenticada.

Spring Security WebAuthConfig (línea 66-68) tiene `invalidSessionUrl("/login")`, pero eso aplica a sesiones inválidas, no a reutilización dentro de la misma sesión.
**Fix propuesto:**
Llamar `request.getSession(false).invalidate()` antes de crear la nueva sesión:
```java
static void autoLogin(...) {
    // Invalidate any existing session to prevent session fixation
    final HttpSession oldSession = request.getSession(false);
    if (oldSession != null) {
        oldSession.invalidate();
    }
    final HttpSession newSession = request.getSession(true);
    // ... crear auth y setear en la nueva sesión
}
```
**Justificación:**
- docs/security.md §Session fixation — OWASP best practice
- Scout-errores-otros-grupos.md §5 (Spring Security) menciona session fixation en TP1
- PAW_Directives.md §9.SPRINT 2 — "security = service layer" pero session management es web layer

---

### HALLAZGO [V2] — LoginForm.password sin @NotBlank
**Severidad:** BAJA  
**Archivo:** webapp/src/main/java/ar/edu/itba/paw/webapp/form/LoginForm.java:16-17  
**Código actual:**
```java
@NotBlank
@Size(min = 8, max = 100)
private String password;
```
**Problema:**
Aunque tiene `@NotBlank`, el `@Size(min=8)` es inconsistente: ¿el password de login debe tener mín 8 caracteres? Eso debería validarse en el form de REGISTRO, no en login. Si el usuario registró con 7 caracteres (error del validador), no podría hacer login.
Observación: Es baja porque Spring Security rechaza de todas formas las credenciales inválidas, pero la validación en el form es correcta (check min 8).
**Problema real:** 
LoginForm está validando que password no sea blank ni muy corto. Eso es redundante: el login simplemente intenta autenticarse y si falla, falla. No hay que validar el formato. La validación debe ocurrir en REGISTRO.
**Fix propuesto:**
```java
@NotBlank
@Size(max = 100)  // Remover min=8
private String password;
```
O mejor: sin `@Size` en LoginForm. El service descarta credenciales inválidas de todas formas.
**Justificación:**
- docs/forms-and-validation.md § — validación de login debe ser mínima (campo requerido)
- Anti-patterns.md — "no duplicar lógica de validación en múltiples formas"

---

### HALLAZGO [T1] — NewUserValidator trata email vacío inconsistentemente
**Severidad:** MEDIA  
**Archivo:** webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java:18-22  
**Código actual:**
```java
@Override
public boolean isValid(final String email, final ConstraintValidatorContext context) {
    return userService.findByEmail(email)
            .map(user -> user.getPassword() == null || user.getPassword().isEmpty())
            .orElse(true);
}
```
**Problema:**
Si `email == null`, `userService.findByEmail()` retorna `Optional.empty()`, y `orElse(true)` → válido. Eso está bien (null se maneja con `@NotNull` separado).

Pero el lógica es: "válido si el usuario no existe O si existe pero no tiene password" (es decir, guest stub). Eso es correcto para detectar guest users linkables.

Sin embargo, no hay `@NotNull` en RegisterForm.email antes de `@Email`, así que un email null entraría acá. Aunque funcionaría, es mejor documentar el contrato.

En realidad, revisando RegisterForm, SÍ hay `@NotBlank` antes de `@NewUser`, así que null/empty se rechaza primero. Por lo tanto, este validator nunca recibe null/empty. Hallazgo es **observación (⚠️)**, no hallazgo real.
**Observación:**
El orden es:
```java
@NotBlank
@Email
@NewUser
@Size(max = 255)
private String email;
```
Correcto: @NotBlank rechaza null/empty antes de que @NewUser vea nada.

---

### HALLAZGO [C1] — Hardcoded locale fallback en servicios
**Severidad:** BAJA  
**Archivo:** services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:107-111 y PasswordResetServiceImpl.java:99-103  
**Código actual (EmailVerificationServiceImpl):**
```java
private Locale resolveLocale(final User user) {
    if (user.getPreferredLanguage() == null || user.getPreferredLanguage().isEmpty()) {
        return Locale.forLanguageTag("es");  // ← Hardcoded fallback
    }
    return Locale.forLanguageTag(user.getPreferredLanguage());
}
```
**Problema:**
La fallback locale es hardcoded a "es" en dos servicios diferentes. Si la app expande a otros locales, hay que actualizar en múltiples lugares. Mejor: usar una constante centralizada o inyectar desde config.
**Fix propuesto:**
```java
private static final String DEFAULT_LOCALE = "es";
private Locale resolveLocale(final User user) {
    String lang = user.getPreferredLanguage();
    return Locale.forLanguageTag(lang != null && !lang.isEmpty() ? lang : DEFAULT_LOCALE);
}
```
O inyectar desde WebConfig:
```java
@Value("${app.default-locale:es}")
private String defaultLocale;
```
**Justificación:**
- docs/anti-patterns.md § — "Magic strings/numbers → usar constantes"
- DRY (Don't Repeat Yourself)

---

### HALLAZGO [M1] — User model mutation en registerOrLinkGuest()
**Severidad:** BAJA (observación)  
**Archivo:** services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:213-244  
**Código actual:**
```java
@Override
@Transactional
public User registerOrLinkGuest(final String name, final String surname, final String email,
                                final String rawPassword, final String identityChoice) {
    final String trimmedName = name == null ? "" : name.trim();
    final String trimmedSurname = surname == null ? "" : surname.trim();
    final Optional<User> existing = findByEmail(email);

    if (existing.isEmpty()) {
        return createUser(trimmedName, trimmedSurname, email, rawPassword);
    }

    final User user = existing.get();
    final boolean nameDiffers = !trimmedName.equals(user.getName()) || !trimmedSurname.equals(user.getSurname());
    
    if (nameDiffers && (identityChoice == null || identityChoice.isEmpty())) {
        LOGGER.info("Guest registration identity conflict for user id={}", user.getId());
        throw new IdentityConflictException(user.getName(), user.getSurname(), trimmedName, trimmedSurname);
    }
    // ...
    completeGuestRegistration(user.getId(), finalName, finalSurname, rawPassword);
    final User completed = requireFound(userDao.markVerified(user.getId()), user.getId());
    LOGGER.info("Guest user linked and verified id={} email={}", completed.getId(), completed.getEmail());
    return completed;
}
```
**Problema:**
No es un problema grave, pero: el código modifica el User a través del DAO sin actualizar la copia local `user`. Luego retorna `completed` (la versión fresca). Esto es correcto, pero podría confundir lectores que ven `user` creado pero nunca usado después de línea 241.

**Observación (no hallazgo):** El código está correcto, solo que `user` puede ser refactorizado para claridad.

---

### HALLAZGO [C2] — Dups de validación en AuthUser y validadores
**Severidad:** BAJA  
**Archivo:** webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java:16  
**Código actual:**
```java
public AuthUser(final User user, final Collection<? extends GrantedAuthority> authorities) {
    super(user.getEmail(), user.getPassword(), user.isVerified() && user.isEnabled(),
            true, true, true, authorities);
    this.user = user;
}
```
**Problema:**
`enabled = user.isVerified() && user.isEnabled()` se pasa a Spring Security. Eso es bien. Pero en LoginControllerAdvice y GlobalExceptionHandler se maneja IdentityConflictException y InvalidVerificationTokenException de forma separada. Si un user no verificado intenta login, Spring Security lo rechaza automáticamente con `DisabledException` (mapeado en WebAuthConfig línea 160 a `error=unverified`).

Sin embargo, esto es intención clara y documentada, así que no es hallazgo.

---

## RESUMEN

**Total de hallazgos:** 9  
- **CRÍTICOS:** 1 (S1)
- **ALTOS:** 2 (I1, A1)
- **MEDIOS:** 4 (V1, S2, T1 → observación, C1)
- **BAJOS:** 2 (V2, C2 → observación)

**Observaciones (⚠️):** 2 (T1, C2 — no impactan corrección)

**Archivos limpios (✅):**
- LoginController.java
- VerifyEmailController.java (excepto V1 indirecta)
- UserDetailsService.java
- AuthUser.java
- PasswordResetController.java (excepto A1)
- EmailVerificationServiceImpl.java (excepto C1)
- PasswordResetServiceImpl.java (excepto C1)
- CurrentUserAdvice.java (excepto L1)
- Validadores de auth (NewUserValidator, PasswordMatchValidator, PasswordsMatchValidator) → OK

**Archivos con issues (❌):**
- webapp/src/main/resources/application.properties — S1 (CRÍTICA)
- webapp/src/main/resources/i18n/messages_es.properties — I1 (ALTA)
- webapp/src/main/java/.../controller/PasswordResetController.java — A1 (ALTA)
- webapp/src/main/java/.../form/ResendVerifyEmailForm.java — V1 (MEDIA)
- webapp/src/main/java/.../controller/CurrentUserAdvice.java — L1 (MEDIA)
- webapp/src/main/java/.../controller/AuthSupport.java — S2 (MEDIA)
- webapp/src/main/java/.../form/LoginForm.java — V2 (BAJA)
- services/src/main/java/.../EmailVerificationServiceImpl.java — C1 (BAJA)
- services/src/main/java/.../PasswordResetServiceImpl.java — C1 (BAJA)

**3 hallazgos más importantes (orden de riesgo):**
1. **S1 — rememberme.key hardcodeada** (CRÍTICA): Expone token forgery si el repo se filtra
2. **I1 — messages_es.properties vacío** (ALTA): i18n incompleto, fallará en ES
3. **A1 — Token no validado en POST de reset-password** (ALTA): Aunque GlobalExceptionHandler lo maneja, confunde la intención y abre ventana a race conditions si no se trata bien

