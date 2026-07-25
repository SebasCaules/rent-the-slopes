# 05 — Runbook de ejecución (para el ejecutor "a ciegas")

> **Qué es esto.** La secuencia **completa y ordenada de pasos atómicos** para ejecutar la migración REST + SPA. Cada paso declara qué archivos toca, el contrato exacto a escribir (o la sección fuente que lo detalla), un **done-test ejecutable** con su salida esperada, sus dependencias y qué hacer si falla. **No hay decisiones abiertas**: todo lo que tenía alternativas quedó resuelto en [`00`](00-decisiones-y-convenciones.md)/[`01`](01-backend-rest-api.md)/[`04 §2`](04-frontend-transfer-spec.md) — si un paso parece ambiguo, la respuesta está en la sección citada, no en tu criterio.
>
> **Reglas de ejecución:**
> 1. **No avances con un done-test rojo.** Se arregla el paso actual; nunca "a ver si se arregla solo".
> 2. **Respetá las dependencias.** El grafo está abajo; dentro de una fase, el orden numérico es el orden de ejecución.
> 3. **No re-decidas.** Si encontrás algo que contradice a `00`/`01`/`04`, ganan esos docs; si creés que hay un error real en ellos, anotalo y seguí con lo que dicen (se revisa después, no se improvisa).
> 4. **Tests existentes intactos:** `mvn test` (services + persistence) debe seguir verde tras cada fase backend — esa capa no se toca.
> 5. Los pasos de pantalla citan su sección de `04` (la spec) y los componentes de `03 §4` — leé esa sección completa antes de escribir el primer archivo del paso.

## Mapa de fases y dependencias

```
BACKEND                                    SPA
B0  Infra Jersey (/api/ping) ──────────┐
B1  JWT stateless (tokens, /api/auth)  │
B2  ErrorDto + mappers + PaginationLinks
B3.0 Ola 0: users + images ────────────┼──►  S-A  Módulo Maven frontend (dep: B0.CHECK)
B3.1 Ola 1: products + satélites       │     S-B  Vite + base + colors.css + fuente
B3.2 Ola 2: rents + reviews            │     S-C  Cliente API + TanStack + parseLinkHeader
B3.3 Ola 3: reports + locations + admin│     S-D  Auth client-side (dep: B3.0.CHECK)
                                       │     S-E  Routing + deep-linking (web.xml final)
                                       └──►  S-F0 Pantallas Ola 0 (dep: S-E.CHECK + B3.0.CHECK)
                                             S-F1 Pantallas Ola 1 (dep: B3.1.CHECK)
                                             S-F2 Pantallas Ola 2 (dep: B3.2.CHECK)
                                             S-F3 Pantallas Ola 3 (dep: B3.3.CHECK)
                                             S-G  i18n (puede arrancar tras S-F0)
                                             S-H  Cache + file-revving
                                             S-I  Tests transversales
                                             FIN  Purga MVC/JSP + WAR final + checklist 00 §13
```

- **Corte mínimo demostrable** (`00 §12 P14`): hasta `S-F3` incluido con las olas 0–3 — eso ya cubre todos los patrones que evalúa la defensa.
- Backend y SPA se pueden intercalar por ola (terminar `B3.n` → construir `S-Fn`), que es el modo recomendado: cada vertical queda demostrable de punta a punta.

---
# Parte I — Backend: infra Jersey + JWT + capa DTO/mappers (Fases B0, B1, B2)

> Fuente: `01-backend-rest-api.md` §2 (Fase 0), §3 (Fase 1), §4 (Fase 2) + `00-decisiones-y-convenciones.md` §6/§7/§8.
> Convención de paquetes usada en todos los pasos: recursos/DTOs/mappers/providers JAX-RS →
> `ar.edu.itba.paw.webapp.api` (+ `.dto`, `.mapper`, `.provider`); infraestructura de seguridad (JWT,
> filtros, resolvers de auth) → `ar.edu.itba.paw.webapp.auth` (paquete ya escaneado por
> `WebConfig`'s `@ComponentScan`).
>
> **Nota de alcance importante (para no romper checkpoints de piezas futuras):** esta pieza NO crea
> `UserResource`, `ProductResource` ni ningún recurso de negocio — eso es la Ola 0/1 del rollout
> (`01 §5`), asignada a otra pieza. Los checkpoints de esta pieza están adaptados para verificar
> únicamente lo que esta pieza construye (`/api/ping`, `/api/auth`). Cuando la pieza del rollout
> agregue `UserResource`, el checkpoint completo de `01 §3.6` (con `GET /api/users/{id}`) queda
> cubierto ahí, no acá.

---

## Fase B0 — Infra Jersey (checkpoint = B0.CHECK ≈ `01 §2.7`)

### B0.1 — Deps Jersey en el pom padre
- **Depende de:** —
- **Toca:** `pom.xml` (editar)
- **Qué hacer:** En `<properties>` agregar `<jersey.version>2.43</jersey.version>`. En
  `<dependencyManagement><dependencies>` agregar las 6 entradas exactas de `01 §2.1`: 6 artifacts
  `org.glassfish.jersey.{containers:jersey-container-servlet-core, ext:jersey-spring5,
  core:jersey-server, ext:jersey-bean-validation, media:jersey-media-json-jackson,
  media:jersey-media-multipart}`, todos con `<version>${jersey.version}</version>`. En
  `jersey-server` agregar el bloque `<exclusions><exclusion><groupId>javax.validation</groupId>
  <artifactId>validation-api</artifactId></exclusion></exclusions>` (evita el `NoSuchMethodError`
  de doble `validation-api` — el proyecto ya trae `2.0.1.Final` en `javax.validation-api.version`).
  No tocar ningún otro módulo.
- **Done-test:**
  ```bash
  mvn -q -N validate
  mvn help:evaluate -Dexpression=jersey.version -q -DforceStdout
  # → 2.43
  grep -c "jersey-bean-validation" pom.xml
  # → 1 (o más, si aparece también en <dependencies> de un hijo — no debería todavía)
  ```
- **Si falla:** `mvn -q -N validate` con XML mal formado → revisar cierre de tags de
  `<dependencyManagement>`; `help:evaluate` vacío → la property no quedó dentro de `<properties>`.

### B0.2 — Deps Jersey en `webapp/pom.xml`
- **Depende de:** B0.1
- **Toca:** `webapp/pom.xml` (editar)
- **Qué hacer:** Agregar las mismas 6 dependencias de `01 §2.2`, **solo `<groupId>` +
  `<artifactId>`** (la versión la resuelve `dependencyManagement`). Dejar un comentario XML junto a
  `jersey-bean-validation` citando que sin esta dependencia `@Valid` pasa de largo → 500 en vez de
  400 (`00 §11 R40`, gotcha crítico).
- **Done-test:**
  ```bash
  mvn -pl webapp -am dependency:tree -Dincludes=org.glassfish.jersey.ext:jersey-bean-validation
  # → aparece jersey-bean-validation:2.43 en el árbol de webapp
  mvn -pl webapp -am dependency:tree -Dincludes=javax.validation:validation-api
  # → UNA sola versión resuelta (2.0.1.Final), no dos copias en conflicto
  ```
- **Si falla:** `dependency:tree` no muestra `jersey-bean-validation` → falta el `<dependency>` en
  `webapp/pom.xml` o el `<properties>`/`<dependencyManagement>` de B0.1 no compiló. Dos versiones de
  `validation-api` → falta la `<exclusion>` de B0.1 en `jersey-server`.

### B0.3 — Paquete `webapp.api` + `JerseyConfig` + `@ComponentScan`
- **Depende de:** B0.2
- **Toca:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/JerseyConfig.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java` (editar)
- **Qué hacer:** Crear `JerseyConfig` con el skeleton exacto de `01 §2.3`:
  ```java
  @Component
  @ApplicationPath("/api")
  public class JerseyConfig extends ResourceConfig {
      public JerseyConfig() {
          packages("ar.edu.itba.paw.webapp.api");
          register(MultiPartFeature.class);
          register(JacksonFeature.class);
          property(ServerProperties.RESPONSE_SET_STATUS_OVER_SEND_ERROR, true);
      }
  }
  ```
  En `WebConfig`, agregar `"ar.edu.itba.paw.webapp.api"` al array de `@ComponentScan` (la lista
  actual empieza con `"ar.edu.itba.paw.webapp.controller", "ar.edu.itba.paw.webapp.auth", ...`).
  **Es obligatorio**: `jersey-spring5` resuelve las instancias de los recursos/providers JAX-RS
  anotados `@Component` a través del `WebApplicationContext` de Spring — si el paquete no está en el
  `@ComponentScan`, Spring nunca crea esos beans y Jersey no los encuentra.
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** `ClassNotFoundException`/import faltante → revisar `org.glassfish.jersey.server.ResourceConfig`,
  `org.glassfish.jersey.media.multipart.MultiPartFeature`,
  `org.glassfish.jersey.jackson.JacksonFeature`, `org.glassfish.jersey.server.ServerProperties`
  vienen de las deps agregadas en B0.2.

### B0.4 — `ObjectMapperContextResolver`
- **Depende de:** B0.3
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/api/provider/ObjectMapperContextResolver.java` (crear)
- **Qué hacer:** Skeleton exacto de `01 §2.5`:
  ```java
  @Provider
  public class ObjectMapperContextResolver implements ContextResolver<ObjectMapper> {
      private final ObjectMapper mapper;

      @Autowired
      public ObjectMapperContextResolver(final ObjectMapper mapper) {
          this.mapper = mapper;
      }

      @Override
      public ObjectMapper getContext(final Class<?> type) {
          return mapper;
      }
  }
  ```
  Esta clase necesita `@Component` (no solo `@Provider`) para que Spring inyecte el `ObjectMapper`
  bean de `WebConfig.objectMapper()` (la misma config JavaTimeModule + sin timestamps que usa MVC).
  Agregar `@Component` a la clase.
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** si Jersey usara un `ObjectMapper` distinto (por ejemplo si además queda registrado
  `jersey-media-moxy` en el classpath) las fechas se serializarían como timestamp numérico en vez de
  ISO-8601 — verificar que `jersey-media-moxy` NO está en ninguna dependencia (`01 §2.1` nota).

### B0.5 — `PingResource` (PoC)
- **Depende de:** B0.3
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/api/PingResource.java` (crear)
- **Qué hacer:** Skeleton exacto de `01 §2.6`:
  ```java
  @Path("ping")
  @Component
  public class PingResource {
      @GET
      @Produces(MediaType.APPLICATION_JSON)
      public Response ping() {
          return Response.ok(java.util.Map.of("status", "ok")).build();
      }
  }
  ```
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** import `javax.ws.rs.*` faltante → confirmar que `jersey-server` (JAX-RS API
  transitiva) está resuelta (B0.2).

### B0.6 — `web.xml`: montar el filtro Jersey bajo `/api/*`
- **Depende de:** B0.4, B0.5
- **Toca:** `webapp/src/main/webapp/WEB-INF/web.xml` (editar)
- **Qué hacer:** Agregar el `<filter>`+`<filter-mapping>` de `01 §2.4`, **después** del bloque
  `springSecurityFilterChain` existente (mismo archivo, últimos elementos antes del `<servlet>`
  `dispatcher`):
  ```xml
  <filter>
    <filter-name>jersey</filter-name>
    <filter-class>org.glassfish.jersey.servlet.ServletContainer</filter-class>
    <init-param>
      <param-name>javax.ws.rs.Application</param-name>
      <param-value>ar.edu.itba.paw.webapp.api.JerseyConfig</param-value>
    </init-param>
  </filter>
  <filter-mapping>
    <filter-name>jersey</filter-name>
    <url-pattern>/api/*</url-pattern>
  </filter-mapping>
  ```
  **NO tocar** el `<servlet>` `dispatcher`, su `<servlet-mapping>` `"/"`, ni los 3 `<error-page>`
  (403/404/500). El comentario "QUITAR" que aparece en `01 §2.4` describe el estado **final**
  (cuando el SPA reemplace las vistas, `00 §12 P13` — decisión big-bang, "JSP fuera al terminar el
  SPA") — todavía no llegamos ahí: esta pieza necesita que `curl http://localhost:8080/` siga
  sirviendo la app MVC/JSP (verificado en B0.CHECK). Ese retiro de `dispatcher`/`error-page` es tarea
  de la pieza de routing SPA (`02 Fase E`), no de esta.
  Orden de filtros resultante en el archivo (de arriba a abajo = orden de evaluación): OEMIV →
  characterEncodingFilter → resourceUrlEncodingFilter → springSecurityFilterChain → **jersey**
  (nuevo, último, `00 §8 R32`).
- **Done-test:**
  ```bash
  grep -A2 "<filter-name>jersey</filter-name>" webapp/src/main/webapp/WEB-INF/web.xml
  # → aparece el <filter-class>...ServletContainer</filter-class>
  grep -B1 "url-pattern>/api/\*" webapp/src/main/webapp/WEB-INF/web.xml
  # → filter-mapping de jersey presente
  grep -c "dispatcher" webapp/src/main/webapp/WEB-INF/web.xml
  # → sigue ≥2 (servlet + servlet-mapping intactos)
  ```
  (La verificación funcional real —que `/api/ping` responda y que `/` siga vivo— se hace en
  B0.CHECK con la app corriendo.)
- **Si falla:** si al levantar la app (B0.CHECK) `/api/ping` da 404 del contenedor (no JSON) →
  revisar que el `<url-pattern>` sea `/api/*` exacto (no `/api` sin el `/*`).

### B0.7 — `WebAuthConfig`: `permitAll` temporal para `/api/ping`
- **Depende de:** B0.5
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java` (editar)
- **Qué hacer:** El `filterChain` actual (basado en sesión) redirige cualquier request anónimo no
  matcheado a `/login` (302), incluido `/api/ping` — todavía no existe ningún matcher para `/api/**`.
  Sin este paso, el checkpoint de `01 §2.7` (`curl /api/ping` → 200) daría 302, no 200. Agregar UNA
  línea al bloque `authorizeHttpRequests`, **antes** de `.requestMatchers("/admin/**").hasRole("ADMIN")`
  (primer-match-gana):
  ```java
  .requestMatchers("/api/ping").permitAll()
  ```
  Este matcher es **temporal y estrecho** (solo `/api/ping`, no todo `/api/**`) — B1.5 lo reemplaza
  por el set definitivo stateless de matchers `/api/**` cuando se agrega JWT. No tocar nada más del
  archivo en este paso (formLogin/rememberMe/logout siguen intactos — la app MVC sigue autenticando
  por sesión hasta B1.5).
- **Done-test:**
  ```bash
  grep -n '"/api/ping").permitAll()' webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java
  # → 1 línea encontrada, antes del matcher de "/admin/**" en el archivo
  ```
- **Si falla:** si la línea queda DESPUÉS de `.anyRequest().hasAnyRole(...)`, Spring Security nunca
  la evalúa (first-match-wins) — moverla antes.

### B0.CHECK — ✅ Checkpoint Fase 0 (≈ `01 §2.7`)
- **Depende de:** B0.1, B0.2, B0.3, B0.4, B0.5, B0.6, B0.7
- **Toca:** — (solo verificación)
- **Qué hacer:** Build completo + levantar Jetty + probar que el stack Jersey responde SIN romper
  la app MVC/JSP vieja.
- **Done-test:**
  ```bash
  mvn clean package -q
  # → BUILD SUCCESS (sin conflictos de validation-api)
  (cd webapp && mvn jetty:run > /tmp/jetty-b0.log 2>&1 &)
  sleep 20
  curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/api/ping
  # → 200
  curl -s http://localhost:8080/api/ping
  # → {"status":"ok"}
  curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/
  # → 200 (la app MVC/JSP sigue viva, aún no migrada)
  pkill -f jetty-maven-plugin || true
  ```
- **Si falla:** `/api/ping` da 404 de Jersey (JSON `{"errors":...}` estilo Jersey, no el 404 del
  contenedor) → revisar `PingResource` no quedó escaneado (falta B0.3 ComponentScan o el
  `packages(...)` de `JerseyConfig`). `/api/ping` da 302 → falta B0.7. `/` deja de responder →
  revisaste/borraste el `<servlet>` `dispatcher` en B0.6 por error — restaurarlo.

---

## Fase B1 — Auth JWT stateless (checkpoint = B1.CHECK ≈ `01 §3.6`, adaptado)

### B1.1 — Deps `jjwt` + `jwt.*` en `application.properties`
- **Depende de:** B0.CHECK
- **Toca:**
  - `pom.xml` (editar)
  - `webapp/pom.xml` (editar)
  - `webapp/src/main/resources/application.properties` (editar)
  - `webapp/src/main/resources/application.example.properties` (crear)
- **Qué hacer:** En `pom.xml`: agregar `<jjwt.version>0.12.6</jjwt.version>` a `<properties>` y 3
  entradas a `<dependencyManagement>`: `io.jsonwebtoken:jjwt-api:${jjwt.version}` (scope `compile`,
  default), `io.jsonwebtoken:jjwt-impl:${jjwt.version}` (scope `runtime`),
  `io.jsonwebtoken:jjwt-jackson:${jjwt.version}` (scope `runtime`). En `webapp/pom.xml` agregar los 3
  `<dependency>` con solo `groupId`+`artifactId` (heredan versión/scope del padre). En
  `application.properties` agregar (mismo patrón que `mail.*`, propiedades externalizadas vía
  `@Value`):
  ```properties
  # JWT stateless auth (Fase B1). Secret: openssl rand -base64 48 (>= 32 bytes).
  jwt.secret=<PEGAR_AQUI_UN_SECRETO_GENERADO_CON_openssl_rand__base64_48>
  jwt.access.expiration.seconds=900
  jwt.refresh.expiration.seconds=2592000
  ```
  Generar el secreto real con `openssl rand -base64 48` y pegarlo (no dejar el placeholder — la app
  no arranca sin un valor de al menos 32 bytes, mismo patrón de validación que
  `rememberme.key` en `WebAuthConfig`). Crear `application.example.properties` (no existe hoy) con
  las 3 claves `jwt.*` **sin valor real** (`jwt.secret=` vacío), documentando el requisito de 32+
  bytes — sigue el patrón pedido por `docs/setup.md` ("Document the required keys in
  application.example.properties").
- **Done-test:**
  ```bash
  mvn -pl webapp -am dependency:tree -Dincludes=io.jsonwebtoken
  # → jjwt-api, jjwt-impl, jjwt-jackson, los 3 en 0.12.6
  grep -c "^jwt\." webapp/src/main/resources/application.properties
  # → 3
  grep -q "jwt.secret=$" webapp/src/main/resources/application.properties && echo "VACIO-MAL" || echo "OK-tiene-valor"
  # → OK-tiene-valor
  ```
- **Si falla:** `dependency:tree` no muestra `jjwt-*` → falta el `<dependency>` en `webapp/pom.xml`
  o la property/`dependencyManagement` en el padre.

### B1.2 — `JwtTokenService`
- **Depende de:** B1.1
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/JwtTokenService.java` (crear)
- **Qué hacer:** `@Component` en `webapp.auth` (infra de seguridad, NO `@Service` — `01 §3.2`).
  Contrato exacto:
  ```java
  @Component
  public class JwtTokenService {

      private static final String CLAIM_UID = "uid";
      private static final String CLAIM_ROLES = "roles";
      private static final String CLAIM_LOCALE = "locale";
      private static final String CLAIM_TYPE = "typ";
      private static final String TYPE_ACCESS = "access";
      private static final String TYPE_REFRESH = "refresh";

      private final SecretKey key;
      private final long accessExpirationSeconds;
      private final long refreshExpirationSeconds;

      @Autowired
      public JwtTokenService(@Value("${jwt.secret}") final String secret,
                             @Value("${jwt.access.expiration.seconds}") final long accessExpirationSeconds,
                             @Value("${jwt.refresh.expiration.seconds}") final long refreshExpirationSeconds) {
          this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
          this.accessExpirationSeconds = accessExpirationSeconds;
          this.refreshExpirationSeconds = refreshExpirationSeconds;
      }

      public String generateAccess(final AuthUser user) { return generate(user, TYPE_ACCESS, accessExpirationSeconds); }
      public String generateRefresh(final AuthUser user) { return generate(user, TYPE_REFRESH, refreshExpirationSeconds); }

      private String generate(final AuthUser user, final String type, final long ttlSeconds) {
          final Instant now = Instant.now();
          final List<String> roles = user.getAuthorities().stream()
                  .map(GrantedAuthority::getAuthority).collect(Collectors.toList());
          return Jwts.builder()
                  .subject(user.getUsername())
                  .claim(CLAIM_UID, user.getUserId())
                  .claim(CLAIM_ROLES, roles)
                  .claim(CLAIM_LOCALE, user.getUser().getPreferredLanguage())
                  .claim(CLAIM_TYPE, type)
                  .issuedAt(Date.from(now))
                  .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                  .signWith(key)
                  .compact();
      }

      /** Devuelve vacío ante CUALQUIER fallo (firma inválida, expirado, malformado). */
      public Optional<Jws<Claims>> parse(final String token) {
          try {
              return Optional.of(Jwts.parser().verifyWith(key).build().parseSignedClaims(token));
          } catch (final JwtException | IllegalArgumentException e) {
              return Optional.empty();
          }
      }

      /** Distingue "expiró" de cualquier otro motivo de fallo — lo usa {@code JwtAuthenticationFilter}
       *  para setear el errorCode {@code TOKEN_EXPIRED} que dispara el refresh en el cliente (00 §6 R27). */
      public boolean isExpired(final String token) {
          try {
              Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
              return false;
          } catch (final ExpiredJwtException e) {
              return true;
          } catch (final JwtException | IllegalArgumentException e) {
              return false;
          }
      }

      public static final String TYPE_ACCESS_VALUE = TYPE_ACCESS; // exponer si otro clase necesita comparar
      public static final String TYPE_REFRESH_VALUE = TYPE_REFRESH;
  }
  ```
  (Los dos `public static final` finales son azúcar para que `AuthResource`/`JwtAuthenticationFilter`
  comparen el claim `typ` sin duplicar el string literal — eliminar si el ejecutor prefiere exponer
  getters en su lugar; lo único obligatorio es que el valor de `typ` sea exactamente `"access"` /
  `"refresh"`.)
  Imports clave: `io.jsonwebtoken.{Jwts,Jws,Claims,JwtException,ExpiredJwtException}`,
  `io.jsonwebtoken.security.Keys`, `javax.crypto.SecretKey`, `ar.edu.itba.paw.webapp.auth.AuthUser`,
  `org.springframework.security.core.GrantedAuthority`.
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** `NoSuchMethodError` en `Jwts.builder().subject(...)` → confirmar que se está usando
  la API fluida de `jjwt 0.12.x` (`subject`/`claim`/`issuedAt`/`expiration`/`signWith(key)`), no la
  API vieja `setSubject`/`setClaims` (deprecada pero también válida — si el ejecutor la usa por
  error de otra versión, revisar que `jjwt.version` sea `0.12.6` exacto en el pom).

### B1.3 — `JwtAuthenticationFilter`
- **Depende de:** B1.2
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/JwtAuthenticationFilter.java` (crear)
- **Qué hacer:** `@Component`, `extends OncePerRequestFilter` (`01 §3.3`). Lee `Authorization: Bearer
  <token>`; si es un access token válido, rehidrata el `AuthUser` completo vía
  `UserDetailsService.loadUserByUsername(sub)` (**Opción A** — revalida `enabled` contra la DB en
  cada request, así un ban surte efecto inmediato). Si el token es inválido/ausente, pasa de largo en
  silencio (no lanza) dejando que el `authenticationEntryPoint` de `WebAuthConfig` (B1.5) decida el
  401. Si el fallo es específicamente "expirado", marca un atributo de request para que el entry
  point pueda devolver `errorCode: TOKEN_EXPIRED` en vez de un 401 genérico (`00 §6 R27`).
  ```java
  @Component
  public class JwtAuthenticationFilter extends OncePerRequestFilter {

      public static final String JWT_EXPIRED_ATTRIBUTE = "jwt.expired";
      private static final String BEARER_PREFIX = "Bearer ";

      private final JwtTokenService jwtTokenService;
      private final UserDetailsService userDetailsService;

      @Autowired
      public JwtAuthenticationFilter(final JwtTokenService jwtTokenService,
                                     final UserDetailsService userDetailsService) {
          this.jwtTokenService = jwtTokenService;
          this.userDetailsService = userDetailsService;
      }

      @Override
      protected void doFilterInternal(final HttpServletRequest request,
                                      final HttpServletResponse response,
                                      final FilterChain chain) throws ServletException, IOException {
          final String header = request.getHeader(HttpHeaders.AUTHORIZATION); // org.springframework.http.HttpHeaders (filtro Spring, NO javax.ws.rs)
          if (header != null && header.startsWith(BEARER_PREFIX)) {
              final String token = header.substring(BEARER_PREFIX.length());
              final Optional<Jws<Claims>> claims = jwtTokenService.parse(token);
              if (claims.isPresent() && JwtTokenService.TYPE_ACCESS_VALUE.equals(claims.get().getPayload().get("typ", String.class))) {
                  authenticateIfEnabled(claims.get().getPayload().getSubject());
              } else if (claims.isEmpty() && jwtTokenService.isExpired(token)) {
                  request.setAttribute(JWT_EXPIRED_ATTRIBUTE, Boolean.TRUE);
              }
          }
          chain.doFilter(request, response);
      }

      private void authenticateIfEnabled(final String email) {
          try {
              final UserDetails details = userDetailsService.loadUserByUsername(email);
              if (details.isEnabled()) {
                  final UsernamePasswordAuthenticationToken auth =
                          new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
                  SecurityContextHolder.getContext().setAuthentication(auth);
              }
              // enabled == false (ban/no verificado) → no autentica; entry point devuelve 401.
          } catch (final UsernameNotFoundException e) {
              // Cuenta borrada entre la emisión del token y este request — no autentica.
          }
      }
  }
  ```
  Registro dentro de la cadena de Security (`http.addFilterBefore(...)`) se hace en B1.5, **no** en
  `web.xml`.
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** ambigüedad de import `UserDetailsService` (hay dos: el de Spring y
  `ar.edu.itba.paw.webapp.auth.UserDetailsService`) → inyectar el de `webapp.auth` (implementa el de
  Spring internamente); tipar el campo con el nombre corto solo si el import es el del paquete
  `webapp.auth`, o calificar explícitamente si hace falta.

