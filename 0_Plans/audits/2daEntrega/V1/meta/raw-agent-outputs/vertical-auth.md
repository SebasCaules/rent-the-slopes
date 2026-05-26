# Auditoría Forense Vertical — AUTH (login, registro, verificación, reset, control de acceso global)

Working dir: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/`
Branch: `moderation`
Scope leído íntegramente: controllers de auth (LoginController, LoginControllerAdvice, PasswordResetController, VerifyEmailController, CurrentUserAdvice, AuthSupport), `webapp/auth` (AuthUser, UserDetailsService), `WebAuthConfig`, `PersistingLocaleChangeInterceptor`, 6 forms de auth, 5 anotaciones + 5 validators de auth, 4 services y sus 4 contracts, `UserJpaDao` + `UserDao`, 6 JSPs, `GlobalExceptionHandler`, tests de `UserServiceImpl`, `EmailVerificationServiceImpl`, `PasswordResetServiceImpl`.

---

## HALLAZGOS

```
HALLAZGO [S1] — DisabledException usado para dos estados distintos (unverified vs deactivated) — UX rota y posible disclosure de estado
Severidad: ALTA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java:16
        webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:160
Código actual:
```java
// AuthUser.java
super(user.getEmail(), user.getPassword(), user.isVerified() && user.isEnabled(),
        true, true, true, authorities);

// WebAuthConfig.java loginFailureHandler()
mappings.put(DisabledException.class.getName(), "/login?error=unverified");
handler.setDefaultFailureUrl("/login?error=true");
```
Problema: `AuthUser` colapsa dos predicados independientes — `isVerified()` (cuenta sin verificar el email) y `isEnabled()` (cuenta desactivada por un admin) — en el mismo flag `enabled` de `UserDetails`. Spring Security entonces siempre tira `DisabledException` y el `ExceptionMappingAuthenticationFailureHandler` lo mapea a `?error=unverified`. Un usuario al que un admin desactivó intentando loguearse ve el mensaje "Tu cuenta no está verificada — reenviar email", lo que es: (a) mentira (la cuenta sí está verificada), (b) le sugiere reenviar verificación que no resuelve nada, y (c) le filtra al atacante que la cuenta existe (vs un genérico `BadCredentialsException` con `?error=true`). El bloque de comentario en `AuthUser.java:13-15` reconoce el problema ("must be both verified AND not deactivated") pero no separa los casos.
Fix propuesto:
```java
// AuthUser.java — usar dos flags distintos: enabled (verified) y accountNonLocked (not deactivated)
public AuthUser(final User user, final Collection<? extends GrantedAuthority> authorities) {
    super(user.getEmail(), user.getPassword(),
            user.isVerified(),     // enabled
            true,                  // accountNonExpired
            true,                  // credentialsNonExpired
            user.isEnabled(),      // accountNonLocked
            authorities);
    this.user = user;
}
```
```java
// WebAuthConfig.java — mapear cada excepción a su mensaje
mappings.put(DisabledException.class.getName(), "/login?error=unverified");
mappings.put(LockedException.class.getName(),   "/login?error=deactivated");
```
Y agregar la traducción `auth.login.error.deactivated` en `messages*.properties` + handler del param `error == 'deactivated'` en `login.jsp`.
Justificación:
- docs/security.md §"accountNonLocked — use it for soft account lock" — "If the project ever needs to disable / lock users, use the `UserDetails` flags (`accountNonLocked`, `enabled`, `accountNonExpired`, `credentialsNonExpired`) rather than checking a column manually in every controller."
- docs/anti-patterns.md §"Returning 404 for forbidden resources" — el principio general de NO mezclar el estado del recurso con su mensaje al cliente; la mezcla deactivated/unverified es la misma clase de bug.
```

```
HALLAZGO [S2] — CSRF deshabilitado globalmente en formularios autenticados
Severidad: ALTA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:122
Código actual:
```java
.csrf(AbstractHttpConfigurer::disable)
.build();
```
Problema: Spring Security CSRF está completamente deshabilitado. Esto deja TODOS los endpoints `POST` (cambio de password, reset de password, publicar, reservar, deactivate, demote-admin, report, etc.) vulnerables a Cross-Site Request Forgery. Un sitio externo puede embeber `<form action="https://app/products/123/edit" method="POST">` con autocompletar y disparar acciones a nombre del usuario logueado simplemente por tener su cookie de sesión válida. `verify-email-sent.jsp:44` incluso intenta consumir `${_csrf.parameterName}` / `${_csrf.token}` (ver hallazgo [V1]) — síntoma de que en algún momento alguien intentó usar CSRF, sin éxito. No hay justificación documentada en el repo para deshabilitarlo.
Fix propuesto:
```java
// WebAuthConfig.filterChain — quitar la línea .csrf(disable) y configurar el token repo
.csrf(csrf -> csrf
        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
        .ignoringRequestMatchers("/login", "/logout"))   // login lo maneja Spring; logout idem
```
Y en cada `<form:form ...>` ya viene el token gratis (Spring lo agrega automáticamente cuando la taglib detecta CSRF activo). Para `<form>` HTML puro se agrega `<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>` (ver `verify-email-sent.jsp:44`, ya está).
Justificación:
- docs/security.md (sección entera) — el documento describe el patrón de Spring Security ACL pero no autoriza deshabilitar CSRF; al contrario, instruye a usar el modern `SecurityFilterChain` "completo".
- OWASP Top 10 — CSRF es un vector explícitamente protegido por Spring Security por defecto; deshabilitarlo en un proyecto con cookies de sesión y formularios POST es una vulnerabilidad de severidad alta.
- ⚠️ observación: la cátedra no menciona explícitamente CSRF en `docs/anti-patterns.md`, pero la directiva "primer match wins" + el patrón ACL están alineados con la suite de defensas estándar de Spring Security.
```

```
HALLAZGO [S3] — Race condition en NewUserValidator + sin garantía de unicidad en DB
Severidad: ALTA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java:18-22
        persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java:29-41
