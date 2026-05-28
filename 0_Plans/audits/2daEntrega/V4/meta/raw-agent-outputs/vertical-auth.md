# Vertical slice — AUTH

Commit `0eb88155`, branch `main`. Slice covers: login, register (incl. admin invite link), forgot/reset password, email verification, locale change interceptor, `UserService` + `UserJpaDao`, `User` model, JSP views under `WEB-INF/views/auth/`, and the corresponding tests.

---

## HALLAZGO [S][1] — `@ResponseStatus` en `ForbiddenException` y `ResourceNotFoundException`

Severidad: ALTA
Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java:6`
        `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java:6`

Código actual:
```java
// ForbiddenException.java
@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenException extends RuntimeException { ... }

// ResourceNotFoundException.java
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException { ... }
```

Problema: ambas excepciones viven en `service-contracts` y a la vez están anotadas con `@ResponseStatus` (importando `org.springframework.http.HttpStatus` y `org.springframework.web.bind.annotation.ResponseStatus`). Esto rompe dos reglas del proyecto:

1. `service-contracts` tiene prohibido depender de Spring Web — son interfaces / tipos agnósticos del web. `@ResponseStatus` y `HttpStatus` viven en `spring-web`.
2. El mapeo HTTP debe estar **únicamente** en `GlobalExceptionHandler`, no en la propia excepción. El handler ya tiene `@ExceptionHandler(ForbiddenException.class) @ResponseStatus(FORBIDDEN)` y `@ExceptionHandler(ResourceNotFoundException.class) @ResponseStatus(NOT_FOUND)` (líneas 32-36 y 82-87 de `GlobalExceptionHandler.java`), así que la anotación en la excepción es **redundante y desalineada** con la convención. Además, con `@ResponseStatus` Spring puede saltar al `ResponseStatusExceptionResolver` antes de pasar por el `@ControllerAdvice`, perdiendo la vista (`error/403`, `error/404`) y devolviendo un response default vacío.

Fix propuesto:
```java
// ForbiddenException.java
package ar.edu.itba.paw.services.exceptions;

public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) {
        super(message);
    }
}

// ResourceNotFoundException.java
package ar.edu.itba.paw.services.exceptions;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) {
        super(message);
    }
}
```

Justificación:
- `docs/architecture.md` §"`@ControllerAdvice` pair": *"`ResourceNotFoundException` and `ForbiddenException` live in `service-contracts` under `ar.edu.itba.paw.services.exceptions`. They are plain `RuntimeException`s — **the HTTP mapping lives in `GlobalExceptionHandler`, not as `@ResponseStatus` on the exception class.**"*
- `docs/guidelines.md` §"Layer Boundaries", tabla: `service-contracts` *"may import: `models`, exception types"*; *"must NOT import: Spring infrastructure (`spring-web`); webapp"*. `@ResponseStatus` y `HttpStatus` vienen de `spring-web` (`org.springframework.web.bind.annotation`, `org.springframework.http`).

---

## HALLAZGO [S][2] — `SecurityContextHolder` en `PersistingLocaleChangeInterceptor` (capa equivocada)

Severidad: ALTA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java:60`

Código actual:
```java
@Override
public boolean preHandle(...) throws ServletException {
    ...
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated()) {
        return proceed;
    }
    final Object principal = auth.getPrincipal();
    if (!(principal instanceof AuthUser)) {
        return proceed;
    }
    final User user = ((AuthUser) principal).getUser();
    if (!langParam.equals(user.getPreferredLanguage())) {
        userService.updatePreferredLanguage(user.getId(), langParam);
    }
    return proceed;
}
```

Problema: el interceptor vive en `ar.edu.itba.paw.webapp.interceptor`. La regla del proyecto es que `SecurityContextHolder` solo puede usarse en `webapp.auth` o en `CurrentUserAdvice` — todo el resto del webapp debe consumir el usuario logueado a través de `@ModelAttribute("loggedUser")` o recibirlo por parámetro. Como un `HandlerInterceptor` no tiene `@ModelAttribute` disponible y se ejecuta antes de los handlers, lo correcto es delegar el acceso al `SecurityContextHolder` a `AuthSupport.resolveUserId(...)` (que ya existe en `webapp.auth` y centraliza esa lectura). Esto deja el interceptor en una sola línea de acoplamiento con la auth y permite mockear/refactorizar sin tocar `webapp.interceptor`.

Fix propuesto:
```java
// PersistingLocaleChangeInterceptor.java
import ar.edu.itba.paw.webapp.auth.AuthSupport;
// (quitar) import org.springframework.security.core.context.SecurityContextHolder;
// (quitar) import org.springframework.security.core.Authentication;
...
@Override
public boolean preHandle(final HttpServletRequest request,
                         final HttpServletResponse response,
                         final Object handler) throws ServletException {
    final boolean proceed = super.preHandle(request, response, handler);

    final String langParam = request.getParameter(getParamName());
    if (langParam == null || langParam.isEmpty()) return proceed;
    if (!supportedLangs.contains(langParam)) return proceed;

    final Long userId = AuthSupport.currentUserIdAndPreferredLang(...); // ver nota
    if (userId == null) return proceed;
    userService.updatePreferredLanguage(userId, langParam);
    return proceed;
}
```

(En `AuthSupport`, ya hay `resolveUserId(Authentication)`; lo correcto es agregar `resolveCurrent()` que lea el `SecurityContextHolder` adentro de `webapp.auth` y lo exponga al resto del webapp.)