### B1.4 — `DisabledReasonResolver`
- **Depende de:** B0.CHECK
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/DisabledReasonResolver.java` (crear)
- **Qué hacer:** Extraer la clasificación de `LoginFailureHandler.resolveBaseFailureUrl` (líneas
  65-90 del archivo actual) a un componente reusable, sin la parte de construir la URL de redirect
  (eso era MVC-only). Contrato:
  ```java
  @Component
  public class DisabledReasonResolver {

      public enum Reason { UNVERIFIED, DEACTIVATED, BANNED }

      private final UserService userService;

      @Autowired
      public DisabledReasonResolver(final UserService userService) {
          this.userService = userService;
      }

      /** Clasifica por qué el login de este email disparó DisabledException. Devuelve {@code null}
       *  solo en el caso defensivo de que la cuenta haya desaparecido entre el intento de auth y esta
       *  consulta (mismo caso límite que documentaba LoginFailureHandler). */
      public Reason classify(final String email) {
          if (email == null || email.isBlank()) {
              return null;
          }
          final Optional<User> maybeUser = userService.findByEmail(email);
          if (maybeUser.isEmpty()) {
              return null;
          }
          final User user = maybeUser.get();
          if (!user.isVerified()) {
              return Reason.UNVERIFIED;
          }
          if (user.getDeactivationSource() == DeactivationSource.SELF) {
              return Reason.DEACTIVATED;
          }
          return Reason.BANNED;
      }
  }
  ```
  Esta clase NO borra todavía `LoginFailureHandler` (eso pasa en B1.5, junto con el resto del rewrite
  de `WebAuthConfig` que lo deja sin wiring) — este paso es puramente aditivo y debe compilar junto
  al `LoginFailureHandler` existente sin tocarlo.
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** import `DeactivationSource` faltante → `ar.edu.itba.paw.models.enums.DeactivationSource`.

### B1.5 — `WebAuthConfig` → STATELESS
- **Depende de:** B1.3, B1.4
- **Toca:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java` (editar — reescritura extensa)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/LoginFailureHandler.java` (borrar)
- **Qué hacer:** Reescribir `WebAuthConfig` según `01 §3.4`. Concretamente:
  - **Constructor:** queda solo con `JwtAuthenticationFilter jwtAuthenticationFilter` inyectado
    (nuevo). Eliminar los parámetros `userDetailsService`, `localeResolver`, `loginFailureHandler`,
    `rememberMeKey` y todo el bloque de validación de longitud de `rememberMeKey` — ninguno se usa ya
    en esta clase (el `AuthenticationManager` de Spring resuelve `UserDetailsService`+`PasswordEncoder`
    automáticamente desde el contexto, sin que `WebAuthConfig` los referencie directo).
  - **Agregar** `@Bean public AuthenticationManager authenticationManager(final AuthenticationConfiguration configuration) throws Exception { return configuration.getAuthenticationManager(); }`
    (formLogin ya no lo auto-cablea — hay que exponerlo explícito, `01 §3.4`).
  - **`sessionManagement`:** reemplazar el bloque actual (`invalidSessionStrategy` +
    `enableSessionUrlRewriting`) por `session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)`.
  - **`authorizeHttpRequests`:** dejar TODOS los matchers MVC existentes intactos (`/images/**`,
    `/.well-known/**`, `/error/**`, `/login`, `/register`, etc. — la app JSP sigue viva). Reemplazar
    la línea temporal de B0.7 (`"/api/ping".permitAll()`) y agregar, **antes** de
    `.requestMatchers("/admin/**").hasRole("ADMIN")`, el bloque definitivo `/api/**` de `01 §3.4`:
    ```java
    .requestMatchers("/api/ping").permitAll()
    .requestMatchers(HttpMethod.POST, "/api/auth").permitAll()
    .requestMatchers(HttpMethod.POST, "/api/users").permitAll()
    .requestMatchers(HttpMethod.GET, "/api/products/**").permitAll()
    .requestMatchers("/api/admin/**").hasRole("ADMIN")
    ```
    (`POST /api/users` y `GET /api/products/**` son forward-looking: los recursos todavía no
    existen — piezas de rollout futuras. Declararlos ahora evita tener que volver a tocar
    `WebAuthConfig` cuando esos recursos se agreguen. Un 404 de Jersey en un path permitAll sin
    recurso registrado es inofensivo.) El catch-all existente
    `.anyRequest().hasAnyRole("USER", "ADMIN")` queda al final sin cambios — cubre tanto rutas MVC
    protegidas como `/api/**` no listado arriba (incluye `DELETE /api/auth`, que requiere USER).
  - **Quitar** los bloques `.formLogin(...)`, `.rememberMe(...)`, `.logout(...)` completos.
  - **Agregar** `http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)`
    encadenado antes de `.build()`.
  - **`exceptionHandling`:** reemplazar el `authenticationEntryPoint`/`accessDeniedPage` actuales
    (basados en redirect a `/login`) por JSON puro:
    ```java
    .exceptionHandling(ex -> ex
        .authenticationEntryPoint((request, response, authException) -> {
            final boolean expired = Boolean.TRUE.equals(request.getAttribute(JwtAuthenticationFilter.JWT_EXPIRED_ATTRIBUTE));
            writeJsonAuthError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    expired ? "TOKEN_EXPIRED" : "UNAUTHENTICATED", "Authentication required");
        })
        .accessDeniedHandler((request, response, accessDeniedException) ->
            writeJsonAuthError(response, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN", "Access denied")))
    ```
    con el helper privado estático:
    ```java
    private static void writeJsonAuthError(final HttpServletResponse response, final int status,
                                           final String errorCode, final String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        // Forma igual a ErrorDto (webapp.api.dto, Fase B2) — {errorMessage, errorCode}. No se
        // reusa la clase ErrorDto acá porque Spring Security actúa ANTES que Jersey y no tiene
        // acceso al ExceptionMapper de esa capa; message/errorCode son siempre constantes propias
        // (nunca input de usuario), así que no hace falta escapar JSON.
        response.getWriter().write(
                "{\"errorMessage\":\"" + message + "\",\"errorCode\":\"" + errorCode + "\"}");
    }
    ```
  - **Quitar** `replaceHistorySuccessHandler()` y `preserveDestinationInvalidSessionStrategy()`
    completos (dead code tras quitar `formLogin`/`invalidSessionStrategy`) y sus imports huérfanos
    (`AuthUser`, `AuthSupport`, `HttpSessionRequestCache`, `SavedRequest`, `InvalidSessionStrategy`,
    `JavaScriptUtils`, `AuthenticationSuccessHandler`, `TimeUnit`, `AuthenticationTrustResolver`,
    `AuthenticationTrustResolverImpl`, `Authentication`,
    `org.springframework.web.servlet.LocaleResolver` — este último queda huérfano porque el paso
    elimina el parámetro `localeResolver` del constructor y era su único consumidor).
  - **Queda sin cambios:** `@EnableWebSecurity`, `@EnableMethodSecurity(prePostEnabled=true)`,
    `@ComponentScan("ar.edu.itba.paw.webapp.auth")`, `webSecurityCustomizer()` (ignora estáticos),
    `.headers(headers -> headers.frameOptions(fo -> fo.sameOrigin()))`, `.csrf(AbstractHttpConfigurer::disable)`
    (correcto en stateless, `00 R30`).
  - **Borrar** `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/LoginFailureHandler.java` (dead
    code: su único consumidor era `.formLogin(...).failureHandler(loginFailureHandler)`, que
    acabás de quitar; su lógica ya vive en `DisabledReasonResolver`, B1.4).
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS (ningún import huérfano, ninguna referencia a LoginFailureHandler)
  grep -rn "LoginFailureHandler" webapp/src/main/java
  # → sin resultados
  grep -n "SessionCreationPolicy.STATELESS" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java
  # → 1 línea
  ```
- **Si falla:** `cannot find symbol AuthenticationConfiguration` → import
  `org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration`.
  Si compila pero el 401 sigue siendo un redirect en vez de JSON → revisar que
  `exceptionHandling` reemplazó (no se sumó a) el bloque viejo con `accessDeniedPage(...)`.

### B1.6 — `AuthResource` (`/api/auth`): login, refresh, logout, redención de token temporal
- **Depende de:** B1.5
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/api/AuthResource.java` (crear)
- **Qué hacer:** `@Path("auth") @Component` en `webapp.api` (`01 §3.5`). Un único método `POST`
  que distingue por el esquema del header `Authorization`: `Basic` → login (contraseña real O
  token temporal de reset/verify — `00 §7`); `Bearer` → refresh (rota ambos tokens, `00 §6 R27/R28`).
  `DELETE` → logout stateless (sin blacklist, `00 §12 P3`).
  ```java
  @Path("auth")
  @Component
  public class AuthResource {

      private static final Logger LOGGER = LoggerFactory.getLogger(AuthResource.class);
      private static final String BASIC_PREFIX = "Basic ";
      private static final String BEARER_PREFIX = "Bearer ";

      @Context private HttpHeaders headers; // javax.ws.rs.core.HttpHeaders (recurso JAX-RS, NO org.springframework.http)
      @Context private UriInfo uriInfo;

      private final AuthenticationManager authenticationManager;
      private final UserDetailsService userDetailsService;
      private final JwtTokenService jwtTokenService;
      private final PasswordResetService passwordResetService;
      private final EmailVerificationService emailVerificationService;
      private final DisabledReasonResolver disabledReasonResolver;

      @Autowired
      public AuthResource(final AuthenticationManager authenticationManager,
                          final UserDetailsService userDetailsService,
                          final JwtTokenService jwtTokenService,
                          final PasswordResetService passwordResetService,
                          final EmailVerificationService emailVerificationService,
                          final DisabledReasonResolver disabledReasonResolver) {
          this.authenticationManager = authenticationManager;
          this.userDetailsService = userDetailsService;
          this.jwtTokenService = jwtTokenService;
          this.passwordResetService = passwordResetService;
          this.emailVerificationService = emailVerificationService;
          this.disabledReasonResolver = disabledReasonResolver;
      }

      @POST
      public Response authenticate() {
          final String header = headers.getHeaderString(HttpHeaders.AUTHORIZATION);
          if (header == null) {
              return authError(Response.Status.UNAUTHORIZED, "UNAUTHENTICATED", "Missing Authorization header");
          }
          if (header.startsWith(BEARER_PREFIX)) {
              return refresh(header.substring(BEARER_PREFIX.length()));
          }
          if (header.startsWith(BASIC_PREFIX)) {
              return login(header.substring(BASIC_PREFIX.length()));
          }
          return authError(Response.Status.UNAUTHORIZED, "UNAUTHENTICATED", "Unsupported Authorization scheme");
      }

      @DELETE
      public Response logout() {
          // Stateless: nada que invalidar server-side (sin blacklist, 00 §12 P3). El cliente
          // descarta ambos tokens. 204 = "listo", sin body.
          return Response.noContent().build();
      }

      private Response login(final String basicCredentials) {
          final String decoded = new String(Base64.getDecoder().decode(basicCredentials), StandardCharsets.UTF_8);
          final int sep = decoded.indexOf(':');
          if (sep < 0) {
              return authError(Response.Status.UNAUTHORIZED, "UNAUTHENTICATED", "Malformed Basic credentials");
          }
          final String email = decoded.substring(0, sep);
          final String secret = decoded.substring(sep + 1);
          try {
              final AuthUser authUser = authenticateOrRedeemToken(email, secret);
              return tokenResponse(authUser);
          } catch (final DisabledException disabled) {
              final DisabledReasonResolver.Reason reason = disabledReasonResolver.classify(email);
              final String errorCode = reason == null ? "UNAUTHENTICATED" : reason.name();
              LOGGER.warn("Login rejected, account disabled: reason={}", errorCode);
              return authError(Response.Status.UNAUTHORIZED, errorCode, "Account is not usable");
          } catch (final AuthenticationException badCredentials) {
              LOGGER.warn("Login rejected: invalid credentials");
              return authError(Response.Status.UNAUTHORIZED, "UNAUTHENTICATED", "Invalid email or password");
          }
      }

      /** Intenta autenticación normal (delegada 100% a AuthenticationManager, 00 R29); si falla por
       *  password incorrecta O por cuenta deshabilitada (no-verificada todavía cuenta como
       *  DisabledException — ver AuthUser.isEnabled), intenta reconocer el secret como un token
       *  temporal de reset o de verificación (patrón "token = contraseña temporal", 00 §7). */
      private AuthUser authenticateOrRedeemToken(final String email, final String secret) {
          try {
              final Authentication auth = authenticationManager.authenticate(
                      new UsernamePasswordAuthenticationToken(email, secret));
              return (AuthUser) auth.getPrincipal();
          } catch (final BadCredentialsException | DisabledException authFailure) {
              return redeemTemporaryToken(email, secret, authFailure);
          }
      }

      private AuthUser redeemTemporaryToken(final String email, final String token, final RuntimeException original) {
          User resolved;
          try {
              resolved = passwordResetService.validateToken(token);
          } catch (final InvalidPasswordResetTokenException resetInvalid) {
              try {
                  resolved = emailVerificationService.verifyByToken(token);
              } catch (final InvalidVerificationTokenException verifyInvalid) {
                  throw original;
              }
          }
          if (!email.equalsIgnoreCase(resolved.getEmail())) {
              throw original;
          }
          return (AuthUser) userDetailsService.loadUserByUsername(resolved.getEmail());
      }

      private Response refresh(final String refreshToken) {
          final Optional<Jws<Claims>> claims = jwtTokenService.parse(refreshToken);
          if (claims.isEmpty() || !JwtTokenService.TYPE_REFRESH_VALUE.equals(claims.get().getPayload().get("typ", String.class))) {
              return authError(Response.Status.UNAUTHORIZED, "TOKEN_EXPIRED", "Refresh token invalid or expired");
          }
          final String email = claims.get().getPayload().getSubject();
          final UserDetails details;
          try {
              details = userDetailsService.loadUserByUsername(email);
          } catch (final UsernameNotFoundException gone) {
              return authError(Response.Status.UNAUTHORIZED, "TOKEN_EXPIRED", "Account no longer exists");
          }
          if (!details.isEnabled()) {
              return authError(Response.Status.UNAUTHORIZED, "BANNED", "Account is disabled");
          }
          return tokenResponse((AuthUser) details);
      }

      private Response tokenResponse(final AuthUser authUser) {
          final String access = jwtTokenService.generateAccess(authUser);
          final String refresh = jwtTokenService.generateRefresh(authUser);
          final String selfHref = uriInfo.getBaseUriBuilder()
                  .path("users").path(String.valueOf(authUser.getUserId())).build().toString();
          final Map<String, Object> body = Map.of(
                  "_links", Map.of("self", Map.of("href", selfHref)));
          return Response.ok(body)
                  .header("X-Access-Token", access)
                  .header("X-Refresh-Token", refresh)
                  .build();
      }

      private Response authError(final Response.Status status, final String errorCode, final String message) {
          return Response.status(status)
                  .type(MediaType.APPLICATION_JSON)
                  .entity(Map.of("errorMessage", message, "errorCode", errorCode))
                  .build();
      }
  }
  ```
  **Nota de alcance:** la reactivación de una cuenta self-deactivated vía token mailed (§7.7,
  "self-deactivated → reactivación") NO está cableada acá — el único método de servicio existente
  para reactivación (`UserService.selfReactivate(email, rawPassword)`) espera la contraseña real, no
  un token, y el endpoint disparador (`POST /users` con el MIME "token-request") es parte del
  rollout de Ola 0 (otra pieza). Esta pieza solo redime los dos flujos que SÍ tienen un método de
  servicio con la forma "token → User" ya existente: `PasswordResetService.validateToken` y
  `EmailVerificationService.verifyByToken`.
- **Done-test:** ver B1.CHECK (requiere la app corriendo).
- **Si falla:** `ClassCastException` a `AuthUser` en `auth.getPrincipal()` → confirmar que
  `UserDetailsService.loadUserByUsername` (el de `webapp.auth`, inyectado como
  `AuthenticationManager`'s `UserDetailsService` vía el `DaoAuthenticationProvider` implícito) sigue
  devolviendo instancias de `AuthUser` (no cambió en esta pieza).

### B1.CHECK — ✅ Checkpoint Fase 1 (adaptado de `01 §3.6` — sin `UserResource`, todavía no existe)
- **Depende de:** B1.6
- **Toca:** — (solo verificación)
- **Qué hacer:** Verificar login/refresh/logout end-to-end contra un usuario real de la base local.
  Crear el usuario registrándose vía la UI MVC que sigue viva (`/register` en el browser, con
  `webapp` corriendo) y luego marcar la cuenta como verificada a mano con un UPDATE puntual contra la
  tabla `users` (columna `verified BOOLEAN`, keyed por `email` — confirmar contra
  `persistence/src/main/resources/db/migration/V5__auth_inline_tokens_and_language.sql` o
  `persistence/src/test/resources/schema.sql` si el nombre de columna cambiara en el futuro):
  ```sql
  UPDATE users SET verified = TRUE WHERE email = '<EMAIL>';
  ```
  Sustituir `<EMAIL>`/`<PASSWORD>` por las credenciales reales usadas al registrarse.
- **Done-test:**
  ```bash
  mvn clean package -q
  (cd webapp && mvn jetty:run > /tmp/jetty-b1.log 2>&1 &)
  sleep 20

  # /api/ping sigue público (matcher no tocado en B1.5)
  curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/api/ping
  # → 200

  # login con credenciales correctas → tokens en headers de RESPUESTA (no en Authorization)
  curl -s -D - -o /dev/null -u '<EMAIL>:<PASSWORD>' -X POST http://localhost:8080/api/auth
  # → HTTP/1.1 200 ; X-Access-Token: eyJ...; X-Refresh-Token: eyJ...

  # login con password incorrecta → 401 JSON con errorCode
  curl -s -u '<EMAIL>:wrong-password' -X POST http://localhost:8080/api/auth
  # → {"errorMessage":"Invalid email or password","errorCode":"UNAUTHENTICATED"}

  # refresh: reintentar con Bearer <REFRESH> (copiado del login exitoso de arriba)
  curl -s -D - -o /dev/null -H 'Authorization: Bearer <REFRESH>' -X POST http://localhost:8080/api/auth
  # → HTTP/1.1 200 ; X-Access-Token y X-Refresh-Token DISTINTOS a los del login (rotación, R27)

  # sin token en un endpoint protegido cualquiera bajo /api (usar DELETE /api/auth mismo)
  curl -s -D - -o /dev/null -X DELETE http://localhost:8080/api/auth
  # → HTTP/1.1 401 ; body {"errorMessage":"Authentication required","errorCode":"UNAUTHENTICATED"}

  # logout autenticado
  curl -s -D - -o /dev/null -H 'Authorization: Bearer <ACCESS>' -X DELETE http://localhost:8080/api/auth
  # → HTTP/1.1 204

  # la app MVC/JSP sigue respondiendo en / (aunque /login ya no procesa formLogin — fuera de
  # alcance de este checkpoint: el retiro completo de la superficie JSP es la pieza SPA)
  curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/
  # → 200

  pkill -f jetty-maven-plugin || true
  ```
- **Si falla:** login da 401 aun con password correcta → revisar que `AuthenticationManager` esté
  expuesto como `@Bean` (B1.5) y que `PasswordEncoder`/`UserDetailsService` sigan siendo beans
  (no se tocaron). Refresh da 401 `TOKEN_EXPIRED` con un refresh recién emitido → revisar el claim
  `typ` se está comparando contra el string `"refresh"` exacto (no `"access"`). `DELETE /api/auth`
  sin token da 403 en vez de 401 → revisar que el matcher `/api/**` catch-all esté DESPUÉS de los
  matchers públicos y que el filtro JWT esté antes de `UsernamePasswordAuthenticationFilter` en la
  cadena.

---

## Fase B2 — DTOs, HATEOAS, `ExceptionMapper`s, paginación (checkpoint = B2.CHECK ≈ `01 §4.4`)

### B2.1 — `ErrorDto`
- **Depende de:** B1.CHECK
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/api/dto/ErrorDto.java` (crear)
- **Qué hacer:** Los 3 campos (`field`, `errorMessage`, `errorCode`), todos `@JsonInclude(NON_NULL)`
  (`01 §4.3`). Constructor no-arg (deserialización) + factories estáticos para no repetir
  `new ErrorDto(null, x, null)` en cada mapper:
  ```java
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public class ErrorDto {
      private String field;
      private String errorMessage;
      private String errorCode;

      public ErrorDto() { }

      public ErrorDto(final String field, final String errorMessage, final String errorCode) {
          this.field = field;
          this.errorMessage = errorMessage;
          this.errorCode = errorCode;
      }

      public static ErrorDto of(final String errorMessage) { return new ErrorDto(null, errorMessage, null); }
      public static ErrorDto of(final String errorMessage, final String errorCode) { return new ErrorDto(null, errorMessage, errorCode); }
      public static ErrorDto ofField(final String field, final String errorMessage) { return new ErrorDto(field, errorMessage, null); }

      public String getField() { return field; }
      public void setField(final String field) { this.field = field; }
      public String getErrorMessage() { return errorMessage; }
      public void setErrorMessage(final String errorMessage) { this.errorMessage = errorMessage; }
      public String getErrorCode() { return errorCode; }
      public void setErrorCode(final String errorCode) { this.errorCode = errorCode; }
  }
  ```
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** — (clase trivial, sin dependencias externas más allá de Jackson).

### B2.2 — Anotación `@PATCH`
- **Depende de:** B0.3
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/api/PATCH.java` (crear)
- **Qué hacer:** JAX-RS no trae `@PATCH` de fábrica (`01 §5`, nota bajo el esqueleto canónico):
  ```java
  @Target(ElementType.METHOD)
  @Retention(RetentionPolicy.RUNTIME)
  @HttpMethod("PATCH")
  public @interface PATCH {
  }
  ```
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** — (anotación trivial).

### B2.3 — `PaginationLinks`
- **Depende de:** B0.3
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/api/PaginationLinks.java` (crear)
- **Qué hacer:** Traduce `Page<T>` (`ar.edu.itba.paw.models.Page`, ya clampeado en el DAO por
  `Pagination.clamp`) a header `Link` (RFC 8288, rels `first`/`prev`/`next`/`last`) + `X-Total-Count`
  (`00 §4 R17`). Usa `Page.hasPreviousPage()`/`hasNextPage()`/`getTotalPages()` ya existentes en el
  modelo — no reimplementar el clamp ni la aritmética acá.
  ```java
  public final class PaginationLinks {

      private static final String TOTAL_COUNT_HEADER = "X-Total-Count";
      private static final String PAGE_PARAM = "page";

      private PaginationLinks() {
      }

      public static <T> Response.ResponseBuilder attach(final Response.ResponseBuilder rb,
                                                         final UriInfo uriInfo,
                                                         final Page<T> page) {
          rb.link(pageUri(uriInfo, 1), "first");
          if (page.hasPreviousPage()) {
              rb.link(pageUri(uriInfo, page.getPageNumber() - 1), "prev");
          }
          if (page.hasNextPage()) {
              rb.link(pageUri(uriInfo, page.getPageNumber() + 1), "next");
          }
          rb.link(pageUri(uriInfo, page.getTotalPages()), "last");
          rb.header(TOTAL_COUNT_HEADER, page.getTotalCount());
          return rb;
      }

      private static URI pageUri(final UriInfo uriInfo, final int pageNumber) {
          // replaceQueryParam PRESERVA los demás query params (search, filtros) — equivalente REST
          // de los hidden fields del JSP (docs/pagination-and-search.md).
          return uriInfo.getRequestUriBuilder().replaceQueryParam(PAGE_PARAM, pageNumber).build();
      }
  }
  ```
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** `Page` no tiene `hasPreviousPage()`/`hasNextPage()`/`getTotalPages()` → confirmar
  import `ar.edu.itba.paw.models.Page` (no una clase homónima de otro paquete).

### B2.4 — `ExceptionMapper`s: familia 404 (`NotFoundExceptionMapper`)
- **Depende de:** B2.1
- **Toca:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/ResourceNotFoundExceptionMapper.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/RentNotFoundExceptionMapper.java` (crear)
- **Qué hacer:** JAX-RS resuelve `ExceptionMapper<E>` por tipo exacto/más específico — como
  `ResourceNotFoundException` y `RentNotFoundException` NO comparten un ancestro propio (ambas
  extienden `RuntimeException` directamente), hacen falta 2 clases físicas para cubrir la fila
  "`NotFoundExceptionMapper`" de la tabla de `01 §4.3` (nota explícita del plan: "un paso puede crear
  varios mappers si el skeleton es idéntico"). `MethodArgumentTypeMismatchException` (la 3ra
  excepción listada en esa fila) es un tipo de **Spring MVC** — no aplica a Jersey: cuando un
  `@PathParam Long id` no puede parsear un valor no numérico, Jersey devuelve 404 nativo sin pasar
  por ningún `ExceptionMapper` (mejora gratis, mismo patrón que el 405 nativo de `01 §4.3`) — no
  escribir mapper para eso.
  Skeleton (repetir para cada exception type, cambiando solo la clase genérica y el nombre):
  ```java
  @Provider
  public class ResourceNotFoundExceptionMapper implements ExceptionMapper<ResourceNotFoundException> {
      @Override
      public Response toResponse(final ResourceNotFoundException ex) {
          return Response.status(Response.Status.NOT_FOUND)
                  .entity(ErrorDto.of(ex.getMessage()))
                  .type(MediaType.APPLICATION_JSON)
                  .build();
      }
  }
  ```
  ```java
  @Provider
  public class RentNotFoundExceptionMapper implements ExceptionMapper<RentNotFoundException> {
      @Override
      public Response toResponse(final RentNotFoundException ex) {
          return Response.status(Response.Status.NOT_FOUND)
                  .entity(ErrorDto.of(ex.getMessage()))
                  .type(MediaType.APPLICATION_JSON)
                  .build();
      }
  }
  ```
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** — (clases triviales, sin dependencias).

### B2.5 — `ExceptionMapper`s: familia 403 (`ForbiddenExceptionMapper`)
- **Depende de:** B2.1
- **Toca:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/ForbiddenExceptionMapper.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/SpringAccessDeniedExceptionMapper.java` (crear)
- **Qué hacer:** 2 clases (mismo motivo que B2.4: `ForbiddenException` y Spring's
  `org.springframework.security.access.AccessDeniedException` no comparten ancestro propio). Loguear
  WARN con `ex.getMessage()` (mismo nivel que `GlobalExceptionHandler.handle403`/`handleAccessDenied`).
  ```java
  @Provider
  public class ForbiddenExceptionMapper implements ExceptionMapper<ForbiddenException> {
      private static final Logger LOGGER = LoggerFactory.getLogger(ForbiddenExceptionMapper.class);
      @Override
      public Response toResponse(final ForbiddenException ex) {
          LOGGER.warn("Forbidden access: {}", ex.getMessage());
          return Response.status(Response.Status.FORBIDDEN)
                  .entity(ErrorDto.of(ex.getMessage())).type(MediaType.APPLICATION_JSON).build();
      }
  }
  ```
  ```java
  @Provider
  public class SpringAccessDeniedExceptionMapper implements ExceptionMapper<AccessDeniedException> {
      private static final Logger LOGGER = LoggerFactory.getLogger(SpringAccessDeniedExceptionMapper.class);
      @Override
      public Response toResponse(final AccessDeniedException ex) {
          LOGGER.warn("Access denied by @PreAuthorize: {}", ex.getMessage());
          return Response.status(Response.Status.FORBIDDEN)
                  .entity(ErrorDto.of(ex.getMessage())).type(MediaType.APPLICATION_JSON).build();
      }
  }
  ```
  (`AccessDeniedException` acá es `org.springframework.security.access.AccessDeniedException` — la
  misma que hoy captura `GlobalExceptionHandler.handleAccessDenied`; NO confundir con la excepción
  homónima de otros paquetes.)
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** ambigüedad de import `AccessDeniedException` (existe también en
  `javax.naming`/otros) → usar `org.springframework.security.access.AccessDeniedException`.

### B2.6 — `ExceptionMapper`s: familia 409 (`ConflictExceptionMapper`) — 11 clases
- **Depende de:** B2.1
- **Toca:** 11 archivos nuevos bajo `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/`:
  `ConflictExceptionMapper.java`, `MissingPickupSpotExceptionMapper.java`,
  `InvalidRentStateExceptionMapper.java`, `RentPeriodNotEndedExceptionMapper.java`,
  `ProviderCbuRequiredExceptionMapper.java`, `NoPriceForRentRangeExceptionMapper.java`,
  `PickupSpotInUseExceptionMapper.java`, `AlreadyReviewedExceptionMapper.java`,
  `ReviewAlreadyRepliedExceptionMapper.java`, `VerificationCooldownExceptionMapper.java`,
  `IdentityConflictExceptionMapper.java` (todas crear)
- **Qué hacer:** Fila más grande de la tabla de `01 §4.3` porque, salvo
  `DuplicatePickupSpotException` (que SÍ extiende `ConflictException` y por lo tanto queda cubierta
  automáticamente por `ConflictExceptionMapper` sin clase propia — JAX-RS resuelve por jerarquía),
  el resto de las excepciones 409 extiende `RuntimeException` directamente (verificado en el código:
  ninguna comparte ancestro con `ConflictException` salvo `DuplicatePickupSpotException` y
  `MissingPickupSpotException`). `MissingPickupSpotException` SÍ extiende `ConflictException`, pero
  necesita su PROPIO mapper (más específico, Jersey lo prioriza sobre el genérico) porque lleva un
  `errorCode` distinto (`PICKUP_SPOT_CONFLICT`, reemplaza el flag `pickupSpotConflict=true` que hoy
  agrega `GlobalExceptionHandler.handleMissingPickupSpot` al modelo MVC).

  **Skeleton genérico** (9 de las 11 clases — todas EXCEPTO `MissingPickupSpotException` e
  `IdentityConflictException`, que llevan cuerpo especial abajo). Reemplazar `<ExceptionType>` y
  `<NombreClase>` por cada fila de la tabla; el mensaje de log es opcional pero recomendado
  (WARN, mismo texto que el `LOGGER.warn` correspondiente en `GlobalExceptionHandler` cuando existe
  uno hoy — para `VerificationCooldownException`, que hoy NO tiene handler dedicado y cae al 500,
  usar un mensaje nuevo consistente):

  | Clase mapper | Tipo de excepción | Mensaje de log (WARN) |
  |---|---|---|
  | `ConflictExceptionMapper` | `ConflictException` (cubre `DuplicatePickupSpotException`) | `"Conflict: {}"` |
  | `InvalidRentStateExceptionMapper` | `InvalidRentStateException` | (sin log — GlobalExceptionHandler tampoco loguea este caso) |
  | `RentPeriodNotEndedExceptionMapper` | `RentPeriodNotEndedException` | (sin log) |
  | `ProviderCbuRequiredExceptionMapper` | `ProviderCbuRequiredException` | `"Approve rejected because provider has no CBU: {}"` |
  | `NoPriceForRentRangeExceptionMapper` | `NoPriceForRentRangeException` | `"Rent rejected because product has no effective price for the requested range: {}"` |
  | `PickupSpotInUseExceptionMapper` | `PickupSpotInUseException` | `"Pickup spot removal rejected: {}"` |
  | `AlreadyReviewedExceptionMapper` | `AlreadyReviewedException` | `"Review rejected: {}"` |
  | `ReviewAlreadyRepliedExceptionMapper` | `ReviewAlreadyRepliedException` | `"Reply rejected: {}"` |
  | `VerificationCooldownExceptionMapper` | `VerificationCooldownException` | `"Verification resend rejected by cooldown: {}"` (excepción NUEVA en la tabla — hoy cae al 500 genérico; este mapper le da 409, cerrando el TODO de `01 §0`) |

  ```java
  @Provider
  public class ProviderCbuRequiredExceptionMapper implements ExceptionMapper<ProviderCbuRequiredException> {
      private static final Logger LOGGER = LoggerFactory.getLogger(ProviderCbuRequiredExceptionMapper.class);
      @Override
      public Response toResponse(final ProviderCbuRequiredException ex) {
          LOGGER.warn("Approve rejected because provider has no CBU: {}", ex.getMessage());
          return Response.status(Response.Status.CONFLICT)
                  .entity(ErrorDto.of(ex.getMessage())).type(MediaType.APPLICATION_JSON).build();
      }
  }
  ```
  (Repetir cambiando el tipo genérico, el nombre de clase y, si la tabla trae uno, el `LOGGER.warn`;
  las 2 filas marcadas "sin log" van sin la línea `LOGGER.warn`, solo `Response.status(CONFLICT)...`.)

  **`MissingPickupSpotExceptionMapper`** (cuerpo especial — `errorCode: PICKUP_SPOT_CONFLICT`):
  ```java
  @Provider
  public class MissingPickupSpotExceptionMapper implements ExceptionMapper<MissingPickupSpotException> {
      private static final Logger LOGGER = LoggerFactory.getLogger(MissingPickupSpotExceptionMapper.class);
      @Override
      public Response toResponse(final MissingPickupSpotException ex) {
          LOGGER.warn("Conflict (missing pickup spot): {}", ex.getMessage());
          return Response.status(Response.Status.CONFLICT)
                  .entity(ErrorDto.of(ex.getMessage(), "PICKUP_SPOT_CONFLICT"))
                  .type(MediaType.APPLICATION_JSON).build();
      }
  }
  ```

  **`IdentityConflictExceptionMapper`** (cuerpo especial — `errorCode: IDENTITY_CONFLICT` + los 4
  nombres en conflicto en el body, sin loguear nombre/apellido por PII — `docs/logging.md`):
  ```java
  @Provider
  public class IdentityConflictExceptionMapper implements ExceptionMapper<IdentityConflictException> {
      private static final Logger LOGGER = LoggerFactory.getLogger(IdentityConflictExceptionMapper.class);
      @Override
      public Response toResponse(final IdentityConflictException ex) {
          LOGGER.debug("Registration identity conflict"); // sin PII (nombre/apellido) — docs/logging.md
          final Map<String, Object> body = new LinkedHashMap<>();
          body.put("errorMessage", ex.getMessage());
          body.put("errorCode", "IDENTITY_CONFLICT");
          body.put("existingName", ex.getExistingName());
          body.put("existingSurname", ex.getExistingSurname());
          body.put("newName", ex.getNewName());
          body.put("newSurname", ex.getNewSurname());
          return Response.status(Response.Status.CONFLICT)
                  .entity(body).type(MediaType.APPLICATION_JSON).build();
      }
  }
  ```
  Esta clase migra a REST el comportamiento de `LoginControllerAdvice.handleIdentityConflict`
  (`webapp/.../controller/LoginControllerAdvice.java`) — **no borrar** ese `@ControllerAdvice` MVC:
  el `/register` JSP sigue vivo y lo sigue necesitando hasta que el SPA lo reemplace (`00 §12 P13`).
  Este mapper es puramente aditivo, para la superficie `/api/**`.
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  find webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper -iname "*ConflictException*.java" -o -iname "*PickupSpot*Mapper.java" -o -iname "*Review*Mapper.java" -o -iname "VerificationCooldownExceptionMapper.java" -o -iname "IdentityConflictExceptionMapper.java" -o -iname "InvalidRentStateExceptionMapper.java" -o -iname "RentPeriodNotEndedExceptionMapper.java" -o -iname "ProviderCbuRequiredExceptionMapper.java" -o -iname "NoPriceForRentRangeExceptionMapper.java" | wc -l
  # → 11
  ```
- **Si falla:** Jersey devuelve 500 en vez de 409 para alguna de estas excepciones en tiempo de
  ejecución (verificable recién en piezas de rollout, cuando exista un recurso que las lance) →
  confirmar que el mapper implementa `ExceptionMapper<TipoExacto>` (no un supertipo demasiado
  genérico) y que quedó bajo `webapp.api.mapper` (escaneado por `packages(...)` de `JerseyConfig`).

### B2.7 — `ExceptionMapper`s: familia 400 no-validación (`BadRequestExceptionMapper`)
- **Depende de:** B2.1
- **Toca:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/MissingRequiredFieldExceptionMapper.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/InvalidUserExceptionMapper.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/InvalidBlockDateExceptionMapper.java` (crear)
- **Qué hacer:** 3 clases (mismo motivo de siempre: ninguna comparte ancestro propio). Todas
  `Response.Status.BAD_REQUEST` + `LOGGER.warn(...)` con el mismo texto que su handler actual en
  `GlobalExceptionHandler`:
  - `MissingRequiredFieldExceptionMapper` → `LOGGER.warn("Missing required field: {}", ex.getMessage())`
  - `InvalidUserExceptionMapper` → `LOGGER.warn("Invalid user input: {}", ex.getMessage())`
  - `InvalidBlockDateExceptionMapper` → `LOGGER.warn("Invalid block date: {}", ex.getMessage())`
  ```java
  @Provider
  public class MissingRequiredFieldExceptionMapper implements ExceptionMapper<MissingRequiredFieldException> {
      private static final Logger LOGGER = LoggerFactory.getLogger(MissingRequiredFieldExceptionMapper.class);
      @Override
      public Response toResponse(final MissingRequiredFieldException ex) {
          LOGGER.warn("Missing required field: {}", ex.getMessage());
          return Response.status(Response.Status.BAD_REQUEST)
                  .entity(ErrorDto.of(ex.getMessage())).type(MediaType.APPLICATION_JSON).build();
      }
  }
  ```
  (Repetir el mismo skeleton para `InvalidUserException`/`InvalidBlockDateException`, cambiando el
  tipo genérico, el nombre de clase y el texto del log según la tabla de arriba.)
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** — (clases triviales).

### B2.8 — `ConstraintViolationMapper` (400, validación, i18n por `Accept-Language`)
- **Depende de:** B2.1
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/ConstraintViolationMapper.java` (crear)
- **Qué hacer:** El mapper "del video" (`01 §4.3`, `00 R41`) — el único de todos los mappers de esta
  pieza que necesita ser `@Component` (inyecta `MessageSource`) y que **NO** puede usar
  `LocaleContextHolder.getLocale()` (da NPE en el contexto Jersey — el filtro de locale de MVC no
  corre para requests `/api/**`). El locale sale de `@Context HttpHeaders` → `Accept-Language`.
  ```java
  @Provider
  @Component
  public class ConstraintViolationMapper implements ExceptionMapper<ConstraintViolationException> {

      @Autowired
      private MessageSource messageSource;

      @Context
      private HttpHeaders headers; // javax.ws.rs.core.HttpHeaders (provider JAX-RS)

      @Override
      public Response toResponse(final ConstraintViolationException ex) {
          final Locale locale = resolveLocale();
          final List<ErrorDto> errors = ex.getConstraintViolations().stream()
                  .map(v -> ErrorDto.ofField(leafField(v.getPropertyPath()), resolveMessage(v, locale)))
                  .collect(Collectors.toList());
          return Response.status(Response.Status.BAD_REQUEST)
                  .entity(new GenericEntity<List<ErrorDto>>(errors) { })
                  .type(MediaType.APPLICATION_JSON)
                  .build();
      }

      private Locale resolveLocale() {
          final List<Locale> accepted = headers.getAcceptableLanguages();
          return (accepted == null || accepted.isEmpty()) ? Locale.forLanguageTag("es") : accepted.get(0);
      }

      /** El path completo llega como "create.arg0.password" — el leaf ("password") es lo que
       *  identifica el campo para el front (00 R41). */
      private String leafField(final javax.validation.Path path) {
          String leaf = "";
          for (final javax.validation.Path.Node node : path) {
              leaf = node.getName();
          }
          return leaf;
      }

      private String resolveMessage(final ConstraintViolation<?> violation, final Locale locale) {
          // El messageTemplate de Hibernate Validator llega como "{clave.i18n}" — pelarle las
          // llaves para resolverlo contra el mismo MessageSource que usa MVC.
          final String template = violation.getMessageTemplate();
          final String key = template.startsWith("{") && template.endsWith("}")
                  ? template.substring(1, template.length() - 1) : template;
          try {
              return messageSource.getMessage(key, null, locale);
          } catch (final org.springframework.context.NoSuchMessageException e) {
              return violation.getMessage(); // fallback: mensaje ya interpolado por Hibernate Validator
          }
      }
  }
  ```
  **No** overridear el `Validator` de Jersey (registra en HK2 e ignora el `ContextResolver` de
  JAX-RS) — la localización se resuelve enteramente acá, en el mapper (`01 §4.3`, última nota).
- **Done-test:** ver B2.CHECK (requiere la app corriendo y un recurso con `@Valid` — se usa el
  propio `AuthResource` no sirve porque no tiene `@Valid`; la verificación real de este mapper llega
  con la primera pieza de rollout que declare un DTO `@Valid`. Por ahora, done-test de compilación):
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** `NoSuchMethodError` en `ConstraintViolation.getMessageTemplate()` → confirmar que
  `javax.validation:validation-api` resuelto es la única versión (`2.0.1.Final`, sin conflicto — ver
  B0.2).

### B2.9 — `ExceptionMapper`s: familia 410 (`GoneExceptionMapper`)
- **Depende de:** B2.1
- **Toca:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/InvalidPasswordResetTokenExceptionMapper.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/InvalidVerificationTokenExceptionMapper.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/InvalidAdminInviteTokenExceptionMapper.java` (crear)
- **Qué hacer:** 3 clases, todas `Response.Status.GONE` (410) + `LOGGER.warn(...)` con el mismo
  texto estático (sin interpolar `ex.getMessage()`, igual que hoy en `GlobalExceptionHandler`, para
  no filtrar el token en logs):
  - `InvalidPasswordResetTokenExceptionMapper` → `LOGGER.warn("Reset password page accessed with invalid or expired token")`
  - `InvalidVerificationTokenExceptionMapper` → `LOGGER.warn("Email verification attempted with invalid or expired token")`
  - `InvalidAdminInviteTokenExceptionMapper` → `LOGGER.warn("Admin invite registration attempted with invalid, missing or expired token")`
  ```java
  @Provider
  public class InvalidPasswordResetTokenExceptionMapper implements ExceptionMapper<InvalidPasswordResetTokenException> {
      private static final Logger LOGGER = LoggerFactory.getLogger(InvalidPasswordResetTokenExceptionMapper.class);
      @Override
      public Response toResponse(final InvalidPasswordResetTokenException ex) {
          LOGGER.warn("Reset password page accessed with invalid or expired token");
          return Response.status(Response.Status.GONE)
                  .entity(ErrorDto.of(ex.getMessage())).type(MediaType.APPLICATION_JSON).build();
      }
  }
  ```
  (Repetir para las otras 2, mismo skeleton, cambiando tipo/clase/texto de log.)
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** — (clases triviales).

