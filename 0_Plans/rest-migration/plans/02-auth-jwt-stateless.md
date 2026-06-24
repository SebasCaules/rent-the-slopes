# Plan 02 — Autenticación stateless por JWT (REST migration)

> **Tipo:** Feature / Refactor cross-cutting. **No toca lógica de negocio.** Reemplaza el mecanismo de *cómo se transporta la identidad* (sesión → token), manteniendo Spring Security como motor de authn/authz.
>
> **Contexto:** parte de la migración Spring MVC+JSP → API REST (Jersey/JAX-RS). Ver el contrato en [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md) §3 (auth) y §10 (P2/P3). Statelessness de la cátedra en `wiki/concepts/rest-api-jersey.md §4`.
>
> **Estado del repo (HEAD):** Spring 5.3.33 · Spring Security **5.8.10** · Hibernate 5.6.15 · Java 21 · **sin Jersey ni JWT todavía**. Auth por sesión (formLogin + JSESSIONID + remember-me 30d) configurada en `WebAuthConfig.java`.

---

## Objetivo

Pasar de **sesión** (JSESSIONID + cookie remember-me) a **stateless** con **token JWT en el header `Authorization: Bearer <token>`**, **manteniendo Spring Security como motor de autorización** y **reutilizando sin tocar** los access handlers (`ProductAccessHandler`, `RentAccessHandler`, `ReportAccessHandler`, `ImageAccessHandler`, `PickupSpotAccessHandler`) y todos los `@PreAuthorize` de los controllers/recursos.

La regla de oro de la cátedra (`wiki §4`, `API_DOCUMENTATION.md §0`): *"Mantener Spring Security para autenticación/autorización, pero cambiando el mecanismo de sesión por token. Jersey reemplaza solo la capa de controllers; todo lo demás (security, services, persistencia) sigue en Spring."*

**Lo que cambia:** cómo viaja la identidad en cada request (header en vez de cookie de sesión) y cómo se la valida (parsear/verificar JWT en vez de leer la sesión). **Lo que NO cambia:** el `AuthUser`, el `UserDetailsService`, el `UserDetails` con sus flags de cuenta, las authorities, los handlers y los `@PreAuthorize`.

---

## Por qué stateless (no es opcional para REST)

`wiki/concepts/rest-api-jersey.md §4`: *"Una API REST de verdad es stateless. Por lo tanto depender de sesiones / cookies para autenticación no es válido. Cada request se autentica solo."* Esquemas mencionados en clase: OAuth, **JWT (recomendado para nuestro caso)**, o HMAC firmando el request. Elegimos **JWT** (`API_DOCUMENTATION.md §3`).

Implicancias de stateless que arrastra el plan:
- No hay `HttpSession` para auth → `SessionCreationPolicy.STATELESS`.
- No hay cookie remember-me → su equivalente es el TTL del token (o un refresh token — P2).
- No hay `SavedRequest`/`InvalidSessionStrategy`/redirect a `/login` → un request sin token válido devuelve **401 JSON**, no un redirect.
- Logout = el cliente descarta el token (revocación server-side opcional — P3).

---

## Fase 1 — Dependencias (JWT)

**Regla del proyecto** (`docs/setup.md` → Dependency Management): la versión vive **solo** en una `<property>` del pom padre; el módulo hijo declara únicamente `groupId` + `artifactId`. **Nada hardcodeado**, ni versiones ni secretos.

### 1.1 Pom padre — `pom.xml`

Property (junto a `jersey.version`):

```xml
<properties>
    ...
    <jjwt.version>0.12.6</jjwt.version>
</properties>
```

`<dependencyManagement>` — JJWT se parte en api / impl / jackson (runtime). El estándar de la librería: `jjwt-api` en compile, `jjwt-impl` y `jjwt-jackson` en `runtime`.

```xml
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>${jjwt.version}</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>${jjwt.version}</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>     <!-- ya tenemos Jackson 2.15.2 en el classpath -->
    <version>${jjwt.version}</version>
    <scope>runtime</scope>
</dependency>
```

### 1.2 `webapp/pom.xml`

Solo `groupId` + `artifactId` (heredan versión y scope del padre):