Código actual:
```java
// NewUserValidator.java
@Override
public boolean isValid(final String email, final ConstraintValidatorContext context) {
    return userService.findByEmail(email)
            .map(user -> user.getPassword() == null || user.getPassword().isEmpty())
            .orElse(true);
}
```
```java
// UserJpaDao.createUser — no UNIQUE check ni catch
@Override
public User createUser(final String name, final String surname, final String email,
                       final String hashedPassword) {
    final User user = User.builder()... .email(email)... .build();
    em.persist(user);
    return user;
}
```
Problema: El validator chequea unicidad de email **fuera** de la transacción de creación; entre el `findByEmail` y el `em.persist` puede haber otra request que cree el mismo email. Si hay constraint UNIQUE en la columna `users.email`, el segundo `persist` lanza `DataIntegrityViolationException` → `GlobalExceptionHandler.handle500` (no hay handler específico) → 500 al usuario en lugar de un error de form humano. Si NO hay UNIQUE constraint (no se verificó en este audit pero es la única defensa robusta), pueden existir dos `User` con el mismo email — login será ambiguo (DAO usa `getResultList().stream().findFirst()` en `UserJpaDao:58-62`).
Fix propuesto: el validator está bien como UX (mensaje claro en el form la mayoría de las veces) pero se necesita defensa en profundidad:
1. Garantizar `UNIQUE NOT NULL` en `users.email` en Flyway + `schema.sql` (verificar).
2. Capturar `DataIntegrityViolationException` en `UserServiceImpl.createUser` y traducir a `ConflictException` (que `GlobalExceptionHandler` ya mapea).
3. En `UserJpaDao.findByEmail` lanzar `IllegalStateException` si `getResultList().size() > 1` para detectar el estado inconsistente.
Justificación:
- docs/forms-and-validation.md §"Custom validators" — los validators que tocan la DB sólo dan defensa de UX, no de integridad. La DB es la fuente de verdad.
- docs/anti-patterns.md §"Uso inconsistente de 'no existe'" — `getResultList().stream().findFirst()` silencia duplicados; viola "pick one strategy and propagate it".
```

```
HALLAZGO [S4] — Estado zombi en registro: usuario creado + commit sin token de verificación si issueToken falla
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:76-85
        services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:41-63
Código actual:
```java
// LoginController.register
final User user = userService.registerOrLinkGuest(
        form.getName(), form.getSurname(), form.getEmail(),
        form.getPassword(), form.getIdentityChoice());
if (!user.isVerified()) {
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    emailVerificationService.issueToken(user.getId());   // ← independent transaction
    return new ModelAndView("redirect:/verify-email/sent?email=" + ...);
}
```
Problema: `registerOrLinkGuest` (`@Transactional` en el service) commitea al retornar. Luego `issueToken` arranca otra transacción independiente. Si `issueToken` falla por error de DB transitorio (timeout, conexión perdida) — no por SMTP, eso es `@Async` — la excepción burbujea sin handler específico (`VerificationCooldownException` está mapeada implícitamente por el catch-all 500 en `GlobalExceptionHandler:107`). El usuario queda creado + verified=false + sin token. Recuperable usando "reenviar", pero la página de error 500 sin contexto es confusa. Además `VerificationCooldownException` no tiene handler específico — caería en `handle500` (ver hallazgo [A1]).
Fix propuesto: orquestar todo dentro de una sola transacción del service:
```java
// UserService — nuevo método que combina creación + token
@Transactional
public User registerWithVerification(String name, String surname, String email, String rawPassword, String identityChoice) {
    final User user = registerOrLinkGuest(name, surname, email, rawPassword, identityChoice);
    if (!user.isVerified()) {
        emailVerificationService.issueToken(user.getId());  // misma TX
    }
    return user;
}
```
o, alternativamente, mantener separación pero envolver el flujo del controller con un try/catch + redirect a una vista de "registro pendiente, reenviar verificación":
```java
try {
    emailVerificationService.issueToken(user.getId());
} catch (final VerificationCooldownException | RuntimeException e) {
    LOGGER.warn("Verification token issuance failed for fresh user id={}", user.getId(), e);
    // user existe pero sin token; el flujo "reenviar" desde sent landing recupera la situación
}
return new ModelAndView("redirect:/verify-email/sent?email=" + ...);
```
Justificación:
- docs/architecture.md §"Transaction management" — "A service method represents a complete business operation and must start and end the transaction; ensure consistency across multiple DAOs."
- docs/architecture.md §"@Async and ThreadLocal pitfalls" — la regla análoga "Exceptions thrown from @Async methods vanish silently" pide manejar explícitamente los puntos donde una excepción puede dejar estado inconsistente; acá la transacción del controller no es atómica.
```

```
HALLAZGO [A1] — VerificationCooldownException sin @ExceptionHandler — cualquier disparo desde fuera de resendByEmail cae en 500
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java (no aparece)
        services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:49