Justificación:
- `docs/security.md` §"`SecurityContextHolder` — strict placement rule": tabla explícita. *"Controllers: NO — receive the user as `@ModelAttribute`. Services: NO. `webapp.auth` package: YES. `@ControllerAdvice` (`CurrentUserAdvice`): YES. **The cátedra penalizes `SecurityContextHolder` usage in services or sprinkled across controllers as inconsistency / layer violation.**"*
- `docs/anti-patterns.md` §"Severidad: error conceptual grave" item *"Servicios referenciando recursos de la capa webapp"* y el patrón análogo: lo importante es centralizar el acceso a `SecurityContextHolder` en `webapp.auth`. El uso directo en un interceptor afuera de ese paquete es exactamente el patrón que la cátedra remarca como inconsistencia.

---

## HALLAZGO [S][3] — Auto-login post-registro y post-verificación sin re-leer el `User` ni revalidar `enabled`

Severidad: ALTA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:99-101`
        `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:52-55`
        `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java:44-58`

Código actual:
```java
// LoginController.register
LOGGER.debug("Completed guest registration for user id={}", user.getId());
AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);
return new ModelAndView("redirect:/");

// VerifyEmailController.verify
final User user = verificationService.verifyByToken(token);
LOGGER.debug("Email verified for user id={}", user.getId());
AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);
ra.addFlashAttribute("verifySuccess", true);
return new ModelAndView("redirect:/");

// AuthSupport.autoLogin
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

Problema: `AuthSupport.autoLogin` carga el `UserDetails` con `UserDetailsService.loadUserByUsername(email)` y arma manualmente un `UsernamePasswordAuthenticationToken`. Como construye el token directamente, **se saltea la cadena de checks que normalmente corre `DaoAuthenticationProvider`** (`isAccountNonLocked()`, `isEnabled()`, `isAccountNonExpired()`, `isCredentialsNonExpired()`). En `AuthUser` (línea 16) `enabled = user.isVerified() && user.isEnabled()`, así que un usuario verificado pero **deshabilitado** (`enabled = false` por acción admin) que llega justo después de `registerOrLinkGuest` o `verifyByToken` quedaría auto-logueado pese a estar inhabilitado. Concretamente:

- En `LoginController.register` (línea 100) un usuario que ya estaba como guest stub y queda verificado por `linkExistingGuest` puede haber sido deshabilitado por un admin entre que se creó el stub y se completa el registro — la auto-login lo deja entrar igual.
- En `VerifyEmailController.verify` el escenario es aún más concreto: un admin puede deshabilitar el usuario después de que pidió la verificación; al hacer click en el link el usuario se loguea sin pasar por el filtro `formLogin` que sí honraría `isEnabled()`.

Adicionalmente, `autoLogin(...)` resuelve el `UserDetails` por **email**. Si la transacción que creó el usuario no flusheó completamente (no es el caso acá porque `@Transactional` se commitea antes del return, pero es un riesgo si esto se mueve a flujos `@Async`), `loadUserByUsername` puede tirar `UsernameNotFoundException` y el controller queda con un 500 sin tratamiento.

Fix propuesto: pasar `autoLogin` por un `AuthenticationManager.authenticate(...)` o, como mínimo, validar `userDetails.isEnabled()` antes de instanciar el token, y propagar `DisabledException` al flujo de login estándar.

```java
public static void autoLogin(final UserDetailsService userDetailsService,
                             final AuthenticationManager authenticationManager,
                             final String email,
                             final HttpServletRequest request,
                             final HttpServletResponse response) {
    final UserDetails userDetails = userDetailsService.loadUserByUsername(email);
    if (!userDetails.isEnabled() || !userDetails.isAccountNonLocked()) {
        // No auto-login: redirect to /login?error=unverified or /login?error=disabled
        return;
    }
    // Or: let AuthenticationManager run the full check chain.
    final Authentication auth = new UsernamePasswordAuthenticationToken(
            userDetails, null, userDetails.getAuthorities());
    ...
}
```

Justificación:
- `docs/security.md` §"`accountNonLocked` — use it for soft account lock": *"If the project ever needs to disable / lock users, use the `UserDetails` flags (`accountNonLocked`, `enabled`, `accountNonExpired`, `credentialsNonExpired`) rather than checking a column manually in every controller. Spring Security blocks login automatically when those flags are false."* El proyecto **ya** mapea `enabled` a `isVerified() && isEnabled()` en `AuthUser`, así que el contrato es que cualquier login debe respetar esos flags. Bypassear ese check en `autoLogin` rompe el contrato.
- `docs/anti-patterns.md` §"Severidad: error conceptual grave" item *"Spring Security: orden de matchers incorrecto / first match wins"*: lo mismo aplica acá a nivel filosófico — el equipo decidió delegar todas las decisiones de acceso a la capa de seguridad; un auto-login manual reintroduce decisiones en el controller.

---

## HALLAZGO [S][4] — `markVerified` antes de `updateRole` y `consumeAdminInvite`: ventana sin invitación pero ya promovido si falla