```xml
<dependency><groupId>io.jsonwebtoken</groupId><artifactId>jjwt-api</artifactId></dependency>
<dependency><groupId>io.jsonwebtoken</groupId><artifactId>jjwt-impl</artifactId></dependency>
<dependency><groupId>io.jsonwebtoken</groupId><artifactId>jjwt-jackson</artifactId></dependency>
```

> JJWT es agnóstico de Spring/Servlet → no rompe la regla "Spring 5 only, NO Spring Boot" de `docs/setup.md`. No estamos agregando ningún `spring-boot-*`.

### 1.3 Propiedades externalizadas — `application.properties`

Hoy ya existe `rememberme.key` (`application.example.properties:23`). Se agregan las del JWT, todas consumidas con `@Value`:

```properties
# JWT — firma HS256. Debe ser >= 32 bytes (256 bits) para HS256. Generar con: openssl rand -base64 48
jwt.secret=
# TTL del access token en segundos (ej. 3600 = 1h). El equivalente al remember-me 30d se discute en P2.
jwt.expiration.seconds=3600
# (opcional, si se decide refresh token en P2)
# jwt.refresh.expiration.seconds=2592000
```

Documentar las claves en `application.example.properties` (sin valor real, igual que `mail.password` está como placeholder). **No commitear el secreto.** El bean valida en el constructor que el secreto esté presente y tenga el largo mínimo, igual que `WebAuthConfig` ya hace con `rememberme.key` (`WebAuthConfig.java:56-60`, lanza `IllegalStateException` si es corto).

---

## Fase 2 — `JwtTokenService` (token provider)

Bean nuevo en `ar.edu.itba.paw.webapp.auth`, **`@Component`** (es infraestructura de seguridad, **NO `@Service`** — `docs/anti-patterns.md`: "stereotype incorrecto: WebSecurity como `@Service`" es error grave; este patrón ya lo respeta `AuthenticationFacade.java:20` y `LoginFailureHandler.java:36`).

Responsabilidad única: **generar / validar / parsear** un JWT. No decide autorización (eso es Spring Security), no hace I/O de DB.

```java
package ar.edu.itba.paw.webapp.auth;

@Component
public class JwtTokenService {

    private static final Logger LOGGER = LoggerFactory.getLogger(JwtTokenService.class);
    private static final int SECRET_MIN_BYTES = 32;          // HS256 requiere >= 256 bits

    private static final String CLAIM_ROLES  = "roles";      // List<String> "ROLE_USER"/"ROLE_ADMIN"
    private static final String CLAIM_LOCALE = "locale";     // BCP-47 (preferredLanguage del User)
    private static final String CLAIM_UID    = "uid";        // domain user id (conveniencia)

    private final SecretKey key;
    private final long expirationSeconds;

    @Autowired
    public JwtTokenService(@Value("${jwt.secret}") final String secret,
                           @Value("${jwt.expiration.seconds}") final long expirationSeconds) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < SECRET_MIN_BYTES) {
            throw new IllegalStateException(
                "jwt.secret must be at least " + SECRET_MIN_BYTES + " bytes. Generate with: openssl rand -base64 48");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationSeconds = expirationSeconds;
    }

    /** Emite un access token a partir de un AuthUser autenticado. */
    public String generate(final AuthUser principal) {
        final Instant now = Instant.now();
        return Jwts.builder()
            .subject(principal.getUsername())                                   // subject = email (igual que loadUserByUsername)
            .claim(CLAIM_UID, principal.getUserId())
            .claim(CLAIM_ROLES, principal.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority).collect(Collectors.toList()))
            .claim(CLAIM_LOCALE, principal.getUser().getPreferredLanguage())    // User.getPreferredLanguage()
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(expirationSeconds)))
            .signWith(key)
            .compact();
    }

    /** Parsea y verifica firma + expiración. Devuelve Optional.empty() si es inválido/expirado. */
    public Optional<Jws<Claims>> parse(final String token) {
        try {
            return Optional.of(Jwts.parser().verifyWith(key).build().parseSignedClaims(token));
        } catch (final JwtException | IllegalArgumentException e) {  // firma inválida, expirado, malformado
            LOGGER.warn("JWT rejected: {}", e.getClass().getSimpleName());   // sin PII: NUNCA loguear el token (docs/logging.md)
            return Optional.empty();
        }
    }

    public String getSubject(final Jws<Claims> jws) { return jws.getPayload().getSubject(); }
    public List<String> getRoles(final Jws<Claims> jws) { /* leer CLAIM_ROLES */ }
    public String getLocale(final Jws<Claims> jws) { /* leer CLAIM_LOCALE */ }
}
```