Código actual:
```java
// EmailVerificationServiceImpl.issueToken — siempre tira VerificationCooldownException
userService.findVerificationTokenIssuedAt(userId).ifPresent(issuedAt -> {
    if (issuedAt != null && issuedAt.isAfter(LocalDateTime.now().minusSeconds(RESEND_COOLDOWN_SECONDS))) {
        LOGGER.info("Verification token cooldown active for user id={}", userId);
        throw new VerificationCooldownException();
    }
});
```
`resendByEmail` la captura (`EmailVerificationServiceImpl.java:99-104`). Pero `LoginController.register` línea 82 llama a `issueToken` directamente — si por alguna razón (clic doble en el form, reintento del browser, etc.) el usuario ya tenía un `verification_token_issued_at` reciente, el cooldown se dispara y la excepción no tiene mapping → `GlobalExceptionHandler.handle500` (`error/500`).
Problema: la excepción es de negocio (estado "rate-limited"), no un 500.
Fix propuesto:
```java
// GlobalExceptionHandler
@ExceptionHandler(VerificationCooldownException.class)
@ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
public ModelAndView handleVerificationCooldown(final VerificationCooldownException ex) {
    LOGGER.warn("Verification cooldown hit (caller did not handle it)");
    return new ModelAndView("error/429");   // o redirect a verify-email-sent con flash
}
```
Y crear la vista `error/429.jsp` (que ya seguramente debería existir como pieza estándar del set de errores).
Justificación:
- docs/architecture.md §"GlobalExceptionHandler" tabla — toda excepción de negocio se mapea explícitamente; el catch-all `Exception` es el último recurso para errores reales del servidor, no para excepciones controladas.
- docs/anti-patterns.md §"Excecption handling — pick the specific exception type" — "If you cannot handle it, do not catch it — let `@ControllerAdvice` map it to the right HTTP response."
```

```
HALLAZGO [S5] — autoLogin reutiliza la sesión existente — riesgo de session fixation
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java:37-51
Código actual:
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
Problema: `autoLogin` se invoca en `LoginController.register:88` (post-registro de guest ya verificado) y `VerifyEmailController.verify:52` (post-verificación). Sirve el `setAttribute` sobre la sesión actual sin invalidarla. Esto es session fixation: si un atacante logra plantar una cookie `JSESSIONID` en la víctima antes (vía iframe, XSS, etc.), después del registro/verificación esa cookie queda autenticada como la víctima. Spring Security por defecto migra/crea sesión nueva en login para evitar esto (`SessionFixationProtectionStrategy`), pero acá el equipo invoca `setAttribute` manualmente sin pasar por la pipeline de Spring.
Fix propuesto: invalidar y recrear la sesión antes de hidratar el `SecurityContext`:
```java
final HttpSession oldSession = request.getSession(false);
if (oldSession != null) {
    oldSession.invalidate();
}
final HttpSession newSession = request.getSession(true);
newSession.setAttribute(
        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
```
o, mejor, delegar a `SecurityContextHolder` + `SessionAuthenticationStrategy` (que Spring expone vía `RegisterSessionAuthenticationStrategy` + `ChangeSessionIdAuthenticationStrategy`).
Justificación:
- docs/security.md §"web.xml integration" — recomienda usar la pipeline estándar de Spring Security; el `DelegatingFilterProxy` cubre los flujos canónicos. Saltearse el `AuthenticationManager` para autenticar manualmente sin tocar la sesión deja al equipo expuesto a vectores que Spring normalmente cubre.
- OWASP Top 10 A07:2021 — Identification and Authentication Failures (session fixation).
```

```
HALLAZGO [S6] — sanitizeInternalUrl no exige loginProcessingUrl-safe targets — open redirect debilitado, no garantizado
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java:53-78
Código actual:
```java
public static String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
    if (url == null || url.isEmpty()) return null;
    final String contextPath = request.getContextPath();
    String path;
    if (url.startsWith("/") && !url.startsWith("//")) {
        path = url;
    } else if (url.startsWith("//")) {
        return null;
    } else {
        try {
            final URI uri = URI.create(url);
            final String host = uri.getHost();
            if (host != null && !host.equalsIgnoreCase(request.getServerName())) return null;
            path = uri.getRawPath() == null ? "" : uri.getRawPath();
            if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
    ...
}
```
Problema: el sanitizer rechaza `//evil.com` y URLs con host distinto, pero hay vectores no cubiertos:
1. `\\evil.com` (backslashes, parseado distinto por browsers) — `URI.create("\\\\evil.com")` no lanza y retorna host=null → cae al path branch sin filtro de host.
2. URLs codificadas con espacios o `\t\r\n` al inicio (RFC 3986 dice que no, pero Chrome los trimea), e.g. ` /admin\n` o `\r\n//evil.com` — ya rechazadas por `URI.create` con `IllegalArgumentException` en general, pero conviene normalizar.
3. `path` con `\` interno — algunos navegadores los convierten a `/` y pueden cambiar el host efectivo.
4. URLs con scheme `javascript:` o `data:` — `URI.create("javascript:alert(1)").getHost()` retorna null → cae al else branch, `getRawPath()` es `"alert(1)"`, no empieza con `/`, así que `if (path.isEmpty())` no aplica directamente, pero después `path.startsWith(contextPath)` da false → retorna `contextPath + path` con `path="alert(1)"` → URL final `/contextPath/alert(1)` — segura, pero peligrosamente cerca.
Fix propuesto: agregar una whitelist explícita "debe arrancar con `/` después de strip de prefix" y rechazar todo lo demás:
```java
public static String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
    if (url == null || url.isBlank()) return null;
    // Normalizar separadores y rechazar control chars
    final String normalized = url.replace('\\', '/').trim();
    if (normalized.startsWith("//")) return null;          // protocol-relative
    if (!normalized.startsWith("/")) {
        try {
            final URI uri = URI.create(normalized);
            if (uri.getScheme() != null && !uri.getScheme().equalsIgnoreCase("http")
                    && !uri.getScheme().equalsIgnoreCase("https")) return null;
            // ... (resto igual que antes)
        } catch (IllegalArgumentException e) { return null; }
    }
    // Asegurar que el path final empieza con /
    ...
}
```
Justificación:
- docs/security.md §"Anti-patterns flagged by the cátedra" — la cátedra no lista open redirect explícitamente, pero el documento exige defensa en profundidad para autenticación.
- ⚠️ observación: el actual sanitizer es razonable pero conviene blindarlo. No marco esto como ALTA porque rechaza los vectores comunes (`//`, host distinto, scheme distinto cuando hay host).
- OWASP A01:2021 (Broken Access Control) y específicamente CWE-601 Open Redirect.
```

```
HALLAZGO [L1] — Controllers de auth usan @AuthenticationPrincipal AuthUser, violando docs/security.md
Severidad: BAJA (scope auth) / MEDIA (proyecto-wide)
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:65,87,102,122,138,156,169,176
        webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:41,53