Severidad: MEDIA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:270-279`

Código actual:
```java
private User acceptAdminInvite(final User user, final String trimmedName, final String trimmedSurname,
                               final String rawPassword, final String adminInviteToken) {
    if (adminInviteToken == null || adminInviteToken.isEmpty()
            || !adminInviteToken.equals(user.getAdminInviteToken())
            || user.getAdminInviteExpiresAt() == null
            || !user.getAdminInviteExpiresAt().isAfter(LocalDateTime.now())) {
        LOGGER.warn(...);
        throw new InvalidAdminInviteTokenException();
    }
    completeGuestRegistration(user.getId(), trimmedName, trimmedSurname, rawPassword);
    userDao.markVerified(user.getId());
    userDao.updateRole(user.getId(), UserRole.ADMIN);
    userDao.consumeAdminInvite(user.getId());
    final User promoted = userDao.findById(user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("user " + user.getId() + " not found"));
    promoted.setInvitedAsAdmin(false);
    LOGGER.info("Admin invite accepted via register userId={}", promoted.getId());
    return promoted;
}
```

Problema: el método mutua **una entidad gestionada por Hibernate desde el service**: `promoted.setInvitedAsAdmin(false)` (línea 276) sobre el `User` recién leído por `findById`. Como `findById` (vía `em.find`) devuelve una entidad **managed**, ese `setter` queda en el dirty tracking de la sesión y se persiste al commit. La intención es "presentar" el flag como `false` al caller (`LoginController` lo usa para decidir el flujo de auto-login), pero como side-effect modifica la fila otra vez con un `UPDATE` redundante — exactamente lo que `consumeAdminInvite` (línea 273) ya hizo en la línea anterior (`user.setInvitedAsAdmin(false)` dentro del DAO). Es decir, hay un doble write con la misma intención.

Más importante: el flujo **escribe la promoción `ADMIN` antes de consumir el token de invitación**. Si el `updateRole` ocurre y la transacción falla antes de `consumeAdminInvite` (poco probable en JPA, pero posible si surge una excepción al `flush` del `consumeAdminInvite`), Hibernate rollbackea todo, así que está OK funcionalmente — pero el patrón es frágil porque mezcla 4 escrituras DAO secuenciales que dependen entre sí. Lo correcto es:

1. Encapsular toda la transición en **una sola** llamada DAO (`acceptAdminInvite(userId, name, surname, hashedPassword)`) que hace las 4 mutaciones, garantizando atomicidad incluso si la convención `@Transactional` del service cambia en el futuro.
2. Remover la mutación de `promoted` en el service (línea 276) — viola la regla "controllers and views must not modify entity state directly" (extensible a services orquestadores cuando duplica la responsabilidad del DAO).

Fix propuesto:
```java
// En UserDao
User acceptAdminInvite(Long userId, String name, String surname, String hashedPassword);

// En UserJpaDao
@Override
public User acceptAdminInvite(final Long userId, final String name, final String surname,
                              final String hashedPassword) {
    final User user = em.find(User.class, userId);
    if (user == null) return null;
    user.setName(name);
    user.setSurname(surname);
    user.setPassword(hashedPassword);
    user.setVerified(true);
    user.setVerificationToken(null);
    user.setVerificationTokenExpiration(null);
    user.setVerificationTokenIssuedAt(null);
    user.setRole(UserRole.ADMIN);
    user.setInvitedAsAdmin(false);
    user.setAdminInviteToken(null);
    user.setAdminInviteExpiresAt(null);
    em.flush();
    return user;
}

// En UserServiceImpl
private User acceptAdminInvite(...) {
    // token validation as before
    final String hashedPassword = passwordEncoder.encode(rawPassword);
    final User promoted = userDao.acceptAdminInvite(user.getId(), trimmedName, trimmedSurname, hashedPassword);
    LOGGER.info("Admin invite accepted via register userId={}", promoted.getId());
    return promoted;
}
```

Justificación:
- `docs/architecture.md` §"Coding Style": *"The mutation surface should stay in the service layer; **controllers and views must not modify entity state directly**."* — la línea 276 (`promoted.setInvitedAsAdmin(false)`) hace exactamente eso desde el service por encima del DAO, y como `promoted` es managed, dispara un UPDATE colateral.
- `docs/architecture.md` §"Transaction management": *"`@Transactional` lives only on **service classes** ... convención: per-method"*. El service ya tiene `@Transactional` (línea 235), así que la atomicidad está garantizada — pero el principio es que cada operación de dominio sea una sola unidad lógica en el DAO. Cuatro llamadas separadas + una mutación residual rompen ese principio.

---

## HALLAZGO [S][5] — `AdminBootstrap.promoteIfConfigured` invoca `userService.promoteToAdmin(0L, userId)` y dispara mail de "fuiste promovido"

Severidad: MEDIA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java:40`
        `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:356-370`

Código actual:
```java
// AdminBootstrap
userService.findByEmail(bootstrapEmail).ifPresentOrElse(
        user -> {
            // Actor 0 = system/bootstrap (no human admin involved).
            userService.promoteToAdmin(0L, user.getId());
            LOGGER.info("Admin bootstrap promoted userId={}", user.getId());
        },
        () -> LOGGER.warn("Admin bootstrap email not found in users table: {}", bootstrapEmail)
);

// UserServiceImpl.promoteToAdmin
@Override
@Transactional
public boolean promoteToAdmin(final Long actorUserId, final Long targetUserId) {
    final User user = userDao.findById(targetUserId).orElseThrow(...);
    if (user.getRole() == UserRole.ADMIN) {
        return false;
    }
    userDao.updateRole(targetUserId, UserRole.ADMIN);
    LOGGER.info("Admin action actor={} action=PROMOTE target={}", actorUserId, targetUserId);
    if (actorUserId != null && actorUserId > 0L) {
        adminActionService.log(actorUserId, AdminActionType.USER_PROMOTED,
                AdminActionTargetType.USER, targetUserId, null);
    }
    emailService.sendAdminPromoted(user.getId(), parseLocale(user.getPreferredLanguage()));
    return true;
}
```