Notas:
- **subject = email**, igual que `UserDetailsService.loadUserByUsername(email)` (`UserDetailsService.java:31`). Así el filtro (Fase 3) puede rehidratar el `AuthUser` por email cuando convenga, sin acoplarse a una estructura distinta de la actual.
- Claims `roles` y `locale` para evitar un round-trip a DB en cada request (ver Fase 3, dos opciones).
- **PII en logs:** `docs/logging.md` prohíbe loguear tokens (verificación, reset, **y JWT**). El `catch` loguea solo la clase de la excepción, nunca el token.
- `AuthUser` ya expone `getUsername()` (heredado de Spring `User`), `getUserId()` (`AuthUser.java:25`) y `getUser().getPreferredLanguage()` — no hay que tocarlo.

---

## Fase 3 — Filtro JWT (`OncePerRequestFilter`)

Filtro nuevo en `ar.edu.itba.paw.webapp.auth`, **`@Component`**, extiende `org.springframework.web.filter.OncePerRequestFilter`. Por request: lee `Authorization: Bearer <token>`, lo valida con `JwtTokenService`, y si es válido **puebla el `SecurityContext`** con un `Authentication` autenticado. Si no hay header o el token es inválido, **no hace nada** y deja seguir la cadena (el `AuthorizationFilter` de Spring decidirá: público → pasa, protegido → 401 vía entry point de Fase 4).

```java
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    private final JwtTokenService jwtTokenService;
    private final UserDetailsService userDetailsService;   // el del proyecto (auth/UserDetailsService.java)

    // ... constructor con @Autowired ...

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        final String header = req.getHeader(HEADER);
        if (header != null && header.startsWith(PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            final String token = header.substring(PREFIX.length());
            jwtTokenService.parse(token).ifPresent(jws -> {
                // OPCIÓN A (recomendada para arrancar): rehidratar el AuthUser desde DB por email.
                //   Reusa loadUserByUsername → re-aplica los flags de cuenta (isEnabled: verified && !disabled)
                //   en cada request, así un ban surte efecto sin esperar a que expire el token.
                final UserDetails ud = userDetailsService.loadUserByUsername(jwtTokenService.getSubject(jws));
                if (ud.isEnabled()) {
                    final Authentication auth = new UsernamePasswordAuthenticationToken(
                            ud, null, ud.getAuthorities());
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
                // OPCIÓN B (más stateless, sin DB): construir las authorities desde el claim "roles".
                //   No revalida el estado de la cuenta hasta que el token expira → peor para bans.
                //   Usar solo si la performance lo exige y se acepta el delay de revocación.
            });
        }
        chain.doFilter(req, res);
    }
}
```

**Decisión A vs B** (anotar en el plan, no bloqueante): empezamos con **A** (rehidratar por email) porque mantiene la semántica actual del `AuthUser` — el flag `enabled = verified && !disabled` (`AuthUser.java:16`) se re-evalúa por request, así un ban/auto-desactivación corta el acceso de inmediato sin depender del TTL. Es un `findByEmail` por request (read, `@Transactional(readOnly=true)` ya en `loadUserByUsername`). Si fuera un cuello de botella → migrar a B + revocación (P3).

### Orden de filtros

1. **Dentro de la cadena de Spring Security:** registrar el filtro JWT **antes** del `UsernamePasswordAuthenticationFilter` con `http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)` (Fase 4). Como sacamos `formLogin`, técnicamente alcanza con que corra antes del `AuthorizationFilter`; `addFilterBefore(..., UsernamePasswordAuthenticationFilter.class)` es la posición canónica.
2. **A nivel `web.xml` (entre el filtro de Jersey y Spring Security):** `wiki §5` y `API_DOCUMENTATION.md §8.1` mandan que el `filter-mapping` de **Jersey** vaya **detrás** de `openEntityManagerInViewFilter` y de `springSecurityFilterChain`, para que Spring Security (con nuestro filtro JWT adentro) **autentique primero** y Jersey reciba el request ya con el `SecurityContext` poblado. Es decir: `OpenEntityManagerInView` → `springSecurityFilterChain` (incluye JWT) → `jersey`. **El filtro JWT NO es un filtro Jersey**: vive dentro de `springSecurityFilterChain`, no en la config de Jersey.