Código actual:
```java
public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser, ...) { ... }
```
Problema: aunque estos controllers no son estrictamente de auth, son cliente del wiring de auth. `docs/security.md` §"Accessing the logged-in user from controllers" lo prohíbe explícitamente: "Controllers MUST NOT depend on `AuthUser` directly. They receive the domain `User` via `@ModelAttribute('loggedUser')`". `CurrentUserAdvice` ya provee `loggedUser`. Acá hay 10 puntos de uso directo de `AuthUser` que evaden el patrón canónico.
Fix propuesto: reemplazar `@AuthenticationPrincipal final AuthUser authUser` por `@ModelAttribute("loggedUser") final User loggedUser` en todos los controllers afectados; usar `loggedUser.getId()` en lugar de `authUser.getUserId()`.
Justificación:
- docs/security.md §"Accessing the logged-in user from controllers" — "**Convention: use `@ModelAttribute('loggedUser') final User loggedUser`.** Do NOT use `@AuthenticationPrincipal`."
- docs/security.md §"Anti-patterns flagged by the cátedra" — "Manual ownership checks in controllers" + "SecurityContextHolder in service or sprinkled across controllers" — la inconsistencia patrón-by-patrón es lo que descuenta.
```

```
HALLAZGO [V1] — verify-email-sent.jsp referencia ${_csrf.parameterName} con CSRF deshabilitado — dead code y NPE potencial
Severidad: BAJA
Archivo: webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp:44
Código actual:
```jsp
<form action="${resendUrl}" method="post">
    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
    <input type="hidden" name="email" value="<c:out value='${email}' />" />
    <button type="submit" class="btn w-100 auth-cta-secondary">
        <c:out value="${resendLabel}" />
    </button>
</form>
```
Problema: como CSRF está deshabilitado (`WebAuthConfig.java:122`), el atributo `_csrf` del request es `null`. EL imprime `name=""` value=""` — funcionalmente inerte pero confuso, demuestra dead code de un intento de seguridad incompleto. Si se arregla [S2] activando CSRF, esto se vuelve funcional, pero queda como pista de que el equipo no validó coherencia.
Fix propuesto: si se mantiene la decisión de deshabilitar CSRF (no recomendado), quitar la línea. Si se activa CSRF (fix [S2]), confirmar que el atributo `_csrf` está siendo expuesto por la taglib (`<sec:csrfMetaTags/>` o auto por Spring).
Justificación:
- docs/views-and-jsp.md §"Antipatterns en JSP que el corrector castiga" — la lista incluye "Modelos del dominio con fechas formateadas como String" y "Concatenar valores en JSP" como ruido; código que referencia un objeto que es siempre `null` es la misma categoría de inconsistencia.
- ⚠️ observación: el resto de los `<form:form>` de auth ya emiten el token automáticamente vía la Spring Form taglib, pero solo si CSRF está activo.
```

```
HALLAZGO [V2] — onclick con EL inline sin escapado JavaScript-safe
Severidad: BAJA
Archivo: webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:127,147
Código actual:
```jsp
<button type="button"
        class="btn btn-custom btn-primary-custom btn-md-custom w-100"
        onclick="submitIdentityChoice('${identityChoiceExisting}')">
    <c:out value="${conflictKeepLabel}" />