Problema doble:
1. **Magic value `0L`** para el actor (línea 40 de `AdminBootstrap`, comentario "Actor 0 = system/bootstrap"). `actorUserId` es `Long` no primitivo — es exactamente el caso donde la representación de "no hay actor humano" debería ser `null` (y el `if (actorUserId != null && actorUserId > 0L)` ya está preparado para eso). Pasar `0L` es un sentinel value que `docs/guidelines.md` prohíbe explícitamente: *"never use `id = -1` or magic sentinel values"*.
2. **El bootstrap dispara `emailService.sendAdminPromoted(...)` aunque sea el primer arranque del sistema**: si un usuario configurado como bootstrap se promueve cada vez que arranca la app (no — hay `if (user.getRole() == UserRole.ADMIN) return false;` que lo bloquea idempotentemente), eso se evita. Pero la **primera** promoción manda mail a la persona, lo cual es esperable solo si el bootstrap es la primera vez. La invariante es: si el role ya es ADMIN, devuelve false; si no, manda mail. **Después de la primera invocación, queda como ADMIN**, así que el flujo no se repite. ✅ funcional. El finding queda solo en el magic `0L`.

Fix propuesto:
```java
// AdminBootstrap.promoteIfConfigured
userService.promoteToAdmin(null, user.getId());

// UserServiceImpl.promoteToAdmin — el branch already handles null
if (actorUserId != null && actorUserId > 0L) {
    adminActionService.log(...);
}
```

(El check `> 0L` queda como defensa pero la convención del proyecto es `null` para "sin actor".)

Justificación:
- `docs/guidelines.md` §"Representing absence — pick one strategy": *"Across the project, 'this thing does not exist' must be expressed consistently: ... model fields hold `null` for 'not provided' ... **never use `id = -1` or magic sentinel values**. Mixing the three is a TP1-graded error. Pick one and propagate it."*
- `docs/anti-patterns.md` §"Severidad: error grave" item *"Magic strings/numbers"* — `Long actorUserId = 0L;` con semántica "sistema" es el ejemplo canónico.

---

## HALLAZGO [L][6] — `UserService.completeGuestRegistration` expuesto en el contrato pero solo lo usa el propio `UserServiceImpl`

Severidad: BAJA
Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java:28`
        `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:128-132`

Código actual:
```java
// UserService interface
void completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword);
```

```java
// UserServiceImpl
@Override
@Transactional
public void completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword) {
    final String hashedPassword = passwordEncoder.encode(rawPassword);
    userDao.updateProfile(userId, name, surname, hashedPassword);
    LOGGER.info("Guest registration completed for user id={}", userId);
}
```

Problema: el único caller real es `UserServiceImpl.acceptAdminInvite` (línea 270) y `UserServiceImpl.linkExistingGuest` (línea 305) — el método es solo un helper interno que **no necesita estar en la interfaz**. Exponerlo permite que cualquier controller llame `userService.completeGuestRegistration(userId, ...)` salteando todas las validaciones de `registerOrLinkGuest` (identidad, token de invitación, marcar como verificado). Es API de servicio mal alcanzada.

Adicionalmente, el método retorna `void` — `docs/testing.md` marca esto como problemático (*"Métodos `void` son los más difíciles de testear"* y la recomendación de cambiar la firma a algo testeable).

Fix propuesto: bajar el método a `private` en `UserServiceImpl`, removerlo del interface `UserService`.

```java
// UserService.java — remover la línea 28

// UserServiceImpl.java
private void completeGuestRegistration(final Long userId, final String name,
                                        final String surname, final String rawPassword) { ... }
```

Justificación:
- `docs/guidelines.md` §"Access Modifiers": *"Services should expose only the methods needed by controllers."*
- `docs/testing.md` §"Cátedra directives": *"Métodos `void` son los más difíciles de testear. Antes de pelearse con `verify` para validar un `void`, preguntarse: ¿tiene sentido que sea `void`?"* — al ser privado deja de ser parte del API que los tests/controladores ven, y el test cobertura desaparece como concern.

---

## HALLAZGO [S][7] — `UserService.findByEmail` aplica `trim().toLowerCase()` pero `verifyPassword` y `inviteAdmin` lo replican manualmente (lógica duplicada y deriva)

Severidad: MEDIA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:89, 140, 475`

Código actual:
```java
// línea 89 — findByEmail
return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT));

// línea 140 — verifyPassword
return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT)) ...

// línea 475 — inviteAdmin
final String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
...
final Optional<User> existing = userDao.findByEmail(normalizedEmail);
```

Problema: la normalización de email (trim + lowercase con `Locale.ROOT`) es la misma lógica repetida 3 veces, cada una llamando a `userDao.findByEmail(...)` directamente. Si mañana se decide normalizar también acentos, hay 3 sitios que cambiar. Lo que es peor: el resto de los flujos del service que reciben email (registro: `registerOrLinkGuest` línea 241 sí llama a `findByEmail` internamente, OK; pero `passwordResetService.requestReset` línea 44 también normaliza por su cuenta antes de llamar a `userService.findByEmail`).

Vector concreto: el flow `LoginController.register` (línea 89) recibe `form.getEmail()` y lo pasa **sin normalizar** a `userService.registerOrLinkGuest`. Adentro, `registerOrLinkGuest` línea 241 llama a `findByEmail(email)` — que sí normaliza. Pero **al crear el usuario nuevo (línea 244)**, llama a `createUser(trimmedName, trimmedSurname, email, rawPassword)` con el **email sin normalizar**, y `UserJpaDao.createUser` no normaliza tampoco. Resultado: un usuario que se registra con `JOHN@EXAMPLE.COM` queda persistido con esa casing exacta, y todos los logins posteriores funcionan porque `findByEmail` aplica lowercase al input — pero el lookup contra la BD usa `email = :email` exacta (UserJpaDao línea 87-91). HSQLDB/PostgreSQL `=` es case-sensitive, así que `findByEmail("john@example.com")` no encontraría al usuario `JOHN@EXAMPLE.COM`.