> No mezclar: el filtro JWT corre dentro de `DelegatingFilterProxy`/`springSecurityFilterChain`; Jersey corre después y solo ve recursos. Esto evita reimplementar autenticación en Jersey y mantiene "Jersey reemplaza solo controllers".

---

## Fase 4 — `WebAuthConfig` stateless

Editar `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java`. **Lo que se mantiene:** `@EnableWebSecurity`, `@EnableMethodSecurity(prePostEnabled = true)` (`WebAuthConfig.java:33` — es lo que hace andar los `@PreAuthorize`), `@ComponentScan("...auth")`, los `requestMatchers` de authz coarse (público / `hasRole("ADMIN")` / `anyRequest().hasAnyRole("USER","ADMIN")`), el `WebSecurityCustomizer` que ignora estáticos, y `csrf disabled`.

**Lo que se saca:** `formLogin(...)`, `rememberMe(...)`, `logout(...)`, `sessionManagement(...invalidSessionStrategy...)`, el `replaceHistorySuccessHandler()` y el `preserveDestinationInvalidSessionStrategy()` (ambos métodos privados → se borran; son lógica de redirect de sesión que no aplica en REST).

```java
@Bean
public SecurityFilterChain filterChain(final HttpSecurity http) throws Exception {
    return http
        // STATELESS: sin sesión para auth. Spring no crea ni lee HttpSession.
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            // --- IDÉNTICOS a los actuales, salvo los paths nuevos de /auth ---
            .requestMatchers("/images/**").permitAll()                  // ACL fina la decide ImageService
            .requestMatchers("/.well-known/**").permitAll()
            .requestMatchers("/error/**").permitAll()
            // Endpoints de auth REST públicos (reemplazan a GET/POST /login). /auth es sustantivo:
            // POST crea (login), PUT renueva (refresh). El verbo lo da el método HTTP, no la URL.
            .requestMatchers(HttpMethod.POST, "/auth").permitAll()
            .requestMatchers(HttpMethod.PUT, "/auth").permitAll()            // si P2 = refresh token
            .requestMatchers(HttpMethod.POST, "/users").permitAll()          // registro (API_DOCUMENTATION.md §7.2)
            // Flujos de token por email (verificación/reset/reactivación) — públicos, como hoy:
            .requestMatchers(HttpMethod.POST, "/email-verifications", "/password-resets",
                             "/account-reactivations").permitAll()
            // Browsing público:
            .requestMatchers(HttpMethod.GET, "/", "/catalog/**", "/products/**", "/locations").permitAll()
            // Admin:
            .requestMatchers("/admin/**").hasRole("ADMIN")               // (si se conserva el namespace /admin)
            .anyRequest().hasAnyRole("USER", "ADMIN")
        )
        // El filtro JWT corre antes del de username/password (que ya no existe) → puebla el contexto.
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
        // 401 JSON en vez de redirect a /login; 403 JSON en vez de accessDeniedPage.
        .exceptionHandling(ex -> ex
            .authenticationEntryPoint(restAuthenticationEntryPoint())   // sin token / token inválido → 401
            .accessDeniedHandler(restAccessDeniedHandler()))            // autenticado sin permiso → 403
        .headers(headers -> headers.frameOptions(fo -> fo.sameOrigin()))   // se conserva (visor PDF inline)
        .csrf(AbstractHttpConfigurer::disable)                              // se conserva — ver nota CSRF abajo
        .build();
}
```

> **El orden de los `requestMatchers` sigue siendo first-match-wins** (`docs/security.md`, `docs/anti-patterns.md`): los públicos antes, `anyRequest()` al final. Mantener exactamente esa disciplina.

### `AuthenticationEntryPoint` REST (401 JSON, no redirect)

Hoy el entry point redirige a `/login` (`WebAuthConfig.java:129-142`). En REST eso es incorrecto: un request sin token a un recurso protegido debe devolver **401** con cuerpo JSON, no un 302 a una pantalla. Bean privado en `WebAuthConfig` (o un `@Component` en `auth/`):