### B2.10 — `PayloadTooLargeExceptionMapper` (413) + `GenericExceptionMapper` (500)
- **Depende de:** B2.1
- **Toca:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/PayloadTooLargeExceptionMapper.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper/GenericExceptionMapper.java` (crear)
- **Qué hacer:**
  - `PayloadTooLargeExceptionMapper implements ExceptionMapper<MultipartException>` —
    `org.springframework.web.multipart.MaxUploadSizeExceededException` **extiende**
    `org.springframework.web.multipart.MultipartException`, así que UN solo mapper tipado sobre
    `MultipartException` cubre ambas (JAX-RS resuelve por jerarquía, igual que con `ConflictException`
    en B2.6). Nota de alcance: estas son excepciones de Spring MVC/`CommonsMultipartResolver`; ningún
    recurso Jersey de esta pieza dispara uploads todavía (eso es Ola 0/1, rollout) — el mapper queda
    registrado preventivamente, tal como pide `01 §4.3`, sin efecto hasta que exista un recurso
    multipart real.
    ```java
    @Provider
    public class PayloadTooLargeExceptionMapper implements ExceptionMapper<MultipartException> {
        @Override
        public Response toResponse(final MultipartException ex) {
            return Response.status(413) // PAYLOAD_TOO_LARGE no tiene constante en Response.Status en esta versión de JAX-RS
                    .entity(ErrorDto.of("Uploaded file is too large")).type(MediaType.APPLICATION_JSON).build();
        }
    }
    ```
  - `GenericExceptionMapper implements ExceptionMapper<RuntimeException>` — catch-all 500. Cubre
    también `EmailTemplateLoadException`, `UnexpectedRentStateException`, `ImageProcessingException`
    (las 3 ya extienden `RuntimeException` directamente y no tienen tratamiento especial distinto del
    catch-all en la tabla de `01 §4.3` — no necesitan mapper propio).
    ```java
    @Provider
    public class GenericExceptionMapper implements ExceptionMapper<RuntimeException> {
        private static final Logger LOGGER = LoggerFactory.getLogger(GenericExceptionMapper.class);
        @Override
        public Response toResponse(final RuntimeException ex) {
            LOGGER.error("Unhandled exception", ex);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(ErrorDto.of("Internal server error")).type(MediaType.APPLICATION_JSON).build();
        }
    }
    ```
    (El mensaje al cliente es genérico a propósito — no exponer `ex.getMessage()` de un 500 no
    controlado; el detalle real queda en el log `ERROR` con stacktrace.)
- **Done-test:**
  ```bash
  mvn -pl webapp -am compile
  # → BUILD SUCCESS
  ```
- **Si falla:** `405`/`500` inesperado en vez de `413` en tiempo de ejecución (piezas futuras) →
  confirmar que `MaxUploadSizeExceededException` sigue extendiendo `MultipartException` en la
  versión de Spring del proyecto (5.3.33 — no cambia entre versiones 5.x).

### B2.11 — Borrar las 2 excepciones muertas
- **Depende de:** B2.4, B2.5, B2.6, B2.7, B2.9, B2.10
- **Toca:**
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/CurrentPriceNotFoundException.java` (borrar)
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/EmailAlreadyUsedException.java` (borrar)
- **Qué hacer:** Ninguna de las dos se lanza en ningún lugar del código (verificado: cero throw
  sites en todo el repo, solo su propia definición) — código muerto, `01 §0`. Borrar los 2 archivos.
  No hace falta tocar ningún mapper (nunca se les asignó uno).
- **Done-test:**
  ```bash
  mvn clean package -q
  # → BUILD SUCCESS (nada las referenciaba, así que compilar todos los módulos no rompe)
  grep -rln "CurrentPriceNotFoundException\|EmailAlreadyUsedException" --include="*.java" . 2>/dev/null
  # → sin resultados
  ```
- **Si falla:** si `mvn clean package` falla con "cannot find symbol", algo SÍ las referenciaba
  (contradice la verificación previa) — buscar con
  `grep -rn "CurrentPriceNotFoundException\|EmailAlreadyUsedException"` antes de reintentar el
  borrado, y si aparece un uso real, no borrar esa clase (era falso el diagnóstico de "código
  muerto" para ese caso puntual).

### B2.CHECK — ✅ Checkpoint Fase 2 (≈ `01 §4.4`)
- **Depende de:** B2.2, B2.3, B2.4, B2.5, B2.6, B2.7, B2.8, B2.9, B2.10, B2.11
- **Toca:** — (solo verificación)
- **Qué hacer:** Confirmar que todo el árbol de mappers/DTOs/helpers compila junto y que el stack
  completo (B0+B1+B2) sigue funcionando de punta a punta. Esta pieza no agrega todavía un recurso
  con `@Valid` real ni uno paginado (eso es rollout, otra pieza), así que el checkpoint verifica lo
  que SÍ existe: build limpio, DTOs/mappers presentes y escaneados, y el flujo de auth de B1
  intacto.
- **Done-test:**
  ```bash
  mvn clean package -q
  # → BUILD SUCCESS, ningún warning de "duplicate provider" en el log de Jersey

  (cd webapp && mvn jetty:run > /tmp/jetty-b2.log 2>&1 &)
  sleep 20

  curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/api/ping
  # → 200 (sigue vivo tras agregar 24 providers al ResourceConfig)

  curl -s -D - -o /dev/null -u '<EMAIL>:<PASSWORD>' -X POST http://localhost:8080/api/auth
  # → 200 con X-Access-Token/X-Refresh-Token (Fase B1 sigue intacta)

  find webapp/src/main/java/ar/edu/itba/paw/webapp/api/mapper -iname "*.java" | wc -l
  # → 24 (2 de B2.4 + 2 de B2.5 + 11 de B2.6 + 3 de B2.7 + 1 de B2.8 + 3 de B2.9 + 2 de B2.10)

  pkill -f jetty-maven-plugin || true
  ```
- **Si falla:** log de Jetty muestra `Provider ... registered twice` → dos mappers están tipados
  sobre el MISMO `ExceptionMapper<E>` (revisar B2.4-B2.10, cada clase debe ser única por tipo de
  excepción). `/api/ping` deja de responder tras esta fase → algún mapper nuevo tiene un error de
  compilación silente en el JAR pero no en el classpath de `mvn compile` (poco probable, pero
  revisar `target/webapp/WEB-INF/classes/.../api/mapper/` tras `mvn package` si el WAR no incluye
  alguna clase nueva).

---

## Definition of Done de esta pieza

- [ ] `mvn clean package` verde desde la raíz.
- [ ] B0.CHECK, B1.CHECK, B2.CHECK pasan los tres, en orden, sin reintroducir errores de las fases
      anteriores (cada checkpoint repite la prueba mínima de las fases previas: `/api/ping` público,
      login/refresh/logout).
- [ ] `grep -rn "LoginFailureHandler"` no da resultados (código muerto eliminado, B1.5).
- [ ] `grep -rn "CurrentPriceNotFoundException\|EmailAlreadyUsedException"` no da resultados (B2.11).
- [ ] Ninguna decisión de los planes viejos (`PUT` para editar, `forwardOn404` sobre `/*`, tokens en
      `Authorization` de la respuesta) sobrevivió — verificado en B1.5/B1.6/B0.6.
- [ ] La app MVC/JSP sigue sirviendo `/` con 200 en los tres checkpoints (coexistencia hasta que la
      pieza SPA la reemplace, `00 §12 P13`).

---

# Parte II — Backend: rollout de recursos por ola (B3.0 – B3.3)

> Continúa desde **B2.CHECK** (Fase 2 del backend: DTOs base, `PaginationLinks`, `ExceptionMapper`s, `ConstraintViolationMapper` — ya existen y pasan su checkpoint). Esta pieza asume que ya existen: el paquete `ar.edu.itba.paw.webapp.api` (recursos), `...api.dto`, `...api.mapper`, `...api.provider`; la anotación `@PATCH` (`webapp.api.PATCH`, `@HttpMethod("PATCH")`); `AuthResource` (`/api/auth`, login/refresh/logout) ya migrado; `JwtAuthenticationFilter` poblando el `SecurityContext`; los 6 `ExceptionMapper`s de `01 §4.3` registrados (incluido `ConflictExceptionMapper` con las subclases y `errorCode`s `USER_EXISTS`/`IDENTITY_CONFLICT`/`PICKUP_SPOT_CONFLICT`/`TOKEN_EXPIRED`); `PaginationLinks.attach(...)`.
>
> **Convención de DTOs de esta pieza** (para no dejar nombres abiertos): factory `fromEntity(UriInfo, Entity)` + overload `fromEntity(UriInfo)` para `.map(...)` (`01 §4.1`). Payload de creación/edición = `XxxCreateDto` / `XxxPatchDto`. Bloque `_links` siempre presente (`00 R13-R16`).
>
> **Convención de vendor MIME de esta pieza** (fija, no reabrir): representación por defecto `application/vnd.paw.<recurso>.v1+json`. Variantes declaradas acá:
> - `application/vnd.paw.user.token-request.v1+json` — dispara el mail unificado reset/verify/reactivate (`00 §7.7`).
> - `application/vnd.paw.product.decorated.v1+json` — agrega `X-Rent-Slopes-Average-Rating` / `X-Rent-Slopes-Rating-Count` sobre `GET /products/{id}` (`00 R22`, `01 §5 Ola 1`).
> - `application/vnd.paw.report.decorated.v1+json` — agrega `X-Rent-Slopes-Report-Total` / `-Pending` / `-Under-Review` / `-Resolved` / `-First-At` / `-Last-At` sobre `GET /reports?product={id}` (D-19).
>
> **Convención de headers custom** (fija): `X-Rent-Slopes-Resource-Id` (id del recurso recién creado, además de `Location`; también lo usa el 409 `USER_EXISTS` con el id del user existente — D-18).
>
> Cada paso: crear el `Resource` (+ sus DTOs si no existen) + registrar `@PreAuthorize` con el access handler real (`webapp/.../auth/*AccessHandler.java`, verificados contra el repo — no inventar métodos). Done-test = `curl` concreto, patrón del "✅ Checkpoint por ola" de `01 §5`.

---

## OLA 0 — users + tokens + images

### B3.0.1 — `UserResource`: `GET /users` (listado ADMIN) y `GET /users/{id}`
- **Depende de:** B2.CHECK
- **Toca:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/UserResource.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/api/dto/UserDto.java` (crear)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserAccessHandler.java` (crear)
- **Qué hacer:** Esqueleto igual al canónico de `01 §5` (`@Path("users") @Component`, `@Context UriInfo`, constructor con `UserService`). Dos métodos:
  - `GET` (sin `{id}`) — `@QueryParam("search")`, `@QueryParam("page") @DefaultValue("1")`; `@PreAuthorize("hasRole('ADMIN')")`. Llama al método de `UserService` que ya alimenta `AdminController.listUsers` (`GET /admin/users?query&page`, fila Ola 0 de `01 §5`). Devuelve `List<UserDto>` + `PaginationLinks.attach(...)` (patrón `01 §4.1`/`§4.2`).
  - `GET /{id}` — `@PathParam("id") long id`; `@PreAuthorize("@userAccessHandler.isSelf(authentication, #id) or hasRole('ADMIN')")`. **Decisión cerrada** (`01 §0`, tabla de access handlers): se crea un **6º access handler**, `webapp/.../auth/UserAccessHandler.java`, con `isSelf(Authentication authentication, Long userId)` — mismo patrón que los 5 existentes (`ProductAccessHandler`, etc.), resolviendo el `userId` del caller vía el mismo mecanismo que ya usan los otros handlers (`AuthSupport`/lookup por email del `Authentication`) y comparándolo contra `#userId`. Es el único mecanismo de "self" para todo `GET/PATCH /users/{id}` en esta pieza — no hay condición inline en el SpEL.
  - `UserDto.fromEntity`: **sin password, sin CBU salvo self, sin tokens** (`00 R42`). Campos derivados **solo si `viewer == target`** (D-08): `missingPublishPrerequisites`, `hasActiveRents`, `bankTransferObligation`, `missingProfileFields` — se omiten (`@JsonInclude(NON_NULL)`) para cualquier otro viewer, incluido ADMIN viendo a otro user. `_links.self` siempre.
- **Done-test:**
  ```bash
  curl -s -H 'Authorization: Bearer <ADMIN_ACCESS>' 'http://localhost:8080/api/users?page=1' -D - -o /dev/null | grep -i '^Link:'
  # → Link con rel=first/last + X-Total-Count
  curl -s -H 'Authorization: Bearer <SELF_ACCESS>' http://localhost:8080/api/users/1 | python3 -m json.tool | grep -c password
  # → 0
  curl -s -o /dev/null -w '%{http_code}' -H 'Authorization: Bearer <OTHER_USER_ACCESS>' http://localhost:8080/api/users/1
  # → 403 (no self, no ADMIN)
  ```
- **Si falla:** si el `GET /users/{id}` de otro user da 200 en vez de 403, la condición SpEL de self está mal armada (revisar que compare contra el `uid` del token, no contra el `id` del path sin más). Si `password` aparece en el JSON, falta anotar el campo en `UserDto`/no se está usando el DTO.

### B3.0.2 — `UserResource`: `POST /users` (registro normal)
- **Depende de:** B3.0.1
- **Toca:**
  - `webapp/.../api/UserResource.java` (editar)
  - `webapp/.../api/dto/UserCreateDto.java` (crear)
- **Qué hacer:** `@POST @Consumes("application/vnd.paw.user.v1+json")`. `UserCreateDto` implementa las mismas interfaces de validación que `RegisterForm` (`NewPasswordsMatching`, y el contrato que usa `@NewUser`) para reusar `@NewUser`/`@NewPasswordMatch` (`01 §4.1`). Body: `name, surname, email, password, confirmPassword` (igual a `RegisterForm`; sin `identityChoice`/`adminInviteToken` en esta rama — eso es la rama admin-invite de B3.0.4). Público (sin `@PreAuthorize`). Llama al método de `UserService` detrás de `LoginController.register` (fila Ola 0 `POST /register → POST /users`, `01 §5`). Respuesta: `201 Created` + `Location: /api/users/{id}` + `X-Rent-Slopes-Resource-Id`, **sin body** (`00 R9`).
- **Done-test:**
  ```bash
  curl -i -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"name":"Ana","surname":"Gomez","email":"ana@example.com","password":"secret123","confirmPassword":"secret123"}' \
    -X POST http://localhost:8080/api/users
  # → HTTP/1.1 201 ; Location: http://localhost:8080/api/users/<id> ; sin body
  curl -i -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"name":"Ana","surname":"Gomez","email":"ana@example.com","password":"a","confirmPassword":"b"}' \
    -X POST http://localhost:8080/api/users
  # → 400, field=password o field=confirmPassword (passwords no matchean / muy corta)
  ```
- **Si falla:** 500 en vez de 400 → falta `jersey-bean-validation` en `webapp/pom.xml` (`01 R40`, gotcha #1). 200 con body → revisar que el método arme `Response.created(...)` sin `.entity(...)`.

### B3.0.3 — `UserResource`: `POST /users` rama `token-request` (reset / verify / reactivate unificados)
- **Depende de:** B3.0.2
- **Toca:** `webapp/.../api/UserResource.java` (editar)
- **Qué hacer:** Segundo método `@POST` en el **mismo path**, discriminado por `@Consumes("application/vnd.paw.user.token-request.v1+json")` (content negotiation sobre `POST`, permitido acá porque el body es idéntico — `{email}` — y solo cambia qué mail dispara el backend; ver la nota de riesgo de `00 §7.7`). Body: `{email}` únicamente. Público. Delega en el método de servicio que ya decide el mail según estado de cuenta (no-verificada → verify, activa → reset, self-deactivated → reactivación) — es la misma pieza que hoy alimenta `PasswordResetController.forgotPassword` + `VerifyEmailController.resend` + `AccountReactivateController` (fila agrupada Ola 0 de `01 §5`). Respuesta: **siempre `202 Accepted` sin body**, sin importar si el email existe o no (anti-enumeración, `00 §7.7`).
- **Done-test:**
  ```bash
  curl -i -H 'Content-Type: application/vnd.paw.user.token-request.v1+json' \
    -d '{"email":"ana@example.com"}' -X POST http://localhost:8080/api/users
  # → 202, sin body
  curl -i -H 'Content-Type: application/vnd.paw.user.token-request.v1+json' \
    -d '{"email":"no-existe@example.com"}' -X POST http://localhost:8080/api/users
  # → 202 idéntico (no debe distinguirse un email inexistente)
  ```
- **Si falla:** dos respuestas distintas (200 vs 404) para email existente/inexistente → viola anti-enumeración; revisar que el catch de "email no encontrado" no escape como 404 sino que el servicio absorba el caso silenciosamente (mismo comportamiento que los controllers MVC actuales).

### B3.0.4 — `UserResource`: `PATCH /users/{id}` (campos por rol)
- **Depende de:** B3.0.1
- **Toca:**
  - `webapp/.../api/UserResource.java` (editar)
  - `webapp/.../api/dto/UserPatchDto.java` (crear)
- **Qué hacer:** `@PATCH @Path("{id}")`. `UserPatchDto` es un **solo tipo** con todos los campos opcionales (`password` + `confirmPassword` vía `NewPasswordsMatching`/`@NewPasswordMatch`, `profilePictureImageId: Long`, `name`, `surname`, `cbu` (**sin** `bankTransferObligation`: ese campo NO es de entrada — es **server-derived**, solo sale en el `GET /users/{id}` para self, `D-08` de `04 §2`; el recurso lo resuelve del lado del servidor — igual que `UpdateCbuForm` lo recibe como contexto server-supplied, no bindable — antes de aplicar la regla equivalente a `@CbuRemovable`, que rechaza limpiar el CBU si el provider tiene obligación de transferencia pendiente), `role: String` (`"ADMIN"`/`"USER"`), `enabled: Boolean`, `reason: String` ≤500 opcional — mismo campo que `SelfDeactivateForm`/`DeactivateUserForm`). El recurso NO reimplementa reglas de "quién puede tocar qué campo": arma un objeto de comando y lo pasa a los métodos de `UserService` que ya existen por caso (uno por família de campo: password cambia vía el método detrás de `ProfileController.changePassword`, `role` vía el método detrás de `promote`/`demote`, `enabled` vía el método detrás de `deactivate`/`reactivate`/`selfDeactivate` — son 4 métodos de servicio distintos, cada uno con su propia guarda de negocio intacta). `@PreAuthorize("hasRole('ADMIN') or @userAccessHandler.isSelf(authentication, #id)")` — mismo access handler cerrado en B3.0.1 —, pero **la guarda fina de "self no puede tocar `role`" o "solo ADMIN puede `enabled` de otro user"** vive en el servicio existente (no se reimplementa acá — `00 R43`). Si el body trae más de una família de campo a la vez, el recurso llama a cada método de servicio correspondiente en secuencia dentro de la MISMA transacción del service (no hace falta `@Transactional` en el recurso — ya está en el service). Respuesta: `200` + `UserDto.fromEntity(uriInfo, updated)` (`00 R10`).
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <SELF_ACCESS>' -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"name":"Ana Maria"}' -X PATCH http://localhost:8080/api/users/1
  # → 200 + UserDto con name actualizado
  curl -i -H 'Authorization: Bearer <SELF_ACCESS>' -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"role":"ADMIN"}' -X PATCH http://localhost:8080/api/users/1
  # → 403 (self no puede auto-promoverse; lo bloquea @PreAuthorize o el guard del service — cualquiera de los dos, nunca 200)
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"role":"ADMIN"}' -X PATCH http://localhost:8080/api/users/5
  # → 200, role=ADMIN
  ```
- **Si falla:** un self-promote que da 200 es un finding de seguridad — revisar que el `@PreAuthorize` (o el service invocado) rechace `role` fuera de ADMIN-only.

### B3.0.5 — `UserResource`: rama admin-invite de `POST /users` (D-18, POST-first)
- **Depende de:** B3.0.2, B3.0.4
- **Toca:** `webapp/.../api/UserResource.java` (editar), `ConflictExceptionMapper` (verificar, no crear — ya existe desde B2)
- **Qué hacer:** **No** es un tercer `@Consumes` — reusa el `POST /users` de B3.0.2 con `Content-Type: application/vnd.paw.user.v1+json` pero body `{"email":"...", "role":"ADMIN"}` **sin** `password`/`confirmPassword`. `@PreAuthorize("hasRole('ADMIN')")` en esta variante (el recurso distingue por la presencia de `role` en el DTO — si `role` viene seteado, exige ADMIN antes de llamar al service; si no, es el registro público de B3.0.2). Delegar al método de servicio detrás de `AdminController.inviteAdmin` (patrón `admin-invite-stub`, `0_Plans/auth/plan_admin-invite-stub-pattern.md`). Dos resultados posibles del service: (a) el email no existe → crea el stub, manda el mail con token temporal → `201` + `Location` + `X-Rent-Slopes-Resource-Id`. (b) el email **ya existe** → el service lanza la excepción de "ya registrado" (`ConflictException` o subclase) → el mapper la traduce a **`409` con `errorCode: USER_EXISTS`** + header `X-Rent-Slopes-Resource-Id: <id del user existente>` (agregar este header en el mapper si todavía no lo pone — verificar contra B2). El cliente (SPA) encadena `PATCH /users/{id} {role:"ADMIN"}` con ese id (D-18) — **no** es responsabilidad de este recurso, es el flujo de la Pieza SPA.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"email":"nuevo-admin@example.com","role":"ADMIN"}' -X POST http://localhost:8080/api/users
  # → 201 + Location + X-Rent-Slopes-Resource-Id (email nuevo)
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"email":"ana@example.com","role":"ADMIN"}' -X POST http://localhost:8080/api/users
  # → 409 {"errorCode":"USER_EXISTS",...} + header X-Rent-Slopes-Resource-Id: <id de ana>
  curl -i -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"email":"x@example.com","role":"ADMIN"}' -X POST http://localhost:8080/api/users   # sin token
  # → 401
  ```
- **Si falla:** 500 en el caso "email ya existe" → falta mapear la excepción concreta de "user ya registrado" al `ConflictExceptionMapper`, o falta setear el header en el mapper (revisar B2).

### B3.0.6 — `ImageResource`: `GET /images/{id}` (binario + ACL)
- **Depende de:** B2.CHECK
- **Toca:** `webapp/src/main/java/ar/edu/itba/paw/webapp/api/ImageResource.java` (crear)
- **Qué hacer:** `@Path("images") @Component`. `GET @Path("{id}")`, `@PathParam("id") long id`. **Sin DTO** — devuelve el binario: `Response.ok(image.getBytes(), image.getContentType())` con `Content-Type` real (usar el mismo mecanismo que hoy resuelve `ImageController.serve` — content-type ya persistido/derivado, `ImageService.detectContentType` si aplica). Autorización: si la imagen es `isProtected` (`ImageService.isProtected(id)`), usar `@PreAuthorize("@imageAccessHandler.canView(authentication, #id)")` (access handler **existente**, `ImageAccessHandler.canView`); si no es protegida, público. Agregar `ETag` (hash del contenido o el `id`, ya que las imágenes son inmutables una vez subidas — no hay `PATCH` de imagen) para cumplir `00 R37` (cache condicional para imágenes editables — en este caso la "edición" es reemplazar la conexión, no el binario, así que el ETag por id alcanza).
- **Done-test:**
  ```bash
  curl -i http://localhost:8080/api/images/1 | head -5
  # → 200 ; Content-Type: image/jpeg (o el real) ; ETag presente ; body binario
  curl -i http://localhost:8080/api/images/999999
  # → 404
  curl -i -H 'Authorization: Bearer <NON_OWNER_ACCESS>' http://localhost:8080/api/images/<protected-id>
  # → 403 (imagen protegida, viewer sin acceso)
  ```
- **Si falla:** `Content-Type: application/octet-stream` genérico en vez del real → el recurso no está leyendo el content-type persistido; revisar `ImageService`. 403 nunca disparado → el `@PreAuthorize` quedó condicionado mal (chequear que `isProtected` se evalúe antes de aplicar la regla, no que todas las imágenes queden públicas).

### B3.0.7 — `ImageResource`: `POST /images` (subida binaria) + `PATCH /users/{id}` foto de perfil (2 pasos)
- **Depende de:** B3.0.6, B3.0.4
- **Toca:** `webapp/.../api/ImageResource.java` (editar)
- **Qué hacer:** `@POST @Consumes(MediaType.MULTIPART_FORM_DATA)`, `@FormDataParam("file") InputStream fileStream` (requiere `jersey-media-multipart`, ya en el pom desde Fase 0). Llama a `ImageService.createImage(bytes)` (o `createRestrictedImage` si el caller pasa un flag "protected" — no aplica a foto de perfil). `@PreAuthorize("isAuthenticated()")` (subir requiere estar logueado; no hay ownership sobre "una imagen nueva" porque todavía no está asociada a nada). Respuesta: `201` + `Location: /api/images/{id}` + `X-Rent-Slopes-Resource-Id`, sin body (`00 R9`). El flujo completo "foto de perfil" (fila Ola 0 de `01 §5`) es: `POST /images` (este paso) → el front toma el id del header → `PATCH /users/{id} {profilePictureImageId: <id>}` (ya implementado en B3.0.4, el campo ya está en `UserPatchDto`).
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ACCESS>' -F 'file=@/tmp/photo.jpg;type=image/jpeg' -X POST http://localhost:8080/api/images
  # → 201 ; Location: .../api/images/<id> ; X-Rent-Slopes-Resource-Id: <id> ; sin body
  curl -i -H 'Authorization: Bearer <ACCESS>' -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"profilePictureImageId": <id>}' -X PATCH http://localhost:8080/api/users/1
  # → 200 ; UserDto con el link de foto apuntando a /api/images/<id>
  ```
- **Si falla:** 400/415 en el `POST` multipart → falta `MultiPartFeature` registrado en `JerseyConfig` (verificar Fase 0) o el `@Consumes` no matchea `multipart/form-data`.

### B3.0.CHECK — Checkpoint Ola 0
- **Depende de:** B3.0.1 … B3.0.7
- **Toca:** — (solo verificación)
- **Qué hacer:** `mvn clean package` verde + la batería ejecutable completa contra un Jetty local recién levantado: registro → login (Basic, admin seed + el user recién registrado) → listado ADMIN → `PATCH` self → subida de imagen → lectura de imagen → los dos negativos (401 sin token, 403 sobre otro user).
- **Done-test:**
  ```bash
  mvn clean package -q && echo BUILD_OK
  # → BUILD_OK
  cd webapp && mvn jetty:run &
  sleep 8
  curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/api/ping   # sanity de Fase 0
  # → 200

  # 1. Registro (B3.0.2) — Ana (self del resto de la batería) y Beto (tercero, sin relación con Ana)
  curl -i -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"name":"Ana","surname":"Gomez","email":"ana@example.com","password":"secret123","confirmPassword":"secret123"}' \
    -X POST http://localhost:8080/api/users
  # → 201 ; Location: http://localhost:8080/api/users/<id> ; sin body
  curl -i -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"name":"Beto","surname":"Diaz","email":"beto@example.com","password":"secret123","confirmPassword":"secret123"}' \
    -X POST http://localhost:8080/api/users
  # → 201 ; Location: http://localhost:8080/api/users/<otro-id>

  # 2. Login Basic (admin seed provisto por el equipo, Ana, y Beto)
  ADMIN_ACCESS=$(curl -s -D - -o /dev/null \
    -H "Authorization: Basic $(printf 'admin-seed@example.com:adminpass' | base64)" \
    -X POST http://localhost:8080/api/auth | grep -i '^X-Access-Token:' | tr -d '\r' | cut -d' ' -f2)
  SELF_ACCESS=$(curl -s -D - -o /dev/null \
    -H "Authorization: Basic $(printf 'ana@example.com:secret123' | base64)" \
    -X POST http://localhost:8080/api/auth | grep -i '^X-Access-Token:' | tr -d '\r' | cut -d' ' -f2)
  OTHER_ACCESS=$(curl -s -D - -o /dev/null \
    -H "Authorization: Basic $(printf 'beto@example.com:secret123' | base64)" \
    -X POST http://localhost:8080/api/auth | grep -i '^X-Access-Token:' | tr -d '\r' | cut -d' ' -f2)
  curl -i -H "Authorization: Basic $(printf 'ana@example.com:secret123' | base64)" -X POST http://localhost:8080/api/auth
  # → 200 ; X-Access-Token: eyJ... ; X-Refresh-Token: eyJ...

  # 3. Listado ADMIN (B3.0.1)
  curl -s -H "Authorization: Bearer $ADMIN_ACCESS" 'http://localhost:8080/api/users?search=&page=1' -D - -o /dev/null | grep -i '^Link:'
  # → Link con rel=first/rel=last + X-Total-Count

  # 4. PATCH self (B3.0.4)
  curl -i -H "Authorization: Bearer $SELF_ACCESS" -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"name":"Ana Maria"}' -X PATCH http://localhost:8080/api/users/1
  # → 200 + UserDto con name actualizado

  # 5. Subida de imagen binaria (B3.0.7)
  IMG_ID=$(curl -s -D - -o /dev/null -H "Authorization: Bearer $SELF_ACCESS" \
    -F 'file=@/tmp/photo.jpg;type=image/jpeg' -X POST http://localhost:8080/api/images \
    | grep -i 'X-Rent-Slopes-Resource-Id' | tr -d '\r' | cut -d' ' -f2)
  curl -i -H "Authorization: Bearer $SELF_ACCESS" -F 'file=@/tmp/photo.jpg;type=image/jpeg' -X POST http://localhost:8080/api/images
  # → 201 ; Location: .../api/images/<id> ; X-Rent-Slopes-Resource-Id: <id> ; sin body

  # 6. Lectura de imagen (B3.0.6)
  curl -i "http://localhost:8080/api/images/$IMG_ID" | head -5
  # → 200 ; Content-Type: image/jpeg (o el real) ; body binario

  # 7. Negativo — sin token
  curl -i http://localhost:8080/api/users/1
  # → 401, body JSON con errorCode

  # 8. Negativo — PATCH de otro user (Beto intenta editar a Ana; ninguno es ADMIN)
  curl -i -H "Authorization: Bearer $OTHER_ACCESS" -H 'Content-Type: application/vnd.paw.user.v1+json' \
    -d '{"name":"hackeado"}' -X PATCH http://localhost:8080/api/users/1
  # → 403, body JSON con errorCode
  ```
- **Si falla:** cualquier 500 no esperado en la secuencia → revisar el `ExceptionMapper` correspondiente antes de tocar el recurso (casi siempre es una excepción de dominio nueva sin mapear, no un bug del recurso). Un 401/403 con body vacío o HTML → falta el `AuthenticationEntryPoint`/`AccessDeniedHandler` JSON de la Fase 1 (no de esta pieza, pero bloquea el checkpoint).

---

## OLA 1 — products (+ quote, availability, statistics, pauses, images N-N, favorites, pickup-spots, history)

### B3.1.1 — `ProductResource`: `GET /products` (catálogo público + filtros ADMIN + `owner=`)
- **Depende de:** B3.0.CHECK
- **Toca:**
  - `webapp/.../api/ProductResource.java` (crear)
  - `webapp/.../api/dto/ProductDto.java` (crear)
- **Qué hacer:** Esqueleto canónico de `01 §5`. Un solo método `GET` que soporta, según quién llama, tres superficies de filtro **ya descriptas en `01 §5 Ola 1` fila 1 y fila `GET /admin/products`**:
  - Público (sin auth, o auth pero sin `status`/`owner`): `location, category, gender, condition, currency, search, minRating, orderBy, direction, dateFrom, dateTo, minPrice.<currencySlug>, maxPrice.<currencySlug>, size.<categorySlug>, page` — todos `@QueryParam` (los `.` dinámicos por moneda/categoría se leen de `@Context UriInfo` → `getQueryParameters()` igual que hoy `CatalogController.parseCategoryFilters`, NO se reimplementa el parseo en el recurso — se reusa el método de `ProductService`/criteria builder existente). Solo ve `status=ACTIVE`.
  - `owner={id}`: si `id` != el propio uid del token y el caller no es ADMIN → **403** (D-16). Si es self o ADMIN, incluye productos no-`ACTIVE` del owner y agrega el campo derivado `stale` en cada `ProductDto` (D-12, solo cuando `owner=self` — se omite para cualquier otro caso, incluido ADMIN mirando a otro owner, `@JsonInclude(NON_NULL)`).
  - `status=&category=&titleQuery=&providerQuery=`: **solo ADMIN** (`@PreAuthorize` exige `hasRole('ADMIN')` cuando el query trae `status`; si un no-ADMIN manda `status=`, el recurso lo ignora silenciosamente en vez de 403 — mismo principio que "un no-admin no puede filtrar por ese estado" de `00 §9 locations`, aplicado acá a products).
  Devuelve `List<ProductDto>` + `PaginationLinks.attach(...)`.
- **Done-test:**
  ```bash
  curl -s 'http://localhost:8080/api/products?category=CLOTHING&page=1' -D - -o /dev/null | grep -i '^Link:\|^X-Total-Count:'
  curl -i -H 'Authorization: Bearer <SELF_ACCESS>' 'http://localhost:8080/api/products?owner=1&page=1'
  # → 200; cada item con "stale" presente
  curl -i -H 'Authorization: Bearer <OTHER_ACCESS>' 'http://localhost:8080/api/products?owner=1'
  # → 403 (owner ajeno, sin ADMIN)
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' 'http://localhost:8080/api/products?status=PAUSED&page=1'
  # → 200, incluye productos PAUSED
  ```
- **Si falla:** el filtro `owner=self` sin ADMIN da 200 sobre otro owner → revisar la comparación `#owner == uid-del-token`, no `#owner != null`. `stale` aparece para `owner={otroId}` → falta el guard "solo si es el propio".

### B3.1.2 — `ProductResource`: `GET /products/{id}` + MIME decorated (averageRating)
- **Depende de:** B3.1.1
- **Toca:** `webapp/.../api/ProductResource.java` (editar)
- **Qué hacer:** `@GET @Path("{id}")` con dos `@Produces`: `application/vnd.paw.product.v1+json` (representación plana, sin rating crudo — `00 §9 averageRating`) y `application/vnd.paw.product.decorated.v1+json` (mismo DTO, pero la respuesta agrega headers `X-Rent-Slopes-Average-Rating` y `X-Rent-Slopes-Rating-Count` calculados desde el mismo `Product` — reusar el `@Formula` ya existente en la entidad, `rating`/`ratingCount`, sin query extra). Público. 404 si no existe (`ResourceNotFoundException` → mapper ya registrado).
- **Done-test:**
  ```bash
  curl -s -o /dev/null -w '%{http_code}' http://localhost:8080/api/products/1        # 200
  curl -s -D - -o /dev/null -H 'Accept: application/vnd.paw.product.decorated.v1+json' http://localhost:8080/api/products/1 \
    | grep -i '^X-Rent-Slopes-Average-Rating:\|^X-Rent-Slopes-Rating-Count:'
  # → ambos headers presentes
  curl -s -o /dev/null -w '%{http_code}' http://localhost:8080/api/products/999999   # 404
  ```
- **Si falla:** headers ausentes con el MIME decorated → falta registrar el segundo `@Produces` o el filtro Jersey no está negociando por `Accept` (verificar que no haya un solo `@Produces` fijo).

### B3.1.3 — `ProductResource`: `POST /products` (crear, multipart) + rama `{source:id}` (replicar, D-17)
- **Depende de:** B3.1.2
- **Toca:**
  - `webapp/.../api/ProductResource.java` (editar)
  - `webapp/.../api/dto/PublishProductDto.java` (crear)
- **Qué hacer:** `@POST @Consumes(MULTIPART_FORM_DATA)`. `PublishProductDto` implementa las mismas interfaces que `PublishProductForm` (`ProductPaymentSelection`, `HasPickupSpotSelection`, el contrato detrás de `@ProductSizeForCategory`) con Validation Group `PublishGroup` (`01 §4.1`). Campos: `title, description, price, currency, locationId, category, brand, size, gender, condition, acceptsCash, acceptsBankTransfer, selectedSpotIds, newSpots` + `@FormDataParam("images") List<InputStream>` (mínimo 1, `@ValidProductImages`). `@PreAuthorize("isAuthenticated()")`. Rama replicar: si el body trae `source: <id>` (Long, sin las imágenes/campos completos — el resto se copia server-side del producto origen vía `ProductService.replicate`-like), el recurso delega en el método de servicio detrás de `ReplicateProductController.replicate`, con `@PreAuthorize` adicional sobre ese id: solo el owner del producto origen puede replicar (`ProductAccessHandler.isOwner(authentication, #source)` evaluado dentro del cuerpo del método si `source` viene seteado — SpEL no puede condicionar sobre el body fácilmente, así que el chequeo va como **primera línea del método**, llamando al access handler directamente: `if (dto.getSource() != null && !productAccessHandler.isOwner(auth, dto.getSource())) throw new AccessDeniedException(...)`, dejando que el `ExceptionMapper` de Spring `AccessDeniedException` (ya mapeado a 403 en B2) lo traduzca). Respuesta: `201` + `Location` + `X-Rent-Slopes-Resource-Id`, sin body.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ACCESS>' -F 'title=Skis' -F 'description=...' -F 'price=100' \
    -F 'currency=USD' -F 'locationId=1' -F 'category=EQUIPMENT' -F 'gender=UNISEX' -F 'condition=GOOD' \
    -F 'acceptsCash=true' -F 'images=@/tmp/ski.jpg;type=image/jpeg' -X POST http://localhost:8080/api/products
  # → 201 + Location + X-Rent-Slopes-Resource-Id
  curl -i -H 'Authorization: Bearer <NON_OWNER_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"source": <id-de-producto-ajeno>}' -X POST http://localhost:8080/api/products
  # → 403
  ```
- **Si falla:** `@ValidProductImages` no dispara (acepta 0 imágenes) → revisar que el Validation Group `PublishGroup` esté declarado en el `@Valid(groups=...)` del parámetro, no solo en la anotación de la clase.

### B3.1.4 — `ProductResource`: `PATCH /products/{id}` (edit + status + reorder imágenes) + `DELETE /products/{id}`
- **Depende de:** B3.1.3
- **Toca:**
  - `webapp/.../api/ProductResource.java` (editar)
  - `webapp/.../api/dto/ProductPatchDto.java` (crear)
- **Qué hacer:** `@PATCH @Path("{id}")`, `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id) or hasRole('ADMIN')")` (edit = owner; `status`/pause-resume-delete de ADMIN son la misma URN — moderación reusa el mismo `PATCH`, `01 §5 Ola 1` fila `status`). `ProductPatchDto`: todos los campos de `PublishProductDto` como opcionales (Validation Group `EditGroup extends Default`) + `status: String` (validado contra `ProviderSettableStatus`/`ProductStatus.isProviderSettable()` cuando el caller no es ADMIN — reusar la anotación existente) + `imageIds: List<Long>` (D-13: la lista ordenada completa define el orden final; ids ausentes de la lista quedan **desconectados** — llama a `ProductImageService.syncImages`/el método que ordena, NO se reimplementa el algoritmo acá). `DELETE @Path("{id}")` → **decisión cerrada:** `productService.updateStatus(id, ProductStatus.DELETED)` — no existe un `softDelete` separado; es el mismo método que atiende `status` en el `PATCH` de arriba, con su guard `isProviderSettable`/`@ProviderSettableStatus` intacto (`01 §5 Ola 1` fila `status`). `@PreAuthorize` mismo criterio, `204` sin body.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"title":"Skis Rossignol"}' -X PATCH http://localhost:8080/api/products/1
  # → 200 + ProductDto con title actualizado
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"status":"UNDER_REVIEW"}' -X PATCH http://localhost:8080/api/products/1
  # → 400 (owner no puede setear un estado admin-managed — @ProviderSettableStatus)
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"status":"DELETED"}' -X PATCH http://localhost:8080/api/products/1
  # → 200
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' -X DELETE http://localhost:8080/api/products/2
  # → 204
  ```
- **Si falla:** `status: UNDER_REVIEW` seteable por el owner → falta reusar `@ProviderSettableStatus`/`isProviderSettable()` como defensa en profundidad (`00 R43`, y precedente de S1 en `docs/correcciones-cohorte.md` — status sin whitelist ya fue finding ALTO en V8).

### B3.1.5 — `ProductResource`: `GET /products/{id}/quote`
- **Depende de:** B3.1.2
- **Toca:** `webapp/.../api/ProductResource.java` (editar)
- **Qué hacer:** `@GET @Path("{id}/quote")`, `@QueryParam("from")`, `@QueryParam("to")` (`LocalDate`, `@DateTimeFormat` no aplica en Jersey — parsear con `LocalDate.parse` y dejar que un `DateTimeParseException` sin capturar caiga al `GenericExceptionMapper`/o envolverlo explícitamente en `BadRequestException` si querés 400 en vez de 500 — preferir 400: envolver el parseo en try/catch `DateTimeParseException` → `throw new BadRequestException(...)`). Público. Delega 1:1 en el servicio que ya arma el desglose por segmento (esto **ya es JSON hoy** — PoC natural de Fase 0, sin lógica nueva).
- **Done-test:**
  ```bash
  curl -s http://localhost:8080/api/products/1/quote?from=2026-08-01&to=2026-08-05 | python3 -m json.tool
  # → 200, desglose por segmento
  curl -i http://localhost:8080/api/products/1/quote?from=not-a-date&to=2026-08-05
  # → 400, no 500
  ```
- **Si falla:** 500 con fecha inválida → falta envolver el parseo; revisar que no se deje pasar la excepción cruda de `LocalDate.parse`.

### B3.1.6 — `ProductResource`: `GET /products/{id}/availability` (payload por rol, D-02/D-03)
- **Depende de:** B3.1.2
- **Toca:** `webapp/.../api/ProductResource.java` (editar), `webapp/.../api/dto/AvailabilityDto.java` (crear)
- **Qué hacer:** `@GET @Path("{id}/availability")`. Misma URN para ambos roles (`00 §9`). Público: `blockedDateRanges` (fechas bloqueadas) + `specialPrices` — lo que hoy consume `detail.jsp` como `blockedDatesJson`/`specialPricesJson` (`ProductAvailabilityController`). Si el caller es el owner (`ProductAccessHandler.isOwner(authentication, #id)` evaluado dentro del método, no como gate — un no-owner sigue viendo la parte pública, no un 403): agregar `rents: List<{renterName, from, to, totalPrice}>` **denormalizado** (D-03 — evita que el front haga N+1 pidiendo `GET /rents/{id}` por cada bloque). El campo `rents` se omite (`@JsonInclude(NON_NULL)`) si el caller no es el owner.
- **Done-test:**
  ```bash
  curl -s http://localhost:8080/api/products/1/availability | python3 -c 'import json,sys; d=json.load(sys.stdin); assert "rents" not in d or d["rents"] is None'
  curl -s -H 'Authorization: Bearer <OWNER_ACCESS>' http://localhost:8080/api/products/1/availability | python3 -c 'import json,sys; d=json.load(sys.stdin); assert isinstance(d.get("rents"), list)'
  ```
- **Si falla:** `rents` visible para un caller anónimo → filtra PII del renter a cualquiera; revisar que el chequeo de owner sea explícito en el método, no delegado al `@PreAuthorize` (que acá NO debe bloquear, solo condicionar el payload).

### B3.1.7 — `ProductResource`: `GET /products/{id}/statistics`
- **Depende de:** B3.1.2
- **Toca:** `webapp/.../api/ProductResource.java` (editar), `webapp/.../api/dto/ProductStatisticsDto.java` (crear)
- **Qué hacer:** `@GET @Path("{id}/statistics")`, `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` (solo owner — `01 §5 Ola 1`). El DTO espeja 1:1 el modelo `ProductStatistics` (`MonthlyValue`, `DoughnutSlice`) ya existente en `models` (`0_Plans/products/statistics/plan_09-statistics-domain-model.md`). Los `label` de cada `DoughnutSlice` viajan como **clave i18n sin resolver** (D-14) — no llamar a `MessageSource` acá, el front resuelve con sus bundles.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' http://localhost:8080/api/products/1/statistics
  # → 200
  curl -i -H 'Authorization: Bearer <OTHER_ACCESS>' http://localhost:8080/api/products/1/statistics
  # → 403
  curl -s -H 'Authorization: Bearer <OWNER_ACCESS>' http://localhost:8080/api/products/1/statistics | grep -o '"label":"[a-z.]*"' | head -1
  # → una clave tipo "statistics.slice.xxx", NO un texto humano resuelto
  ```
- **Si falla:** el `label` viene ya traducido en español → el DTO está llamando `MessageSource` en el recurso; sacarlo, es responsabilidad de la SPA (D-14).

### B3.1.8 — `ProductResource`: `GET/POST /products/{id}/pauses` + `DELETE /products/{id}/pauses/{blockId}`
- **Depende de:** B3.1.2
- **Toca:** `webapp/.../api/ProductResource.java` (editar), `webapp/.../api/dto/PauseDto.java` (crear)
- **Qué hacer:** Sub-recurso encapsulado (`00 §9 rents`: "pausas vía `/products/{id}/pauses`, statu quo" — se descarta `/blocks/{id}` top-level, P15). `GET @Path("{id}/pauses")` → lista de pausas del producto (`BlockService.findPauseBlocksByProduct`/`getBlocksByProduct` filtrado), owner-only. `POST @Path("{id}/pauses")` body `{pauseFrom, pauseTo}` → `BlockService.createManualBlock`, valida solapamiento (`NonOverlappingPause`, `@PauseOverlapTarget` — reusar, no reimplementar), owner-only, `201` + `Location`. `DELETE @Path("{id}/pauses/{blockId}")` → `BlockService.deleteManualBlock`, owner-only, `204`.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"pauseFrom":"2026-09-01","pauseTo":"2026-09-05"}' -X POST http://localhost:8080/api/products/1/pauses
  # → 201 + Location
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' -X DELETE http://localhost:8080/api/products/1/pauses/<blockId>
  # → 204
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"pauseFrom":"2026-09-02","pauseTo":"2026-09-03"}' -X POST http://localhost:8080/api/products/1/pauses
  # (repetido sobre un rango ya pausado) → 409
  ```
- **Si falla:** el solapamiento no da 409 → revisar que se esté llamando al mismo método de servicio con la validación intacta (no un `createBlock` genérico sin el chequeo).

### B3.1.9 — `ProductResource`: imágenes N-N (`GET/POST/DELETE /products/{id}/images`)
- **Depende de:** B3.1.4, B3.0.7
- **Toca:** `webapp/.../api/ProductResource.java` (editar)
- **Qué hacer:** `GET @Path("{id}/images")` → público, `List<{_links:{self: /api/images/{imgId}}}>` (links, no bytes — `00 §9 images`) desde `ProductImageService.getImageIdsByProductId`. `POST @Path("{id}/images")` body `{imageId: <id>}` → `ProductImageService.attachImageIds(productId, [imageId])`, owner-only, `201` + `Location: /api/products/{id}/images/{imageId}`. `DELETE @Path("{id}/images/{imgId}")` → borra la **conexión** (no el binario — el binario se borra, si acaso, por un GC separado, no acá), owner-only, `204`. El **reorden** de la lista completa NO va acá: es `PATCH /products/{id} {imageIds:[...]}`, ya cubierto en B3.1.4 (D-13) — no dupliques la lógica de orden en este sub-recurso.
- **Done-test:**
  ```bash
  curl -s http://localhost:8080/api/products/1/images | python3 -m json.tool   # links a /api/images/{id}
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"imageId": <id>}' -X POST http://localhost:8080/api/products/1/images
  # → 201
  curl -i -H 'Authorization: Bearer <OWNER_ACCESS>' -X DELETE http://localhost:8080/api/products/1/images/<imgId>
  # → 204
  curl -s -o /dev/null -w '%{http_code}' http://localhost:8080/api/images/<imgId>
  # → 200 (el binario SIGUE existiendo tras el DELETE de la conexión)
  ```
- **Si falla:** el `DELETE` de la conexión también borra el binario (`GET /images/{imgId}` da 404 después) → revisar que el método llamado sea el de la tabla puente, no `ImageService.deleteById`.

### B3.1.10 — `FavoriteResource`: `GET /users/{id}/favorites` + `POST /users/{id}/favorites` + `DELETE /users/{id}/favorites/{productId}`
- **Depende de:** B3.1.2
- **Toca:**
  - `webapp/.../api/FavoriteResource.java` (crear)
  - `webapp/.../api/dto/FavoriteDto.java` (crear)
- **Qué hacer:** **Decisión cerrada — patrón conexión** (`01 §5 Ola 1` fila `favoritos`, `00 §9 favorites`): `user_favorites` es N–N puro (`@ManyToMany`, PK compuesta, sin surrogate id), así que no hay "id de favorito" — la identidad de la relación es el par `(userId, productId)`. `FavoriteResource` con `@Path("users/{userId}/favorites") @Component`. `@PreAuthorize` self-only sobre `#userId` (`@userAccessHandler.isSelf(authentication, #userId)`, mismo access handler cerrado en B3.0.1). `GET` → `FavoriteService.getFavorites(selfId, page)` (ya devuelve `Page<Product>`), paginado; cada entrada = `{_links:{self: /api/users/{userId}/favorites/{productId}, product: /api/products/{productId}}}` — **sin** título/precio/ningún campo de producto embebido (R3/R15; el front sigue el link `product` si necesita el detalle). `POST` (mismo path, sin sub-id) body `{productId}` → `FavoriteService.addFavorite(selfId, productId)`, `201` + `Location: /api/users/{userId}/favorites/{productId}` (**sin** `X-Rent-Slopes-Resource-Id`: la relación no tiene id propio, la URN completa **es** el identificador). `DELETE @Path("{productId}")` → `FavoriteService.removeFavorite(selfId, productId)`, `204` (borra la **conexión**, nunca el producto).
- **Done-test:**
  ```bash
  curl -s -H 'Authorization: Bearer <SELF_ACCESS>' http://localhost:8080/api/users/1/favorites | python3 -m json.tool
  # → array de {"_links":{"self":".../users/1/favorites/<productId>","product":".../products/<productId>"}}, sin campos de producto embebidos
  curl -i -H 'Authorization: Bearer <SELF_ACCESS>' -H 'Content-Type: application/vnd.paw.favorite.v1+json' \
    -d '{"productId": 3}' -X POST http://localhost:8080/api/users/1/favorites
  # → 201 + Location: .../api/users/1/favorites/3
  curl -i -H 'Authorization: Bearer <SELF_ACCESS>' -X DELETE http://localhost:8080/api/users/1/favorites/3
  # → 204
  curl -i -H 'Authorization: Bearer <OTHER_ACCESS>' -X DELETE http://localhost:8080/api/users/1/favorites/3
  # → 403 (no self, no ADMIN — favoritos son estrictamente privados)
  ```
- **Si falla:** el body del `GET` trae `title`/`price` del producto embebido → viola R3/R15; sacar esos campos y dejar solo `_links`. Un `DELETE` de otro user sobre `/users/1/favorites/{productId}` da 204 → falta el `@PreAuthorize` self-only en el sub-recurso.

### B3.1.11 — `PickupSpotResource`: CRUD bajo `/users/{id}/pickup-spots`
- **Depende de:** B3.0.CHECK
- **Toca:**
  - `webapp/.../api/PickupSpotResource.java` (crear)
  - `webapp/.../api/dto/PickupSpotDto.java` (crear)
  - `webapp/.../api/dto/PickupSpotCreateDto.java` (crear)
- **Qué hacer:** Entidad débil (`00 R6`), `@Path("users/{userId}/pickup-spots")`. `GET` (sin sub-id) → `PickupSpotService.findActiveByUserId`, self-only, **límite duro ≤10** en vez de paginación completa (`00 R18` excepción explícita para pickup-spots) — si la lista supera 10 en algún fixture de test, truncar y loguear WARN (no debería pasar en la práctica: la UI ya limita altas). `POST` body `{description, availabilityFrom, availabilityTo}` (`@NotBlank`, `LocalTime` ISO — mismos campos que `PickupSpotForm`) → `PickupSpotService.addSpot`, `201` + `Location`. `GET @Path("{spotId}")` → uno solo, self-only vía `PickupSpotAccessHandler.isOwner` (access handler **existente**). `PATCH @Path("{spotId}")` → `PickupSpotService.updateSpot`, mismo access handler. `DELETE @Path("{spotId}")` → `PickupSpotService.removeSpot`, mismo access handler, `204`; si el spot está en uso por algún producto activo, el service ya lanza `PickupSpotInUseException` → mapeado a 409 (verificar en B2).
- **Done-test:**
  ```bash
  curl -s -H 'Authorization: Bearer <SELF_ACCESS>' http://localhost:8080/api/users/1/pickup-spots | python3 -m json.tool
  curl -i -H 'Authorization: Bearer <SELF_ACCESS>' -H 'Content-Type: application/vnd.paw.pickup-spot.v1+json' \
    -d '{"description":"Base Catedral","availabilityFrom":"09:00:00","availabilityTo":"18:00:00"}' \
    -X POST http://localhost:8080/api/users/1/pickup-spots
  # → 201 + Location
  curl -i -H 'Authorization: Bearer <SELF_ACCESS>' -X DELETE http://localhost:8080/api/users/1/pickup-spots/<in-use-id>
  # → 409 (spot en uso por un producto activo)
  ```
- **Si falla:** `DELETE` de un spot en uso da 204 en vez de 409 → falta el mapper de `PickupSpotInUseException` o el recurso está llamando a un método de servicio distinto (verificar `removeSpot` vs un delete crudo).

### B3.1.12 — `UserResource`: `GET /users/{id}/history`
- **Depende de:** B3.1.10
- **Toca:** `webapp/.../api/UserResource.java` (editar, o sub-path en `FavoriteResource` si se prefiere agrupar por shape — mismo shape que favoritos, D-15)
- **Qué hacer:** `@GET @Path("{id}/history")` (bajo `UserResource`), self-only. Mismo shape que favoritos: lista paginada de links a `/products/{id}`, con el precio efectivo resuelto **al seguir el link** (no se calcula en este endpoint — evita duplicar la lógica de precio, ya vive en `ProductDto.fromEntity`). Fuente: `ProductViewService`/el método detrás de `HistoryController.myHistory`.
- **Done-test:**
  ```bash
  curl -s -H 'Authorization: Bearer <SELF_ACCESS>' 'http://localhost:8080/api/users/1/history?page=1' -D - -o /dev/null | grep -i '^Link:'
  curl -i -H 'Authorization: Bearer <OTHER_ACCESS>' http://localhost:8080/api/users/1/history
  # → 403
  ```
- **Si falla:** 403 nunca se dispara para un caller distinto de self → falta el `@PreAuthorize` self-only (copiar el criterio de B3.0.1, no reinventar).

### B3.1.CHECK — Checkpoint Ola 1
- **Depende de:** B3.1.1 … B3.1.12
- **Toca:** — (solo verificación)
- **Qué hacer:** `mvn clean package` verde + recorrer un flujo completo: crear producto → verlo en catálogo → agregarlo a favoritos → pausarlo → borrarlo. Confirma que las 12 piezas de la ola interoperan sobre el mismo producto.
- **Done-test:**
  ```bash
  mvn clean package -q && echo BUILD_OK
  # crear, listar, favoritear, pausar y borrar un producto de punta a punta con curl (usar los comandos de B3.1.3/.1/.10/.8/.4 en secuencia sobre el mismo <id> devuelto por el POST)
  # → cada paso responde el status esperado de su propio done-test
  ```
- **Si falla:** el punto de falla indica cuál sub-paso de la ola quedó mal cableado — revisar ese paso puntual, no la ola entera.

---

## OLA 2 — rents + reviews

### B3.2.1 — `RentResource`: `POST /rents` (crear)
- **Depende de:** B3.1.CHECK
- **Toca:**
  - `webapp/.../api/RentResource.java` (crear)
  - `webapp/.../api/dto/RentDto.java` (crear)
  - `webapp/.../api/dto/RentCreateDto.java` (crear)
- **Qué hacer:** `@Path("rents") @Component`. `RentCreateDto`: `productId, startDate, endDate, pickupSpotId` — **sin `paymentMethod`** (`01 §5 Ola 2` fila `POST /products/{id}/rent`: la firma real es `RentService.createRent(startDate, endDate, productId, renterId, pickupSpotId)` — `service-contracts/.../RentService.java:25` —, sin ese parámetro; el método de pago se fija recién en la transición a pago, ver B3.2.4). `@PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #dto.productId)")` — **atención**: SpEL no puede leer `#dto.productId` directo en todas las versiones; si no resuelve, mover el chequeo a la primera línea del método (mismo patrón de B3.1.3 para `source`). `201` + `Location: /api/rents/{id}` + `X-Rent-Slopes-Resource-Id`, sin body.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <RENTER_ACCESS>' -H 'Content-Type: application/vnd.paw.rent.v1+json' \
    -d '{"productId":1,"startDate":"2026-08-01","endDate":"2026-08-05","pickupSpotId":1}' \
    -X POST http://localhost:8080/api/rents
  # → 201 + Location
  curl -i -H 'Authorization: Bearer <PROVIDER_OF_PRODUCT_1_ACCESS>' -H 'Content-Type: application/vnd.paw.rent.v1+json' \
    -d '{"productId":1,"startDate":"2026-08-01","endDate":"2026-08-05","pickupSpotId":1}' \
    -X POST http://localhost:8080/api/rents
  # → 403 (el provider no puede rentar su propio producto — canCreateRent lo rechaza)
  ```
- **Si falla:** el self-rent no da 403 → revisar que `canCreateRent` reciba el `productId` correcto (no el `id` de la reserva, que todavía no existe).

### B3.2.2 — `RentResource`: `GET /rents/{id}` + `GET /rents?role=&filter=&page=`
- **Depende de:** B3.2.1
- **Toca:** `webapp/.../api/RentResource.java` (editar)
- **Qué hacer:** `GET @Path("{id}")` → `@PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #id)")` (access handler existente). `GET` (lista) → `@QueryParam("role")` (`"renter"`/`"provider"`), `@QueryParam("filter")`, `@QueryParam("page")`. Si `role=renter` → `RentService.getRenterDashboardRents(selfId, filter, page)`; si `role=provider` → `getProviderDashboardRents(selfId, ...)`. Ambos siempre scoped al `self` del token — **no** hay `?role=renter&userId=otro`, el recurso ignora cualquier intento de leer reservas ajenas por este filtro (self-only implícito, sin parámetro de usuario expuesto).
- **Done-test:**
  ```bash
  curl -s -H 'Authorization: Bearer <RENTER_ACCESS>' 'http://localhost:8080/api/rents?role=renter&page=1' -D - -o /dev/null | grep -i '^Link:'
  curl -i -H 'Authorization: Bearer <OTHER_PARTICIPANT_ACCESS>' http://localhost:8080/api/rents/<id-ajeno>
  # → 403
  ```
- **Si falla:** un usuario ve reservas de otro con `?role=renter` → el recurso no está leyendo `self` del token para el scoping, revisar que no acepte un `userId` externo.

### B3.2.3 — `RentResource`: `PATCH /rents/{id}` — respond (ACCEPTED/REJECTED)
- **Depende de:** B3.2.2
- **Toca:**
  - `webapp/.../api/RentResource.java` (editar)
  - `webapp/.../api/dto/RentPatchDto.java` (crear)
- **Qué hacer:** `@PATCH @Path("{id}")`. **Autorización primero, validación después** (`00 §9 rents`): `@PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #id)")` se evalúa antes que cualquier `@Valid` sobre el body (esto ya es el orden natural de JAX-RS + Spring Security — `@PreAuthorize` corre en el `@Around` de seguridad, antes de que el método (y su `@Valid`) se ejecute). `RentPatchDto.status: String` (`"ACCEPTED"|"REJECTED"` en esta rama) → `RentService.respondToRent(id, accepted)`. `409` si la transición es inválida (ej. ya respondida) — la máquina de estados del service ya lanza `InvalidRentStateException`, mapeada.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <PROVIDER_ACCESS>' -H 'Content-Type: application/vnd.paw.rent.v1+json' \
    -d '{"status":"ACCEPTED"}' -X PATCH http://localhost:8080/api/rents/<id>
  # → 200 + RentDto con status ACCEPTED
  curl -i -H 'Authorization: Bearer <PROVIDER_ACCESS>' -H 'Content-Type: application/vnd.paw.rent.v1+json' \
    -d '{"status":"ACCEPTED"}' -X PATCH http://localhost:8080/api/rents/<id>
  # (repetido) → 409
  curl -i -H 'Authorization: Bearer <RENTER_ACCESS>' -H 'Content-Type: application/vnd.paw.rent.v1+json' \
    -d '{"status":"ACCEPTED"}' -X PATCH http://localhost:8080/api/rents/<id>
  # → 403 (el renter no puede aceptar su propia solicitud)
  ```
- **Si falla:** 403 llega DESPUÉS de un 400 de validación en vez de antes → revisar que el `@PreAuthorize` esté en el método (no en un chequeo manual dentro del cuerpo que corre después del bind del body).

### B3.2.4 — `RentResource`: `PATCH /rents/{id}` — pago (initiate-payment)
- **Depende de:** B3.2.3, B3.0.7
- **Toca:**
  - `webapp/.../api/RentResource.java` (editar), `RentPatchDto` (editar)
  - `service-contracts/.../RentService.java` (editar) — agrega el overload `initiatePayment(Long rentId, PaymentMethod paymentMethod, Long paymentImageId)`
  - `services/.../RentServiceImpl.java` (editar) — implementa el overload
- **Qué hacer:** El comprobante de pago sube primero como imagen (`POST /images`, B3.0.7, mismo mecanismo que la foto de perfil) → el front toma el id → `PATCH /rents/{id} {paymentMethod, paymentImageId, status:"PAYMENT_PENDING"}` (`PAYMENT_PENDING` es el valor real de `RentStatus` para este tránsito — ya usado tal cual en el done-test de abajo). `@PreAuthorize` renter-only (`canAccessAsRenter`). **Sub-tarea de servicio (cambio permitido, `01 §0`):** hoy `RentService.initiatePayment(rentId, paymentMethod, byte[] paymentProofBytes)` solo acepta bytes crudos; se agrega el **overload** `initiatePayment(rentId, paymentMethod, paymentImageId)` que asocia la imagen **ya subida** (validando su existencia/ownership y marcándola restringida) sin alterar la máquina de estados ni la lógica del método original. El recurso llama a este overload — NO decodifica bytes de imagen desde el DTO, ya llegaron como `Image` vía `POST /images`; el service toma el `imageId` y lo asocia.
- **Done-test:**
  ```bash
  IMG_ID=$(curl -s -H 'Authorization: Bearer <RENTER_ACCESS>' -F 'file=@/tmp/comprobante.png;type=image/png' \
    -X POST http://localhost:8080/api/images -D - -o /dev/null | grep -i X-Rent-Slopes-Resource-Id | tr -d '\r' | cut -d' ' -f2)
  curl -i -H 'Authorization: Bearer <RENTER_ACCESS>' -H 'Content-Type: application/vnd.paw.rent.v1+json' \
    -d "{\"paymentMethod\":\"BANK_TRANSFER\",\"paymentImageId\":$IMG_ID,\"status\":\"PAYMENT_PENDING\"}" \
    -X PATCH http://localhost:8080/api/rents/<id>
  # → 200
  ```
- **Si falla:** 409 inesperado → la reserva no estaba en el estado previo correcto para iniciar pago; revisar la secuencia (debe estar `ACCEPTED` antes de `initiate-payment`, según la máquina de estados existente — no se cambia acá).

### B3.2.5 — `RentResource`: `PATCH /rents/{id}` — accept-payment / cancel / cancel-payment / initiate-return / confirm-return
- **Depende de:** B3.2.4
- **Toca:** `webapp/.../api/RentResource.java` (editar), `RentPatchDto` (editar)
- **Qué hacer:** Todas las transiciones restantes de la fila agrupada de `01 §5 Ola 2` comparten el mismo `PATCH /rents/{id} {status: <valor>}`: `accept-payment→PAYMENT_ACCEPTED` (provider — G-06: el enum real no tiene `ACTIVE`), `cancel`/`cancel-payment`/`initiate-return`/`confirm-return` (participante según el caso — usar `canAccessAsProvider`/`canAccessAsRenter`/`canAccessAsParticipant` según cuál transición, mapeando 1:1 contra qué rol dispara cada acción hoy en `RentRequestController`). El recurso arma un único `if/else` (o un `Map<String, BiFunction<Long,Long,Rent>>`) que despacha al método de `RentService` correspondiente (`acceptPayment`, `cancelRent`, `cancelPayment`, `initiateReturn`, `confirmReturn`) — **no** reimplementa la máquina de estados, cada método de servicio ya valida su propia precondición y lanza `InvalidRentStateException`/`RentPeriodNotEndedException` si corresponde (→ 409, ya mapeado).
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <PROVIDER_ACCESS>' -H 'Content-Type: application/vnd.paw.rent.v1+json' \
    -d '{"status":"ACTIVE"}' -X PATCH http://localhost:8080/api/rents/<id>
  # → 200
  curl -i -H 'Authorization: Bearer <RENTER_ACCESS>' -H 'Content-Type: application/vnd.paw.rent.v1+json' \
    -d '{"status":"RETURN_PENDING"}' -X PATCH http://localhost:8080/api/rents/<not-yet-active-id>
  # → 409 (no puede iniciar devolución de algo que no está ACTIVE)
  ```
- **Si falla:** un `status` no reconocido (typo) da 500 en vez de 400 → agregar un `default` explícito en el despachador que lance `BadRequestException("status inválido")`, no dejar caer al catch-all.

### B3.2.6 — `RentResource`: `POST /rents/{id}/reviews` (crear)
- **Depende de:** B3.2.2
- **Toca:**
  - `webapp/.../api/RentResource.java` (editar)
  - `webapp/.../api/dto/ReviewCreateDto.java` (crear)
- **Qué hacer:** **Decisión cerrada (estructura Review, ver B3.2.7):** la **creación** vive en `RentResource` porque cuelga de la URN del rent; el resto del ciclo de vida de la review (`GET/PATCH /reviews/{id}`, `GET /reviews?productId=`) vive en la clase separada `ReviewResource`, `@Path("reviews")` — dos clases, sin mezclarlas y sin alternativa. `@POST @Path("{id}/reviews") @Consumes(MULTIPART_FORM_DATA)` sobre `RentResource`, campos `rating, comment` + `@FormDataParam("images") List<InputStream>` (≤5, `@ValidReviewImages`). `@PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #id)")` + el service verifica elegibilidad (`isEligibleForReview`) y ya lanza `AlreadyReviewedException` si corresponde (409, mapeado). Respuesta: `201` + `Location: /api/reviews/{id}` (**la URN canónica única**, no `/rents/{id}/reviews/{reviewId}` — R3), sin body.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <RENTER_ACCESS>' -F 'rating=5' -F 'comment=Genial' \
    -X POST http://localhost:8080/api/rents/<completed-rent-id>/reviews
  # → 201 ; Location: http://localhost:8080/api/reviews/<id>
  curl -i -H 'Authorization: Bearer <RENTER_ACCESS>' -F 'rating=5' -F 'comment=otra vez' \
    -X POST http://localhost:8080/api/rents/<same-rent-id>/reviews
  # (repetido sobre el mismo rent) → 409
  ```
- **Si falla:** 500 en la segunda llamada en vez de 409 → falta el mapper de `AlreadyReviewedException` (verificar tabla de B2) o el recurso está capturando la excepción y relanzando distinto.

### B3.2.7 — `ReviewResource`: `GET /reviews/{id}` + `GET /reviews?productId={id}` — estructura cerrada
- **Depende de:** B3.2.6
- **Toca:**
  - `webapp/.../api/ReviewResource.java` (crear)
  - `webapp/.../api/dto/ReviewDto.java` (crear)
  - `service-contracts/.../ReviewService.java` (editar) — agrega `findById(Long reviewId)`
  - `services/.../ReviewServiceImpl.java` (editar) — implementa `findById`
- **Qué hacer:** **Decisión cerrada, sin alternativas:** una sola clase, `ReviewResource`, `@Path("reviews") @Component` — contiene `GET /{id}`, `GET` (lista) y `PATCH /{id}` (reply, B3.2.8). La creación (`POST /rents/{id}/reviews`) vive aparte en `RentResource` (B3.2.6) y no se repite acá. **Sub-tarea de servicio (cambio permitido, `01 §0`):** agregar `ReviewService.findById(Long reviewId)` — hoy solo existe `findByRentId` (`service-contracts/.../ReviewService.java:19`); `GET/PATCH /reviews/{id}` lo necesitan para resolver la review por su propio id sin pasar por el rent. `GET @Path("{id}")` → participante (`canAccessAsParticipant` sobre el `rentId` de la review — resolver el `rentId` desde la `Review` cargada vía el nuevo `findById`, no del path, porque el path no lo trae). `GET` (lista) → `@QueryParam("productId")` **obligatorio en esta variante** (público, filtro de vista — `ReviewService.getReviewViewsByProduct`), paginado.
- **Done-test:**
  ```bash
  curl -s 'http://localhost:8080/api/reviews?productId=1&page=1' -D - -o /dev/null | grep -i '^Link:'
  curl -i -H 'Authorization: Bearer <PARTICIPANT_ACCESS>' http://localhost:8080/api/reviews/<id>
  # → 200
  curl -i -H 'Authorization: Bearer <UNRELATED_ACCESS>' http://localhost:8080/api/reviews/<id>
  # → 403
  ```
- **Si falla:** `GET /reviews` sin `productId` da 500 → agregar `@DefaultValue` o validar explícitamente y devolver 400 si falta (no es opcional real, es "obligatorio en esta variante").

### B3.2.8 — `ReviewResource`: `PATCH /reviews/{id}` (reply del provider)
- **Depende de:** B3.2.7
- **Toca:** `webapp/.../api/ReviewResource.java` (editar), `webapp/.../api/dto/ReviewPatchDto.java` (crear)
- **Qué hacer:** `@PATCH @Path("{id}")`, body `{reply: <texto>}` (única mutación posible sobre una review — `00 §9 reviews`: "la respuesta del provider es un atributo de la review"). `@PreAuthorize` sobre el owner del producto de la review — resolver `productId` desde la `Review` cargada y usar `productAccessHandler.isOwner(authentication, productIdDeLaReview)` (no hay un handler de reviews dedicado; reusar el de producto es correcto porque la regla de negocio real es "el dueño del producto responde"). `ReviewService.replyToReview(rentId, reply)` ya lanza `ReviewAlreadyRepliedException` si ya tiene reply (409, mapeado).
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <PRODUCT_OWNER_ACCESS>' -H 'Content-Type: application/vnd.paw.review.v1+json' \
    -d '{"reply":"Gracias por la reseña!"}' -X PATCH http://localhost:8080/api/reviews/<id>
  # → 200
  curl -i -H 'Authorization: Bearer <PRODUCT_OWNER_ACCESS>' -H 'Content-Type: application/vnd.paw.review.v1+json' \
    -d '{"reply":"otra vez"}' -X PATCH http://localhost:8080/api/reviews/<id>
  # (repetido) → 409
  ```
- **Si falla:** un caller que no es el owner del producto logra responder → revisar que el `@PreAuthorize` esté resolviendo el `productId` de la review correcta, no de un producto arbitrario del path (acá no hay `productId` en el path — hay que cargarlo del recurso).

### B3.2.CHECK — Checkpoint Ola 2
- **Depende de:** B3.2.1 … B3.2.8
- **Toca:** — (solo verificación)
- **Qué hacer:** `mvn clean package` verde + flujo completo: crear reserva → aceptarla → iniciar pago → aceptar pago → devolución → review → reply.
- **Done-test:**
  ```bash
  mvn clean package -q && echo BUILD_OK
  # correr en secuencia B3.2.1 → B3.2.3 → B3.2.4 → B3.2.5(accept-payment) → B3.2.5(confirm-return) → B3.2.6 → B3.2.8
  # sobre el mismo <rentId> devuelto por el POST inicial
  # → cada paso responde el status esperado de su propio done-test
  ```
- **Si falla:** el punto exacto de la cadena que rompe indica qué transición quedó mal cableada al método de servicio equivocado.

---

## OLA 3 — moderación (reports + conversation) + locations + admin-actions

### B3.3.1 — `ReportResource`: `POST /reports` (crear)
- **Depende de:** B3.2.CHECK
- **Toca:**
  - `webapp/.../api/ReportResource.java` (crear)
  - `webapp/.../api/dto/ReportDto.java` (crear)
  - `webapp/.../api/dto/ReportCreateDto.java` (crear)
- **Qué hacer:** `@Path("reports") @Component`. `ReportCreateDto`: `productId, reason, comments` (`@ReportReasonRequired`, mismos campos que `ReportProductForm`). `@PreAuthorize("isAuthenticated()")` — cualquier USER puede reportar cualquier producto (no hay ownership que chequear acá, la regla de "no podés reportar tu propio producto" si existe vive en el servicio, no se reimplementa). `ReportService.submitReport(selfId, productId, reason, comments)`. `201` + `Location`.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <USER_ACCESS>' -H 'Content-Type: application/vnd.paw.report.v1+json' \
    -d '{"productId":1,"reason":"INAPPROPRIATE_CONTENT","comments":"..."}' -X POST http://localhost:8080/api/reports
  # → 201 + Location
  ```
- **Si falla:** 400 con `reason` ausente no dispara → revisar que `@ReportReasonRequired` esté anotado sobre el campo del DTO, no solo del form MVC viejo.

### B3.3.2 — `ReportResource`: `GET /reports` (ADMIN, filtros + `groupBy`)
- **Depende de:** B3.3.1
- **Toca:** `webapp/.../api/ReportResource.java` (editar)
- **Qué hacer:** `@GET`, `@PreAuthorize("hasRole('ADMIN')")` cuando el query trae `status`/`reason`/`from`/`to` sin `product=` (esos filtros son admin-only, mismo principio que locations en `00 §9`). `@QueryParam`: `status, reason, product, reporter, from, to, page, groupBy`. `groupBy=product` → `ReportService.getRepeatedProductReports()` (fila "repeated" de `01 §5`). `groupBy=provider` → `getRepeatedProviderReports()` (D-22, leaderboard). Sin `groupBy`, con `product={id}`: ver B3.3.3 (fila separada porque cambia de auth). Paginado con `PaginationLinks`.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' 'http://localhost:8080/api/reports?status=PENDING&page=1'
  # → 200 + Link header
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' 'http://localhost:8080/api/reports?groupBy=provider'
  # → 200, agregados por provider
  curl -i -H 'Authorization: Bearer <USER_ACCESS>' 'http://localhost:8080/api/reports?status=PENDING'
  # → 403 (no-admin no filtra por status global)
  ```
- **Si falla:** un USER ve `?status=PENDING` global → falta el `@PreAuthorize` condicionado a la presencia de `status` sin `product=` (revisar que el `product={id}` scoped SÍ sea accesible a un no-admin — ese es el paso B3.3.3, no este).

### B3.3.3 — `ReportResource`: `GET /reports?product={id}` (admin + provider, payload por rol) + MIME decorated (D-19) + `?awaitingProviderResponse=true`
- **Depende de:** B3.3.2
- **Toca:** `webapp/.../api/ReportResource.java` (editar)
- **Qué hacer:** Misma URN sirve a ADMIN (`GET /admin/reports/by-product/{id}`) y al provider dueño del producto (`GET /my-listings/products/{id}/reports`) — `00 §9 reports`: `@PreAuthorize("hasRole('ADMIN') or @productAccessHandler.isOwner(authentication, #product)")`. El `ReportDto` **omite la identidad del reportante** cuando el viewer es el provider (no ADMIN) — condicional dentro de `ReportDto.fromEntity`, recibiendo el rol del viewer como parámetro explícito (no leer `SecurityContextHolder` desde el DTO — pasarlo desde el recurso, `00 R43`). MIME decorated (`application/vnd.paw.report.decorated.v1+json`) sobre esta misma query: agrega headers `X-Rent-Slopes-Report-Total`, `-Pending`, `-Under-Review`, `-Resolved`, `-First-At`, `-Last-At` desde `ReportService.getProductReportSummary(productId)` (D-19). Filtro adicional en el **mismo método** `GET` (sin `product=`): `@QueryParam("awaitingProviderResponse")` — si es `true`, scoped al provider autenticado (`ReportService.findReportsAwaitingProviderResponse(selfId, page)`), **no** admin-accesible con este filtro (es una vista de provider, D-19/anexo fila `GET /my-listings/reports`).
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' 'http://localhost:8080/api/reports?product=1'
  curl -i -H 'Authorization: Bearer <PROVIDER_OF_1_ACCESS>' 'http://localhost:8080/api/reports?product=1' \
    | python3 -c 'import sys,json; [print("reporterEmail" in r) for r in json.load(sys.stdin)]'
  # → False para todos (provider no ve identidad del reportante)
  curl -s -D - -o /dev/null -H 'Authorization: Bearer <ADMIN_ACCESS>' \
    -H 'Accept: application/vnd.paw.report.decorated.v1+json' 'http://localhost:8080/api/reports?product=1' \
    | grep -i '^X-Rent-Slopes-Report-'
  # → 6 headers presentes
  curl -i -H 'Authorization: Bearer <PROVIDER_ACCESS>' 'http://localhost:8080/api/reports?awaitingProviderResponse=true&page=1'
  # → 200, solo reportes del propio provider
  ```
- **Si falla:** el provider ve `reporterEmail`/el nombre del reportante → falta condicionar el DTO por rol, revisar que `fromEntity` reciba el viewer role y no solo el `UriInfo`.

### B3.3.4 — `ReportResource`: `GET /reports/{id}`
- **Depende de:** B3.3.3
- **Toca:** `webapp/.../api/ReportResource.java` (editar)
- **Qué hacer:** `@GET @Path("{id}")`. `@PreAuthorize("hasRole('ADMIN') or @reportAccessHandler.isProviderOfReport(authentication, #id)")` (access handler **existente**, `ReportAccessHandler.isProviderOfReport`). Mismo criterio de payload-por-rol que B3.3.3 (D-21: si el viewer es ADMIN, agregar el campo derivado `conflictOfInterest: boolean` — `true` si ese mismo admin es el provider del producto reportado, vía `reportAccessHandler.isProviderOfReport(authentication, id)` evaluado dentro del método, no en el `@PreAuthorize` — el admin SÍ puede ver el detalle aunque tenga conflicto, solo se le deshabilitan las acciones de resolución en B3.3.5).
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' http://localhost:8080/api/reports/1
  # → 200, incluye "conflictOfInterest": true|false
  curl -i -H 'Authorization: Bearer <UNRELATED_USER_ACCESS>' http://localhost:8080/api/reports/1
  # → 403
  ```
- **Si falla:** `conflictOfInterest` ausente para ADMIN → falta setear el campo en el DTO cuando el viewer es ADMIN (se omite para providers, que no necesitan ese dato).

### B3.3.5 — `ReportResource`: `PATCH /reports/{id}` (resolve) + guard de conflicto de interés (D-21)
- **Depende de:** B3.3.4
- **Toca:** `webapp/.../api/ReportResource.java` (editar), `webapp/.../api/dto/ReportPatchDto.java` (crear)
- **Qué hacer:** `@PATCH @Path("{id}")`. `ReportPatchDto`: `resolution: String` (`@AdminSelectableResolution` — reusar la anotación existente para rechazar `PROVIDER_DELETED_PRODUCT` como valor manual). **Decisión cerrada:** `ReportStatus` real es `PENDING/RESOLVED/REJECTED` (`models/.../enums/ReportStatus.java`) — **no existe `UNDER_REVIEW` en este enum**, así que este `PATCH` **no** acepta `status`. "Iniciar revisión" es un estado del **producto**, no del reporte, y se resuelve en `PATCH /products/{id}` (ver **B3.3.5b**, paso separado). `@PreAuthorize("hasRole('ADMIN') and !@reportAccessHandler.isProviderOfReport(authentication, #id)")` — el admin que es provider del producto reportado **no puede resolver su propio reporte** (mismo guard que ya existe en el service como defensa en profundidad, `0_Plans/moderation/plan_admin-self-report-conflict-of-interest-guard.md`; acá se declara además en el `@PreAuthorize`, siguiendo `00 §9 reports`: "ADMIN (no provider del producto)"). Bulk resolve (`N × PATCH /reports/{id}`, `00 R12b`) es responsabilidad del **cliente** — este paso no agrega un endpoint batch.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.report.v1+json' \
    -d '{"resolution":"WARNING_ISSUED"}' -X PATCH http://localhost:8080/api/reports/1
  # → 200
  curl -i -H 'Authorization: Bearer <ADMIN_WHO_IS_PROVIDER_ACCESS>' -H 'Content-Type: application/vnd.paw.report.v1+json' \
    -d '{"resolution":"WARNING_ISSUED"}' -X PATCH http://localhost:8080/api/reports/<report-sobre-su-propio-producto>
  # → 403 (conflicto de interés)
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.report.v1+json' \
    -d '{"resolution":"PROVIDER_DELETED_PRODUCT"}' -X PATCH http://localhost:8080/api/reports/1
  # → 400 (no es admin-selectable — @AdminSelectableResolution)
  ```
- **Si falla:** el admin con conflicto de interés logra resolver (200 en vez de 403) → revisar que el `@PreAuthorize` esté evaluando `isProviderOfReport` con el **producto del reporte**, no con un id fijo de prueba.

### B3.3.5b — `ProductResource`: `PATCH /products/{id}` — start-review (ADMIN, D-21)
- **Depende de:** B3.3.5, B3.1.4
- **Toca:** `webapp/.../api/ProductResource.java` (editar), `webapp/.../api/dto/ProductPatchDto.java` (editar)
- **Qué hacer:** **Decisión cerrada** (`01 §5 Ola 3` fila `start-review`): "iniciar revisión" es `PATCH /products/{id}` `{status:"UNDER_REVIEW", reportId}` — **no** `PATCH /reports/{id}`, porque `UNDER_REVIEW` es un estado del **producto** (`ProductStatus`), no del `ReportStatus` (ver B3.3.5). Extiende el `ProductPatchDto` de B3.1.4 con el campo admin-only `reportId: Long`, obligatorio cuando `status == "UNDER_REVIEW"`. `@PreAuthorize("hasRole('ADMIN') and !@reportAccessHandler.isProviderOfReport(authentication, #dto.reportId)")` cuando el body trae ese caso — mismo guard de conflicto de interés que B3.3.5, evaluado sobre el `reportId` del body (si el SpEL no puede leer `#dto.reportId`, mover el chequeo a la primera línea del método, mismo patrón de B3.1.3 para `source`). Delega en `ProductService.adminStartReview(actorUserId, reportId)` — **método ya existente** (`services/.../ProductServiceImpl.java:610`, `service-contracts/.../ProductService.java:159`); no hay lógica nueva de negocio, solo el cableado REST. `reportId` es contexto para el audit-trail, no se persiste en el producto. Un no-ADMIN que intenta setear `status:"UNDER_REVIEW"` ya es rechazado por el guard `@ProviderSettableStatus`/`isProviderSettable()` de B3.1.4 (defensa en profundidad, no se duplica acá).
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"status":"UNDER_REVIEW","reportId":1}' -X PATCH http://localhost:8080/api/products/1
  # → 200 ; ProductDto con status UNDER_REVIEW
  curl -i -H 'Authorization: Bearer <ADMIN_WHO_IS_PROVIDER_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"status":"UNDER_REVIEW","reportId":<report-sobre-su-propio-producto>}' -X PATCH http://localhost:8080/api/products/1
  # → 403 (conflicto de interés)
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.product.v1+json' \
    -d '{"status":"UNDER_REVIEW","reportId":1}' -X PATCH http://localhost:8080/api/products/1
  # (repetido, producto ya UNDER_REVIEW) → 409
  ```
- **Si falla:** `status:"UNDER_REVIEW"` sin `reportId` da 500 en vez de 400 → falta validar explícitamente que `reportId` venga seteado antes de llamar a `adminStartReview` (no dejar caer el `NullPointerException` al catch-all).

### B3.3.6 — `ReportResource`: `POST/GET /reports/{id}/conversation` (D-23)
- **Depende de:** B3.3.4
- **Toca:** `webapp/.../api/ReportResource.java` (editar), `webapp/.../api/dto/ConversationMessageDto.java` (crear)
- **Qué hacer:** Sub-recurso plural, sin `DELETE` (`00 §9`). `POST @Path("{id}/conversation")` body `{text}` → despacha a `ReportService.askProviderForInfo` (si el caller es ADMIN) o `respondToAdmin` (si el caller es el provider) — el recurso decide cuál llamar según el rol del caller autenticado, **no** según un campo del body. `GET @Path("{id}/conversation")` → arma una lista de ≤2 `ConversationMessageDto` a partir de los campos singulares actuales del modelo (`question`/`response` — sin migración de schema, D-23): si `question` es no-nulo, un mensaje con `author:"ADMIN"`; si `response` es no-nulo, un segundo mensaje con `author:"PROVIDER"`. Mismo `@PreAuthorize` que B3.3.4 (ADMIN o provider del producto).
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.report.v1+json' \
    -d '{"text":"¿Podés confirmar el estado del producto?"}' -X POST http://localhost:8080/api/reports/1/conversation
  # → 201
  curl -s -H 'Authorization: Bearer <PROVIDER_ACCESS>' http://localhost:8080/api/reports/1/conversation | python3 -m json.tool
  # → array con ≤2 mensajes
  curl -i -H 'Authorization: Bearer <PROVIDER_ACCESS>' -H 'Content-Type: application/vnd.paw.report.v1+json' \
    -d '{"text":"Ya lo solucioné"}' -X POST http://localhost:8080/api/reports/1/conversation
  # → 201 (ahora responde el provider — respondToAdmin)
  ```
- **Si falla:** el `POST` del provider llama a `askProviderForInfo` en vez de `respondToAdmin` (mensaje mal atribuido) → revisar que el recurso decida el método de servicio por el rol resuelto del `Authentication`, no por un parámetro del cliente.

### B3.3.7 — `LocationResource`: `GET /locations` (activas, `?featured=true`, `?status=` admin-only)
- **Depende de:** B3.2.CHECK
- **Toca:**
  - `webapp/.../api/LocationResource.java` (crear)
  - `webapp/.../api/dto/LocationDto.java` (crear)
- **Qué hacer:** `@Path("locations") @Component`. `GET` sin params → público, `LocationService.findAllActive()`. `?featured=true` → público, `LocationService.findFeatured()` (subconjunto curado, D-01 del anexo: NO es lo mismo que "activas" — no conflates). `?status=PENDING` → **solo ADMIN** (`00 §9 locations`: "un no-admin no puede filtrar por ese estado"), `LocationService.findByStatus(PENDING)`.
- **Done-test:**
  ```bash
  curl -s http://localhost:8080/api/locations | python3 -m json.tool          # todas las activas
  curl -s 'http://localhost:8080/api/locations?featured=true' | python3 -m json.tool   # subconjunto curado
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' 'http://localhost:8080/api/locations?status=PENDING'
  # → 200
  curl -i 'http://localhost:8080/api/locations?status=PENDING'                # sin token
  # → 401 (o 403 si hay token de USER no-admin)
  ```
- **Si falla:** `?featured=true` devuelve las mismas locations que sin filtro → revisar que esté llamando `findFeatured()` y no `findAllActive()` por error de copy-paste.

### B3.3.8 — `LocationResource`: `POST /locations` (campos por rol) + `PATCH /locations/{id}`
- **Depende de:** B3.3.7
- **Toca:** `webapp/.../api/LocationResource.java` (editar), `webapp/.../api/dto/LocationCreateDto.java` (crear), `webapp/.../api/dto/LocationPatchDto.java` (crear)
- **Qué hacer:** `POST`, `@PreAuthorize("isAuthenticated()")`. `LocationCreateDto`: `city, region` siempre (D-09 — nombres del contrato, no `cityName`/`countryRegion` del form MVC viejo); `slug, status` **solo si el caller es ADMIN** — si un USER los manda, el recurso los **ignora** (no 400, los descarta silenciosamente antes de llamar al service, mismo principio que el resto de "campos por rol"). Si ADMIN manda `status` (ej. `ACTIVE` directo, alta sin pasar por `PENDING`) → `LocationService.createByAdmin(city, region, slug)`; si no hay `status`/no es ADMIN → `LocationService.requestLocation(city, region, selfId)` (backend fuerza `PENDING`). `PATCH @Path("{id}")` → `{status, slug}`, `@PreAuthorize("hasRole('ADMIN')")`, delega en `LocationService.approve`/`reject` según `status` pedido.
- **Done-test:**
  ```bash
  curl -i -H 'Authorization: Bearer <USER_ACCESS>' -H 'Content-Type: application/vnd.paw.location.v1+json' \
    -d '{"city":"Ushuaia","region":"Tierra del Fuego","status":"ACTIVE"}' -X POST http://localhost:8080/api/locations
  # → 201, pero la location queda PENDING (status del body se ignoró, no vino de ADMIN)
  curl -i -H 'Authorization: Bearer <ADMIN_ACCESS>' -H 'Content-Type: application/vnd.paw.location.v1+json' \
    -d '{"status":"ACTIVE","slug":"ushuaia-tdf"}' -X PATCH http://localhost:8080/api/locations/<pending-id>
  # → 200, ahora sí ACTIVE
  ```
- **Si falla:** un USER logra crear una location `ACTIVE` directo → falta el guard "solo ADMIN puede setear `status`/`slug` en el POST"; revisar que el recurso arme el `LocationCreateDto` filtrando esos campos antes de decidir qué método de servicio llamar.

### B3.3.9 — `AdminActionsResource`: `GET /admin-actions`
- **Depende de:** B3.3.6
- **Toca:**
  - `webapp/.../api/AdminActionsResource.java` (crear)
  - `webapp/.../api/dto/AdminActionDto.java` (crear)
- **Qué hacer:** `@Path("admin-actions") @Component`. **Decisión cerrada:** `@PreAuthorize("hasRole('ADMIN')")` **por método**, no a nivel clase — consistente con el resto de los recursos ADMIN-only de esta pieza (`ReportResource`, `LocationResource`), que anotan cada método individualmente. `@QueryParam`: `actionType, actor, from, to, report, page`. `report={id}` → timeline de un reporte puntual (producto+provider+report armado server-side, D-20): `AdminActionService.findReportTimeline(reportId, productId, providerId, ...)` — el recurso resuelve `productId`/`providerId` cargando el `Report` primero (mismo patrón que B3.3.4), no los recibe como query aparte. Sin `report=`, usa `findByCriteria` (filtros sueltos), paginado.
- **Done-test:**
  ```bash
  curl -s -H 'Authorization: Bearer <ADMIN_ACCESS>' 'http://localhost:8080/api/admin-actions?page=1' -D - -o /dev/null | grep -i '^Link:'
  curl -s -H 'Authorization: Bearer <ADMIN_ACCESS>' 'http://localhost:8080/api/admin-actions?report=1' | python3 -m json.tool
  # → timeline scoped a ese reporte
  curl -i -H 'Authorization: Bearer <USER_ACCESS>' 'http://localhost:8080/api/admin-actions?page=1'
  # → 403
  ```
- **Si falla:** `?report=1` devuelve el timeline completo sin scoping → revisar que se esté usando `findReportTimeline` y no `findByCriteria` con un filtro `report` que no existe en el criteria.

### B3.3.CHECK — Checkpoint Ola 3 (fin de Fase 3 / rollout completo)
- **Depende de:** B3.3.1 … B3.3.9, B3.3.5b
- **Toca:** — (solo verificación)
- **Qué hacer:** `mvn clean package` verde + flujo: crear reporte → admin lo pone en revisión → conversación admin↔provider → admin resuelve → verificar que aparece en `/admin-actions?report={id}`. Además correr el checklist de defensa completo de `00 §13` contra todo lo migrado en las 4 olas.
- **Done-test:**
  ```bash
  mvn clean package -q && echo BUILD_OK
  cd webapp && mvn jetty:run &
  sleep 8
  curl -s -o /dev/null -w '%{http_code}\n' -H 'Authorization: Bearer <ADMIN_ACCESS>' http://localhost:8080/api/reports
  # → 200
  # correr en secuencia: B3.3.1 (crear) → B3.3.5b (start-review, PATCH /products/{id}) → B3.3.6 (conversation x2) → B3.3.5 (resolve, PATCH /reports/{id}) → B3.3.9 (?report=)
  ```
- **Si falla:** cualquier paso de la cadena que no encadene con el anterior (ej. el `reportId` devuelto por B3.3.1 no aparece en el timeline de B3.3.9) indica que `findReportTimeline` no está recibiendo el `reportId` real — revisar el `Location` header parseado en el script de la cadena.

---

## Cobertura contra el inventario (`_ANEXO-endpoints-inventory.md`)

Los 4 gaps genuinos que el anexo marca **sin fila** en `01 §5` quedan resueltos en esta pieza:
1. `GET /admin/products` (filtros de moderación) → cubierto en **B3.1.1** (rama `status=`/`titleQuery=`/`providerQuery=`, ADMIN-only).
2. `GET /my-listings/reports` (awaiting provider response) → cubierto en **B3.3.3** (`?awaitingProviderResponse=true`).
3. Filtro `size.<category>` del catálogo → cubierto en **B3.1.1** (mencionado explícitamente junto a `minPrice.`/`maxPrice.` dinámicos).
4. `GET /` landing con `findFeatured()` → cubierto en **B3.3.7** (`?featured=true`, distinto de "activas").

Las 3 filas "implícitas pero no escritas" del anexo también quedan explícitas: `GET /profile`→`GET /users/{id}` en **B3.0.1**; `GET /admin/reports/by-product/{id}` vs `GET /my-listings/products/{id}/reports` como la misma URN con payload por rol en **B3.3.3**; `GET /my-listings/reports/{id}`→`GET /reports/{id}` en **B3.3.4**.

---

# Parte III — SPA: andamiaje (Fases S-A a S-E)

> Fuente: `02-react-spa.md` Fases A–E (líneas 22–250) · `00-decisiones-y-convenciones.md` §8 (routing) · `03-frontend-design-system.md` §1 (colors.css) y §5.2.10 (theme pre-paint) · `04-frontend-transfer-spec.md` §1/§2/V2 §9 (ErrorPage, auth).
>
> Alcance de esta pieza: **solo el andamiaje** (build integrado en el WAR, scaffold Vite, cliente HTTP central, auth mecánica, routing + deep-linking). Las pantallas reales (catálogo, detalle, dashboard, admin…) son la **Pieza 4** (`04-frontend-transfer-spec.md`, Fase F de `02`) y consumen lo que acá se construye.
>
> Dependencias externas (fuera de esta pieza): **`B0.CHECK`** = checkpoint Fase 0 del backend (`01 §2.7` — Jersey activo bajo `/api/*`, recurso PoC `/api/ping` responde). **`B3.0.CHECK`** = checkpoint del rollout Ola 0 del backend (`01 §5 Ola 0` — auth JWT + `/api/users` + tokens reales, no un stub).

---

### S-A.1 — Crear el módulo Maven `frontend` (vacío) y registrarlo en el pom padre

- **Depende de:** `B0.CHECK` (Jersey activo en `/api/*` — el resto de esta pieza asume que hay un backend real para probar el proxy más adelante; este paso puntual no lo usa todavía, pero abre la pieza).
- **Toca:**
  - `pom.xml` (editar) — raíz del repo
  - `frontend/pom.xml` (crear)
- **Qué hacer:**
  1. En `pom.xml` (padre), agregar dentro de `<properties>`:
     ```xml
     <frontend-maven-plugin.version>1.15.0</frontend-maven-plugin.version>
     <frontend.node.version>v20.11.0</frontend.node.version>
     ```
  2. En `<modules>`, agregar `<module>frontend</module>` **antes** de `<module>webapp</module>` (`02 Fase A.1` — el orden real del reactor lo termina forzando la dependencia que `webapp` declara sobre `frontend` en `S-A.3`, pero se lista antes por legibilidad).
  3. Crear `frontend/pom.xml` con `packaging` `jar`, `parent` apuntando al pom raíz, sin plugins todavía (se agregan en `S-A.2`). El pom raíz real (`pom.xml:3-5`) declara `groupId=ar.edu.itba.paw`, `artifactId=paw-webapp2026a`, `version=1.0-SNAPSHOT` — usar esos valores exactos, no inventar un artifactId:
     ```xml
     <project>
       <parent><groupId>ar.edu.itba.paw</groupId><artifactId>paw-webapp2026a</artifactId><version>1.0-SNAPSHOT</version></parent>
       <artifactId>frontend</artifactId>
       <packaging>jar</packaging>
     </project>
     ```
- **Done-test:**
  ```bash
  grep -c "<module>frontend</module>" pom.xml
  # → 1
  mvn -q -pl frontend validate
  # → BUILD SUCCESS (el módulo existe y resuelve el parent)
  ```
- **Si falla:** si `mvn validate` no encuentra el módulo, revisar que `frontend/pom.xml` tenga el `artifactId` del padre exacto (copiar de `pom.xml` línea del `<artifactId>` raíz, no adivinar).

---

### S-A.2 — `frontend-maven-plugin`: instala Node/npm y corre el build en la fase `prepare-package`

- **Depende de:** S-A.1
- **Toca:**
  - `frontend/pom.xml` (editar)
  - `frontend/package.json` (crear — placeholder, sin dependencias todavía)
- **Qué hacer:**
  1. Agregar a `frontend/pom.xml` el plugin exacto de `02 §A.2`:
     ```xml
     <build><plugins>
       <plugin>
         <groupId>com.github.eirslett</groupId><artifactId>frontend-maven-plugin</artifactId>
         <version>${frontend-maven-plugin.version}</version>
         <configuration><installDirectory>target</installDirectory></configuration>
         <executions>
           <execution><id>install-node-and-npm</id><goals><goal>install-node-and-npm</goal></goals>
             <configuration><nodeVersion>${frontend.node.version}</nodeVersion></configuration></execution>
           <execution><id>npm-install</id><goals><goal>npm</goal></goals>
             <configuration><arguments>ci</arguments></configuration></execution>
           <execution><id>npm-build</id><goals><goal>npm</goal></goals><phase>prepare-package</phase>
             <configuration><arguments>run build</arguments></configuration></execution>
         </executions>
       </plugin>
     </plugins></build>
     ```
  2. Crear un `frontend/package.json` **placeholder** (se reemplaza por el scaffold real de Vite en `S-B.1`) con un script `build` que solo prueba la tubería Maven→npm sin depender de ningún paquete externo (evita que `npm ci` falle por falta de `package-lock.json`: agregar también un `package-lock.json` vacío válido, o correr `npm install --package-lock-only` una vez localmente antes de commitear):
     ```json
     { "name": "frontend", "version": "0.0.0", "private": true,
       "scripts": { "build": "mkdir -p dist/assets && echo '<!doctype html><html><body>placeholder</body></html>' > dist/index.html && echo 'console.log(1)' > dist/assets/app.placeholder.js" } }
     ```
- **Done-test:**
  ```bash
  cd frontend && mvn clean package
  target/node/node --version
  # → v20.11.0 (ejecuta el binario instalado; no alcanza con `ls` para confirmar que corre)
  ls dist/index.html dist/assets/app.placeholder.js
  # → ambos existen (confirma que Maven corrió npm ci + npm run build)
  ```
- **Si falla:** si `npm ci` rechaza por falta de lockfile, correr `npm install --package-lock-only` dentro de `frontend/` una vez y commitear el `package-lock.json` resultante — `npm ci` requiere el lockfile presente, a diferencia de `npm install`.

---

### S-A.3 — `webapp` empaqueta el `dist/` del SPA en el WAR

- **Depende de:** S-A.2
- **Toca:** `webapp/pom.xml` (editar)
- **Qué hacer:** en `webapp/pom.xml`, agregar (`02 §A.3`):
  1. Una dependencia sobre `frontend` con `<scope>provided</scope>` y `<type>pom</type>` — **solo** fuerza el orden del reactor (frontend construye antes que webapp); no aporta classpath:
     ```xml
     <dependency>
       <groupId>ar.edu.itba.paw</groupId><artifactId>frontend</artifactId>
       <scope>provided</scope><type>pom</type>
     </dependency>
     ```
  2. `maven-war-plugin` con `<webResources>` apuntando a `../frontend/dist`:
     ```xml
     <plugin><artifactId>maven-war-plugin</artifactId>
       <configuration><webResources><resource>
         <directory>../frontend/dist</directory>
       </resource></webResources></configuration>
     </plugin>
     ```
- **Done-test:**
  ```bash
  mvn clean package
  unzip -l webapp/target/*.war | grep -E 'index.html|assets/app.placeholder.js'
  # → ambas rutas listadas dentro del WAR
  ```
- **Si falla:** si el WAR no trae el `dist/`, confirmar que `mvn clean package` corrió desde la **raíz** (no `-pl webapp` solo, que saltearía el build de `frontend`) y que el path relativo `../frontend/dist` es correcto desde `webapp/pom.xml`.

---

### S-A.CHECK — ✅ Checkpoint A

- **Depende de:** S-A.1, S-A.2, S-A.3
- **Toca:** (ninguno — solo verificación)
- **Qué hacer:** correr la verificación literal de `02 §A.4`. En este punto el `dist/` es el placeholder de `S-A.2`; el checkpoint solo certifica que la **tubería Maven** está bien armada — `S-B.CHECK` certifica el build real de Vite.
- **Done-test:**
  ```bash
  mvn clean package
  unzip -l webapp/target/*.war | grep -E 'index.html|assets/'
  # → el SPA (aunque sea el placeholder) está DENTRO del WAR
  ```
- **Si falla:** no avanzar a Fase B — revisar el orden del reactor (`mvn -pl webapp -am package` debe mostrar a `frontend` construyendo primero en el log).

---

### S-B.1 — Scaffold Vite (`react-ts`) + dependencias npm exactas

- **Depende de:** S-A.CHECK
- **Toca:**
  - `frontend/package.json` (editar — reemplaza el placeholder de `S-A.2` con el real de Vite + las deps de `02 §B.1`)
  - `frontend/index.html`, `frontend/vite.config.ts`, `frontend/tsconfig.json`, `frontend/src/main.tsx`, `frontend/src/App.tsx` (crear — generados por el scaffold de Vite)
- **Qué hacer:** dentro de `frontend/`, correr:
  ```bash
  npm create vite@latest . -- --template react-ts
  npm i @tanstack/react-query axios react-router-dom react-i18next i18next
  npm i -D vitest @testing-library/react @testing-library/jest-dom msw jsdom
  ```
  (`02 §B.1` — versiones sin fijar a mano, usar las que resuelva npm al momento de instalar; aceptar sobrescribir los archivos placeholder de `S-A.2` cuando el scaffolder lo pregunte).
- **Done-test:**
  ```bash
  cd frontend && npm run build
  ls dist/index.html dist/assets/*.js
  # → build real de Vite (nombre de archivo con hash de contenido, ej. index-4f9a2b1c.js), ya NO el placeholder
  ```
- **Si falla:** si `npm create vite@latest .` rechaza por directorio no vacío, borrar `dist/`, `package-lock.json` y `package.json` del placeholder de `S-A.2` antes de re-ejecutar (conservar `frontend/pom.xml`, no es tocado por el scaffolder).

---

### S-B.2 — `vite.config.ts`: `base` = context-path del WAR + proxy de dev

- **Depende de:** S-B.1
- **Toca:** `frontend/vite.config.ts` (editar)
- **Qué hacer:** escribir el skeleton con `base` **condicional** (`D-27` de `04 §2` — el `base` de prod debe coincidir con el context-path real del WAR desplegado (Pampero: `/paw-2026a-10/`), pero Jetty local en modo `npm run dev` sirve la SPA en la raíz `/`; usar el mismo valor fijo en ambos casos rompe uno de los dos):
  ```js
  export default defineConfig(({ command }) => ({
    base: command === 'serve' ? '/' : '/paw-2026a-10/',
    build: { outDir: 'dist' },
    server: { proxy: { '/api': 'http://localhost:8080' } },
  }));
  ```
  (`command === 'serve'` es `npm run dev`; `command === 'build'` es `npm run build` — Vite expone este flag al `defineConfig` callback).
- **Done-test:**
  ```bash
  grep -q "command === 'serve' ? '/' : '/paw-2026a-10/'" frontend/vite.config.ts && echo OK
  grep -q "'/api': 'http://localhost:8080'" frontend/vite.config.ts && echo OK
  ```
  Verificación manual (con el backend corriendo — `cd webapp && mvn jetty:run` en otra terminal):
  1. `cd frontend && npm run dev` (deja el server de Vite corriendo en background).
  2. `curl -s http://localhost:5173/api/ping` → `{"status":"ok"}` (el proxy de Vite reenvía la request a `:8080`; nada en el código dispara todavía esta llamada desde el browser, así que confirmarla por `curl` en vez de mirar la pestaña Network).
- **Si falla:** un `curl` que no responde o da error de conexión en `/api/ping` indica que el backend no está corriendo en `:8080` o que el proxy de Vite no matchea el path — confirmar `server.proxy` literal.

---

### S-B.3 — Estructura de carpetas de `frontend/src/`

- **Depende de:** S-B.1
- **Toca:**
  - `frontend/src/api/.gitkeep`, `frontend/src/auth/.gitkeep`, `frontend/src/i18n/.gitkeep`, `frontend/src/routes/.gitkeep`, `frontend/src/components/.gitkeep`, `frontend/src/test/.gitkeep` (crear)
- **Qué hacer:** crear los 6 subdirectorios exactos de `02 §B.3` (`api`, `auth`, `i18n`, `routes`, `components`, `test`), cada uno con un `.gitkeep` para que git los trackee vacíos hasta que se llenen en los pasos siguientes.
- **Done-test:**
  ```bash
  ls frontend/src | sort
  # → api auth App.tsx components i18n main.tsx routes test (+ el resto default de Vite)
  ```
- **Si falla:** — (paso sin lógica, solo creación de directorios; si `ls` no muestra alguno, crearlo a mano).

---

### S-B.4 — Portar `colors.css` + cargar Manrope

- **Depende de:** S-B.1
- **Toca:**
  - `frontend/src/styles/colors.css` (crear — copia exacta)
  - `frontend/src/main.tsx` (editar — importar el CSS)
  - `frontend/index.html` (editar — `<link>` de Google Fonts)
- **Qué hacer:**
  1. Copiar `webapp/src/main/webapp/css/colors.css` **byte a byte, sin modificar** a `frontend/src/styles/colors.css` (`03 §1` — el archivo no depende de JSP ni JSTL, se porta tal cual).
  2. En `frontend/src/main.tsx`, importar `./styles/colors.css` **antes** de cualquier otro CSS de componente (para que la cascada de tokens gane).
  3. En `frontend/index.html`, dentro de `<head>`, agregar el link de Google Fonts para Manrope (`03 §2.1` deja esto abierto; la decisión que lo cierra es **`D-26`** de `04 §2`: la SPA carga la fuente de verdad en vez de perpetuar el fallback silencioso actual):
     ```html
     <link rel="preconnect" href="https://fonts.googleapis.com">
     <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;450;600;650;700;750;800&display=swap" rel="stylesheet">
     ```
- **Done-test:**
  ```bash
  diff webapp/src/main/webapp/css/colors.css frontend/src/styles/colors.css
  # → sin diferencias (exit code 0)
  grep -c "fonts.googleapis.com/css2?family=Manrope" frontend/index.html
  # → 1
  ```
- **Si falla:** si `diff` reporta diferencias, volver a copiar el archivo (no editarlo a mano) — cualquier divergencia rompe la paridad con el dark mode documentada en `03 §1`.

---

### S-B.CHECK — ✅ Checkpoint B

- **Depende de:** S-B.1, S-B.2, S-B.3, S-B.4
- **Toca:** (ninguno — solo verificación)
- **Qué hacer:** repetir `02 §B.4` con el scaffold real ya en su lugar.
- **Done-test:**
  ```bash
  cd frontend && npm run dev &
  sleep 3
  curl -sf http://localhost:5173 | grep -q 'id="root"' && echo "shell OK"
  kill %1
  npm run build
  ls dist/assets/*.js   # → nombre con hash real de contenido (ej. main-a1b2c3d4.js), no "app.placeholder.js"
  ```
- **Si falla:** si `dist/assets/` sigue mostrando `app.placeholder.js`, `S-B.1` no reemplazó correctamente el placeholder — re-ejecutar el scaffold.

---

### S-C.1 — `api/client.ts`: instancia de axios + interceptores request/response

- **Depende de:** S-B.CHECK
- **Toca:**
  - `frontend/src/api/client.ts` (crear)
  - `frontend/src/auth/tokenStore.ts` (crear — versión mínima, `S-D.1` la completa)
- **Qué hacer:**
  1. `tokenStore.ts` (mínimo para que `client.ts` compile): `getAccess()`/`setAccess(v)`/`getRefresh()`/`setRefresh(v)`/`clear()` sobre `localStorage`, keys `rts-access-token`/`rts-refresh-token`.
  2. `client.ts` con el skeleton exacto de `02 §C.1`: `axios.create({ baseURL: '/api' })`; interceptor de **request** inyecta `Authorization: Bearer <access>` si hay token y `Accept-Language: i18n.language` (`00 §11 R41` — el backend localiza errores por este header); interceptor de **response** hace refresh-by-retry en `401` con flag `_retried` en la config del request para evitar loop (`00 §6 R27/R28`), y **no** refresca en `403` (propaga el error tal cual). La función `refreshTokens()` que invoca es un placeholder (`throw new Error('not implemented')`) hasta `S-D.2`.
- **Done-test:**
  ```bash
  cd frontend && npx tsc --noEmit
  # → sin errores de tipo en api/client.ts ni auth/tokenStore.ts
  ```
- **Si falla:** errores de tipo en el interceptor de response suelen venir de no tipar `error.config` como `AxiosRequestConfig & { _retried?: boolean }` — agregar esa extensión de tipo.

---

### S-C.2 — `api/links.ts`: parser del header `Link` (RFC 8288) + test unitario

- **Depende de:** S-C.1
- **Toca:**
  - `frontend/src/api/links.ts` (crear)
  - `frontend/src/api/links.test.ts` (crear)
- **Qué hacer:** implementar `parseLinkHeader(h: string | undefined): Record<string, string>` (`02 §C.2`) que separa por coma, extrae `<url>` y `rel="x"` de cada segmento y devuelve `{ first, prev, next, last }` (solo las rels presentes). Un header `undefined` o vacío devuelve `{}`.
  Test unitario cubriendo el ejemplo literal de `00 §4 R17`:
  ```
  Link: </api/products?page=1>; rel="first", </api/products?page=3>; rel="next",
        </api/products?page=1>; rel="prev", </api/products?page=9>; rel="last"
  ```
  → `{ first: '/api/products?page=1', next: '/api/products?page=3', prev: '/api/products?page=1', last: '/api/products?page=9' }`, más un caso `undefined` → `{}`.
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/api/links.test.ts
  # → 2 tests verdes (caso con 4 rels + caso undefined/vacío)
  ```
- **Si falla:** revisar el regex de extracción de `rel="..."` — debe tolerar espacios variables entre `;` y `rel=`.

---

### S-C.3 — `QueryClient` + `QueryClientProvider` montado en la raíz

- **Depende de:** S-C.1
- **Toca:**
  - `frontend/src/api/queryClient.ts` (crear)
  - `frontend/src/main.tsx` (editar — envuelve `<App />` en `<QueryClientProvider>`)
- **Qué hacer:** instanciar `new QueryClient()` (retry por defecto de TanStack está bien para esta pieza; no se afina acá) y envolver el árbol de React. Documentar en un comentario el contrato de mutation que **todo** hook de `api/queries/<recurso>.ts` de la Pieza 4 debe seguir (`02 §C.3`, `04 §1.2`): `onSuccess` — si la respuesta es `200`+entidad, `qc.setQueryData(key, res.data)`; si es `204`, `qc.invalidateQueries({queryKey: key})`. Los hooks concretos por recurso (`useProduct`, `usePatchProduct`, etc.) se crean en la Pieza 4 junto con cada pantalla — acá solo el `QueryClient` compartido.
- **Done-test:**
  ```bash
  cd frontend && npm run build
  # → build verde, sin warning "No QueryClient set, use QueryClientProvider to set one"
  ```
- **Si falla:** el warning de "No QueryClient set" indica que `<QueryClientProvider>` no envuelve el punto donde se monta `<App />` — confirmar en `main.tsx`.

---

### S-C.4 — Componente de prueba + test de refresh-by-retry (MSW)

- **Depende de:** S-C.1, S-C.2, S-C.3
- **Toca:**
  - `frontend/src/test/setup.ts` (crear — arranca el server de MSW para Vitest)
  - `frontend/src/api/client.test.ts` (crear)
  - `frontend/vitest.config.ts` o `vite.config.ts` (editar — agregar bloque `test: { setupFiles: ['./src/test/setup.ts'], environment: 'jsdom' }`)
- **Qué hacer:** con MSW (`msw/node`), mockear `GET /api/products` para que la **primera** llamada responda `401` y la **segunda** `200` con un array fijo, y mockear `POST /api/auth` (refresh) para que responda `200` con headers `x-access-token`/`x-refresh-token` nuevos. Montar un componente mínimo `ProductsProbe` que use `useQuery(['products'], () => client.get('/products').then(r => r.data))` con React Testing Library, y verificar: (a) el primer render dispara `GET /products` → `401`; (b) el interceptor llama `POST /auth` (refresh) automáticamente; (c) reintenta `GET /products` → `200` y el componente termina renderizando el array mockeado; (d) el conteo de llamadas a `/auth` es exactamente 1 (no bucle).
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/api/client.test.ts src/api/links.test.ts
  # → todos verdes; el test de refresh confirma 2 llamadas a /products (401 luego 200) y exactamente 1 a /auth
  ```
- **Si falla:** un loop infinito o un segundo llamado a `/auth` indica que el flag `_retried` de `S-C.1` no se está seteando antes de reintentar, o que el handler MSW no es stateful (debe contar invocaciones, no responder siempre `401`).

---

### S-C.CHECK — ✅ Checkpoint C

- **Depende de:** S-C.1, S-C.2, S-C.3, S-C.4
- **Toca:** (ninguno — solo verificación)
- **Qué hacer:** correr la suite completa de la fase.
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/api && npm run build
  # → todos los tests de src/api/ verdes; build verde
  ```
- **Si falla:** no avanzar a Fase D — cualquier fallo acá se propaga a `S-D` (auth reusa `client.ts`).

---

### S-D.1 — `tokenStore.ts` completo + `login()`

- **Depende de:** S-C.CHECK, `B3.0.CHECK` (auth real migrado en el backend — `01 §5 Ola 0`).
- **Toca:**
  - `frontend/src/auth/tokenStore.ts` (editar — completa `S-C.1`: soporte `localStorage` vs `sessionStorage` según `rememberMe`)
  - `frontend/src/auth/authApi.ts` (crear)
  - `frontend/src/auth/authApi.test.ts` (crear)
- **Qué hacer:** implementar `login(email, password, rememberMe)` con el skeleton exacto de `02 §D.1`:
  ```ts
  async function login(email: string, password: string) {
    const res = await axios.post('/api/auth', null, {
      headers: { Authorization: 'Basic ' + btoa(`${email}:${password}`) },
    });
    tokenStore.setAccess(res.headers['x-access-token']);
    tokenStore.setRefresh(res.headers['x-refresh-token']);
  }
  ```
  `btoa` (base64) es obligatorio (`00 §6 R24` — nunca mandar `email:password` crudo). Los tokens se leen de los **headers de respuesta** (`x-access-token`/`x-refresh-token`), nunca del body (`00 §6 R25`). `rememberMe=true` persiste en `localStorage`; `false` en `sessionStorage` (decisión puramente client-side, no hay campo de servidor equivalente — `04 V2 §1`).
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/auth/authApi.test.ts
  # → MSW: POST /api/auth con Basic responde con headers x-access-token/x-refresh-token → login() los persiste; con rememberMe=false, en sessionStorage
  ```
- **Si falla:** si los tokens quedan `undefined`, confirmar que el handler MSW del test setea los headers con **minúsculas** (`x-access-token`) — axios normaliza los nombres de header a minúsculas al leerlos.

---

### S-D.2 — `refreshTokens()` real (reemplaza el placeholder de `S-C.1`)

- **Depende de:** S-D.1
- **Toca:**
  - `frontend/src/auth/authApi.ts` (editar — agrega `refreshTokens()`)
  - `frontend/src/api/client.ts` (editar — importa el `refreshTokens` real)
- **Qué hacer:** `refreshTokens()` manda el refresh token vigente (`tokenStore.getRefresh()`) al endpoint de refresh definido en `01 §3.5`, y ante una respuesta `200` **rota los dos tokens** (single-use, `00 §6 R27`): persiste el nuevo access **y** el nuevo refresh, descartando los viejos. Reemplazar el placeholder `throw new Error('not implemented')` de `client.ts` por esta función real.
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/api/client.test.ts
  # → el test de refresh-by-retry de S-C.4 sigue verde, ahora contra refreshTokens() real (no el placeholder)
  ```
- **Si falla:** si el segundo test de refresh consecutivo reusa el refresh token viejo y falla, revisar que `refreshTokens()` sobreescriba `tokenStore` con **ambos** tokens nuevos antes de devolver el control al interceptor.

---

### S-D.3 — `AuthContext` + `ProtectedRoute`

- **Depende de:** S-D.1
- **Toca:**
  - `frontend/src/auth/AuthContext.tsx` (crear)
  - `frontend/src/auth/ProtectedRoute.tsx` (crear)
  - `frontend/src/auth/ProtectedRoute.test.tsx` (crear)
- **Qué hacer:** `AuthContext` expone `{ isAuthenticated, login, logout }` derivado de `tokenStore` (presencia de access token = autenticado; `logout` = `tokenStore.clear()`). `ProtectedRoute` con el skeleton de `02 §D.2`:
  ```tsx
  <Route element={<ProtectedRoute role="ADMIN" />}> <Route path="/admin/*" .../> </Route>
  ```
  gatea por presencia de token y, si se pasa `role`, por el rol decodificado del **payload** del JWT de acceso (decodificación local, sin verificar firma — la verificación real es del backend). Comportamiento exacto, sin ambigüedad entre los dos casos (`04 §2` R6/S-D.3 hardening): **sin token** → `<Navigate to={`/login?next=${location.pathname}`} />` (redirige, preservando adónde iba); **con token pero rol insuficiente** → renderiza un fallback **403 client-side, sin redirect** (un placeholder mínimo acá; `S-E.4` lo reemplaza por el `ErrorPage` compartido una vez que existe). **No reemplaza** el `@PreAuthorize` del backend (`04 §1.6`): es solo UX — evita el parpadeo de una pantalla que de todos modos el backend va a rechazar con `403`.
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/auth/ProtectedRoute.test.tsx
  # → sin token: redirige a /login?next=<ruta-actual>; con token pero rol insuficiente: renderiza el fallback 403 SIN redirigir (permanece en la misma URL, no navega a /login ni a otra ruta); con token+rol correcto: renderiza los children
  ```
- **Si falla:** si el rol no se lee bien, confirmar el nombre exacto del claim de rol dentro del payload del JWT (definido en `01 §3.2 JwtTokenService`) — no asumir un nombre de claim distinto al que emite el backend.

---

### S-D.4 — Páginas mínimas `/login` y `/register` (mecánica de auth, sin diseño final)

- **Depende de:** S-D.3
- **Toca:**
  - `frontend/src/routes/LoginPage.tsx` (crear)
  - `frontend/src/routes/RegisterPage.tsx` (crear)
  - `frontend/src/routes/App.tsx` (editar — router + rutas `/login`, `/register` + `<AuthProvider>` envolviendo el árbol)
- **Qué hacer:** un form mínimo (inputs `email`/`password` sin estilos del design system todavía — la Pieza 4, `04 V2 §1/§2`, construye el contenido final) que llama `login()` de `S-D.1` y navega a `next` (query param, default `/`) al resolver con éxito. `RegisterPage` puede ser un stub con un único input `email` y un botón que llama `POST /api/users` (sin todavía el manejo completo de conflictos de identidad — eso es Pieza 4). El objetivo de este paso es que el **mecanismo** de auth funcione de punta a punta contra un backend real.
- **Done-test:** manual (requiere el backend real corriendo, no hay stub de integración automatizado en esta pieza):
  1. En una terminal: `cd webapp && mvn jetty:run` (backend con Ola 0 migrada).
  2. En otra: `cd frontend && npm run dev`.
  3. Abrir `http://localhost:5173/login`, loguearse con un usuario real de la base → en DevTools → Application → Local/Session Storage aparecen `rts-access-token`/`rts-refresh-token`.
  4. Navegar a una ruta envuelta en `<ProtectedRoute>` (agregar una ruta de prueba `/protected-probe` si no hay ninguna real todavía) → renderiza sin redirigir.
  5. Borrar `rts-access-token` del storage y refrescar la ruta protegida → redirige a `/login`.
- **Si falla:** un login que no persiste tokens indica que el backend no está devolviendo los headers `X-Access-Token`/`X-Refresh-Token` (revisar `B3.0.CHECK` — confirmar que Fase 1 del backend esté realmente activa, no solo Fase 0).

---

### S-D.5 — Flujo token-temporal client-side (reset / verify / reactivate)

- **Depende de:** S-D.1, S-D.2
- **Toca:**
  - `frontend/src/auth/tempTokenAuth.ts` (crear)
  - `frontend/src/auth/tempTokenAuth.test.ts` (crear)
- **Qué hacer:** implementar `redeemTempToken(email: string, token: string)` que hace `POST /api/auth` con `Authorization: Basic base64(email:token)` — el mismo mecanismo que `login()` de `S-D.1`, pero el "token" ocupa el lugar del password (`00 §7`, `04 §2 D-04`). Devuelve `{ accessToken, refreshToken }` en éxito (`200`); en `410 Gone` (token consumido/expirado, `01 §4.3`) lanza un error tipado (`TempTokenExpiredError`) para que el caller renderice el estado `TokenInvalidState` (`04 V2 §3`) en vez de un error genérico. Este único mecanismo cubre los 3 casos de `00 §7.6/§7.7`: reset de password, verify de cuenta y reactivación de cuenta self-deactivated — la Pieza 4 lo consume desde las 3 pantallas correspondientes (`04 V2 §3/§4/§5`), no se duplica.
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/auth/tempTokenAuth.test.ts
  # → caso 200: redeemTempToken devuelve {accessToken, refreshToken}; caso 410: lanza TempTokenExpiredError (no un Error genérico)
  ```
- **Si falla:** si el caller no puede distinguir el `410` de otro error, confirmar que `TempTokenExpiredError` sea una subclase de `Error` con un campo discriminador (`name === 'TempTokenExpiredError'` o similar), no solo un mensaje de texto.

---

### S-D.CHECK — ✅ Checkpoint D

- **Depende de:** S-D.1, S-D.2, S-D.3, S-D.4, S-D.5
- **Toca:** (ninguno — solo verificación)
- **Qué hacer:** correr la suite automatizada + repetir la verificación manual de `02 §D.4`.
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/auth
  # → todos verdes
  ```
  manual (con backend Ola 0 corriendo):
  1. Login real → tokens guardados; navegar a una ruta protegida funciona.
  2. `logout()` (desde `AuthContext`) limpia el storage y redirige a `/login`.
  3. Deep-link de reset (`/reset-password?token=xxx&email=...` — aunque la pantalla final es Pieza 4, probar `redeemTempToken` desde la consola del browser o un botón de prueba temporal) obtiene access+refresh temporales (verificar en Network que la llamada usa `Authorization: Basic`, no `Bearer`).
  4. Un usuario sin rol `ADMIN` no ve una ruta envuelta en `<ProtectedRoute role="ADMIN">`, y si fuerza la URL, la llamada a la API subyacente responde `403` (verificar en Network — la protección real es del backend, no del cliente).
- **Si falla:** revisar que `B3.0.CHECK` esté realmente verde (JWT emitiendo por headers, no por body) antes de sospechar del código de esta pieza.

---

### S-E.1 — `web.xml` final: assets estáticos + catch-all del SPA

- **Depende de:** S-D.CHECK
- **Toca:**
  - `webapp/src/main/webapp/WEB-INF/web.xml` (editar — **agregar** después del `filter-mapping` de Jersey que ya existe de `01 §2.4`; no tocar ese bloque)
  - `webapp/pom.xml` (editar — agregar `contextPath` al `jetty-maven-plugin` ya declarado)
- **Qué hacer:**
  1. En `web.xml`, agregar exactamente el skeleton de `02 §E.1` / `00 §8` **después** del filtro Jersey existente:
     ```xml
     <!-- 2. assets hasheados del SPA → default servlet -->
     <servlet-mapping><servlet-name>default</servlet-name><url-pattern>/assets/*</url-pattern></servlet-mapping>
     <!-- 3. catch-all → index.html del SPA (deep-links client-side) -->
     <servlet><servlet-name>spa</servlet-name><jsp-file>/index.html</jsp-file></servlet>
     <servlet-mapping><servlet-name>spa</servlet-name><url-pattern>/*</url-pattern></servlet-mapping>
     ```
     El pattern más específico gana: `/api/*` → Jersey (ya existente), `/assets/*` → estáticos, **el resto** → `index.html`, que React Router resuelve client-side. **Prohibido** el atajo "mapear todo 404 a index.html" con `forwardOn404` (`00 §8 R33` — rompería los `404` JSON de la API).
  2. En `webapp/pom.xml`, el `jetty-maven-plugin` ya está declarado (hereda versión y `configuration` — `jvmArgs`/`scanInternalSeconds`/`httpConnector` — del `pluginManagement` del pom padre, `pom.xml:344-357`) sin `contextPath`, así que Jetty local sirve en `/`. `D-27` de `04 §2` fija que a partir de **este paso** el WAR integrado se sirva localmente bajo el mismo context-path que Pampero (`/paw-2026a-10`), para que el `base` condicional de `vite.config.ts` (`S-B.2`) tenga sentido al probar el WAR ya construido. Agregar `<configuration><webApp>...` al plugin existente (es aditivo — no pisa la config heredada del padre, solo agrega el nodo `webApp`):
     ```xml
     <plugin>
       <groupId>org.eclipse.jetty</groupId>
       <artifactId>jetty-maven-plugin</artifactId>
       <configuration>
         <webApp>
           <contextPath>/paw-2026a-10</contextPath>
         </webApp>
       </configuration>
     </plugin>
     ```
- **Done-test:**
  ```bash
  grep -A2 'jersey</filter-name>' webapp/src/main/webapp/WEB-INF/web.xml | grep -q '/api/\*' && echo "Jersey OK"
  grep -c 'url-pattern>/assets/\*<' webapp/src/main/webapp/WEB-INF/web.xml   # → 1
  grep -c 'servlet-name>spa<' webapp/src/main/webapp/WEB-INF/web.xml         # → 2 (declaración + mapping)
  grep -q '<contextPath>/paw-2026a-10</contextPath>' webapp/pom.xml && echo "contextPath OK"
  ```
- **Si falla:** si sigue habiendo un `servlet-mapping` del viejo `DispatcherServlet` a `/`, eliminarlo (debió sacarse en `01 §2.4` — competiría con el `/*` de `spa`). Si `mvn jetty:run` no levanta bajo el nuevo context-path, confirmar que el `<configuration>` agregado quedó dentro del **mismo** bloque `<plugin>` que ya existía (dos bloques `<plugin>` para el mismo `artifactId>` en el mismo `pom.xml` no se fusionan).

---

### S-E.2 — `index.html`: script de theme pre-paint inline

- **Depende de:** S-B.4
- **Toca:** `frontend/index.html` (editar)
- **Qué hacer:** agregar en `<head>`, **antes de cualquier `<link rel="stylesheet">`**, un `<script>` inline **sin `defer`** que lee `localStorage.getItem('rts-theme')` (o `matchMedia('(prefers-color-scheme: dark)').matches` si no hay preferencia guardada) y setea `document.documentElement.setAttribute('data-theme', ...)` **antes del primer paint** (`03 §5.2.10` — evita el flash de tema incorrecto). Key exacta `rts-theme` — no renombrar, para no perder la preferencia de usuarios existentes del deploy JSP.
- **Done-test:**
  ```bash
  grep -n "rts-theme" frontend/index.html
  # → aparece en un <script> ubicado antes del primer <link rel="stylesheet">
  cd frontend && npm run build && grep -q "rts-theme" dist/index.html && echo OK
  ```
  Verificación manual: en DevTools, `localStorage.setItem('rts-theme','dark')` → refrescar `http://localhost:5173` → `<html data-theme="dark">` desde el primer frame, sin parpadeo claro→oscuro.
- **Si falla:** un flash de tema visible indica que el script quedó como `<script defer>`, o después del CSS — debe ser el primer elemento ejecutable del `<head>`.

---

### S-E.3 — `document.title` por ruta

- **Depende de:** S-D.4
- **Toca:**
  - `frontend/src/routes/useDocumentTitle.ts` (crear)
  - `frontend/src/routes/useDocumentTitle.test.ts` (crear)
  - `frontend/src/routes/LoginPage.tsx`, `frontend/src/routes/RegisterPage.tsx` (editar — usan el hook)
- **Qué hacer:** hook `useDocumentTitle(titleKey: string)` que en un `useEffect` setea `document.title` a partir de la clave i18n de la ruta (`00 §8`, `02 §E.2` — "`<title>` por página cambia con la navegación"). Usarlo en `LoginPage`/`RegisterPage` como primeras dos rutas instrumentadas; el resto de las rutas de la Pieza 4 reusa el mismo hook.
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/routes/useDocumentTitle.test.ts
  # → montar un componente de prueba con el hook → document.title queda seteado al valor esperado
  ```
- **Si falla:** si el título no persiste tras un segundo render, confirmar que el `useEffect` no tenga un cleanup que lo resetee innecesariamente entre renders del mismo componente.

---

### S-E.4 — Páginas de error client-side (`ErrorPage` parametrizado)

- **Depende de:** S-D.3
- **Toca:** *(parche G-05, 2026-07-25 — acá vive la **única** creación de `ErrorPage`; `S-F0.8` lo reusa, no lo recrea)*
  - `frontend/src/components/ErrorPage.tsx` (crear — ubicación canónica `components/`, es pieza compartida del catálogo `03 §4`)
  - `frontend/src/components/ErrorPage.test.tsx` (crear)
  - `frontend/src/routes/error/RouteNotFound.tsx` (crear — wrapper fino que renderiza `<ErrorPage code={404}/>` para rutas cliente inexistentes)
  - `frontend/src/routes/App.tsx` (editar — ruta catch-all de React Router para "ruta cliente no encontrada" apunta a `<RouteNotFound/>`)
- **Qué hacer:** un único componente `ErrorPage({ code, icon?, headingKey?, descKey?, ctaKey? })` — la firma completa de `04 V2 §9`, con defaults por código para `icon`/claves i18n/CTA — reusado para los 6 estados (`400`/`403`/`404`/`409`/`413`/`500`): estructura idéntica (ícono + heading + descripción + botón "volver al inicio"), solo cambian las claves i18n y el ícono por código. Se monta en dos situaciones distintas, que **no deben confundirse**: (a) React Router no encuentra una ruta cliente definida → el catch-all del router monta `RouteNotFound` (el wrapper de `ErrorPage code={404}`; ruta de **navegación** inexistente, ej. `/esto-no-existe`); (b) una llamada de **datos** (`GET`) responde 404/403/409/413/500 → el componente que hizo el fetch renderiza `ErrorPage` directo con el código recibido. Ninguno de los dos casos es el catch-all de **servlet** de `S-E.1` (ese sirve `index.html` para que React Router decida — nunca debe llegar un 404 de servlet a esta pantalla).
- **Done-test:**
  ```bash
  cd frontend && npx vitest run src/components/ErrorPage.test.tsx
  # → ErrorPage renderiza el heading/desc correctos para cada uno de los 6 códigos (400/403/404/409/413/500)
  ```
- **Si falla:** si dos códigos distintos renderizan el mismo texto, revisar que las claves i18n pasadas por prop no tengan un valor por default compartido tapando el `code` real.

---

### S-E.CHECK — ✅ Checkpoint E (el más importante para la nota)

- **Depende de:** S-E.1, S-E.2, S-E.3, S-E.4
- **Toca:** (ninguno — solo verificación)
- **Qué hacer:** el checkpoint literal de `02 §E.3` — build completo + deploy + prueba de deep-linking real. **A partir de este checkpoint** el context-path local deja de ser `/` (`S-E.1` acaba de configurar `<contextPath>/paw-2026a-10</contextPath>` en el `jetty-maven-plugin`) — toda URL/`curl` de esta sección lleva el prefijo `/paw-2026a-10/`. Esto es distinto de los checkpoints anteriores: `B0`/`B3.0` (backend) y `S-A.CHECK`–`S-D.CHECK` (esta pieza) corrieron **sin** prefijo porque probaban contra Jetty en `/` o contra el dev server de Vite (`:5173`, que siempre sirve en `/` por el `base` condicional de `S-B.2`) — no cambiarlos retroactivamente.
- **Done-test:**
  ```bash
  mvn clean package
  # deployar el WAR resultante (o correr `mvn jetty:run` desde webapp con el WAR ya integrado y el contextPath de S-E.1)
  ```
  manual (todas las rutas de la SPA quedan bajo `http://localhost:8080/paw-2026a-10/...`):
  1. Navegar a `http://localhost:8080/paw-2026a-10/login?next=/some-protected-path`, copiar la URL completa, abrirla en otra pestaña → misma vista (mismo `next` preservado).
  2. Refrescar (F5) en `http://localhost:8080/paw-2026a-10/login?next=/x` y en cualquier otra ruta profunda ya montada (ej. `http://localhost:8080/paw-2026a-10/register?email=a@b.com`) → **NO** da 404 ni la página de error del servidor (Tomcat/Jetty) — sirve `index.html` y React Router resuelve la ruta.
  3. Back/forward del navegador respeta la URL exacta (query params y prefijo `/paw-2026a-10/` incluidos).
  4. `curl -i http://localhost:8080/paw-2026a-10/api/products/999999` (o cualquier recurso ya migrado en el backend) → responde `404` con body **JSON**, **NO** `index.html`.
- **Si falla:** si el paso 4 devuelve `index.html` en vez de JSON, el `servlet-mapping` de `/api/*` no está ganando precedencia sobre el catch-all `/*` — revisar el orden literal en `web.xml` (Jersey debe aparecer con el pattern más específico, `S-E.1`). Si el paso 2 da 404 de servidor, confirmar que el `servlet` `spa` (`jsp-file /index.html`) esté correctamente registrado y que no quede ningún `<error-page>` de MVC compitiendo (debieron eliminarse en `01 §2.4`). Si **ninguna** URL responde bajo `/paw-2026a-10/` (todo sigue en `/`), el `contextPath` de `S-E.1` no se aplicó — confirmar que `mvn jetty:run` se relanzó después del cambio en `webapp/pom.xml` (Jetty no recarga la config del plugin en caliente).

---

# Parte IV — SPA: pantallas por ola + i18n + cache + tests (S-F0…S-F3, S-G, S-H, S-I, FIN.1)

> Fuente por pantalla: `04-frontend-transfer-spec.md` (cada paso cita su sección exacta — V1-V5 + §2 decisiones D-xx). Componentes: `03-frontend-design-system.md §4` (catálogo tag→componente) y `03 §5`/`03 §6` (JS/UX + i18n). Convención de carpetas: `02 Fase B.3` (`frontend/src/{api,auth,i18n,routes,components,test}`). Todas las rutas de archivo son relativas a `frontend/src/`.
>
> **Regla de props/paths repetida:** cuando un componente ya fue creado en un paso anterior (mismo nombre exacto que en `03 §4`/`04`), los pasos siguientes lo **reusan por import**, no lo recrean — la sección "Toca" de cada paso solo lista archivos nuevos o efectivamente editados en ese paso.

---

## OLA 0 — Auth, perfil, pickup-spot onboarding, error pages, admin/users

### S-F0.0 — Componentes base de Ola 0: `AuthNavbar`, `ThemeToggle`, `LangToggle`, `TokenInvalidState`, `TextInput`, `FeedbackModal`, `ConfirmModal`, `EmptyState`, `PageHeader`, `Pagination`, `TimeWheel`

> ⚠ **G-01 (2026-07-25):** los componentes de este paso que existan en el port `rts-react` se **adaptan** desde `.design-sync/rts-react/src/components/` aplicando el delta de [`_ANEXO-reconciliacion-port.md`](_ANEXO-reconciliacion-port.md) (§2 delta estándar, §3 inventario por componente) — **no se crean de cero**. Solo los componentes del anexo §4 son creación nueva.

> Este paso adelanta la creación de **todos** los componentes canónicos que reusan 2+ pantallas de Ola 0 (y, de ahí en más, el resto del proyecto). Ninguna pantalla de Ola 0 (S-F0.1…S-F0.9) vuelve a crearlos — los importan. Cualquier paso posterior de Ola 1+ que los necesite también los importa de acá (no hay una segunda "creación" en Ola 1).

- **Depende de:** S-E.CHECK, B3.0.CHECK
- **Toca:** `components/AuthNavbar.tsx` (crear), `components/ThemeToggle.tsx` (crear), `components/LangToggle.tsx` (crear), `components/TokenInvalidState.tsx` (crear), `components/TextInput.tsx` (crear), `components/FeedbackModal.tsx` (crear), `components/ConfirmModal.tsx` (crear), `components/EmptyState.tsx` (crear), `components/PageHeader.tsx` (crear), `components/Pagination.tsx` (crear), `components/TimeWheel.tsx` (crear)
- **Qué hacer:**
  - `ThemeToggle`: replica `03 §4.10` (`theme-toggle.tag`) — switch decorativo que alterna `data-theme` en `<html>` y persiste en `localStorage['rts-theme']` (misma key exacta, `03 §5.2.10`). El script pre-paint que lee esa key **va inline en `index.html`**, no en este componente (evita el FOUC; el componente solo maneja el toggle en caliente).
  - `LangToggle`: replica `03 §4.10` (`lang-toggle.tag`) — dropdown `es|en|fr` con banderas; en vez de `?lang=` + `window.location.replace`, llama `i18n.changeLanguage(code)` (de `react-i18next`, disponible recién tras S-G.2 — hasta entonces dejar el `onChange` como no-op comentado `// TODO S-G.2`) y persiste el código elegido en `localStorage`.
  - `AuthNavbar`: replica `03 §4.10` (`auth-navbar.tag`) — logo + marca + `LangToggle` + `ThemeToggle`, sin links de navegación ni perfil.
  - `TokenInvalidState`: replica el patrón "icono + H2 + P + Button" descrito en `04 V2 §3` (nota `admin-invite-invalid`) — props `titleKey`, `descKey`, `ctaHref` (default `/login`). Se reusa en S-F0.3 y S-F0.4.
  - `TextInput`: replica `03 §4.2` (`text-input.tag`) — **componente canónico de todo input/textarea/password del proyecto** (`docs/views-and-jsp.md`), con contador de caracteres automático cuando `maxLength` está seteado (`03 §5.2.8`, sin opt-in manual). Reusado por S-F0.1/0.2/0.3/0.4/0.5/0.6/0.7/0.9 y, de ahí en más, por toda pantalla con un form de la SPA (S-F1.6 crea únicamente `Select` sobre esta base, no un segundo `TextInput`).
  - `FeedbackModal`: replica `03 §4.8` (`feedback-modal.tag`) — modal de resultado (éxito/error) parametrizado por `{icon, titleKey, descKey, ctaKey}`. Reusado en login (`forgotSentModal`/`resetSuccessModal`, `data-bs-backdrop="static"` en el segundo), landing (verificación de mail exitosa) y detalle de producto (resultado de reserva/reporte enviado).
  - `ConfirmModal`: replica `03 §4.8` (`confirm-modal.tag`) — modal de confirmación parametrizado por `variant` (`danger` para destructivas, default para el resto). Reusado en profile (borrar pickup spot, desactivar cuenta), detalle de producto (pausar/eliminar admin), my-listings (pausar/activar/eliminar) y el resto de acciones destructivas del proyecto.
  - `EmptyState`: replica `03 §4.10` (`empty-state.tag`) — bloque de icono+título+descripción+CTA para listas vacías, reusado en toda pantalla con un listado (catálogo, my-listings, favorites, history, dashboards, admin).
  - `PageHeader`: replica `03 §4.10` (`page-header.tag`) — título+subtítulo+`countText` ya formateado por el backend (pluralización `choice`/i18next). Reusado en toda pantalla paginada o con contador (my-listings, admin/*, availability).
  - `Pagination`: replica `03 §4.10` (`pagination.tag`) — se alimenta **solo** del header `Link` (`00 §4 R17`), nunca construye números de página a mano. Reusado en toda pantalla paginada del proyecto (catálogo, dashboards, admin/*, favorites, history, my-listings).
  - `TimeWheel`: replica `03 §4.2` (`time-wheel.tag`) — slot-machine de hora/minuto/AM-PM con drag (`onPointerDown/Move/Up`) + botones ↑/↓; dos modos de binding (`selects` para perfil, `time-input` para pickup-spot/onboarding), wheel-pairing `from`/`to` que se auto-restringe (`from < to`) comparando el estado de la instancia hermana. Reusado en S-F0.6 (perfil, ×2 por spot) y S-F0.7 (onboarding, ×2) — ninguno de los dos pasos vuelve a crearlo.
- **Done-test:**
  ```bash
  cd frontend && npm run test -- AuthNavbar.test.tsx ThemeToggle.test.tsx TextInput.test.tsx FeedbackModal.test.tsx ConfirmModal.test.tsx EmptyState.test.tsx PageHeader.test.tsx Pagination.test.tsx TimeWheel.test.tsx
  # → verde: ThemeToggle alterna data-theme y persiste 'rts-theme'; TokenInvalidState renderiza title/desc/CTA desde props; TextInput muestra el contador de caracteres solo cuando maxLength está seteado; ConfirmModal cambia de tono con variant="danger"; Pagination parsea el header Link sin construir números de página a mano; TimeWheel restringe from<to entre dos instancias hermanas
  ```
  Manual: 1) montar una página de prueba con `<AuthNavbar/>`, togglear tema → `<html data-theme>` cambia sin recargar. 2) recargar la página con tema oscuro guardado → no hay flash de tema claro (ver script inline en `index.html`, ya presente desde S-B). 3) `TimeWheel` con `wheelId="from"`/`wheelId="to"` en la misma página se auto-restringe sin necesitar un estado padre explícito.
- **Si falla:** si el `data-theme` no persiste entre recargas, revisar que el script pre-paint de `index.html` (de Fase B) lee la misma key `rts-theme` que escribe este componente — no renombrar la key. Si algún paso posterior (S-F0.7, S-F0.9, S-F1.0, S-F1.3, S-F1.6) vuelve a listar uno de estos 11 componentes como "(crear)", es una regresión de este paso — debe decir "(ya creado en S-F0.0)" y solo importarlo.

---

### S-F0.1 — `/login`

- **Depende de:** S-F0.0
- **Toca:** `routes/auth/LoginPage.tsx` (crear), `components/AuthAlert.tsx` (crear), `components/ForgotPasswordModal.tsx` (crear), `api/queries/auth.ts` (crear)
- **Qué hacer:** reusa `TextInput` (email/password) y `FeedbackModal` (×2 instancias: `forgotSentModal`, `resetSuccessModal` con `data-bs-backdrop="static"`) de S-F0.0 sin recrearlos. Construir según `04 V2 §1` completo (endpoints, form, i18n, paridad no obvia). `AuthAlert` con `variant: 'warning'|'info'|'danger'` (4 casos del `errorCode` de `01 §5 Ola 0`: `UNVERIFIED`/`DEACTIVATED`/`BANNED`/genérico). `ForgotPasswordModal` dispara `POST /users` con el MIME `token-request` (`00 §7.7`) + `{email}`, siempre resuelve éxito (anti-enumeración). El submit de login hace `POST /auth` con `Authorization: Basic base64(email:password)` (patrón de `02 Fase D.1`, ya en `api/queries/auth.ts`). Guardar `next` de la query string y usarlo para el redirect post-login.
- **Done-test:**
  ```bash
  npm run test -- LoginPage.test.tsx
  # → verde: mapeo errorCode→AuthAlert (4 casos), next sobrevive al submit y redirige tras 200, forgot-password siempre abre el modal de éxito
  ```
  Manual: 1) login con credenciales válidas contra el backend real → tokens en `localStorage`/store y redirect a `/`. 2) `/login?next=/favorites` tras login exitoso navega a `/favorites`, no a `/`. 3) "olvidé mi contraseña" con un email inexistente igual muestra el modal de éxito (no filtra existencia).
- **Si falla:** el 401 de `POST /auth` trae el campo **`errorCode`** (`UNVERIFIED`/`DEACTIVATED`/`BANNED`) del `ErrorDto` — contrato fijado en `04 §2 D-06`/`01 §4.3`. Cualquier otro `errorCode` (o su ausencia, ej. credenciales inválidas) cae en la variante genérica de `AuthAlert` — no inventar un 5º caso ni un valor de enum adicional.

---

### S-F0.2 — `/register`

- **Depende de:** S-F0.0
- **Toca:** `routes/auth/RegisterPage.tsx` (crear), `components/IdentityConflictModal.tsx` (crear)
- **Qué hacer:** reusa `TextInput` (name/surname/email/password/confirmPassword) de S-F0.0 sin recrearlo. Construir según `04 V2 §2`. `POST /users` con body `{name,surname,email,password,confirmPassword,identityChoice?,adminInviteToken?}`. Email `disabled` (no solo `readonly`) cuando `adminInviteToken` está presente, pero su valor controlado viaja igual en el body. `IdentityConflictModal` (`static backdrop`, sin Escape, 2 columnas existente/nuevo) se abre en `409 {errorCode:"IDENTITY_CONFLICT", existingName, existingSurname, newName, newSurname}` y reintenta el mismo `POST` con `identityChoice` seteado. `410 Gone` reemplaza el form por `TokenInvalidState` (mensaje "invite inválido", CTA a `/login`).
- **Done-test:**
  ```bash
  npm run test -- RegisterPage.test.tsx
  # → verde: email disabled+prefilled con adminInviteToken; 409 abre el modal con los 4 valores y cada botón reintenta con identityChoice correcto; 410 reemplaza el form por TokenInvalidState
  ```
  Manual: 1) `/register?email=x@y.com&token=abc` → campo email deshabilitado con ese valor. 2) mapeo de 400 con `field=confirmPassword` pinta el error debajo de ese input. 3) tras un 201 exitoso, navega/loguea según lo que el backend devuelva (confirmar contra Ola 0 real).
- **Si falla:** el `409` de `IdentityConflictException` está mapeado por el `ConflictExceptionMapper` con el body enriquecido `{errorCode:"IDENTITY_CONFLICT", existingName, existingSurname, newName, newSurname}` (`04 §2 D-07`/`01 §4.3`) — si el body real no trae esos 4 campos, es un bug de implementación del mapper, no una forma alternativa a inferir.

---

### S-F0.3 — `/reset-password`

- **Depende de:** S-F0.0
- **Toca:** `routes/auth/ResetPasswordPage.tsx` (crear)
- **Qué hacer:** reusa `TextInput` (password/confirmPassword) y `TokenInvalidState` de S-F0.0 sin recrearlos. Construir según `04 V2 §3`. Al montar: `POST /auth` con `Authorization: Basic base64(email:token)` (query params `token`+`email`, `00 §7.3` — el link de mail debe traer ambos). `200` → guarda tokens temporales y muestra el form de nueva password; `410 Gone` → `<TokenInvalidState>` (de S-F0.0). Submit: `PATCH /users/{id}` `{password}` (sin `token` en el body — la identidad ya la prueba el access token temporal en `Authorization: Bearer`). Éxito → limpiar tokens temporales, toast + redirect a `/login`.
- **Done-test:**
  ```bash
  npm run test -- ResetPasswordPage.test.tsx
  # → verde: Basic OK habilita el form; Basic 410 muestra TokenInvalidState; el PATCH usa el bearer temporal, no manda 'token' en el body
  ```
  Manual: 1) mientras el `POST /auth` inicial resuelve, se ve un loading state (no hay flash de form vacío). 2) `@PasswordsMatch` client-side bloquea el submit con passwords distintas antes de llamar a la API.
- **Si falla:** el link de mail trae **`?token=&email=`** (`04 §2 D-04`, `00 §7.3`) — si el link real todavía omite `email`, es un bug de implementación del backend Ola 0 en `buildResetUrl` (ya decidido que debe incluirlo), no una forma alternativa a inventar (ej. un endpoint de lookup-por-token).

---

### S-F0.4 — `/verify-email/sent` y `/verify-email`

- **Depende de:** S-F0.0
- **Toca:** `routes/auth/VerifyEmailSentPage.tsx` (crear), `routes/auth/VerifyEmailPage.tsx` (crear)
- **Qué hacer:** construir según `04 V2 §4`. `/verify-email?token=&email=`: al montar, `POST /auth` Basic email:token → `200` → cuenta verificada + tokens guardados → redirect a `/` (o `/login` con flash si la cuenta quedó deshabilitada); `410` → `<TokenInvalidState>`. `/verify-email/sent?email=`: botón "reenviar" dispara `POST /users` con el mismo MIME `token-request` (`00 §7.7`), siempre muestra el flash de éxito inline (anti-enumeración).
- **Done-test:**
  ```bash
  npm run test -- VerifyEmailPage.test.tsx VerifyEmailSentPage.test.tsx
  # → verde: token válido guarda tokens y redirige a /; token inválido/expirado (410) → TokenInvalidState; reenviar siempre muestra el flash de éxito
  ```
  Manual: 1) `/verify-email/sent?email=x@y.com` interpola el email en el texto vía i18n `arguments`. 2) reenviar con un email que no existe igual muestra éxito.
- **Si falla:** reenviar verify y disparar reset son el **mismo mecanismo**: un solo MIME `token-request` sobre `POST /users {email}`, y es el backend quien decide qué mail mandar según el estado de la cuenta (`04 §2 D-11`, `00 §7.7`) — no distinguir variantes de MIME client-side ni introducir un segundo endpoint.

---

### S-F0.5 — `/account/reactivate`

- **Depende de:** S-F0.0
- **Toca:** `routes/auth/ReactivateAccountPage.tsx` (crear)
- **Qué hacer:** construir según `04 V2 §5`. Disparo: `POST /users` con MIME `token-request` + `{email}` (mismo mecanismo unificado, `00 §7.7`/`01 §5 Ola 0`). Redención: `POST /auth` Basic email:token → el backend re-habilita la cuenta y devuelve access+refresh. Los 3 escenarios de error del backend (conflict/forbidden/not-found) colapsan al **mismo mensaje genérico** bajo el campo `password` (anti-enumeración, no 3 mensajes distintos).
- **Done-test:**
  ```bash
  npm run test -- ReactivateAccountPage.test.tsx
  # → verde: los 3 escenarios de error del backend renderizan el mismo mensaje genérico en password; éxito redirige a /login con flash reactivateSuccess
  ```
  Manual: 1) éxito navega a `/login` y el flash se muestra ahí (via `location.state`, no query param persistente).
- **Si falla:** ninguna alternativa nueva a evaluar — es el mismo mecanismo de token-temporal ya construido en S-F0.3; si el `POST /auth` no re-habilita la cuenta, es un bug de backend Ola 0, no del front.

---

### S-F0.6 — `/profile?intent=publish`

- **Depende de:** S-F0.0
- **Toca:** `routes/profile/ProfilePage.tsx` (crear), `components/ProfilePhotoModal.tsx` (crear), `components/ProfilePasswordModal.tsx` (crear), `components/PickupSpotEditModal.tsx` (crear), `api/queries/users.ts` (crear), `api/queries/pickupSpots.ts` (crear)
- **Qué hacer:** reusa `TextInput` (edición inline por campo), `ConfirmModal` (×2: eliminar pickup spot con `variant="danger"`, desactivar cuenta) y `TimeWheel` (×2 por spot, modo `time-input`) de S-F0.0 sin recrearlos. Construir según `04 V2 §6` completo — es la pantalla con más endpoints de Ola 0 (`GET/PATCH /users/{id}`, `GET/POST/PATCH/DELETE /users/{id}/pickup-spots`, `POST /images`). Edición **inline por campo** (nombre/apellido/CBU): estado `isEditing` + valor original por campo, cancelar no llama al server. Guard `@CbuRemovable`: si `GET /users/{id}` trae `bankTransferObligation:true`, bloquear el intento de limpiar el CBU antes del submit. Alta de pickup spot es tarjeta inline (no modal); edición y borrado sí son modales. `ProfilePhotoModal`: preview `FileReader` + guard de 10 MB que limpia la selección + barra de progreso simulada (no XHR real). `?intent=publish` dispara scroll + auto-edit del primer campo de `missingPublishPrerequisites` tras el primer render con datos.
- **Done-test:**
  ```bash
  npm run test -- ProfilePage.test.tsx
  # → verde: guard CbuRemovable bloquea el submit con bankTransferObligation=true; toggle editar→cancelar restaura el valor original sin llamar a la API; foto >10MB no llama a POST /images; borrar un spot en uso (409) no lo saca de la lista; intent=publish dispara auto-scroll+auto-edit
  ```
  Manual: 1) danger zone oculta el CTA de desactivar (no solo deshabilitado) cuando `hasActiveRents=true`. 2) CBU solo acepta dígitos al tipear. 3) modal de confirmar-borrado de spot se re-estila a `variant="danger"`.
- **Si falla:** `missingPublishPrerequisites`/`hasActiveRents`/`bankTransferObligation`/`missingProfileFields` están embebidos en `GET /users/{id}` solo para el usuario `self` (`04 §2 D-08`) — si alguno falta en la respuesta real, es un bug de implementación del DTO en backend Ola 0, no una señal para recalcular la regla de negocio client-side.

---

### S-F0.7 — `/onboarding/pickup-spot`

- **Depende de:** S-F0.0, S-F0.6 (reusa `api/queries/pickupSpots.ts`)
- **Toca:** `routes/onboarding/PickupSpotOnboardingPage.tsx` (crear), `components/OnboardingShell.tsx` (crear)
- **Qué hacer:** construir según `04 V2 §7`. `TimeWheel` (ya creado en S-F0.0, modo `time-input`, 1 campo `HH:mm`) se importa sin recrearse. `OnboardingShell`: layout de 2 columnas (aside + form panel), sin navbar completa — es un **muro bloqueante** (`ProtectedRoute` fuerza esta ruta cuando el guard de onboarding aplica). El guard no depende de un campo booleano dedicado: `GET /users/{id}` embebe `missingPublishPrerequisites`/`missingProfileFields` para el usuario `self` (`04 §2 D-08`), y el muro se activa cuando ese listado contiene el prerequisito de pickup spot — es la decisión más simple sobre datos ya confirmados, no requiere un endpoint aparte. `POST /users/{id}/pickup-spots` → `201` → navega a `/` (nunca vuelve a mostrar el muro).
- **Done-test:**
  ```bash
  npm run test -- PickupSpotOnboardingPage.test.tsx TimeWheel.test.tsx
  # → verde: guard de onboarding redirige cuando aplica y deja pasar cuando no; submit exitoso redirige a /; to<=from bloquea el submit con error visible
  ```
  Manual: 1) desde esta pantalla, el único link de salida es "cerrar sesión" (no hay navbar de navegación). 2) `TimeWheel` con `wheelId="from"`/`wheelId="to"` se auto-restringe `from < to`.
- **Si falla:** el guard usa la inferencia decidida arriba (prerequisito de pickup spot presente en `missingPublishPrerequisites`, `04 §2 D-08`) — no bloquear el paso esperando un campo booleano dedicado que el contrato no define.

---

### S-F0.8 — Páginas de error (`ErrorPage` + wiring transversal)

- **Depende de:** S-E.CHECK
- **Toca:** `components/ErrorPage.tsx` (**reusar de `S-E.4`** — editar solo para la sub-variante 409; parche G-05: la creación única fue en `S-E.4`, igual que `routes/error/RouteNotFound.tsx`), `api/client.ts` (editar — mapear status→variante)
- **Qué hacer:** `ErrorPage` y `RouteNotFound` **ya existen** (creados en `S-E.4` con la firma completa `{code, icon?, headingKey?, descKey?, ctaKey?}` de `04 V2 §9`) — este paso NO los recrea (regla de la Parte IV: componentes ya creados se reusan por import). Acá va el wiring transversal + la sub-variante del 409. El 409 tiene 2 sub-variantes (genérica / `pickupSpotConflict`) — distinguir por `errorCode: "PICKUP_SPOT_CONFLICT"` del body (`04 §2 D-10`, `01 §4.3`); cualquier otro `errorCode` (o su ausencia) cae en la variante genérica. **No** confundir con el "not found" de rutas del router (`RouteNotFound`, para URLs de la SPA que no matchean ninguna ruta) — `ErrorPage` se dispara únicamente cuando un `GET` de **datos** responde 4xx/5xx real. Wiring: cada hook de TanStack Query que falla con esos status debe poder renderizar `ErrorPage` (vía `error.response.status` del axios error) en el componente consumidor.
- **Done-test:**
  ```bash
  npm run test -- ErrorPage.test.tsx
  # → verde: un GET de datos con 404/403/409/413/500 renderiza ErrorPage con el código y las claves i18n correctas; el 409 con flag pickup-spot renderiza la variante específica
  ```
  Manual: 1) `curl http://localhost:8080/api/products/999999` (a mano) sigue devolviendo `404` JSON, no HTML — confirma que `web.xml`/`forwardOn404` de S-E no interfiere. 2) una ruta de React inexistente (`/esto-no-existe`) muestra `RouteNotFound`, no `ErrorPage`.
- **Si falla:** si un 404 de dato termina cayendo en `index.html` en vez de JSON, revisar el `web.xml` de `S-E.1` (precedencia `/api/*` antes que el catch-all) — no parchear con `forwardOn404`.

---

### S-F0.9 — `/admin/users`

- **Depende de:** S-F0.0, B3.0.CHECK
- **Toca:** `routes/admin/AdminUsersPage.tsx` (crear), `components/RoleBadgeMenu.tsx` (crear), `components/StatusBadgeMenu.tsx` (crear), `components/DeactivateUserModal.tsx` (crear), `components/ManageRoleModal.tsx` (crear), `components/ReactivateUserModal.tsx` (crear), `components/ResetPasswordModal.tsx` (crear), `components/AdminTabs.tsx` (**adaptar del port** — anexo G-01 §3), `components/InviteAdminForm.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §1`. `AdminTabs`: replica `03 §4.10` (`admin-tabs.tag`) — 5 links con `active` recibido **por prop explícita**, no por comparación de ruta (asimetría real vs. `Navbar`, no "arreglar" acá). `PageHeader`/`Pagination`/`TextInput`/`EmptyState` (ya creados en S-F0.0) se importan sin recrearse. `GET /users?search=&page=` (⚠ el query param es `search`, no `query` como el JSP legacy). Los 4 modales de acción se pueblan con estado local (`userId`/`email` seleccionados), no leyendo `data-*` del DOM. Chips de rol/estado con 3 estados de render (interactivo/locked-disabled/locked-self). **Invitar admin (`InviteAdminForm`, flujo POST-first, `04 §2 D-18`):** submit dispara `POST /users {email, role:"ADMIN"}`; si responde `201`, listo (usuario nuevo creado ya como admin); si responde `409 {errorCode:"USER_EXISTS"}` con el header `X-Rent-Slopes-Resource-Id`, encadenar automáticamente `PATCH /users/{id} {role:"ADMIN"}` usando ese id (promueve al usuario existente) — un solo submit del usuario, dos requests posibles en cadena, sin pedir confirmación intermedia.
- **Done-test:**
  ```bash
  npm run test -- AdminUsersPage.test.tsx
  # → verde: chip renderiza la variante correcta según enabled+isSelf; promote/demote hacen PATCH con el role correcto y actualizan la fila sin recargar toda la lista; cambiar el buscador resetea page a 1; invitar un email nuevo hace solo POST /users; invitar un email existente encadena POST→409 USER_EXISTS→PATCH /users/{id} usando X-Rent-Slopes-Resource-Id
  ```
  Manual: 1) fila del propio admin actuante lleva badge "(vos)" y look de fila deshabilitada. 2) botón "reset password" deshabilitado para `isSelf` con tooltip.
- **Si falla:** si el backend todavía expone `query` en vez de `search`, usar el nombre real hasta que Ola 0 backend confirme el rename — no romper la build por el mismatch, mapear en el hook de query. Si el `409` de invitar un email existente no trae `X-Rent-Slopes-Resource-Id`, no inventar un lookup-por-email aparte — es el mismo header que ya usa el patrón POST-first del resto de la API (`04 §2 D-18`).

**✅ S-F0.CHECK:** las 9 pantallas de Ola 0 cargan datos reales contra el backend, cada mutación actualiza el estado sin full-reload, y ningún texto queda hardcodeado (grep de string literal visible da 0 en `routes/auth/`, `routes/profile/`, `routes/onboarding/`, `routes/admin/AdminUsersPage.tsx`).

---

## OLA 1 — Landing, catálogo, detalle, availability, superficie del provider, favoritos, historial, locations/request

### S-F1.0 — Componentes compartidos de Ola 1 (chrome + listing + form de producto)

> ⚠ **G-01 (2026-07-25):** los componentes de este paso que existan en el port `rts-react` se **adaptan** desde `.design-sync/rts-react/src/components/` aplicando el delta de [`_ANEXO-reconciliacion-port.md`](_ANEXO-reconciliacion-port.md) (§2 delta estándar, §3 inventario por componente) — **no se crean de cero**. Solo los componentes del anexo §4 son creación nueva.

- **Depende de:** S-F0.CHECK, B3.1.CHECK
- **Toca:** `components/Navbar.tsx` (crear), `components/Footer.tsx` (crear), `components/ToastProvider.tsx` (crear), `components/ProductCard.tsx` (crear), `components/ProductBasicFields.tsx` (crear), `components/ProductPricingFields.tsx` (crear), `components/SpecialPricesEditor.tsx` (crear), `components/PaymentMethodsFields.tsx` (crear), `components/PickupSpotsFields.tsx` (crear), `components/PriceConflictModal.tsx` (crear), `hooks/useProductImageEditor.ts` (crear)
- **Qué hacer:**
  - `Navbar`: replica `03 §4.10` (`navbar.tag`) — activo por comparación de la ruta actual (`useLocation()`), dropdown de perfil, notificaciones (5 puntos, `NotificationDot`), bloque admin gateado por rol del token (UX-only). `Footer`: replica `03 §4.10` sin el contenedor de toasts (fix `FX-16` — **no** acoplar el `ToastProvider` a `Footer`; el contenedor vive en el layout raíz).
  - `ToastProvider`: implementa `03 §5.2.9` (`useToast().show(msg, type)`, 4 tipos, timeout 4500ms, `aria-live="polite"`), montado una vez en el layout raíz de la app (no dentro de `Footer`).
  - `EmptyState`/`Pagination` (ya creados en S-F0.0): se importan sin recrearse — replican `03 §4.10`. `ProductCard` (NUEVO, creado en este paso): replica `03 §4.3` — con sus modos (`editUrl` = owner, `isFavorite`/`noFavorite`, `stale`, `rentTotal`/`rentRangePill`).
  - `ProductBasicFields`/`ProductPricingFields`/`SpecialPricesEditor`/`PaymentMethodsFields`/`PickupSpotsFields`: la partición explícita de `product-details-fields.tag` (`03 §4.2`, nota "candidato a partirse", y `04` nota transversal del Vertical 3) — 5 sub-componentes reusados por `/publish`, `/products/:id/edit`, `/products/:id/replicate` con props ligeramente distintas (`currencyEditable`, prefill). `PriceConflictModal` (compartido edit/replicate, `04 V3 §3`). `useProductImageEditor(productId)`: hook compartido de reorder+upload+attach+detach de imágenes (unifica `edit-images.js`/`upload-handler.js`, fix `J-3`).
- **Done-test:**
  ```bash
  npm run test -- Navbar.test.tsx ProductCard.test.tsx ProductBasicFields.test.tsx
  # → verde: Navbar marca activo por ruta actual; ProductCard modo owner muestra el toggle de status solo para ACTIVE/PAUSED; el Select de talle de ProductBasicFields se limpia al cambiar a una categoría sin talle
  ```
  Manual: 1) montar una página con `ToastProvider` en el root y sin `Footer` → un toast igual se muestra (confirma que no depende de `Footer`). 2) `ProductCard` en 2 instancias simultáneas en la misma página navegan su carrusel de forma independiente (sin flags globales compartidos — fix del bug `window.__pcNavInit`, `03 §4.3`).
- **Si falla:** si el toggle de status de `ProductCard` dispara la mutación antes de confirmar en el modal, revisar que el `onChange` del switch no mute el estado hasta la confirmación (paridad exacta con el JSP, `04 V3 §1`).

---

### S-F1.1 — `/` (landing)

- **Depende de:** S-F1.0
- **Toca:** `routes/landing/LandingPage.tsx` (crear), `components/LocationCard.tsx` (crear)
- **Qué hacer:** construir según `04 V1 §1`. `LocationCard` replica `03 §4.3` (`location-card.tag`) — **sin** la prop `productCount` (prop muerta en ambos extremos, no portar). `GET /locations?featured=true` (público). El mapeo `slug→asset` de imágenes de location es una constante estática client-side (no del backend) con fallback genérico. Modal de verificación exitosa (`FeedbackModal`) se abre por `location.state.verifySuccess` (reemplazo del flash-attribute de servidor), con `history.replaceState`-equivalente tras mostrarse.
- **Done-test:**
  ```bash
  npm run test -- LandingPage.test.tsx
  # → verde: N locations renderizan N LocationCard con el link correcto a /products?location=; modal de verificación se muestra solo con el flag de navegación y no reaparece tras limpiar la URL; fallback de imagen para slug no reconocido
  ```
  Manual: 1) `<html lang>` refleja el locale activo, no hardcodeado.
- **Si falla:** ninguna alternativa — es la pantalla más simple del proyecto; `GET /locations?featured=true` ya está documentado en `01 §5 Ola 3` (no es una decisión pendiente), así que si todavía no está desplegado es solo una cuestión de orden de rollout — mostrar el grid vacío hasta que esté disponible, sin bloquear el resto de la landing.

---

### S-F1.2 — `/products` (catálogo)

- **Depende de:** S-F1.0
- **Toca:** `routes/catalog/CatalogPage.tsx` (crear), `components/FilterPanel.tsx` (crear), `components/FilterSection.tsx` (crear), `components/FilterCheckbox.tsx` (crear), `components/SearchBar.tsx` (crear), `components/RatingFilterStars.tsx` (crear), `components/DateRangePicker.tsx` (crear), `lib/domain.ts` (crear), `api/queries/products.ts` (crear)
- **Qué hacer:** construir según `04 V1 §2` completo — **el caso canónico de estado-en-URL** del proyecto (`03 §5.2.1`). Todo filtro/tab/orden/página vive en `useSearchParams`, nunca en estado React puro. `lib/domain.ts` declara la constante estática `applicableSizesByCategory` (espejo de `Category.usesSize()`, decisión `04 D-01` — no hay endpoint). `DateRangePicker` replica `03 §4.6` (`calendar.tag`, modo `filterModes`). `RatingFilterStars`: NUEVO, toggle (clic en el valor activo lo limpia). Reglas de reset de página (`docs/pagination-and-search.md`): cambiar cualquier filtro/búsqueda → `page=1`; cambiar sort → **no** resetea `page` (paridad exacta, no "mejorar"). Sort `PRICE`/`TOTAL_PRICE` mutuamente excluyentes según `dateFrom`/`dateTo` activos — leer el `orderBy` efectivo de la respuesta. Paginar siguiendo el header `Link` (`api/links.ts` de S-C), nunca construyendo `?page=N` a mano salvo para el propio cambio de página.
- **Done-test:**
  ```bash
  npm run test -- CatalogPage.test.tsx
  # → verde: construir la query string desde un estado de filtros dado replica los nombres de param exactos; cambiar un filtro resetea page=1 preservando search; destildar una categoría limpia sus size.<slug>; el toggle de rating limpia minRating en vez de reafirmarlo
  ```
  Manual: 1) recargar `/products?location=bariloche&page=2` reproduce exactamente esa vista. 2) toggle de precio por moneda: destildar una moneda con valores cargados los descarta antes de navegar. 3) el pill de rango de fechas se pasa a cada `ProductCard` junto con `rentTotal`/`rentDays` cuando hay fechas activas.
- **Si falla:** si el sort seleccionado deja de ser válido tras cambiar el rango de fechas y la UI no lo refleja, revisar que se lee el `orderBy` efectivo de la respuesta del backend, no el que el usuario seleccionó originalmente.

---

### S-F1.3 — `/products/:id` (detalle)

- **Depende de:** S-F1.0, S-F1.2 (reusa `lib/domain.ts`, `DateRangePicker`)
- **Toca:** `routes/products/ProductDetailPage.tsx` (crear), `components/ImageCarousel.tsx` (crear), `components/ImageGallery.tsx` (crear), `components/Lightbox.tsx` (crear), `components/ReviewCard.tsx` (crear), `components/ReservationModal.tsx` (crear), `components/ReportProductModal.tsx` (crear), `components/AdminProductActionsMenu.tsx` (crear), `components/ShareLinkModal.tsx` (crear), `hooks/useClipboard.ts` (crear), `api/queries/reviews.ts` (crear), `api/queries/favorites.ts` (crear)
- **Qué hacer:** construir según `04 V1 §3` completo — pantalla con más paridad-no-obvia del proyecto. `ConfirmModal`/`FeedbackModal` (ya creados en S-F0.0) se importan sin recrearse. `useClipboard()` implementa exactamente `03 §5.2.6` (Clipboard API solo si `isSecureContext`, si no `execCommand` con `<textarea>` insertado **dentro del modal/portal activo**, nunca en `document.body` — el deploy real es HTTP). `Lightbox` unifica el lightbox de `ImageCarousel` y el de fotos de reseña (fix `J-5`, parametrizado por `photos.length`). Precio **nunca** se calcula en el cliente: cada cambio de fecha (calendario de página **y** modal, ambos comparten el mismo estado de fechas) dispara `GET /products/{id}/quote` con `AbortController`/invalidación de TanStack (protege la race latente descrita en `04`, que hoy solo el modal evita). Persistencia local de fechas elegidas en `localStorage['paw.rent.dates.<productId>']`, restaurada solo si no hay prefill por query param. Modo histórico (producto no-`ACTIVE` + autenticado) oculta todo CTA salvo el banner informativo. `ReportProductModal`: flujo de 2 modales encadenados (form → confirmación → `POST /reports`). Acciones admin (pausar/reanudar/eliminar) siempre con `ConfirmModal` previo.
- **Done-test:**
  ```bash
  npm run test -- ProductDetailPage.test.tsx useClipboard.test.ts
  # → verde: cambiar el rango de fechas dispara exactamente un quote por selección estable y descarta respuestas fuera de orden; un solo pickup spot se auto-selecciona sin control visible; modo histórico oculta CTA de reserva/favorito/reportar/admin; el reporte no dispara el POST hasta confirmar en el 2º modal
  ```
  Manual: 1) producto no-`ACTIVE` visitado anónimo → 404 (nunca llega a renderizarse). 2) botón "copiar" del `ShareLinkModal` funciona simulando `window.isSecureContext=false` (fallback `execCommand`). 3) reviews con fotos abren un lightbox independiente del de `ImageCarousel` (2 instancias no interfieren).
- **Si falla:** `blockedDates`/`specialPrices` para el detalle público vienen de `GET /products/{id}/availability` con el payload de rol público (`04 §2 D-02`) — si la respuesta real no los trae para un visitante no-owner, es un bug de implementación del payload-por-rol en backend Ola 1, no una señal para calcularlos en el cliente.

---

### S-F1.4 — `/products/:id/availability`

- **Depende de:** S-F1.0, S-F1.3 (reusa `DateRangePicker`/`Calendar`)
- **Toca:** `routes/products/ProductAvailabilityPage.tsx` (crear), `components/AvailabilityCalendar.tsx` (crear), `components/RentStatusBadge.tsx` (crear), `components/BackLink.tsx` (crear)
- **Qué hacer:** construir según `04 V1 §4`. `BackLink` replica `03 §4.10` (`back-link.tag`). `AvailabilityCalendar` replica `03 §4.6` (`availability-calendar.tag`, modo solo-lectura). `RentStatusBadge` replica `03 §4.9` — mapeo **exhaustivo y tipado** (TS `Record<RentStatus, {...}>`) de los 12 valores de `RentStatus`, sin fallback silencioso (a diferencia del JSP legacy — no replicar el silent-fallback). `GET /products/{id}/availability` (owner) debe traer producto + reservas activas denormalizadas (renter+total+moneda+estado) + bloques de pausa — un único payload, no 5 llamadas. Filtrado de la lista de reservas por mes visible del calendario es **client-side puro** sobre datos ya cargados (no refetch). Hover cruzado calendario↔lista comparte estado de "id resaltado".
- **Done-test:**
  ```bash
  npm run test -- ProductAvailabilityPage.test.tsx RentStatusBadge.test.tsx
  # → verde: RentStatusBadge cubre los 12 valores de RentStatus (test tipado/exhaustivo); navegar el calendario a un mes sin reservas oculta las cards y muestra el mensaje de mes vacío; el hover resalta exactamente las celdas del rango [from,to]
  ```
  Manual: 1) banner "pausado" se muestra solo si `product.paused===true`. 2) botón "Gestionar pausas" navega con `?from=availability`.
- **Si falla:** el payload de `GET /products/{id}/availability` para el owner viene **denormalizado** (renterName + totalPrice por reserva, `04 §2 D-03`) — si la respuesta real no lo trae, es un bug de implementación en backend Ola 1 a resolver ahí, nunca con un loop de `GET /rents/{id}` en el cliente (N+1 prohibido).

---

### S-F1.5 — `/my-listings`

- **Depende de:** S-F1.0
- **Toca:** `routes/my-listings/MyListingsPage.tsx` (crear), `components/MyListingsInboxLink.tsx` (crear)
- **Qué hacer:** construir según `04 V3 §1`. `GET /products?owner={loggedUserId}&page=` (forzado a `self`, nunca un `owner` arbitrario). Badge "reportes esperando respuesta": `GET /reports?awaitingProviderResponse=true&page=1` leyendo `X-Total-Count`. Badge `stale` por producto viene embebido en el DTO (`stale: boolean`, decisión `04 D-12`) — **nunca** recalculado client-side. Toggle de switch Activo/Pausado no muta hasta confirmar en `ConfirmModal`; si se cancela, el switch vuelve a su posición anterior sin request. `UNDER_REVIEW`/`PAUSED_NO_PICKUP_SPOT` sin toggle (etiqueta bloqueada); `DELETED` sin switch (spacer).
- **Done-test:**
  ```bash
  npm run test -- MyListingsPage.test.tsx
  # → verde: cancelar el modal de pausar/activar no dispara ningún request y revierte el switch; confirmar dispara PATCH con el status correcto; los banners de stale/reportes solo se renderizan con contador > 0
  ```
  Manual: 1) `UNDER_REVIEW` no muestra switch, solo etiqueta. 2) cambiar de página conserva la ausencia de filtros (no hay estado que perder).
- **Si falla:** `stale` viaja embebido en `ProductDto` cuando `owner=self` (`04 §2 D-12`) y el conteo de `awaitingProviderResponse` ya es un query param real y documentado (`01 §5 Ola 3`, se lee de `X-Total-Count`) — si cualquiera de los dos falta en la respuesta real, es un bug de implementación de backend Ola 1, nunca una señal para inferir "stale" con una regla de fecha en el cliente (sería lógica de negocio en el front, prohibido).

---

### S-F1.6 — `/publish`

- **Depende de:** S-F1.0
- **Toca:** `routes/products/PublishProductPage.tsx` (crear), `components/ImageUpload.tsx` (crear), `components/FormSection.tsx` (crear), `components/Select.tsx` (crear), `hooks/useFileUpload.ts` (crear)
- **Qué hacer:** construir según `04 V3 §2`. `TextInput` (ya creado en S-F0.0) se importa sin recrearse. `Select` (NUEVO en este paso) replica `03 §4.2` (`dropdown.tag`) — mismo criterio de contador de caracteres automático cuando `maxLength` está seteado (`03 §5.2.8`, sin opt-in manual). `useFileUpload({maxFiles,maxSizeMb})` reemplaza `upload-handler.js` (preview, drag-reorder, guard de tamaño/cantidad, bloqueo de submit). `PublishGateModal` (`static backdrop`, no cerrable) si `missingPublishPrerequisites` no está vacío. Reusa `ProductBasicFields`/`ProductPricingFields`/`SpecialPricesEditor`/`PaymentMethodsFields`/`PickupSpotsFields` de S-F1.0 con `currencyEditable=true`. `POST /products` multipart → `201`+`Location` → navega a `/products/{id}` (parseado del header, no de un body). Mapeo de 400 con `field` en `dot.path` (`specialPrices[0].priceTo`) pinta el error en la fila correcta del array dinámico.
- **Done-test:**
  ```bash
  npm run test -- PublishProductPage.test.tsx useFileUpload.test.ts
  # → verde: el Select de talle se deshabilita/limpia al elegir categoría sin talle; un 400 con field="specialPrices[1].priceTo" pinta el error en la 2ª fila; al menos un método de pago es requerido antes de permitir submit; el modal de gate bloquea sin missingPublishPrerequisites vacío
  ```
  Manual: 1) subir un archivo no-PNG/JPEG es rechazado client-side antes del `POST /products`. 2) "Cancelar" navega con `history.back()`-equivalente (fallback a `/` sin referrer del mismo host).
- **Si falla:** `missingPublishPrerequisites` viaja embebido en `GET /users/{id}` (`04 §2 D-08`) y el mapa categoría↔talles es la constante estática de `lib/domain.ts` (S-F1.2, `04 §2 D-01` — vocabulario de dominio, nunca un endpoint) — si alguno de los dos no está disponible, es un bug de implementación de esas dos decisiones ya cerradas, no motivo para bloquear el form completo.

---

### S-F1.7 — `/products/:id/edit`

- **Depende de:** S-F1.0, S-F1.6 (reusa `TextInput`/`Select`/`ImageUpload`/`useFileUpload`)
- **Toca:** `routes/products/EditProductPage.tsx` (crear), `components/ExistingImageGallery.tsx` (crear)
- **Qué hacer:** construir según `04 V3 §3`. `ExistingImageGallery`: grid reordenable por drag (usa `useProductImageEditor` de S-F1.0), **sin badge de portada** (no replicar `showCoverBadge` — es de `upload-handler.js`, distinto componente). `currency` no editable (texto plano + valor preservado en el payload sin `<Select>`). `PriceConflictModal` (de S-F1.0) se dispara si el nuevo precio default conflictúa con precios especiales existentes, **antes** del submit — bloquea hasta confirmación explícita. `PATCH /products/{id}` con todos los campos + **`imageIds`** (array ordenado de ids existentes que define el orden final; la omisión de un id es su desconexión — `04 §2 D-13`, altas/bajas individuales van por `POST`/`DELETE` de la conexión imagen-producto). Botón "Descartar" navega a `/my-listings` (asimetría real vs. `/publish`, no `history.back()`).
- **Done-test:**
  ```bash
  npm run test -- EditProductPage.test.tsx
  # → verde: reordenar el grid produce el array imageIds correcto (04 §2 D-13, no existingImageOrder); el conflicto de precios bloquea el submit hasta confirmar; currency no es editable pero se preserva en el payload; vaciar el grid existente sin subir nuevas dispara @AtLeastOneImage, mantener 0 nuevas con existentes no
  ```
  Manual: 1) "Descartar" navega a `/my-listings`, no atrás en el historial.
- **Si falla:** el campo del `PATCH` es **`imageIds`**, no `existingImageOrder` — el contrato ya está cerrado en `04 §2 D-13`; si el backend rechaza el nombre, revisar que no se reintrodujo el nombre viejo del form MVC.

---

### S-F1.8 — `/products/:id/replicate`

- **Depende de:** S-F1.0, S-F1.6, S-F1.7 (reusa todo el form de edit + `PriceConflictModal`)
- **Toca:** `routes/products/ReplicateProductPage.tsx` (crear)
- **Qué hacer:** construir según `04 V3 §4`. Mismos componentes que `/publish`/`/edit` pero `currency` **sí** editable (a diferencia de edit) y prefill completo desde el producto **fuente** (`:id` de la ruta nunca cambia). Crear: `POST /products {source: id, ...resto de campos, imageIds}` multipart — `source` confirmado (`04 §2 D-17`, cierra `00 §12 P8`: descarta `/replicate` como sub-recurso de acción) y `imageIds` es el mismo campo de orden de imágenes existentes que en edit (`04 §2 D-13`, no `existingImageOrder`). "Descartar" apunta al producto **fuente** (`/products/{id}` con el id original), nunca al nuevo. Submit exitoso navega a `/products/{newId}` usando el id del header `Location`.
- **Done-test:**
  ```bash
  npm run test -- ReplicateProductPage.test.tsx
  # → verde: "Descartar" navega al producto fuente, nunca a una ruta relativa que dependa del producto nuevo; submit exitoso navega a /products/{newId} usando el header Location; currency está editable (Select presente y habilitado); el POST incluye source e imageIds
  ```
  Manual: 1) reordenar/quitar imágenes de la fuente antes de crear usa el mismo mecanismo que edit (`imageIds`).
- **Si falla:** `POST /products {source:id}` ya está confirmado (`04 §2 D-17`) — si el backend lo rechaza, es un bug de implementación de esa decisión, no motivo para introducir `/products/{id}/replicate` como sub-recurso.

---

### S-F1.9 — `/products/:id/statistics`

- **Depende de:** S-F1.0
- **Toca:** `routes/products/ProductStatisticsPage.tsx` (crear), `components/StatCard.tsx` (crear), `components/RentStatusDoughnut.tsx` (crear), `components/MonthlyBarChart.tsx` (crear), `components/CalendarHeatmap.tsx` (crear)
- **Qué hacer:** construir según `04 V3 §5`. `StatCard` replica `03 §4.3` (`stat-card.tag`) — tooltip condicional solo si `explanation` está presente (una sola rama de render con atributos condicionales, no duplicar markup como el JSP). `RentStatusDoughnut`/`MonthlyBarChart`/`CalendarHeatmap`: SVG ad-hoc, cada uno con su propio estado vacío (`totalRents===0`/`totalViews===0`/`totalRevenue===0`). El `label` de cada slice de la dona es una **clave i18n cruda** que se resuelve con `t(slice.label)` (no viene ya traducida). Valores `null` (`conversionRate`/`averageRentDurationDays`/`averageRating`) se muestran con placeholder `—`, nunca `0`/`NaN`.
- **Done-test:**
  ```bash
  npm run test -- ProductStatisticsPage.test.tsx
  # → verde: cada uno de los 3 gráficos renderiza su estado vacío cuando el contador es 0; valores null muestran el placeholder, no NaN/0%; el tooltip de barra mensual compone "{mes abreviado} {año}" (+ monto formateado para revenue)
  ```
  Manual: 1) el heatmap de 12 meses checkea membership contra `monthsWithRentsThisYear`, no compara por índice.
- **Si falla:** el DTO de `GET /products/{id}/statistics` espeja 1:1 el modelo `ProductStatistics` y los `label` de los slices son claves i18n sin resolver que la SPA resuelve con `t(...)` (`04 §2 D-14`) — si el shape real difiere, ajustar el mapeo de campos contra la respuesta real, no inventar campos nuevos.

---

### S-F1.10 — `/products/:id/pauses`

- **Depende de:** S-F1.0, S-F1.4 (reusa `DateRangePicker`)
- **Toca:** `routes/products/ProductPausesPage.tsx` (crear), `components/PausesTable.tsx` (crear)
- **Qué hacer:** construir según `04 V3 §6`. `?from=availability` opcional determina `backHref`/`backText` — se preserva en 2 lugares (el `backHref` del header **y** el query param oculto en el submit de creación y en cada "Eliminar" de la tabla). `GET /products/{id}/pauses` (lista + calendario) + `GET /products/{id}/availability` (rangos reservados, no pausables). `POST /products/{id}/pauses` `{pauseFrom,pauseTo}` → invalida ambas queries tras éxito (no PRG).
- **Done-test:**
  ```bash
  npm run test -- ProductPausesPage.test.tsx
  # → verde: con from=availability el backHref apunta a /products/:id/availability; el query param from viaja intacto en crear y eliminar; el calendario marca no-seleccionables tanto blockedRanges como rentedRangesJson
  ```
  Manual: 1) crear/eliminar una pausa invalida la query de disponibilidad (el calendario de esta pantalla y el de `/availability` quedan consistentes si se navega entre ambas).
- **Si falla:** si crear una pausa sobre un rango con reserva activa no da 409 desde el backend, revisar que el calendario solo previene visualmente — la validación autoritativa sigue siendo del servidor.

---

### S-F1.11 — `/favorites`

- **Depende de:** S-F1.0
- **Toca:** `routes/favorites/FavoritesPage.tsx` (crear)
- **Qué hacer:** construir según `04 V3 §7`. **Patrón conexión** (`04 §2 D-15`): la tabla de favoritos tiene PK compuesta usuario+producto, sin id surrogate (mismo caso que producto–imagen, `00 §9`) — agregar es `POST /users/{me}/favorites {productId}`, quitar es **`DELETE /users/{me}/favorites/{productId}`** (usa el `productId`, no un "id de favorito" separado que no existe). **Regla HATEOAS** (`00 §9 R3`): `GET /users/{id}/favorites?page=` es una lista **paginada de links**, no productos completos — resolver cada link con `GET /products/{id}` en **paralelo** (`useQueries`, máx `PAGE_SIZE` simultáneos, nunca en cascada secuencial). El `_links.self` de cada entrada ya es la URL de conexión (`/users/{me}/favorites/{productId}`) — usarla directo para el `DELETE`, no reconstruirla a mano. Quitar un favorito remueve la card de la lista sin esperar un refetch completo.
- **Done-test:**
  ```bash
  npm run test -- FavoritesPage.test.tsx
  # → verde: cargar la página dispara 1 request de lista + N de resolución en paralelo (no en cascada); quitar un favorito dispara DELETE /users/{me}/favorites/{productId} (usando el productId de la entrada, nunca un id de favorito separado); estado vacío muestra CTA a /products, no lista vacía silenciosa
  ```
  Manual: 1) el corazón siempre está en estado "favorito" acá (solo toggle a "quitar", nunca a "agregar").
- **Si falla:** si `_links.self` de una entrada no apunta a `/users/{me}/favorites/{productId}`, es un bug de backend Ola 1 en la implementación del patrón conexión (`04 §2 D-15` ya fija el contrato) — no inventar un endpoint `/favorites/{id}` con id propio.

---

### S-F1.12 — `/history`

- **Depende de:** S-F1.0
- **Toca:** `routes/history/HistoryPage.tsx` (crear)
- **Qué hacer:** construir según `04 V3 §8`. `GET /users/{id}/history?page=` — un producto visto N veces aparece **una sola vez** (upsert por usuario+producto, más reciente). Precio mostrado es el **efectivo hoy**, nunca uno "histórico" — viene embebido en el item, no se recalcula. Formateo de fecha con el mismo patrón fijo `dd/MM/yyyy HH:mm` (no locale-aware, paridad con `pawfn:fmtDateTime`).
- **Done-test:**
  ```bash
  npm run test -- HistoryPage.test.tsx
  # → verde: un producto visitado más de una vez aparece una sola vez en la lista renderizada (sin duplicar por key); el precio mostrado corresponde al campo "efectivo hoy", no a un campo histórico si existiera
  ```
  Manual: 1) estado vacío con CTA a `/products`.
- **Si falla:** si el DTO de historial no embebe el producto (solo trae un link), aplicar el mismo patrón de resolución en paralelo de S-F1.11 (`useQueries`) — no un loop secuencial.

---

### S-F1.13 — `/locations/request`

- **Depende de:** S-F1.0
- **Toca:** `routes/locations/RequestLocationPage.tsx` (crear)
- **Qué hacer:** construir según `04 V2 §8`. `POST /locations {status:"PENDING", city, region}` — `city`/`region` son los nombres definitivos del contrato (`04 §2 D-09`, `01 §5 Ola 3`); el form sigue mostrando las etiquetas visibles `cityName`/`countryRegion` al usuario, pero el submit mapea esos dos inputs a `city`/`region` en el body (los nombres de campo del form no cambian, solo el mapeo de salida). Tras `201`, limpiar el form y mostrar el flash de éxito inline (sin navegar) en vez de replicar el `redirect:/locations/request` del MVC legacy.
- **Done-test:**
  ```bash
  npm run test -- RequestLocationPage.test.tsx
  # → verde: submit exitoso limpia el form y muestra el flash de éxito; el body enviado usa city/region (no cityName/countryRegion); mapeo de 400 a los inputs cityName/countryRegion del form
  ```
  Manual: ninguna paridad adicional — pantalla simple de un solo form.
- **Si falla:** si el backend rechaza `{city, region}`, revisar que no se está enviando `cityName`/`countryRegion` sin mapear — `04 §2 D-09` ya fija los nombres del contrato, no hay variante alternativa que probar.

**✅ S-F1.CHECK:** las 14 pantallas de Ola 1 (13 rutas + shared) cargan datos reales, ninguna calcula precios/stale/prerequisitos en el cliente (todo viene del DTO), y el estado de catálogo/favoritos/historial sobrevive a un refresh de página.

---

## OLA 2 — Dashboard de reservas, gestión de reserva, reseña

### S-F2.0 — Componentes compartidos de Ola 2: `RentTabs`, `RentCard`, `DashboardRowGroup`

> ⚠ **G-01 (2026-07-25):** los componentes de este paso que existan en el port `rts-react` se **adaptan** desde `.design-sync/rts-react/src/components/` aplicando el delta de [`_ANEXO-reconciliacion-port.md`](_ANEXO-reconciliacion-port.md) (§2 delta estándar, §3 inventario por componente) — **no se crean de cero**. Solo los componentes del anexo §4 son creación nueva.

- **Depende de:** S-F1.CHECK, B3.2.CHECK
- **Toca:** `components/RentTabs.tsx` (crear), `components/RentCard.tsx` (crear), `components/DashboardRowGroup.tsx` (crear), `lib/rentDashboard.ts` (crear), `api/queries/rents.ts` (crear)
- **Qué hacer:** `RentTabs` replica `03 §4.9` — envuelve `FilterPanel` (de S-F1.0) con badges de conteo por tab. `RentCard` replica `03 §4.9` — variante de `ProductCard` (de S-F1.0) para reservas, con banner condicional por `status`+`role` y acción por celda de la matriz `role×status` (más chica que `RentActionPanel`, botones inline). `DashboardRowGroup`: NUEVO, `<details>`/`<summary>` colapsable para las filas agrupadas de Activas/Finalizadas. `lib/rentDashboard.ts`: funciones puras `groupActiveRents(rents)`/`groupFinishedRents(rents)` que replican **exactamente** `RentServiceImpl.ACTIVE_ROW_ORDER` (`04 V4 §1`, orden `PENDING`/`APPROVED`/`PAYMENT_PENDING`/`RETURN_PENDING`) y el criterio de `RentData.isFinished()` para `confirmed`/`completed` — es la única lógica de agrupamiento del proyecto y se comparte entre las 2 pantallas de dashboard, un único set de tests.
- **Done-test:**
  ```bash
  npm run test -- rentDashboard.test.ts RentStatusBadge.test.tsx
  # → verde: dado un array de RentDto con estados mixtos, groupActiveRents/groupFinishedRents devuelven las filas en el orden y bucketing correcto (incluida fila vacía); un rent con finished=false y rentTo futura cae en 'confirmed', uno con rentTo pasada en 'completed'
  ```
  Manual: ninguna — este paso es 100% lógica pura + componentes visuales sin backend real todavía conectado (se conecta en S-F2.1/2).
- **Si falla:** si el orden de las filas de Activas no coincide con `RentStatus.java:11-22`, corregir la constante en `lib/rentDashboard.ts`, no inventar un orden alternativo "más lógico".

---

### S-F2.1 — `/dashboard/rents` (rol renter)

- **Depende de:** S-F2.0
- **Toca:** `routes/dashboard/RenterDashboardPage.tsx` (crear)
- **Qué hacer:** construir según `04 V4 §1`. `GET /rents?role=renter&filter={slug}&page={n}` — `filter` ∈ `activas|finalizadas|caducadas|rechazadas` (default `activas`). Cambiar de tab resetea `page=1`; cambiar de página conserva `filter`. Empty-state contextual: CTA "Ver catálogo" → `/products`. Tabs Activas no pagina (agrupa con `lib/rentDashboard.ts` de S-F2.0); Finalizadas sí pagina; Caducadas/Rechazadas grilla plana sin sub-tabs (no replicar sub-tabs de Rechazadas — verificado que el código actual no las tiene, pese a un plan histórico que las mencionaba).
- **Done-test:**
  ```bash
  npm run test -- RenterDashboardPage.test.tsx
  # → verde: cambiar de tab resetea page a 1 en la URL; tab sin ninguna reserva (totalCount===0) renderiza EmptyState con CTA "Ver catálogo" sin renderizar paginación
  ```
  Manual: 1) `rentStateError` (si viene de una transición fallida en la pantalla de manage) se muestra como toast global, no un `<span>` oculto.
- **Si falla:** no hay un endpoint dedicado a `tabCounts` por categoría en el contrato — la decisión (más simple que agregar un endpoint nuevo) es pedir las 4 combinaciones de `filter` con `page=1` y leer `X-Total-Count` de cada una para poblar los badges de las tabs; no inventar un conteo client-side sobre datos parciales.

---

### S-F2.2 — `/dashboard/received` (rol provider)

- **Depende de:** S-F2.0, S-F2.1 (comparte el mismo componente de página parametrizado por `role`)
- **Toca:** `routes/dashboard/ProviderDashboardPage.tsx` (crear)
- **Qué hacer:** construir según `04 V4 §2` — recomendado que ambas pantallas de dashboard compartan **un solo** componente de página parametrizado por `role: "renter"|"provider"` (mismo patrón que el JSP legacy hace vía `role`/`i18nPrefix`/`baseHref`); si se decide así, este paso extrae ese componente común a `components/RentDashboardView.tsx` y ambas páginas (`RenterDashboardPage`/`ProviderDashboardPage`) quedan como wrappers finos. `GET /rents?role=provider&filter=&page=`. Empty-state CTA "Publicar" → `/publish` (no "Ver catálogo"). Ningún `RentCard` de esta vista muestra el CTA de reseña (nunca pasar `reviewableRentIds`, o pasarlo vacío).
- **Done-test:**
  ```bash
  npm run test -- ProviderDashboardPage.test.tsx
  # → verde: el empty-state CTA apunta a /publish cuando role=provider; ningún RentCard incluye el botón de reseña aunque el mock traiga canReview:true; reusa los mismos tests de agrupamiento de rentDashboard.ts contra la función compartida
  ```
  Manual: ninguna adicional — pantalla espejo de S-F2.1.
- **Si falla:** si el `otherUser` de `RentDto` no cambia de nombre según rol (debe ser el renter para provider, el provider para renter), es un dato del propio DTO — verificar que el backend ya lo resuelve así, no invertirlo client-side.

---

### S-F2.3 — `/rents/:rentId` (gestión de reserva)

- **Depende de:** S-F1.3 (reusa `Lightbox`, `useClipboard`, `ConfirmModal`, `FeedbackModal`)
- **Toca:** `routes/rents/RentManagePage.tsx` (crear), `components/RentProgressStepper.tsx` (crear), `components/RentActionPanel.tsx` (crear), `components/RentStepSnapshot.tsx` (crear), `components/SelectedPickupSpot.tsx` (crear), `components/PaymentProofViewer.tsx` (crear), `lib/rentActions.ts` (crear)
- **Qué hacer:** construir según `04 V4 §3` completo — **el componente de estado más grande del proyecto**. `lib/rentActions.ts`: mapa tipado `(isProvider: boolean, rentStatus: RentStatus) → AccionesDisponibles` (TS `Record` que fuerza cubrir los 24 pares relevantes, sin fallback silencioso — ver `03 §4.9` nota sobre `rent-action-panel.tag`). **Todas las transiciones usan el mismo verbo `PATCH /rents/{id}`** con body distinto (tabla completa en `04 V4 §3` — 8 acciones; usar `{status:"PAYMENT_ACCEPTED"}`, el nombre real del enum de dominio — no `"ACTIVE"`, que no existe en `RentStatus`). Un `409` en cualquier `PATCH` muestra el toast `rent.flash.stateError` sin optimistic-update. `PaymentProofViewer`: intenta `<img>`, si el `Content-Type`/campo `paymentProofPdf` indica PDF, cae a un visor con zoom propio (no depender solo del evento `onError` si el campo está disponible). Snapshot de método de pago (`rentPaymentPreference`) determina la UI de `APPROVED` para el renter (`BOTH`→chooser, `CASH`/`BANK_TRANSFER` solo→bloque directo) — dato del rent, nunca se re-consulta el producto. Reply del provider a la reseña: `PATCH /reviews/{id} {reply}` (atributo de la review, no sub-recurso de acción).
- **Done-test:**
  ```bash
  npm run test -- RentManagePage.test.tsx lib/rentActions.test.ts
  # → verde: para cada uno de los 24 pares (isProvider, rentStatus) relevantes el mapa devuelve el set correcto de acciones; un PATCH con 409 muestra el toast y no optimistic-update; el chooser BOTH alterna bloques sin request; un archivo >10MB es rechazado antes del POST a /images
  ```
  Manual: 1) copiar email/CBU usa `useClipboard` (fallback HTTP-safe funcionando con `isSecureContext=false`). 2) lightbox del comprobante y de fotos de reseña son instancias independientes de `Lightbox` (de S-F1.3) sin interferir. 3) el link `_links.review` ausente no dispara ningún `GET /reviews/{id}` (evita 404 innecesario).
- **Si falla:** si el mapa de acciones no cubre alguno de los 12 valores de `RentStatus`, el compilador TS debe fallar (es la garantía buscada) — completar la rama faltante, no silenciarla con un `default`.

---

### S-F2.4 — `/rents/:rentId/review`

- **Depende de:** S-F2.3 (reusa `useFileUpload` de S-F1.6)
- **Toca:** `routes/rents/RentReviewPage.tsx` (crear), `components/StarRatingInput.tsx` (crear)
- **Qué hacer:** construir según `04 V4 §4`. Redirect client-side a `/rents/:rentId` si `canReview===false` (equivalente al redirect server-side actual). `StarRatingInput`: 5 estrellas, estado `hoverValue` separado del `value` confirmado. Fotos: flujo de 2 pasos — cada archivo por `POST /images` → array de `imageIds` → `POST /rents/{id}/reviews {rating, comment?, imageIds?}` (nunca multipart directo al recurso de review, a diferencia del MVC legacy). Éxito (`201`) → navega a `/rents/:rentId` con toast (no depende de query param persistente). Errores de validación **no** navegan, re-renderizan el mismo form.
- **Done-test:**
  ```bash
  npm run test -- RentReviewPage.test.tsx StarRatingInput.test.tsx
  # → verde: seleccionar la estrella N asigna rating=N para los 5 valores; un 6º archivo de foto es rechazado client-side; tras un 201, hubo N llamadas a POST /images antes del POST /rents/{id}/reviews, y 0 llamadas previas cuando reviewImages=[]
  ```
  Manual: 1) el botón de submit no muestra spinner (paridad deliberada, `data-no-spinner` de hoy).
- **Si falla:** `canReview` se deriva **server-side** y viaja embebido en `RentManageDto` (decisión: es un hecho de negocio ya calculado, igual que `stale`/`missingPublishPrerequisites`, nunca recalculado en el cliente) — si no viene en la respuesta real, es un bug de implementación del DTO en backend Ola 2, no motivo para inferirlo con una regla de fecha/estado en el front.

**✅ S-F2.CHECK:** las 4 pantallas de reservas de Ola 2 cubren el ciclo completo request→accept→pay→return→review contra el backend real, sin ningún endpoint de acción fuera de `PATCH /rents/{id}` y `POST/PATCH /reviews`.

---

## OLA 3 — Admin (products/reports/locations/actions) + my-listings reports

### S-F3.0 — Componentes compartidos de Ola 3: `AdminReportItem`, `ReportsSubTabs`, filtros diferidos

> ⚠ **G-01 (2026-07-25):** los componentes de este paso que existan en el port `rts-react` se **adaptan** desde `.design-sync/rts-react/src/components/` aplicando el delta de [`_ANEXO-reconciliacion-port.md`](_ANEXO-reconciliacion-port.md) (§2 delta estándar, §3 inventario por componente) — **no se crean de cero**. Solo los componentes del anexo §4 son creación nueva.

- **Depende de:** S-F2.CHECK, B3.3.CHECK
- **Toca:** `components/AdminReportItem.tsx` (crear), `components/AdminReportsListModal.tsx` (crear), `components/ReportsSubTabs.tsx` (crear), `components/ExpandableText.tsx` (crear), `hooks/useDeferredFilters.ts` (crear)
- **Qué hacer:** `AdminReportItem` replica `03 §4.10` — fuente única de "un reporte en una lista", con `showProduct`/mapas de imagen por id ya resueltos del DTO (no N+1 client-side). `AdminReportsListModal` replica `03 §4.10` — modal grande/scrollable envolviendo una lista de `AdminReportItem`. `ReportsSubTabs`: NUEVO, nav interna Dashboard/Repetidos reusada en S-F3.2/S-F3.3. `ExpandableText` replica `03 §4.10` — mide overflow real con `ref`+`useLayoutEffect` (`scrollHeight>clientHeight`) antes de mostrar el toggle "ver más" (no mostrarlo si el texto no desborda). `useDeferredFilters`: hook único que reemplaza el patrón `admin-filters.js`/`window.initAdminFilters` (`03 §5.1`) — estado de filtros derivado de `useSearchParams`, array de "chips activos", flag `dirty` cuando hay cambios sin aplicar; se reusa en S-F3.1 (products), S-F3.2 (reports) y S-F3.7 (actions).
- **Done-test:**
  ```bash
  npm run test -- useDeferredFilters.test.ts ExpandableText.test.tsx
  # → verde: remover un chip de filtro no dispara fetch hasta "Aplicar" (marca dirty); ExpandableText no muestra el toggle cuando el contenido medido no excede el clamp
  ```
  Manual: ninguna — paso de infraestructura compartida, se verifica en uso dentro de S-F3.1+.
- **Si falla:** si `useDeferredFilters` resetea `page` incorrectamente al aplicar, revisar que solo lo hace al confirmar "Aplicar", no en cada tecleo (paridad con `admin-filters.js`).

---

### S-F3.1 — `/admin/products`

- **Depende de:** S-F3.0
- **Toca:** `routes/admin/AdminProductsPage.tsx` (crear), `components/AdminProductStatusMenu.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §2`. `GET /products?status=&category=&titleQuery=&providerQuery=&page=` (admin-only, excluye `DELETED` de las opciones de filtro). `AdminProductStatusMenu`: `DELETED`→pill estática, `UNDER_REVIEW`→link a `/admin/reports/by-product/{id}`, resto→dropdown Resume/Pausar/Eliminar con `ConfirmModal` re-temático por tono (warning/danger). Click en la fila navega al detalle salvo click en celda de status/acciones (`closest()`-guard). `useDeferredFilters` (de S-F3.0) para el patrón "staged chips + Aplicar".
- **Done-test:**
  ```bash
  npm run test -- AdminProductsPage.test.tsx
  # → verde: construcción del query string preserva filtros aplicados y resetea page=1 al aplicar uno nuevo; el pill de status renderiza la variante correcta (estática/link/dropdown); pause/delete disparan el verbo correcto solo tras confirmar
  ```
  Manual: 1) click en cualquier celda de status/acciones no navega a la fila.
- **Si falla:** ninguna alternativa — endpoint documentado 1:1 en `01 §5 Ola 1`.

---

### S-F3.2 — `/admin/reports`

- **Depende de:** S-F3.0
- **Toca:** `routes/admin/AdminReportsPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §3`. `GET /reports?status=&reason=&product=&reporter=&from=&to=&page=` (mapeo de nombres: `productQuery→product`, `reporterQuery→reporter`, `fromDate→from`, `toDate→to`). `DateRangePicker` (de S-F1.2) con `filterModes`. Validación client-side espejo de `@PastOrPresentDate`/`@ValidDateRange` (rango inválido se descarta silenciosamente server-side — replicar la validación para no confundir al usuario con un filtro ignorado). Chip de fecha con 4 variantes de texto (exacta/rango/solo-desde/solo-hasta). Avatares/covers vienen ya resueltos en el DTO (sin mapas construidos client-side).
- **Done-test:**
  ```bash
  npm run test -- AdminReportsPage.test.tsx
  # → verde: el chip de fecha muestra el texto correcto para las 4 combinaciones; cambiar un filtro resetea la página a 1 preservando los demás; empty state alterna entre "sin reportes" y "sin resultados filtrados"
  ```
  Manual: ninguna adicional.
- **Si falla:** si un rango de fecha futura no se descarta silenciosamente (da 500), es bug de backend Ola 3 — no ocultarlo con un try/catch client-side.

---

### S-F3.3 — `/admin/reports/repeated`

- **Depende de:** S-F3.0, S-F3.2 (reusa `ReportsSubTabs`)
- **Toca:** `routes/admin/AdminReportsRepeatedPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §4`. `GET /reports?groupBy=product` (leaderboard productos) y `GET /reports?groupBy=provider` (leaderboard proveedores) — ambos valores del mismo query param `groupBy` (`04 §2 D-22`, contrato cerrado, no un endpoint separado). Fila `#1` con estilo especial. 2 CTAs por fila: modal de detalle (`AdminReportsListModal` de S-F3.0) y, solo en el leaderboard de productos, botón a `/admin/reports/by-product/{id}`.
- **Done-test:**
  ```bash
  npm run test -- AdminReportsRepeatedPage.test.tsx
  # → verde: la pantalla pide GET /reports?groupBy=product y GET /reports?groupBy=provider por separado; el primer elemento de cada leaderboard recibe el estilo top; el modal de una fila muestra exactamente los reportes de esa fila; los 3 casos de empty state (ninguno/solo productos/solo proveedores) renderizan el mensaje correcto
  ```
  Manual: ninguna adicional.
- **Si falla:** si `?groupBy=provider` responde con un shape distinto al de `?groupBy=product`, es un bug de implementación del backend Ola 3 (`04 §2 D-22` ya fija el nombre del valor) — no sustituirlo por otro nombre de query param.

---

### S-F3.4 — `/admin/reports/by-product/:productId`

- **Depende de:** S-F3.0, S-F1.0 (reusa `ProductCard`)
- **Toca:** `routes/admin/AdminReportsByProductPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §5`. `GET /products/{id}` + `GET /reports?product={id}&page=`. El resumen del producto (`pendingCount`/`resolvedCount`/`rejectedCount`/`countByReason`/`firstReportedAt`/`lastReportedAt`) **no** requiere un endpoint aparte: viaja como MIME **decorated** sobre la misma `GET /reports?product={id}` — el cliente lee los agregados de los headers `X-Rent-Slopes-*` (mismo patrón que `averageRating` en el detalle de producto, `04 §2 D-19`), nunca recalculados client-side sobre la página parcial. Conflicto de interés: `ReportDto` (vista ADMIN) trae el campo derivado **`conflictOfInterest: boolean`** (el admin autenticado es provider del producto, `04 §2 D-21`) — si es `true`, **todos** los campos del bulk-form quedan deshabilitados + banner de advertencia, sin decodificar el JWT client-side para inferirlo. El backend igual deniega con 403 (`@PreAuthorize` real) como defensa en profundidad. Bulk resolve = **N × `PATCH /reports/{id}`** (nunca un PATCH filtrado global, `00 §9 R12b`) — tolerar éxito parcial y refrescar mostrando cuántos se resolvieron. Checkbox `confirmed` bloquea el submit hasta marcarse.
- **Done-test:**
  ```bash
  npm run test -- AdminReportsByProductPage.test.tsx
  # → verde: el resumen (pendingCount/countByReason/etc.) se lee de los headers X-Rent-Slopes-* de la respuesta de GET /reports?product={id}, no de un segundo endpoint; el bulk-resolve dispara exactamente un PATCH por cada reporte pendiente visible; el checkbox confirmed bloquea el submit; cuando reportDto.conflictOfInterest es true ningún input del bulk-form es interactivo; pendingCount===0 reemplaza el panel por el callout de éxito
  ```
  Manual: 1) `page` de la lista de reportes se preserva en un hidden field del bulk-form (no salta a página 1 tras un error de validación).
- **Si falla:** si `@PreAuthorize` del backend ya deniega el bulk-resolve al admin-provider con 403, la UI igual debe deshabilitar antes de intentar leyendo `conflictOfInterest` (defensa en profundidad de UX, no solo depender del 403, `04 §2 D-21`).

---

### S-F3.5 — `/admin/reports/:reportId`

- **Depende de:** S-F3.0
- **Toca:** `routes/admin/AdminReportDetailPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §6`. `GET /reports/{id}` + `GET /products/{id}` (manejar 404 del producto con estado "no disponible", sin romper la pantalla). Hero de 4 estados (`conflict`/`start`/`active`/`terminal`) computado client-side desde `status`+`product.status`+`report.conflictOfInterest` (mismo campo derivado que S-F3.4, `04 §2 D-21`). `POST /reports/{id}/conversation {text}` para preguntar (el endpoint envuelve los campos singulares actuales como lista de ≤2 mensajes, sin migración de schema — `04 §2 D-23`; tratar la respuesta como array de 0-2 elementos, contrato ya listo para N). `PATCH /reports/{id} {resolution, reason}` para resolver; **iniciar revisión** = `PATCH /products/{id} {status:"UNDER_REVIEW", reportId}` (B3.3.5b — el estado es del producto, `01 §5 Ola 3`). **Timeline lateral:** `GET /admin-actions?report={id}` (`04 §2 D-20`) — el scope producto+provider+report ya viene armado server-side, sin necesidad de mergear múltiples fuentes client-side. Newest-first, creación del reporte siempre al final.
- **Done-test:**
  ```bash
  npm run test -- AdminReportDetailPage.test.tsx
  # → verde: la lógica de selección del hero cubre las 5 combinaciones de estado; el botón "preguntar" no abre confirmación con menos de 10 caracteres; resolve requiere resolution seleccionado antes de habilitar submit; con report.conflictOfInterest=true los inputs de resolve/ask están deshabilitados; el timeline se carga con GET /admin-actions?report={id} y ordena newest-first con la creación del reporte al final
  ```
  Manual: 1) sección "Ask provider" solo visible si `PENDING && !adminQuestion && product existe`.
- **Si falla:** si `GET /admin-actions?report={id}` no devuelve el historial completo esperado (creación + acciones de moderación), es un bug de backend Ola 3 en la implementación del filtro `report` (`04 §2 D-20` ya fija el contrato) — no inventar un merge client-side de múltiples fuentes no documentadas.

---

### S-F3.6 — `/admin/locations`

- **Depende de:** S-F3.0
- **Toca:** `routes/admin/AdminLocationsPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §7`. `GET /locations?status=PENDING` (admin-only) + `GET /locations` (activas). Approve: `PATCH /locations/{id} {status:"ACTIVE", slug}` — el form de approve va **embebido por fila**, un error de validación en una fila no afecta a las demás. Reject: `PATCH /locations/{id} {status:"REJECTED"}`, sin `ConfirmModal` previo (submit directo). Alta directa admin: `POST /locations {city, region, slug, status:"ACTIVE"}` (nombres de campo del contrato — **nunca** `cityName`/`countryRegion`, que son solo los nombres del form MVC legado; `04 §2 D-09` fija `{city, region}` + `slug`/`status` para la variante admin, `01 §5 Ola 3`).
- **Done-test:**
  ```bash
  npm run test -- AdminLocationsPage.test.tsx
  # → verde: el error de validación de slug en una fila pendiente no afecta a las demás; reject dispara PATCH sin modal previo; el form de alta envía {city, region, slug, status} y valida esos 3 campos antes de habilitar submit
  ```
  Manual: 1) locations activas se muestran como grid de tiles, no tabla.
- **Si falla:** si el `POST /locations` de alta admin rechaza `{city, region, slug, status}`, revisar que el mapeo del submit no reintrodujo los nombres del form legado (`cityName`/`countryRegion`) — `04 §2 D-09` ya fija el contrato, no hay variante alternativa que probar.

---

### S-F3.7 — `/admin/actions`

- **Depende de:** S-F3.0
- **Toca:** `routes/admin/AdminActionsPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §8`. `GET /admin-actions?actionType=&actor=&from=&to=&page=` (mapeo `actorQuery→actor`, `fromDate→from`, `toDate→to`). `useDeferredFilters` (de S-F3.0). Columna "razón": clamp a 2 líneas con toggle "ver más/ver menos" que **solo aparece si el texto realmente desborda** — usar `ResizeObserver`/medición post-mount (no un chequeo fijo en el primer render, por si una web-font tardía cambia el layout). Fallback de 2 niveles si no hay `reason`: clave `admin.action.reason.auto.{actionType}` → si tampoco existe, em-dash.
- **Done-test:**
  ```bash
  npm run test -- AdminActionsPage.test.tsx
  # → verde: el toggle "ver más" solo se muestra cuando el texto excede el clamp (mock de altura); el fallback de razón auto-generada cae al em-dash cuando no hay reason ni key de auto-reason; cambiar actionType resetea page a 1
  ```
  Manual: ninguna adicional.
- **Si falla:** si el toggle aparece siempre (independiente del overflow real), revisar que la medición usa `scrollHeight`/`clientHeight` reales del DOM montado, no un valor estimado.

---

### S-F3.8 — `/my-listings/reports`

- **Depende de:** S-F1.0
- **Toca:** `routes/my-listings/MyListingsReportsPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §9`. `GET /reports?awaitingProviderResponse=true&page=` (scoped al provider autenticado, sin `@PreAuthorize` de recurso individual — el JWT resuelve el `providerId`). Toast de éxito tras volver de responder se dispara directo sobre la respuesta `201`/`200` de `POST /reports/{id}/conversation` (pantalla S-F3.10), sin depender de flash+redirect.
- **Done-test:**
  ```bash
  npm run test -- MyListingsReportsPage.test.tsx
  # → verde: empty state se muestra cuando reports está vacío; la paginación preserva la ruta base sin filtros adicionales
  ```
  Manual: ninguna adicional.
- **Si falla:** ninguna alternativa — pantalla de solo lectura simple.

---

### S-F3.9 — `/my-listings/products/:productId/reports`

- **Depende de:** S-F1.0, S-F3.0 (reusa `ProductCard`, `ExpandableText`)
- **Toca:** `routes/my-listings/ProductReportsPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §10`. `GET /products/{id}` (ownership vía guard) + `GET /reports?product={id}&page=` (misma URN que admin, payload filtrado por rol: **nunca** identidad del reportante ni motivo/comentarios originales). Callout de privacidad siempre visible, incluso con lista vacía. Timeline **oldest-first** por reporte (al revés de la vista admin — no invertir accidentalmente el orden al reusar código de S-F3.5). CTA "responder" solo bajo las 3 condiciones exactas (`PENDING && adminQuestion existe && !providerResponse`).
- **Done-test:**
  ```bash
  npm run test -- ProductReportsPage.test.tsx
  # → verde: el timeline se ordena oldest-first (a diferencia de la vista admin); el CTA "responder" solo se muestra bajo las 3 condiciones exactas; el callout de privacidad se renderiza siempre, incluso con reports vacío
  ```
  Manual: ninguna adicional.
- **Si falla:** si el timeline sale newest-first por reusar sin cuidado la lógica de S-F3.5, invertir el orden explícitamente en este componente (no compartir la misma función de ordenamiento entre ambas pantallas).

---

### S-F3.10 — `/my-listings/reports/:reportId`

- **Depende de:** S-F3.9
- **Toca:** `routes/my-listings/ReportRespondPage.tsx` (crear)
- **Qué hacer:** construir según `04 V5 §11`. `GET /reports/{id}` (scoped a provider) + `GET /products/{id}` (preview, puede faltar si borrado). `POST /reports/{id}/conversation {text: response}`. `ConfirmModal` gatea el submit solo si el textarea ya tiene ≥10 caracteres. `409` (ya respondido/resuelto entre que se abrió la pantalla y se envió) → callout de conflicto **inline sin navegar**, no redirect.
- **Done-test:**
  ```bash
  npm run test -- ReportRespondPage.test.tsx
  # → verde: el botón "responder" no abre el confirm-modal con menos de 10 caracteres; un 409 muestra el callout de conflicto sin navegar fuera de la pantalla; un submit exitoso navega a /my-listings/reports con toast de éxito
  ```
  Manual: ninguna adicional.
- **Si falla:** si el 409 navega en vez de quedarse inline, revisar que el manejo de error del `POST /reports/{id}/conversation` no usa el mismo interceptor genérico de "error fatal → ErrorPage" — este caso es un conflicto de negocio recuperable, no un error de sistema.

**✅ S-F3.CHECK:** las 10 pantallas admin/moderación de Ola 3 cargan datos reales scoped por rol (provider nunca ve PII vedada), y ningún `PATCH`/`DELETE` de bulk-resolve apunta a un filtro en vez de a un id.

---

## i18n, cache, tests transversales, purga final

### S-G.1 — Generar bundles `es.json`/`en.json`/`fr.json` desde `messages*.properties`

- **Depende de:** S-F0.CHECK
- **Toca:** `i18n/es.json` (crear), `i18n/en.json` (crear), `i18n/fr.json` (crear)
- **Qué hacer:** migrar según `03 §6.6` — namespace = prefijo de dominio (`03 §6.2`), excluyendo las ~35 claves de Bean Validation (`NotBlank.*`/`Size.*`/`NotNull.*`/...) y las ~228 de `email.*` (quedan exclusivamente en backend, `03 §6.5`/`§6.6`). Convertir las **6 claves `{0,choice,...}`** (`catalog.count`, `catalog.days`, `myListings.stale.banner.title`, `dashboard.counter.noun`, `reviews.count`, `admin.reports.repeated.count`) a pares `_one`/`_other` de i18next (`03 §6.3`) — verificar visualmente que el string de cada rama coincide con el original (la rama `0#` de `catalog.count`/`reviews.count` se colapsa a `_other` con `count=0`, no requiere `_zero`). Convertir toda interpolación `{0}`/`{1}` a `{{var}}` nombrado (`03 §6.4`) — nombrar cada placeholder leyendo el sitio de uso real (no hay mapeo automático). `enum.*` (93 claves) migra tal cual — la SPA sigue resolviendo `t('enum.category.' + value)` sobre el `.name()` crudo del DTO.
- **Done-test:**
  ```bash
  node -e "const es=require('./frontend/src/i18n/es.json'); console.log(Object.keys(es).length)"
  # → un número > 0; comparar manualmente que ninguna clave de validation.*/NotBlank.*/email.* está presente
  npm run test -- i18n.test.ts
  # → verde: catalog.count_one/_other producen el mismo texto que las ramas 1#/1< del choice original para count=1 y count=5
  ```
  Manual: 1) abrir `es.json` y confirmar que las 6 claves choice tienen su par `_one`/`_other`. 2) confirmar que `fr.json` tiene la misma cantidad de keys que `es.json`/`en.json` (paridad, igual que hoy en los `.properties`).
- **Si falla:** si una clave de interpolación queda con `{0}` sin convertir, buscar el sitio de uso real (grep del código JSP fuente citado en `03 §6.4`) para nombrar el placeholder correctamente — no adivinar el nombre.

---

### S-G.2 — Wiring `react-i18next` + `<html lang>` + `Accept-Language`

- **Depende de:** S-G.1
- **Toca:** `i18n/index.ts` (crear), `components/LangToggle.tsx` (editar — conectar `i18n.changeLanguage`), `api/client.ts` (editar — confirmar el header ya seteado en S-C)
- **Qué hacer:** inicializar `react-i18next` con los 3 bundles de S-G.1. Efecto que setea `document.documentElement.lang = i18n.language` en cada `languageChanged` (`03 §7.1` — colapsa las 43 declaraciones por-JSP del proyecto legacy a una sola línea reactiva). Completar el `onChange` de `LangToggle` (dejado como TODO en S-F0.0) para llamar `i18n.changeLanguage(code)` y persistir en `localStorage`. Confirmar que `api/client.ts` (de S-C) manda `Accept-Language: i18n.language` en cada request — el backend localiza los `ErrorDto` con ese header, no con `LocaleContextHolder`.
- **Done-test:**
  ```bash
  npm run test -- i18n-wiring.test.tsx
  # → verde: cambiar el idioma actualiza document.documentElement.lang y persiste en localStorage; el siguiente request de axios lleva el header Accept-Language actualizado
  ```
  Manual: 1) cambiar idioma con `LangToggle` en cualquier pantalla ya migrada → los textos cambian sin recargar la página. 2) forzar un 400 de validación con el idioma en `fr` → el mensaje de error del campo llega en francés (confirma que el backend usa `Accept-Language`, no el locale del actor).
- **Si falla:** si el mensaje de error no cambia de idioma, revisar que el `ConstraintViolationMapper` del backend (pieza de backend) usa `Accept-Language` y no `LocaleContextHolder.getLocale()` (R41) — no es un bug del front si el backend ignora el header.

---

### S-G.3 — Barrido final de textos hardcodeados

- **Depende de:** S-F3.CHECK, S-G.2
- **Toca:** ninguno nuevo — revisión/edición puntual de cualquier `routes/**/*.tsx`, `components/**/*.tsx` con texto literal
- **Qué hacer:** grep de strings JSX literales fuera de `t(...)` en `frontend/src/{routes,components}` — incluye `aria-label`, `alt`, `title`, `document.title` por ruta (`03 §7.1`/`§7.2`/`§7.3`). Cualquier hallazgo se reemplaza por una clave de `i18n/*.json` (agregarla a los 3 bundles si falta).
- **Done-test:**
  ```bash
  grep -rEn '>[A-ZÁÉÍÓÚÑa-záéíóúñ]{4,}[^{]*<' frontend/src/routes frontend/src/components | grep -v "t('" | grep -v "t(\"" 
  # → 0 líneas (o solo falsos positivos justificados y documentados inline)
  ```
  Manual: ninguna — chequeo puramente estático.
- **Si falla:** cada línea que matchea el grep es un texto hardcodeado real — mover a i18n, no silenciar el grep con un `.eslintignore` amplio.

---

### S-H.1 — Cache no condicional + file-revving para `/assets/*`

- **Depende de:** S-E.CHECK
- **Toca:** `webapp/src/main/webapp/WEB-INF/web.xml` (editar — filtro de cache), `webapp/src/main/java/.../config/UnconditionalCacheFilter.java` (crear)
- **Qué hacer:** implementar según `02 Fase H` + `00 §10 R35/R36`. Vite ya hashea nombres (`main.<hash>.js`, desde S-B) — file-revving resuelto. Agregar `UnconditionalCacheFilter` (o resource handler con `setCachePeriod`) que setea `Cache-Control: public, max-age=<mucho>, immutable` **solo** sobre `/assets/*`. `index.html` explícitamente **no** cacheado agresivo (`Cache-Control: no-cache`) porque referencia los nombres hasheados — sin esto, un deploy nuevo serviría JS viejo indefinidamente.
- **Done-test:**
  ```bash
  mvn clean package && cd webapp && mvn jetty:run
  ASSET_JS=$(ls target/*/assets/*.js 2>/dev/null | head -1 || ls ../frontend/dist/assets/*.js | head -1)
  ASSET_NAME=$(basename "$ASSET_JS")
  curl -I "http://localhost:8080/assets/${ASSET_NAME}" | grep -i cache-control
  # → Cache-Control: public, max-age=..., immutable
  curl -I http://localhost:8080/index.html | grep -i cache-control
  # → Cache-Control: no-cache (o ausencia de immutable/max-age largo)
  ```
  Manual: ninguna adicional — verificable 100% por curl.
- **Si falla:** si `/assets/*` no lleva el header, revisar que el filtro está mapeado exactamente a ese `url-pattern` en `web.xml` y no colisiona con el `servlet-mapping` de `S-E.1`.

---

### S-H.2 — `ETag` para `/api/images/{id}`

- **Depende de:** S-H.1, B3.0.CHECK (el endpoint de imágenes ya existe)
- **Toca:** el recurso JAX-RS de imágenes (pieza de backend — verificar con `ETag`/`EntityTag` de Jersey)
- **Qué hacer:** según `00 §10 R37/R38` — las imágenes de BD son **editables** (foto de perfil, imágenes de producto), así que **no** pueden usar cache inmutable plano. Setear `ETag` (hash del contenido o `updatedAt`) en la respuesta de `GET /images/{id}` y honrar `If-None-Match` → `304`. El cliente (axios) **no** debe pisar el cache del server con `Cache-Control: no-cache` manual en el request.
- **Done-test:**
  ```bash
  curl -I http://localhost:8080/api/images/1 | grep -i etag
  # → ETag: "..."
  curl -I -H 'If-None-Match: "<mismo-etag>"' http://localhost:8080/api/images/1
  # → 304 Not Modified
  ```
  Manual: 1) reemplazar la foto de perfil (S-F0.6) → el `ETag` de esa imagen cambia y el navegador vuelve a descargarla (no queda una imagen vieja cacheada indefinidamente).
- **Si falla:** si el `ETag` no cambia tras editar la imagen, revisar que se calcula sobre el contenido/timestamp real, no un valor estático por id.

---

### S-I.1 — Tests transversales restantes (parser `Link`, interceptor 401→refresh, mapeo `ErrorDto`)

- **Depende de:** S-F3.CHECK
- **Toca:** `api/links.test.ts` (crear si no existe ya de S-C), `api/client.test.ts` (crear), `lib/errorMapping.ts` (crear), `lib/errorMapping.test.ts` (crear)
- **Qué hacer:** cubrir los 3 transversales de `02 Fase I` que no quedaron ya cubiertos por los tests por-pantalla: (1) `parseLinkHeader` con distintos headers `Link` reales (1 página, N páginas, sin `rel=prev`/`next` en los extremos); (2) el interceptor de `api/client.ts` — un 401 dispara refresh y reintenta el mismo request exactamente una vez (no un loop infinito si el refresh también falla), un 403 **no** dispara refresh; (3) `lib/errorMapping.ts` — función pura que traduce un array `ErrorDto[]` a un `Record<field, message>` reusada por **todos** los forms de la app (evita que cada pantalla reimplemente el mapeo).
- **Done-test:**
  ```bash
  npm run test -- api/links.test.ts api/client.test.ts lib/errorMapping.test.ts
  # → verde: parseLinkHeader cubre página única/N páginas/extremos; 401→refresh→retry ocurre una sola vez y un refresh fallido limpia tokens y redirige a /login; 403 nunca dispara refresh; errorMapping mapea field→message 1:1 incluyendo paths con índice (specialPrices[0].priceTo)
  ```
  Manual: ninguna — 100% lógica, sin DOM.
- **Si falla:** si el interceptor reintenta en loop ante un refresh que sigue fallando, agregar el guard `_retried` (ya presente en el snippet de `02 §C.1`) — no lo omitir.

---

### S-I.2 — Corrida completa verde (frontend + backend)

- **Depende de:** S-I.1, S-G.3, S-H.2, S-F3.CHECK
- **Toca:** ninguno — solo verificación
- **Qué hacer:** correr la batería completa de tests de ambos lados del proyecto y confirmar 0 rojos antes de pasar a la purga final.
- **Done-test:**
  ```bash
  mvn test                          # persistence + services siguen verdes (R47 — nada de estas capas se tocó)
  cd frontend && npm run test       # todos los *.test.ts/*.test.tsx de S-F0…S-F3 + S-G + S-H en verde
  npm run build                     # dist/ se genera sin errores de TS
  ```
  Manual: ninguna — es el gate antes de `FIN.1`.
- **Si falla:** identificar si el rojo es de un test de pantalla (volver al paso `S-Fx.y` correspondiente) o de un transversal (`S-I.1`) — no forzar un `--passWithNoTests` ni saltear un archivo rojo.

---

### FIN.1 — Purga MVC/JSP + WAR final + checklist de defensa

- **Depende de:** S-I.2, S-H.2, S-G.3 (todo lo anterior de esta pieza) — y de que las piezas de backend (B0-B3.3) y SPA-foundation (S-A…S-E) también estén en `CHECK`
- **Toca:** `webapp/src/main/webapp/WEB-INF/views/**` (borrar), `webapp/src/main/webapp/WEB-INF/tags/**` (borrar), `webapp/src/main/webapp/css/**` (borrar los archivos ya portados a `03`/componentes React; conservar solo lo que la SPA siga sirviendo como assets estáticos si aplica), `webapp/src/main/java/.../config/WebConfig.java` (editar — eliminar la "muere-lista" de `01 §2.5`: `@EnableWebMvc`, `implements WebMvcConfigurer`, `viewResolver()`, `multipartResolver()`, `extendMessageConverters()`, `addInterceptors()`, override `getValidator()`), `webapp/src/main/java/.../controller/**` (borrar los `@Controller` MVC ya reemplazados por recursos JAX-RS — mantener solo lo que `01` no haya migrado si el corte fue parcial)
- **Qué hacer:** ejecutar la purga **solo** si el corte de esta entrega cubre las 4 olas completas (si el corte real quedó en Ola 0-3 sin Ola 4+, dejar vivas las JSPs de las pantallas no migradas y documentarlo — no borrar cobertura funcional viva). Confirmar que `WebConfig` conserva exactamente lo listado como "sobrevive" en `01 §2.5` (`dataSource`, `entityManagerFactory`, `transactionManager`, `messageSource`, `validator()`, `flyway`, `passwordEncoder`, `objectMapper()`, `mailSender`, `taskExecutor`, `propertySourcesPlaceholderConfigurer`, y las anotaciones `@EnableTransactionManagement`/`@EnableAsync`/`@EnableScheduling`). Recorrer y tildar el checklist completo de `00 §13`.
- **Done-test:**
  ```bash
  mvn clean package                              # UN solo WAR con SPA + API integrados (R46)
  find webapp/src/main/webapp/WEB-INF/views -type f | wc -l   # → 0 (o solo las de pantallas explícitamente fuera del corte)
  grep -c "DispatcherServlet" webapp/src/main/webapp/WEB-INF/web.xml   # → 0
  cd webapp && mvn jetty:run
  # navegar toda la app por la UI: login, catálogo, publicar, reservar, aceptar, pagar, devolver, reseñar, admin — cero JSPs, cero 500 inesperados
  ```
  Manual: recorrer el checklist de `00 §13` línea por línea y tildar cada ítem contra el estado real del código (no contra la intención).
- **Si falla:** si `mvn clean package` rompe tras borrar un `@Controller`, verificar que ningún recurso JAX-RS de `01` dependía de una clase compartida con el controller borrado (extraerla a un helper común antes de borrar, no restaurar el controller entero).