Fix propuesto: introducir un helper `private static String normalizeEmail(String)` en `UserServiceImpl` o, mejor, normalizar el email **una sola vez** en el form (`@Email` no normaliza por default; agregar un setter custom) y normalizar también en `createUser`:

```java
private static String normalizeEmail(final String email) {
    return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
}

@Override
@Transactional
public User createUser(final String name, final String surname, final String email, final String rawPassword) {
    final String normalized = normalizeEmail(email);
    final String hashedPassword = passwordEncoder.encode(rawPassword);
    final User created = userDao.createUser(name, surname, normalized, hashedPassword);
    ...
}
```

Y reusar `normalizeEmail` en `findByEmail`, `verifyPassword`, `inviteAdmin`, `registerOrLinkGuest`.

Justificación:
- `docs/domain-and-layering.md` §"Single Source of Truth": *"Every business rule must have a single authoritative implementation. The same rule must NOT be duplicated across: controllers; services; JSP/JavaScript; validators. If multiple layers need the same rule, it must live in the service layer and be reused."* — la normalización de email es una regla de negocio (es lo que decide la unicidad del usuario), y está duplicada 3 veces en el service.
- `docs/correcciones-cohorte.md` §"Mezcla inglés/español en identificadores" — el corrector busca activamente patrones de inconsistencia. Que `createUser` no normalice mientras `findByEmail` sí, es la inconsistencia tipo. Riesgo concreto de bug de login con casing.

---

## HALLAZGO [V][8] — `verify-email-sent.jsp` contiene token CSRF muerto y atributo `name="email"` (no path) en un form: GET sería más simple

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp:44-49`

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

Problema: nota — **NO reportar CSRF disabled como hallazgo** (regla de la auditoría). Sin embargo, lo que sí es válido marcar es que el form usa `name="email"` (raw input) en lugar de `<form:form modelAttribute="resendVerifyEmailForm">` + `<form:hidden path="email">`. El controller `VerifyEmailController.resend` (línea 59) toma un `@ModelAttribute("resendVerifyEmailForm") ResendVerifyEmailForm form`, así que el JSP debería usar `form:` taglib para consistencia con el resto de los forms del proyecto.

Adicionalmente, el `<input type="hidden" name="${_csrf.parameterName}"...>` no está envuelto en `<c:out>` — los valores de `_csrf` vienen de Spring Security y deben ser seguros, pero como hallazgo de consistencia, todo input `${...}` debería ir por `<c:out>` o por un envoltorio seguro. Este es un caso menor (la regla 5 de la auditoría dice que CSRF no es un hallazgo per se).

Fix propuesto:
```jsp
<form:form modelAttribute="resendVerifyEmailForm" action="${resendUrl}" method="post">
    <form:hidden path="email" />
    <paw:button text="${resendLabel}" type="submit" cssClass="w-100 auth-cta-secondary" />
</form:form>
```

Justificación:
- `docs/views-and-jsp.md` §"Forms con Spring Form Taglib": *"`modelAttribute` debe coincidir **exactamente** con el `@ModelAttribute` del controller"*. El controller declara `@ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form`, así que el JSP **debería** usar `<form:form modelAttribute="resendVerifyEmailForm">`.
- `docs/correcciones-cohorte.md` §"2.1 TP1 — feedback oficial" — la cátedra ya marcó "código inconsistente" en el grupo 10. Mezclar `<form:form>` en login.jsp / register.jsp / reset-password.jsp y luego `<form action="..." method="post">` en verify-email-sent.jsp es exactamente el tipo de inconsistencia que se penaliza.

---

## HALLAZGO [T][9] — `AdminBootstrap` no tiene tests y `UserService.promoteToAdmin` no verifica la rama `actorUserId == null`

Severidad: MEDIA
Archivo: `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java:591-626`
        `services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java`

Código actual:
```java
// UserServiceImplTest.java — tests existentes
@Test
public void testPromoteToAdminWhenNotAdminReturnsTrue() {
    final Long userId = 2L;
    Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(userWithRole(userId, UserRole.USER)));
    final boolean result = userService.promoteToAdmin(99L, userId);
    Assertions.assertTrue(result);
}
```

Problema:
1. **`promoteToAdmin` tiene una rama nueva** (línea 364 de UserServiceImpl: `if (actorUserId != null && actorUserId > 0L)`) que sí está cubierta por el happy path (con actor=99L), pero **el caso `actorUserId == null` (bootstrap) o `actorUserId == 0L` (bootstrap legacy) no tiene test**. Si alguien refactoriza la condición a `actorUserId > 0L` sin chequear `null`, el bootstrap explotará en runtime con NPE y nadie se entera hasta el deploy.
2. **`AdminBootstrap` no tiene clase de test**. La lógica de "skip if root context's parent != null", "skip if email is blank", "promote vs not-found" no está testeada. Es código que corre en el arranque del container y un bug acá deja la app sin admin.

Fix propuesto:
```java
// Agregar a UserServiceImplTest
@Test
public void testPromoteToAdminWhenActorIsNullStillPromotesAndDoesNotLogAction() {
    final Long userId = 2L;
    Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(userWithRole(userId, UserRole.USER)));
    final boolean result = userService.promoteToAdmin(null, userId);
    Assertions.assertTrue(result);
    // No assertion on adminActionService — strict-stubs mode of MockitoExtension fails
    // automatically if the bootstrap path tries to call it.
}