```java
private AuthenticationEntryPoint restAuthenticationEntryPoint() {
    return (request, response, authException) -> {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);          // 401
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("[{\"field\":null,\"errorMessage\":\"Unauthorized\"}]");
    };
}
```

> El cuerpo usa el formato `ErrorDto {field, errorMessage}` que el plan de `ExceptionMapper` define para el resto de la API (`API_DOCUMENTATION.md §5`). El mensaje debería localizarse vía `MessageSource` + `Accept-Language` (Fase 6) para no dejar texto hardcodeado (`docs/views-and-jsp.md`). Idealmente este entry point delega en el mismo helper que arma los `ErrorDto` de los mappers.

El `AccessDeniedHandler` análogo devuelve **403 JSON** (autenticado pero sin permiso — es lo que disparan los `@PreAuthorize` cuando un handler devuelve `false`).

### CSRF queda disabled — NO es finding

`docs/security.md` → "CSRF — disabled on purpose (NOT a finding)": el proyecto deshabilita CSRF deliberadamente (`WebAuthConfig.java:149`), es el patrón que mostró la cátedra y la decisión del equipo. Con auth stateless por header `Authorization` (no cookies), CSRF deja de aplicar por diseño (un atacante no puede forzar al browser a adjuntar un header `Authorization` cross-site). **No re-flaggear.** Cualquier pasada de `/gp` o `/corrector-eyes` que lo levante es falso positivo aquí.

---

## Fase 5 — Endpoints de auth (recursos Jersey)

Recurso nuevo `ar.edu.itba.paw.webapp.controller.AuthController` (`@Component @Path("auth")`), siguiendo el esqueleto JAX-RS del `wiki §6/§7` (inyección por constructor, `@Context UriInfo`, devuelve `Response`).

### `POST /auth` — crear la autenticación (login)

`API_DOCUMENTATION.md §3/§7.1`: `body {email, password}` → `201 {token, user:{...}}` (token también en header). `/auth` es un sustantivo (el recurso "autenticación"); el verbo lo da el método HTTP — `POST` crea, así que **no** hace falta `/login` en la URL.

Valida credenciales **a través de Spring Security**, no a mano — reusa el `AuthenticationManager`/`DaoAuthenticationProvider` que internamente llama a nuestro `UserDetailsService` y compara con el `PasswordEncoder`. Hay que exponer el `AuthenticationManager` como bean (en `WebAuthConfig`, vía `AuthenticationConfiguration.getAuthenticationManager()`), porque sin `formLogin` Spring ya no lo arma solo.

```java
@POST   // path completo = /auth (el @Path("auth") está en la clase); sin sub-path de verbo
@Consumes(MediaType.APPLICATION_JSON) @Produces(MediaType.APPLICATION_JSON)
public Response login(@Valid final LoginDto dto) {
    final Authentication auth;
    try {
        auth = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(dto.getEmail(), dto.getPassword()));
    } catch (final DisabledException e) {
        // unverified / self-deactivated / admin-ban: el motivo concreto lo resuelve la misma lógica
        // que hoy vive en LoginFailureHandler (ver abajo) → 403 con código en el body.
        ...
    } catch (final BadCredentialsException e) {
        ...   // 401 credenciales inválidas
    }
    final AuthUser principal = (AuthUser) auth.getPrincipal();
    final String token = jwtTokenService.generate(principal);
    // 201: POST /auth crea la autenticación. (Sin Location: el recurso "autenticación"
    // no es GET-eable; el token ES su representación, va en el body + header.)
    return Response.status(Response.Status.CREATED)
                   .entity(LoginResponseDto.from(uriInfo, principal.getUser(), token))
                   .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                   .build();
}
```

- `LoginDto {@NotEmpty @Email email; @NotEmpty password}` con Bean Validation (requiere `jersey-bean-validation` — ver `API_DOCUMENTATION.md §8.2`).
- `LoginResponseDto {token, UserDto user}` — `UserDto` nunca expone `password`/`cbu` (`API_DOCUMENTATION.md §6`).
- El `AuthenticationManager` corre el mismo `DaoAuthenticationProvider` → mismo `PasswordEncoder`, mismo gate de cuenta (`AuthUser.isEnabled()`). **No se duplica la verificación de password en ningún lado.**