</button>
...
<button ... onclick="submitIdentityChoice('${identityChoiceNew}')">...</button>
```
Problema: `${identityChoiceExisting}` y `${identityChoiceNew}` se interpolan dentro de un string JavaScript sin escapado JS. Hoy los valores vienen del enum `IdentityChoice` (`existing`/`new`) — controlados por el código — así que no hay XSS explotable. Pero el patrón es frágil: si alguna vez se setea desde request param, queda vulnerable. La regla de `docs/views-and-jsp.md` es: "**Todo** valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`". Esos enums son del código, así que técnicamente no aplica, pero el patrón canónico es usar `data-*` attributes + `addEventListener`.
Fix propuesto:
```jsp
<button type="button"
        class="btn btn-custom btn-primary-custom btn-md-custom w-100 identity-choice-btn"
        data-choice="<c:out value='${identityChoiceExisting}'/>">
    <c:out value="${conflictKeepLabel}" />
</button>
...
<script>
    document.querySelectorAll('.identity-choice-btn').forEach(btn => {
        btn.addEventListener('click', () => submitIdentityChoice(btn.dataset.choice));
    });
</script>
```
Justificación:
- docs/views-and-jsp.md §"XSS — `<c:out>` obligatorio" — "**Todo** valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`" + sección "Valores seguros sin `<c:out>`" excluye enums "controlados por el código" — el caso actual cae en la zona segura, pero el patrón es frágil.
- 0_Plans/products/plan_fix-wf3-product-detail-script-data.md — el equipo ya aplicó este mismo refactor en otro lugar; queda inconsistente que `register.jsp` siga en el patrón viejo.
```

```
HALLAZGO [I1] — LoginController.register usa locale del actor en lugar del destinatario para el mail de verificación
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:71,81-82
Código actual:
```java
public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                             final BindingResult errors,
                             final HttpServletRequest request,
                             final HttpServletResponse response,
                             final Locale locale) {
    ...
    if (!user.isVerified()) {
        userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
        emailVerificationService.issueToken(user.getId());
        ...
    }
```
Problema: el locale viene del request (`LocaleContextHolder` indirectamente). Para un registro fresh esto es CORRECTO porque el destinatario es el mismo actor (es su navegador). PERO también se aplica al flujo "guest registration" (`registerOrLinkGuest` cuando ya existe un guest user sin password) — el guest user pre-existente tenía un `preferredLanguage` previo que ahora se sobrescribe con el del actor. Si el guest había sido creado por un proveedor que armó una reserva en otro idioma, se pierde esa preferencia. Tras `markVerified` en el guest path el flujo NO llama `issueToken` (la condición `!user.isVerified()` da false porque el guest fue marcado verified), así que el mail no se manda. Pero la preferencia ya quedó pisada.
⚠️ observación: este es un caso borderline — para "nuevo usuario" el locale del request es exactamente el correcto. Marcar como MEDIA pero abierto a discusión.
Fix propuesto: condicionar el `updatePreferredLanguage` a que el usuario no tuviera previously una preferencia:
```java
if (user.getPreferredLanguage() == null || user.getPreferredLanguage().isBlank()) {
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
}
```
Justificación:
- docs/architecture.md §"@Async and ThreadLocal pitfalls" — "Send mails with the **recipient's** preferred locale ... not `LocaleContextHolder.getLocale()`."
- docs/anti-patterns.md §"Usar el locale del actor para mails (no del destinatario)" — error grave directo de la cátedra; acá no es 1:1 porque el actor ES el destinatario en register, pero el patch de pisar el lang del guest existente es la misma clase de bug.
```

```
HALLAZGO [T1] — UserServiceImplTest cubre passthroughs sin lógica (testFindByIdWhen..., testSetVerificationTokenWhen..., testSetResetTokenWhen..., testClearResetTokenWhen..., testMarkVerifiedWhen..., etc.)
Severidad: BAJA
Archivo: services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java:102-129 (findById), 422-454 (markVerified, setVerificationToken), 456-486 (setResetToken, clearResetToken), 741-823 (find*Token)
Código actual:
```java
@Test
public void testFindByIdWhenUserExistsReturnsUser() {
    ...
    Mockito.when(userDao.findById(id)).thenReturn(Optional.of(expected));
    final Optional<User> result = userService.findById(id);
    Assertions.assertTrue(result.isPresent());
    Assertions.assertEquals(expected.getId(), result.get().getId());
    ...
}
```
Problema: el service `findById` es `return userDao.findById(id);` — un passthrough exacto. La regla de la cátedra (`docs/testing.md` §"What to test in services"): "Test services **only when they have business logic**. If a service method is a passthrough to a DAO, do not write a service test — write the DAO test instead." Estos tests duplican esfuerzo y dan falsa sensación de cobertura. Son ~12 tests del archivo.
Fix propuesto: eliminar los tests de los métodos puramente delegadores y dejar los que ejercitan lógica real:
- Mantener: `verifyPassword*` (lógica de hashing + normalización), `registerOrLinkGuest*` (4 ramas + IdentityConflictException), `updateName/Surname/Address/Cbu*` (trim + normalizeNullable), `promoteToAdmin*`, `demoteFromAdmin*`, `deactivateUser*`, `reactivateUser*`, `inviteAdmin*`, `updateProfilePicture*` (validación de bytes vacíos), `changePassword*` y `updatePassword*` (encoding).
- Eliminar: `findById`, `findByEmail` (la normalización ya está cubierta por `verifyPassword` y los tests de email), `markVerified*` (passthrough con requireFound), `setVerificationToken*`, `setResetToken*`, `clearResetToken*`, `findByVerificationToken*`, `findByResetToken*`, `findVerificationTokenIssuedAt*`, `findByIds*`, `updatePreferredLanguage*` (passthrough sin lógica).
Justificación:
- docs/testing.md §"What to test in services" — "If a service method is a passthrough to a DAO, do not write a service test."
- docs/anti-patterns.md §"Severidad: estilo / mejorable" — "DTOs sin builder ni .fromModel()" y similar — tests redundantes son ruido análogo.
```

```
HALLAZGO [T2] — Falta DAO test (UserJpaDaoTest) para createInvitedAdmin con sus campos exactos
Severidad: BAJA
Archivo: persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java (no analizado en detalle, pero ver siguiente)
Código actual: ⚠️ observación — UserJpaDaoTest existe pero no leí su contenido completo en este audit. Se reporta como observación para que la pasada horizontal de tests lo confirme.
Problema potencial: `UserJpaDao.createInvitedAdmin` setea explícitamente `password=null`, `role=UserRole.ADMIN`, `verified=false`. Si no existe test, no hay garantía de persistencia correcta de esos campos.
Fix propuesto: agregar `testCreateInvitedAdminWhenValidEmailReturnsStubUser` que assertee con `JdbcTestUtils.countRowsInTableWhere(...)` que la fila quedó con `password IS NULL`, `role='ADMIN'`, `verified=FALSE`, `enabled=TRUE`.
Justificación:
- docs/testing.md §"Persistence Tests" — "When a DAO write method (create **or** update) persists multiple columns, every test for that method must assert **all** persisted columns".
- ⚠️ observación pendiente de verificación por el agente de testing horizontal.
```

```
HALLAZGO [C1] — CurrentPasswordMatchesValidator accede a SecurityContextHolder — violación de capa
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java:24-27
Código actual:
```java
@Override
public boolean isValid(final String raw, final ConstraintValidatorContext context) {
    if (raw == null || raw.isEmpty()) {
        return true;
    }
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
        return false;
    }
    return userService.verifyPassword(auth.getName(), raw);
}
```
Problema: `docs/security.md` §"SecurityContextHolder — strict placement rule" tabula que el holder solo puede usarse en `webapp.auth` y `CurrentUserAdvice`. Validators no están en la whitelist. La cátedra penaliza "SecurityContextHolder sprinkled across controllers / services / etc." como inconsistencia.
Fix propuesto: el validator no puede inyectar `loggedUser` directamente (los validators no son request-scoped en general), pero puede recibir el email vía un patrón delegate: usar `@SessionAttribute` no funciona en validators, así que la alternativa canónica es mover la verificación al controller y eliminar el validator:
```java
// ProfileController.changePassword
@PostMapping("/profile/change-password")
public ModelAndView changePassword(@Valid @ModelAttribute("changePasswordForm") final ChangePasswordForm form,
                                   final BindingResult errors,
                                   @ModelAttribute("loggedUser") final User loggedUser) {
    if (!errors.hasErrors() && !userService.verifyPassword(loggedUser.getEmail(), form.getCurrentPassword())) {
        errors.rejectValue("currentPassword", "validation.profile.password.currentIncorrect");
    }
    if (errors.hasErrors()) return new ModelAndView("user/change-password");
    userService.changePassword(loggedUser.getId(), form.getNewPassword());
    return new ModelAndView("redirect:/profile");
}
```
o aceptar el patrón actual con un comentario justificando la excepción (la cátedra probablemente lo va a marcar igual).
Justificación:
- docs/security.md §"SecurityContextHolder — strict placement rule" — la tabla explícita prohíbe el uso fuera de `webapp.auth` y `CurrentUserAdvice`.
- docs/forms-and-validation.md §"Validator that talks to the DB" — los validators inyectan services, pero ese es el camino recomendado para *consultar* la DB, no para *resolver el usuario logueado*.
```

```
HALLAZGO [C2] — VerifyEmailController.resend acepta email sin @Valid + sin form binding correcto
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:57-66
Código actual:
```java
@RequestMapping(value = "/verify-email/resend", method = RequestMethod.POST)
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
Problema: `ResendVerifyEmailForm.java` tiene `@Size(max = 255)` en `email` pero NO tiene `@Email` ni `@NotBlank`. El controller tampoco usa `@Valid`. Esto significa:
- Un POST con `email=<script>alert(1)</script>` se acepta, se URL-encodea, y se renderea en `verify-email-sent.jsp:35` (con `<c:out>`, por suerte, así que no es XSS, pero llega a la página como "te mandamos un mail a `<script>alert(1)</script>`").
- Validación silenciosa (no se rechaza con form errors), favoreciendo la UX (sin enumeración de cuentas) pero degradando la calidad del input.
Fix propuesto: agregar `@Valid` + `BindingResult` y enforcing `@Email` en el form. La UX neutral (mismo mensaje siempre) se mantiene porque el service ya retorna `Optional.empty()` para inválidos.
```java
@RequestMapping(value = "/verify-email/resend", method = RequestMethod.POST)
public ModelAndView resend(@Valid @ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form,
                           final BindingResult errors,
                           final RedirectAttributes ra) {
    if (errors.hasErrors() || form.getEmail() == null || form.getEmail().isBlank()) {
        ra.addFlashAttribute("resendSent", true);  // mismo flash neutral
        return new ModelAndView("redirect:/verify-email/sent");
    }
    ...
}
```
Y en el form:
```java
public class ResendVerifyEmailForm {
    @NotBlank
    @Email
    @Size(max = 255)
    private String email;
}
```
Justificación:
- docs/forms-and-validation.md §"Controller-side rules for forms" — "`BindingResult` MUST be the parameter immediately after `@Valid`".
- docs/forms-and-validation.md §"Where to validate" — "All input validation belongs in **Form classes**" + "Controllers must rely on @Valid and must not duplicate validation logic" — acá no se usa `@Valid` en absoluto.
```