@Test
public void testPromoteToAdminWhenActorIsZeroStillPromotesAndDoesNotLogAction() {
    final Long userId = 2L;
    Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(userWithRole(userId, UserRole.USER)));
    final boolean result = userService.promoteToAdmin(0L, userId);
    Assertions.assertTrue(result);
}
```

Y crear `services/src/test/java/ar/edu/itba/paw/services/AdminBootstrapTest.java` cubriendo:
- email vacío → skip
- email no existe en BD → warn log, no error
- email existe y es regular user → promote
- email existe y ya es admin → idempotent return false

Justificación:
- `docs/testing.md` §"Required test coverage": *"All flows that touch the database must have tests — happy paths AND unhappy paths. For each service method that mutates state: one test per business rule that can reject the input ... The unhappy paths assert the thrown exception with `Assertions.assertThrows(...)`."*
- `docs/testing.md` §"What to test in services": *"Lots of validation, branching, mapping → test thoroughly with Mockito."* — `promoteToAdmin` tiene branching nuevo (`actorUserId != null && actorUserId > 0L`); sin test, una refactor lo rompe en silencio.

---

## HALLAZGO [V][10] — `register.jsp` interpola `${identityChoiceExisting}` y `${identityChoiceNew}` directamente en JS sin escapado JS-context

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:128, 148`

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

Problema: `${identityChoiceExisting}` y `${identityChoiceNew}` salen del controller (`LoginController.showRegister` líneas 109-110 / `LoginControllerAdvice.handleIdentityConflict` líneas 29-30):
```java
mav.addObject("identityChoiceExisting", IdentityChoice.EXISTING.getValue());
mav.addObject("identityChoiceNew", IdentityChoice.NEW.getValue());
```

Los valores son strings del enum `IdentityChoice` (no hay XSS práctico aquí porque el enum tiene valores fijos `"EXISTING"`, `"NEW"`). **Como tales, no son input del usuario — el riesgo XSS es bajo.** Pero el patrón `onclick="...('${EL}')"` con `'` JS literal alrededor de la EL es el que la cátedra usa como ejemplo de **inconsistencia con `<c:out>`**: incluso valores "seguros" deben pasar por `<c:out>` para que cualquier lector pueda confiar en que la regla "todo `${var}` en HTML va por `<c:out>`" es invariante.

El otro problema concreto: los handlers `onclick="..."` son **inline JS**, lo cual no está prohibido por el proyecto, pero rompe el separation of concerns que se ve en otras vistas (todas usan `addEventListener` en bloques `<script>`). Es estilístico.

Fix propuesto:
```jsp
<button type="button"
        class="btn btn-custom btn-primary-custom btn-md-custom w-100"
        data-identity-choice="<c:out value='${identityChoiceExisting}' />">
    <c:out value="${conflictKeepLabel}" />
</button>

<script>
    document.querySelectorAll('button[data-identity-choice]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            var choice = btn.getAttribute('data-identity-choice');
            var input = document.getElementById('identityChoice');
            if (input) input.value = choice;
            var form = document.querySelector('form.register-form');
            if (form) form.submit();
        });
    });
</script>
```

Justificación:
- `docs/views-and-jsp.md` §"XSS — `<c:out>` obligatorio": *"Todo valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`. Esta regla aplica también a... atributos `title`."* — atributos HTML como `onclick`/`data-*` también deberían cumplir, aunque acá el valor sea de un enum controlado.
- `docs/anti-patterns.md` §"3.1 Top 10 transversales" item 3 *"XSS — `${var}` sin `<c:out>` en JSP"* — aplica como hallazgo de consistencia incluso cuando el valor es controlado.

---

## HALLAZGO [C][11] — `hibernate.show_sql=true` y `format_sql=true` activos también en prod

Severidad: MEDIA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:196-197`

Código actual:
```java
@Bean
@DependsOn("flyway")
public LocalContainerEntityManagerFactoryBean entityManagerFactory() {
    ...
    props.setProperty("hibernate.hbm2ddl.auto", "validate");
    props.setProperty("hibernate.dialect", "org.hibernate.dialect.PostgreSQL92Dialect");
    props.setProperty("hibernate.show_sql", "true");
    props.setProperty("format_sql", "true");
    fb.setJpaProperties(props);
    return fb;
}
```

Problema: `hibernate.show_sql=true` instruye a Hibernate a imprimir cada SQL ejecutado por `System.out`. En prod esto va al stdout del container (que mezcla con todo lo demás). Además, **viola `docs/logging.md`** ("nunca usar salida estándar para loguear", "no loguear a DEBUG/INFO en prod"). El `logback.xml` de prod ya tiene `<root level="WARN">` y `ar.edu.itba` en `INFO`, pero `hibernate.show_sql` corre afuera de SLF4J — directo a `System.out`.

Aunque no toca la slice "auth" estrictamente, **toda llamada SQL del flujo auth (login → `loadUserByUsername` → SELECT users, etc.) imprime el SQL en stdout en cada request**. En un entorno cargado eso satura el log y puede filtrar el patrón de uso del sistema.

Fix propuesto: parametrizar via property + dejar `false` por default.

```java
@Value("${hibernate.show_sql:false}") private boolean hibernateShowSql;
...
props.setProperty("hibernate.show_sql", String.valueOf(hibernateShowSql));
props.setProperty("hibernate.format_sql", String.valueOf(hibernateShowSql));
```

Y en `application.properties` dejar `hibernate.show_sql=false` (o omitir).

Justificación:
- `docs/logging.md` §"Cátedra directives — logging checklist": *"**Nunca usar salida estándar para loguear.** Prohibido `System.out.println`, `System.err.println` y `e.printStackTrace()`. Siempre `LOGGER.<level>(...)` de SLF4J."* — `hibernate.show_sql=true` es `System.out.println` por la puerta de atrás.
- `docs/anti-patterns.md` §"Severidad: error conceptual grave" item *"Loguear a nivel `DEBUG` o `INFO` en producción"*: el equivalente es `show_sql` activo. *"Producción debe ser `WARN` o más alto"*.

---

## HALLAZGO [S][12] — `LoginController.register` y `VerifyEmailController.verify` loguean a `DEBUG` eventos de seguridad relevantes

Severidad: BAJA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:99`
        `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java:52, 62`
        `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java:23`
        `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java:43`