### Reuso de `LoginFailureHandler` → códigos de error en el body

Hoy `LoginFailureHandler` (`LoginFailureHandler.java`) traduce un `DisabledException` a un query param (`?error=unverified` / `?error=deactivated` / `?error=banned`) leyendo `user.isVerified()` y `user.getDeactivationSource()`. En REST no hay redirect con query param: esa **misma lógica de clasificación** se reutiliza para devolver un **cuerpo de error con código**. Plan:

- Extraer la clasificación de `resolveBaseFailureUrl` (`LoginFailureHandler.java:65-90`) a un helper compartido en `auth/` (p. ej. `DisabledReasonResolver.classify(email) → enum {UNVERIFIED, DEACTIVATED, BANNED}`).
- `AuthController.login`, al cazar `DisabledException`, llama al helper y devuelve `403` (o el status que defina el contrato) con `ErrorDto {field:"account", errorMessage:<código i18n>}`.
- `LoginFailureHandler` (el filtro de formLogin) **se elimina** junto con `formLogin` (Fase 4), pero su lógica de clasificación sobrevive en el helper. No se pierde el distingo unverified/deactivated/banned que ya tiene tests/UX.

### `PUT /auth` — renovar la autenticación (refresh) — P2

`API_DOCUMENTATION.md §10 P2`: ¿refresh token (equivalente al remember-me 30d) o un solo access token con TTL largo? **Decisión abierta.** El refresh **reemplaza** la autenticación actual por una renovada → `PUT /auth` (mismo recurso, sin verbo en la URL), `@PUT` en `AuthController`. El plan deja el endpoint declarado y el matcher `permitAll()`, pero la implementación depende de P2:
- **Sin refresh** (un access token con TTL configurable): `PUT /auth` no existe; el cliente re-loguea al expirar (otro `POST /auth`).
- **Con refresh:** access token corto + refresh token largo (persistido o firmado aparte); `PUT /auth` con `{refreshToken}` cambia el refresh válido por un access nuevo. Esto sí requiere algo de estado server-side si se quiere revocar (cae en P3).

### `POST /users` — registro

`API_DOCUMENTATION.md §7.2`: `POST /register` → `POST /users` → `201 + Location`. Es parte del plan de `users`, no de éste, pero el matcher público se declara acá (Fase 4) y el flujo de verificación de email sigue igual (el `autoLogin` se adapta — ver "Qué NO cambia").

---

## Fase 6 — i18n por `Accept-Language` + claim en el JWT

`API_DOCUMENTATION.md §0/§3` + `wiki §8`: en REST el locale viaja por header **`Accept-Language`** (la SPA tiene sus propios bundles), no por la `CookieLocaleResolver` actual.

- **Errores de la API** (mensajes de `ConstraintViolationMapper`, del entry point 401/403, etc.) se localizan con el `MessageSource` de Spring resolviendo el locale desde `Accept-Language`.
- **El JWT puede llevar el locale del usuario en un claim** (`CLAIM_LOCALE`, Fase 2), poblado desde `User.getPreferredLanguage()`. Útil para mails disparados por acciones autenticadas: la regla de `docs/logging.md`/`docs/views-and-jsp.md` es que el mail usa el **`preferredLanguage` del destinatario**, no el locale del actor. Como los services ya reciben el `User`/`userId` y leen `getPreferredLanguage()`, esto **no cambia** — el claim es una conveniencia para el front, no la fuente de verdad del mail.

### Gotcha — `LocaleContextHolder` NPE en Jersey

`wiki §8` (escollo del video): `LocaleContextHolder.getLocale()` puede tirar **NPE** en el contexto de Jersey (el `LocaleContext` de Spring no se puebla como en MVC, donde lo hacía el interceptor del `DispatcherServlet` que ya no existe). Mitigación: resolver el locale **explícitamente desde `Accept-Language`** en la cadena de filtros / en el `ConstraintViolationMapper`, con fallback al default, en vez de confiar en el `LocaleContextHolder`. No depender del `ThreadLocal` que MVC poblaba.

---

## Qué NO cambia (reuso explícito)