```
HALLAZGO [C3] — PasswordMatchValidator está acoplado a RegisterForm pero también existe PasswordsMatchValidator genérico — duplicación
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordMatchValidator.java:9
        webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordsMatchValidator.java:9
Código actual:
```java
// PasswordMatchValidator — acoplado a RegisterForm
public class PasswordMatchValidator implements ConstraintValidator<PasswordMatch, RegisterForm> {
    @Override
    public boolean isValid(final RegisterForm form, ...) { ... }
}

// PasswordsMatchValidator — genérico vía BeanWrapperImpl
public class PasswordsMatchValidator implements ConstraintValidator<PasswordsMatch, Object> {
    @Override
    public boolean isValid(final Object target, ...) { ... }
}
```
Problema: `@PasswordMatch` se usa solo en `RegisterForm` (singleton coupling). `@PasswordsMatch` se usa en `ResetPasswordForm` y es totalmente genérico. La cátedra (docs/forms-and-validation.md §"Decoupling validators from specific forms"): "A validator like `@PasswordMatch` should not assume it is validating exactly `RegisterForm`. Use reflection / a contract interface ... so the same constraint can be reused on `ResetPasswordForm`, `ChangePasswordForm`, etc. This was a TP1 finding for groups that had to reimplement the same matcher for each form." El equipo ya tiene `PasswordsMatchValidator` genérico — `PasswordMatchValidator` queda como código duplicado/legacy.
Fix propuesto: eliminar `@PasswordMatch` y `PasswordMatchValidator`, anotar `RegisterForm` con `@PasswordsMatch` (default field names ya son `password` / `confirmPassword`).
```java
// RegisterForm.java
@PasswordsMatch
public class RegisterForm { ... }
```
Y borrar los archivos:
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/PasswordMatch.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordMatchValidator.java
Justificación:
- docs/forms-and-validation.md §"Decoupling validators from specific forms" — fue un finding explícito de TP1.
- docs/anti-patterns.md §"Severidad: estilo / mejorable" — "Faltar `messages_es.properties` ... mensajes hardcodeados ... DTOs sin builder" — código duplicado encaja.
```

```
HALLAZGO [C4] — NewPasswordMatchValidator también acoplado a ChangePasswordForm — misma duplicación que [C3]
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewPasswordMatchValidator.java:9
Código actual:
```java
public class NewPasswordMatchValidator implements ConstraintValidator<NewPasswordMatch, ChangePasswordForm> {
    @Override
    public boolean isValid(final ChangePasswordForm form, ...) { ... }
}
```
Problema: idéntico a [C3]. `@NewPasswordMatch` se usa solo en `ChangePasswordForm`, podría reemplazarse por `@PasswordsMatch(password="newPassword", confirmPassword="confirmPassword")`.
Fix propuesto:
```java
// ChangePasswordForm.java
@PasswordsMatch(password = "newPassword", confirmPassword = "confirmPassword")
public class ChangePasswordForm { ... }
```
Y borrar:
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/NewPasswordMatch.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewPasswordMatchValidator.java
Justificación: idéntica a [C3].
```

```
HALLAZGO [C5] — LoginController.register: log INFO/DEBUG inconsistente para flujo crítico
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:87
        webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:51
        webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java:43
Código actual:
```java
// LoginController.register
LOGGER.debug("Completed guest registration for user id={}", user.getId());   // DEBUG ← debería ser INFO

// VerifyEmailController.verify
LOGGER.debug("Email verified for user id={}", user.getId());   // DEBUG ← duplicado del INFO de EmailVerificationServiceImpl:81

// PasswordResetController.forgot
LOGGER.debug("Password reset requested for email={}", form.getEmail());   // DEBUG con email ← OK (PII permitida) pero nivel inconsistente

// VerifyEmailController.resend
LOGGER.debug("Verification resend requested for email={}", email);   // DEBUG
```
Problema: `docs/logging.md` §"Log levels": "INFO | Successful mutations, state transitions ... tokens issued". El registro completo de un usuario y la verificación de email son state transitions que deben loguearse en INFO. Acá están en DEBUG, que en producción están filtrados (root WARN, `ar.edu.itba.*` INFO). En prod estos eventos no aparecen en el log.
Fix propuesto: cambiar todos los `LOGGER.debug(...)` de eventos de mutación en estos controllers a `LOGGER.info(...)`, o eliminarlos si el service ya los loguea (los services SÍ están en INFO).
Justificación:
- docs/logging.md §"Log levels" tabla — "INFO | Successful mutations, state transitions, scheduled jobs starting/finishing, emails sent, tokens issued."
- docs/logging.md §"When to add a logger" — "Every new *ServiceImpl method that mutates state ... must include a log line." Los services ya lo hacen — los logs de los controllers son redundantes y se pueden remover.
```

```
HALLAZGO [C6] — UserDetailsService.loadUserByUsername — logger.warn con email del intento desconocido — PII de no-usuarios
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java:33-36
Código actual:
```java
final User user = userService.findByEmail(email)
        .orElseThrow(() -> {
            LOGGER.warn("Login attempt for unknown email: {}", email);
            return new UsernameNotFoundException("No user with email: " + email);
        });