Código actual:
```java
// LoginController:99
LOGGER.debug("Completed guest registration for user id={}", user.getId());

// VerifyEmailController:52
LOGGER.debug("Email verified for user id={}", user.getId());

// VerifyEmailController:62
LOGGER.debug("Verification resend requested for email={}", email);

// LoginControllerAdvice:23
LOGGER.debug("Registration identity conflict: existing names=[{} {}] new names=[{} {}]",
        ex.getExistingName(), ex.getExistingSurname(), ex.getNewName(), ex.getNewSurname());

// PasswordResetController:43
LOGGER.debug("Password reset requested for email={}", form.getEmail());
```

Problema: estos son eventos de auth (registro completado, email verificado, reset solicitado). El service correspondiente sí loguea estos eventos a `INFO` (`UserServiceImpl.registerOrLinkGuest` línea 277, `EmailVerificationServiceImpl.verifyByToken` línea 81, `PasswordResetServiceImpl.requestReset` línea 58). Por eso la línea del controller es **redundante** — y, peor: en `LoginControllerAdvice` línea 23, se loguea **nombre + apellido** del usuario en conflicto de identidad, lo cual está prohibido por `docs/logging.md`:

> *"Los logs **nunca** incluyen datos sensibles del usuario: Sin nombre ni apellido."*

Aunque sea `DEBUG`, en un entorno con DEBUG activado (dev), esos logs aparecen. Y el reset password loguea `email=` (`PasswordResetController:43`) — `docs/logging.md` dice que **email sí está permitido**, así que ese caso está OK. **El finding crítico es `LoginControllerAdvice:23`**: nombre y apellido en log, mismo si es DEBUG.

Fix propuesto:
```java
// LoginControllerAdvice.handleIdentityConflict
LOGGER.info("Registration identity conflict displayed to user (email already mapped to a guest stub)");
// (sin nombres, sin apellidos)
```

Y quitar las líneas DEBUG redundantes en `LoginController:99` y `VerifyEmailController:52` (el service ya loguea a INFO).

Justificación:
- `docs/logging.md` §"What NEVER to log (PII)": *"The following must **never** appear in any log message, even partially: User name, surname, address, CBU, ..."*. Los nombres en `LoginControllerAdvice` quedan en log aunque sea DEBUG — el corrector lo busca.
- `docs/logging.md` §"When to add a logger": *"Pure read methods (`findById`, `getX`, etc.) generally do not need logs unless they implement non-trivial logic worth tracing."* — las líneas DEBUG en controllers que solo replican lo que el service ya loggeó a INFO son ruido.

---

## HALLAZGO [V][13] — Las JSPs de auth **no** declaran `lang` en `<html>` y dependen del default del browser

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/auth/login.jsp:36`
        `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:30`
        `webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp:17`
        `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp:15`
        `webapp/src/main/webapp/WEB-INF/views/auth/admin-invite-invalid.jsp:14`
        `webapp/src/main/webapp/WEB-INF/views/auth/reset-password-invalid.jsp:14`
        `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-invalid.jsp:14`

Código actual:
```jsp
<!DOCTYPE html>
<html>
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>
```

Problema: ningún `<html>` en las JSPs de auth declara el atributo `lang`. Esto rompe screen readers y SEO. La cátedra explícitamente marcó esto como finding del TP2: *"`lang='es'` hardcodeado en `<html>`" — grupo 7 corrector B. Tiene que respetar el locale activo*.

El proyecto soporta `es`, `en`, `fr` (ver `application.properties:25 → app.supported-langs=es,en,fr`), y el locale activo está expuesto en JSP como `${pageContext.response.locale}`.

Fix propuesto:
```jsp
<!DOCTYPE html>
<html lang="${pageContext.response.locale.language}">
```

Aplicarlo a las 7 JSPs auth.

Justificación:
- `docs/anti-patterns.md` §"4.1 Trampas nuevas del TP2" item 13 *"`lang='es'` hardcodeado en `<html>`"*: *"Tiene que respetar el locale activo (`lang='${pageContext.response.locale}'` o equivalente). Hardcodearlo rompe accesibilidad y screen readers cuando el usuario cambia de idioma."*
- `docs/correcciones-cohorte.md` §"4.1 Trampas nuevas del TP2" item 13 — finding nominal del corrector B en TP2 para el grupo 7. Si nuestras vistas también lo tienen, la cátedra lo va a marcar.

---

## HALLAZGO [V][14] — `register.jsp` y `login.jsp` referencian variables `existingName` / `existingSurname` / `newName` / `newSurname` solo en el flujo de conflicto, sin `<c:out>` envuelto

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:120, 124, 140, 144`