| Componente | Archivo | Por qué sobrevive |
|---|---|---|
| `AuthUser` | `auth/AuthUser.java` | Sigue siendo el `UserDetails` con el `User` de dominio adentro + flag `enabled = verified && !disabled` (`:16`). El filtro JWT lo rehidrata vía `UserDetailsService`. |
| `UserDetailsService` | `auth/UserDetailsService.java` | El `AuthenticationManager` del login y el filtro JWT lo siguen usando para cargar el usuario por email (`:31`) y armar authorities desde `user.getRole().getAuthority()` (`:44`). |
| `AuthSupport.resolveUserId` | `auth/AuthSupport.java:23` | Lo consumen **todos** los access handlers. Intacto. |
| `AuthSupport.autoLogin` | `auth/AuthSupport.java:54` | **Se adapta**: en vez de poblar el `SecurityContext`+sesión tras verificar email/completar guest-registration, **emite un token JWT** (llama a `jwtTokenService.generate`) y lo devuelve al cliente. El gate `!userDetails.isEnabled() → no logear` (`:59`) se conserva. |
| `AuthenticationFacade` | `auth/AuthenticationFacade.java` | Lee el `Authentication` del `SecurityContext`, que el filtro JWT puebla igual que antes lo hacía la sesión. Intacto. |
| Los 5 access handlers | `ProductAccessHandler`, `RentAccessHandler`, `ReportAccessHandler`, `ImageAccessHandler`, `PickupSpotAccessHandler` | Operan sobre el `Authentication` del contexto, agnósticos de cómo se autenticó (sesión o token). **Cero cambios.** |
| `@PreAuthorize` + `@EnableMethodSecurity` | controllers + `WebAuthConfig.java:33` | La autorización declarativa por método es idéntica; method security no depende del transporte de la identidad. |
| `WebSecurityCustomizer` (ignore estáticos) | `WebAuthConfig.java:64-68` | Se conserva. |

> `AuthSupport.sanitizeInternalUrl/Path` (`:88-127`) y `applyPreferredLocale` (`:30`) eran para el flujo de redirect de sesión (`?next=`, `SavedRequest`, `CookieLocaleResolver`). En REST **dejan de usarse para auth**; revisar si quedan referencias muertas tras sacar `formLogin`/`replaceHistorySuccessHandler` y borrarlas (anti-patrón "código muerto / tests comentados" de `docs/guidelines.md`). El locale del front pasa a `Accept-Language` (Fase 6).

---

## Cómo probarlo (`curl`)

Igual que el video (`wiki §8`: todo se prueba con `curl -v` contra Jetty en `localhost:8080`). **Regla del equipo (MEMORY): siempre contra localhost, nunca el deploy.**

```bash
# 1. Login (crear autenticación) → obtener token
curl -v -H 'Content-Type: application/json' \
     -d '{"email":"renter@example.com","password":"secret123"}' \
     http://localhost:8080/auth
#   → 201, body {"token":"...", "user":{...}}, header Authorization: Bearer <jwt>

TOKEN="<pegar el jwt>"

# 2. Request autenticado con el token (no hay /users/me: el id sale del user.id del login)
curl -v -H "Authorization: Bearer $TOKEN" http://localhost:8080/users/1
#   → 200

# 3. Sin token a recurso protegido
curl -v http://localhost:8080/users/1
#   → 401 (entry point JSON), NO un 302 a /login

# 4. Token inválido / manipulado
curl -v -H "Authorization: Bearer abc.def.ghi" http://localhost:8080/users/1
#   → 401

# 5. Token válido pero sin permiso (USER pegándole a /admin/**, o tocando recurso de otro dueño)
curl -v -H "Authorization: Bearer $TOKEN" http://localhost:8080/admin/users
#   → 403 (access denied handler / @PreAuthorize)

# 6. Login de cuenta deshabilitada (unverified / deactivated / banned)
#   → 403 con ErrorDto {field:"account", errorMessage:<código>}
```

Verificar en cada caso: **status code**, header `Authorization` (en login), `Content-Type: application/json`, y el JSON. Probar `-H 'Accept-Language: en'` para confirmar que los mensajes de error se localizan (Fase 6).

---

## Decisiones abiertas (referir al contrato)