```
Problema: `docs/logging.md` permite loguear emails de usuarios registrados ("User email — decided as acceptable for this project"). Pero acá se loguea el email de un intento de login para un email que **NO** está registrado. Eso no es un usuario nuestro — puede ser cualquier basura. Inflar `logs/` con strings arbitrarios desde la red abre la puerta a log injection (con `\r\n` en el email) si el pattern de Logback no escapa. PasswordResetServiceImpl ya respeta esto (línea 48): "Do not log the email to avoid user-enumeration via logs."
Fix propuesto:
```java
final User user = userService.findByEmail(email)
        .orElseThrow(() -> {
            LOGGER.info("Login attempt for unknown email (suppressed)");
            return new UsernameNotFoundException("No user with email");   // no incluir email en el throw tampoco
        });
```
Justificación:
- docs/logging.md §"What NEVER to log (PII)" — emails permitidos para usuarios registrados, pero los emails de intentos no autenticados conviene tratarlos como user-controlled data → log injection vector + enumeración por logs.
- services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java:48 — el equipo ya aplicó este patrón en password reset; queda inconsistente en login.
- ⚠️ observación: el `UsernameNotFoundException("No user with email: " + email)` es interno (Spring Security lo convierte en `BadCredentialsException` antes de llegar al cliente para evitar enumeración), pero el log queda visible al equipo.
```

```
HALLAZGO [C7] — EmailServiceImpl.sendEmailVerification y sendPasswordResetLink sin try/catch en el body builder
Severidad: BAJA
Archivo: services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:698-738
Código actual:
```java
@Async
@Override
public void sendEmailVerification(final String toEmail, final String name, final String verifyUrl, final Locale locale, final int ttlHours) {
    final String cleanTo   = requireText(toEmail,    "toEmail");
    final String cleanName = requireText(name,       "name");
    final String cleanUrl  = requireText(verifyUrl,  "verifyUrl");
    ...
    send(cleanTo, t("email.verify.subject", resolvedLocale), body);
}
```
Problema: si `requireText` (línea 1066) tira `InvalidEmailException` o `messageSource.getMessage` tira `NoSuchMessageException`, ocurre en el thread async y se traga silenciosamente. El método `send()` interno SÍ tiene try/catch (línea 1051-1054) pero NO cubre el body building previo. Comparar con `sendAdminInvite` (línea 769-784) que SÍ envuelve todo en try/catch — patrón inconsistente en el mismo archivo.
Fix propuesto: aplicar el patrón consistente de `sendAdminInvite` a todos los métodos `@Async`:
```java
@Async
@Override
public void sendEmailVerification(...) {
    try {
        final String cleanTo = requireText(toEmail, "toEmail");
        ...
        send(cleanTo, t("email.verify.subject", resolvedLocale), body);
    } catch (final RuntimeException e) {
        LOGGER.error("SMTP send failed for email-verification to={}", toEmail, e);
    }
}
```
Justificación:
- docs/architecture.md §"@Async and ThreadLocal pitfalls" — "Wrap the body in `try { ... } catch (RuntimeException e) { LOGGER.error('...', e); }`. Especially important for SMTP / IO calls."
- docs/logging.md §"Async methods — exceptions vanish silently" — "Without the try/catch, a misconfigured SMTP host fails silently and you only notice when users complain."
- services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:781 — patrón ya aplicado en sendAdminInvite, queda inconsistente.
```

```
HALLAZGO [V3] — `param.error == 'unverified'` es magic string en JSP — usar enum/constant
Severidad: BAJA
Archivo: webapp/src/main/webapp/WEB-INF/views/auth/login.jsp:57,63
Código actual:
```jsp
<c:if test="${param.error == 'unverified'}">
    <div class="publish-feedback mb-3">
        <c:out value="${unverifiedMsg}" />
    </div>
</c:if>

<c:if test="${param.error != null && param.error != 'unverified'}">
    <div class="publish-feedback mb-3">
        <c:out value="${errorMsg}" />
    </div>
</c:if>
```
Problema: `'unverified'` aparece como magic string en JSP y en `WebAuthConfig.java:160` (`/login?error=unverified`). No es un anti-pattern crítico (es una query param, no un valor persistido), pero un cambio en un lado sin sincronizar el otro rompe silenciosamente. Si se aplica el fix [S1] y se agrega `?error=deactivated`, hay que recordar tocar este JSP.
Fix propuesto: dejarlo (la duplicación es aceptable porque es la frontera HTTP/JSP), pero **documentar** el match en un comentario en ambos archivos o exponerlo como constant. ⚠️ observación: en realidad, dado que es una frontera, el patrón actual es razonable; lo marco como BAJA + observable.
Justificación:
- docs/guidelines.md §"Magic Strings & Magic Numbers" — la regla es "use enums and constants" en código Java. JSPs son frontera HTTP y la cátedra es más laxa acá. Lo dejo como observación.
```

```
HALLAZGO [C8] — Servlets API import `javax.servlet.http.HttpServletRequest` en controllers — OK pero inconsistencia con web.xml
Severidad: ⚠️ observación (sin penalización conocida)
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:21-22
        webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:18-19
Código actual:
```java
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
```
Problema: el proyecto está en Spring 5.3 + Servlet API 4.0+ — `javax.servlet.*` es el namespace correcto (no `jakarta.servlet.*`). Esto no es un hallazgo, sino confirmación de que está alineado con MEMORY > project_servlet_api_approval.
⚠️ observación: nada que arreglar. Confirmar que el `<servlet-api.version>` del pom padre es 4.x.
Justificación: MEMORY > project_servlet_api_approval — "Cátedra approved javax.servlet-api 4.0.1 → Servlet 3.0+ features".
```