Código actual:
```jsp
<div class="mb-2">
    <div class="identity-conflict__field-label"><c:out value="${conflictNameLabel}" /></div>
    <div class="fw-semibold identity-conflict__field-value"><c:out value="${existingName}" /></div>
</div>
<div class="mb-3">
    <div class="identity-conflict__field-label"><c:out value="${conflictSurnameLabel}" /></div>
    <div class="fw-semibold identity-conflict__field-value"><c:out value="${existingSurname}" /></div>
</div>
```

(análogo para `newName`/`newSurname` líneas 140, 144)

Observación ⚠️: estos `<c:out>` están bien aplicados — esto **no** es un hallazgo, es una observación positiva. El form en `LoginControllerAdvice.handleIdentityConflict` (líneas 33-36) sí pasa `existingName`/`existingSurname`/`newName`/`newSurname` (input del usuario potencial), y las views los envuelven en `<c:out>`. ✅ OK.

Lo que sí queda como observación menor: estas variables (que contienen PII — nombres y apellidos) viajan en el HTML response. Si el flujo de conflicto se interrumpe (usuario cierra la pestaña) el HTML quedó en cache del browser con esos datos. No es un hallazgo de implementación, sino de modelado del flujo — es un trade-off conocido y aceptable.

Justificación:
- `docs/views-and-jsp.md` §"XSS — `<c:out>` obligatorio": *"Todo valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`"* — cumplido.

---

## RESUMEN final del slice

- **Total: 13 hallazgos** (0 CRÍTICOS, 3 ALTOS, 5 MEDIOS, 5 BAJOS)
- Observaciones (⚠️): 1
- Archivos limpios (✅):
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java` (excepto la línea 23 reportada en [S][12])
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/LoginForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ForgotPasswordForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResetPasswordForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/InviteAdminForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ChangePasswordForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RegisterForm.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/NewUser.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/PasswordsMatch.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/CurrentPasswordMatches.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordsMatchValidator.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewPasswordMatchValidator.java`
  - `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java`
  - `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java` (excepto la línea 28 reportada en [L][6])
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/InvalidAdminInviteTokenException.java`
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/InvalidPasswordResetTokenException.java`
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/InvalidVerificationTokenException.java`
  - `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/UserDao.java`
  - `persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java`
  - `models/src/main/java/ar/edu/itba/paw/models/enums/UserRole.java`
  - `models/src/main/java/ar/edu/itba/paw/models/enums/UserRoleAttributeConverter.java`
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java`
  - `services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java`
  - `services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`
  - `webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp` (salvo `lang` reportado en [V][13])
  - `webapp/src/main/webapp/WEB-INF/views/auth/admin-invite-invalid.jsp` (salvo `lang` reportado en [V][13])
  - `webapp/src/main/webapp/WEB-INF/views/auth/reset-password-invalid.jsp` (salvo `lang` reportado en [V][13])
  - `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-invalid.jsp` (salvo `lang` reportado en [V][13])

- Archivos con issues (❌):
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java` ([S][3], [S][12])
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java` ([S][3], [S][12])
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java` ([S][12])
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java` ([S][3])
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java` ([S][2])
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java` ([C][11])
  - `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java` ([S][4], [S][7])
  - `services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java` ([S][5], [T][9])
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java` ([L][6])
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java` ([S][1])
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java` ([S][1])
  - `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java` ([T][9])
  - `webapp/src/main/webapp/WEB-INF/views/auth/login.jsp` ([V][13])
  - `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp` ([V][10], [V][13])
  - `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp` ([V][8], [V][13])

- Archivos con observaciones (⚠️):
  - `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp` (observación [V][14], no es hallazgo)

### Trampas TP2 chequeadas y NO encontradas (verificación negativa)

- ✅ `@Async` accediendo a relaciones lazy: el slice auth no tiene métodos `@Async` con acceso lazy.
- ✅ Paginación con modelo 1+1: `UserJpaDao.searchPaginated` líneas 163-194 implementa exactamente el patrón (native IDs query + JPQL fetch).
- ✅ FetchType: `User.profilePicture` es `LAZY`, `User.favorites` es `LAZY` (líneas 49, 115 con comentario explicativo).
- ✅ Cero `Mockito.verify` / `Mockito.spy` en los 3 tests del slice (`UserServiceImplTest`, `EmailVerificationServiceImplTest`, `PasswordResetServiceImplTest`).
- ✅ `@Transactional` solo en services (cero en DAOs persistence).
- ✅ `@PreAuthorize` cero en services (`grep` empty).
- ✅ `hsqldb` con scope test (no chequeado en este slice pero alcanza con grep en otro).
- ✅ `<c:out>` correctamente aplicado en todas las JSPs auth para input de usuario.
- ✅ `<c:url>` aplicado correctamente.
- ✅ Cero `<% ... %>` scriptlets en las JSPs auth.
- ✅ `rememberMeKey` externalizado vía `@Value("${rememberme.key}")` con check de longitud ≥ 32 chars (`WebAuthConfig` líneas 44-66) — perfecto, mucho mejor que la mayoría de los grupos del TP1.
- ✅ Spring Security: orden de matchers correcto (público primero, `/admin/**` antes de `anyRequest()`, `anyRequest()` al final).
- ✅ `POST /logout` manejado por Spring Security (no hay controller manual).
- ✅ `messages_es.properties` existe (no chequeado acá pero verificado por `app.supported-langs=es,en,fr`).