- **P2 (auth/JWT)** — `API_DOCUMENTATION.md §10`: ¿`jjwt` OK? ¿refresh token (equivalente al remember-me 30d) o un solo access token con TTL largo? Define si `PUT /auth` (refresh) existe (Fase 5) y la property `jwt.refresh.expiration.seconds` (Fase 1.3).
- **P3 (logout/revocación)** — `API_DOCUMENTATION.md §10`: stateless puro (el cliente descarta el token, sin endpoint server-side) vs revocación server-side (blacklist de jti / token versioning por usuario). Stateless puro no requiere nada; revocación reintroduce estado server-side (tensión con §4 de la wiki) y condiciona la Opción A/B del filtro (Fase 3).
- **Storage del token del lado SPA** (trade-off, `API_DOCUMENTATION.md §3/§9`, `wiki §4`): **Local Storage** (vulnerable a XSS) vs **Cookie** (vulnerable a MITM, manda el token en todos los requests incl. assets, menos control de cuándo se envía). Decisión del plan `05-spa-frontend.md`, no de éste — pero condiciona si CSRF tiene que volver (si el token viaja en cookie, CSRF vuelve a ser relevante; con header `Authorization` no).
- **Opción A vs B del filtro JWT** (Fase 3): rehidratar por email (revocación inmediata de bans, 1 read/request) vs authorities desde el claim (sin DB, revocación solo al expirar). Arrancamos con A.

---

## Checklist

- [ ] `jjwt` (api/impl/jackson) con versión por `<property>` en el pom **padre**; hijo solo `groupId`+`artifactId`; impl/jackson en `runtime`.
- [ ] `jwt.secret` / `jwt.expiration.seconds` externalizadas (`@Value`), documentadas en `application.example.properties`, **sin valor commiteado**. Bean valida largo mínimo del secreto en el constructor.
- [ ] `JwtTokenService` es `@Component` en `webapp.auth` (NO `@Service`). Genera/valida/parsea. Subject=email, claims roles+locale+uid.
- [ ] **NUNCA loguear el token** (PII — `docs/logging.md`); el `catch` loguea solo la clase de excepción.
- [ ] `JwtAuthenticationFilter extends OncePerRequestFilter`, `@Component`, puebla el `SecurityContext`; no rompe la cadena si no hay token.
- [ ] `addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class)` dentro de la chain de Spring Security.
- [ ] `web.xml`: filtro de Jersey **detrás** de `OpenEntityManagerInView` y `springSecurityFilterChain`.
- [ ] `WebAuthConfig`: `SessionCreationPolicy.STATELESS`; sacados `formLogin`/`rememberMe`/`logout`/`invalidSessionStrategy`/`replaceHistorySuccessHandler`/`preserveDestinationInvalidSessionStrategy`.
- [ ] `@EnableMethodSecurity(prePostEnabled=true)` y los `requestMatchers` (orden first-match-wins, públicos antes de `anyRequest()`) **conservados**.
- [ ] `AuthenticationEntryPoint` → **401 JSON** (no redirect a `/login`); `AccessDeniedHandler` → **403 JSON**. Mensajes vía `MessageSource`/`Accept-Language`.
- [ ] CSRF **disabled** (conservado) — NO re-flaggear (`docs/security.md`).
- [ ] `AuthenticationManager` expuesto como bean (sin `formLogin` ya no se arma solo).
- [ ] `POST /auth` (crear autenticación) valida con el `AuthenticationManager` (mismo `PasswordEncoder` + gate de cuenta); devuelve `{token, user}` + header. **No** se duplica la verificación de password.
- [ ] Clasificación unverified/deactivated/banned de `LoginFailureHandler` extraída a un helper y reusada para el body de error 403; `LoginFailureHandler` (filtro de formLogin) eliminado.
- [ ] `AuthSupport.autoLogin` adaptado para emitir token JWT (gate `isEnabled()` conservado).
- [ ] Los 5 access handlers, `AuthUser`, `UserDetailsService`, `AuthenticationFacade`, `@PreAuthorize`: **sin cambios**.
- [ ] Código muerto de redirect de sesión (`sanitizeInternalUrl/Path`, `applyPreferredLocale` si quedan huérfanos) eliminado.
- [ ] i18n por `Accept-Language`; mitigado el NPE de `LocaleContextHolder` en Jersey.
- [ ] `curl`: login→token→request OK · sin token 401 · token inválido 401 · sin permiso 403.
- [ ] P2/P3 marcadas como abiertas (refresh token / revocación).