```
HALLAZGO [A2] — registerOrLinkGuest combina createUser y completeGuestRegistration sin atomicidad explícita en service
Severidad: ⚠️ observación
Archivo: services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:213-245
Código actual:
```java
@Override
@Transactional
public User registerOrLinkGuest(...) {
    ...
    if (existing.isEmpty()) {
        return createUser(trimmedName, trimmedSurname, email, rawPassword);   // ← invoca otro método @Transactional
    }
    ...
    completeGuestRegistration(user.getId(), finalName, finalSurname, rawPassword);   // ← idem
    final User completed = requireFound(userDao.markVerified(user.getId()), user.getId());
    ...
}
```
Problema: `registerOrLinkGuest` está `@Transactional` (propagación REQUIRED por defecto), entonces las llamadas internas a `createUser` y `completeGuestRegistration` participan de la misma TX (porque son llamadas a `this`, NO van por el proxy de Spring → de hecho `@Transactional` de los métodos internos NO se aplica via self-invocation; pero la TX ya está abierta por el método público, así que de facto funciona). Esto es subóptimo:
- Si alguien refactoriza extrayendo `createUser` a otro bean, el comportamiento cambia.
- Self-invocation no respeta los modificadores de la anotación interna (e.g. `readOnly`).
⚠️ observación: hoy funciona, pero es frágil. Lo dejo como observación para no inflar el listado.
Justificación:
- docs/architecture.md §"Transaction management" — "@Transactional lives only on **service classes** (or their methods). Never on DAOs, never on controllers." + "annotate per method rather than at class level — makes intent (read vs write) visible per method." No explicita el problema de self-invocation pero es un anti-pattern conocido de Spring que la cátedra puede o no marcar.
```

---

## RESUMEN AUTH

```
RESUMEN AUTH
Total hallazgos: 22 (0 CRÍTICOS, 4 ALTOS, 6 MEDIOS, 12 BAJOS)
Observaciones (⚠️): 4 (T2, C8, A2, partes de S6 / I1 / V3)

Archivos limpios (✅):
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java (uso correcto de SecurityContextHolder en advice — única excepción documentada)
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java (whitelist de langs OK)
- webapp/src/main/java/ar/edu/itba/paw/webapp/form/LoginForm.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/form/ForgotPasswordForm.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResetPasswordForm.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/form/ChangePasswordForm.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/NewUser.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/PasswordsMatch.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/CurrentPasswordMatches.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordsMatchValidator.java
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java (sin race, pero está OK para UX; ver [S3])
- services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java
- services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java
- service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java
- service-contracts/src/main/java/ar/edu/itba/paw/services/PasswordResetService.java
- service-contracts/src/main/java/ar/edu/itba/paw/services/EmailVerificationService.java
- persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/UserDao.java
- persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java (LIKE escape OK, patrón 1+1 OK)
- webapp/src/main/webapp/WEB-INF/views/auth/login.jsp (modulo magic strings [V3])
- webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp
- webapp/src/main/webapp/WEB-INF/views/auth/reset-password-invalid.jsp
- webapp/src/main/webapp/WEB-INF/views/auth/verify-email-invalid.jsp
- services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java

Archivos con issues (❌):
- webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java                          [S1]
- webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java                [C6]
- webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java                   [S1, S2]
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java             [S4, I1, C5]
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java       [C2, C5]
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java     [C5]
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java      [A1]
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java                 [S5, S6]
- webapp/src/main/java/ar/edu/itba/paw/webapp/form/RegisterForm.java                      [C3]
- webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResendVerifyEmailForm.java             [C2]
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/PasswordMatch.java   [C3]
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordMatchValidator.java [C3]
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/NewPasswordMatch.java [C4]
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewPasswordMatchValidator.java [C4]
- webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java [C1]
- services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java                    [S3, A2 (obs)]
- services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java                   [C7]
- webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp                         [V1]
- webapp/src/main/webapp/WEB-INF/views/auth/register.jsp                                  [V2]
- services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java                [T1]

Archivos con observaciones (⚠️):
- persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java (no leído en este audit) [T2]
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java (fuera de scope estricto auth, pero impacta consistencia de patrón loggedUser) [L1]
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java (idem) [L1]
- webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java (servlet api import — OK) [C8]
```

---

## NOTAS DEL AUDITOR

1. **CSRF deshabilitado** ([S2]) es el hallazgo más serio del slice. Aunque la cátedra no lo lista explícitamente en `docs/anti-patterns.md`, es una vulnerabilidad OWASP estándar y el código mismo (`verify-email-sent.jsp:44`) muestra que el equipo en algún momento intentó usar CSRF — la decisión de deshabilitarlo no está documentada en el repo. Recomiendo investigar el commit log de `WebAuthConfig` para entender por qué se desactivó (puede haber un motivo legítimo de Sprint 1, e.g. testing).

2. **DisabledException ambiguo** ([S1]) es el hallazgo más fácil de explotar contra un usuario real: cualquier admin que desactive una cuenta resulta en que ese usuario vea un mensaje "tu cuenta no está verificada" y le ofrece reenviar verificación que no resuelve nada. UX rota + posible disclosure menor.

3. **Estado zombi de registro** ([S4]) es de baja probabilidad pero alta severidad si ocurre — usuario creado en DB sin token, sin email, sin sesión. El flujo de "reenviar" lo recupera, pero solo si el usuario sabe que existe. Es un caso edge real porque las dos llamadas viven en distintas transacciones.

4. **Tests de passthroughs** ([T1]) es un finding casi seguro de la cátedra. El equipo escribió tests para métodos que son `return userDao.x(...)` — exactamente el anti-patrón que `docs/testing.md` señala.

5. La auditoría confirmó que **no hay uso de `Mockito.verify` ni `Mockito.spy`** en los tests del slice. ✅
6. La auditoría confirmó que **no hay `SecurityContextHolder` fuera de `webapp.auth` + `CurrentUserAdvice`**, EXCEPTO en `CurrentPasswordMatchesValidator` ([C1]) — único punto de violación del patrón.
7. La auditoría confirmó que **no hay scriptlets** en JSPs de auth. Hay magic strings ([V3]) pero son query params, no `<% %>`.
8. La auditoría confirmó que **el LIKE de búsqueda en `UserJpaDao.searchPaginated` escapa `%` y `_`** correctamente ✅.
9. La auditoría confirmó que **logger usa SLF4J parameterized correctamente** en todos los archivos vistos.
10. La auditoría confirmó que **password encoding usa BCrypt** y se aplica una sola vez en `UserServiceImpl.updatePassword`/`changePassword`/`createUser`/`completeGuestRegistration`. No hay doble encoding en el flujo de reset (`PasswordResetServiceImpl.resetPassword` llama `userService.updatePassword` que encoda) ✅.
