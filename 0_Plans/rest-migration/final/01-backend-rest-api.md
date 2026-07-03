# 01 — Backend: API REST (Jersey + JWT + DTOs + ExceptionMappers + rollout)

> **Qué es esto.** El plan del **backend** de la entrega final: convertir los ~70 endpoints Spring MVC (`ModelAndView`→JSP) en una **API REST (Jersey/JAX-RS)** stateless con JWT, DTOs con HATEOAS y `ExceptionMapper`s. Mezcla **teoría** (para defender el diseño) con **pasos concretos y checkpoints**. Las **reglas** viven en [`00-decisiones-y-convenciones.md`](00-decisiones-y-convenciones.md) — acá está el **cómo**, y se cita `00 §X` en vez de repetir.
>
> **Regla madre:** Jersey reemplaza **solo controllers**. `services`, `persistence` (JPA/Hibernate, patrón 1+1, clamp en el DAO), `models`, Spring Security (motor de authz), `MessageSource`, transacciones → **intactos**.
>
> **Consumidor:** la SPA de [`02-react-spa.md`](02-react-spa.md). El contrato de esta API es lo que ese plan consume.

---

## 0. Piezas del repo que se reusan sin tocar (con refs reales)

Verificado sobre `main` (HEAD `04813204`). No reinventar nada de esto:

| Pieza | Archivo | Rol en la API |
|---|---|---|
| Patrón 1+1 + clamp | `persistence/.../ProductJpaDao.java` (`findByCriteria` L364+, `JOIN FETCH` L499-503, `Pagination.clamp` L165/213/529) | La paginación REST solo traduce `Page<T>` → header `Link` |
| 5 access handlers | `webapp/.../auth/{Product,Rent,Report,Image,PickupSpot}AccessHandler.java` | `@PreAuthorize` en los recursos, **verbatim** (son agnósticos de sesión vs token) |
| `AuthUser` / `UserDetailsService` | `webapp/.../auth/` | El filtro JWT rehidrata el `AuthUser` vía `loadUserByUsername(email)` |
| 26 excepciones de dominio | `service-contracts/.../services/exceptions/` | → `ExceptionMapper`s (§4) |
| Flujos de token | `services/.../{PasswordResetServiceImpl, EmailVerificationServiceImpl}.java`, `UserServiceImpl` (`inviteAdmin` L571, `selfReactivate` L542) | Backend del patrón "token = contraseña temporal" (`00 §7`) |
| Validators + contratos | `webapp/.../validation/` (`PasswordsMatching`, `HasPickupSpotSelection`, `PriceRangeBounds`, …) | Los DTOs implementan las **mismas interfaces** que los forms |
| `ObjectMapper` (Jackson + JavaTimeModule) | `WebConfig.objectMapper()` L172-190 | Reusar la **misma** config para el JSON provider de Jersey |
| i18n | `webapp/src/main/resources/i18n/` (`messages`, `_en`, `_es`, `_fr` — **`_fr` está completo**, sin gap) | El backend localiza **solo errores** por `Accept-Language`; los bundles van a la SPA |

**Limpieza oportuna** (la detectó el mapeo del repo, hacerla al pasar por §4):
- `CurrentPriceNotFoundException` y `EmailAlreadyUsedException` → **código muerto** (nunca se lanzan). Borrar, no mapear.
- `VerificationCooldownException` hoy cae al catch-all → **500**; darle mapper **409**. `InvalidEmailException` es guard interno de `EmailServiceImpl` (no llega a la web).

---

## 1. Teoría REST para defender (lo mínimo que hay que poder explicar)

La defensa pregunta *por qué*, no solo *qué*. Resumen defendible (detalle y fuentes en `00`):

- **¿Qué hace que una URL sea una URN?** Identifica **un recurso**, no una acción ni un filtro ni "el yo". Por eso `/books/bestRated`, `/api/users/top-rated`, `/api/user`, `/users/email/{email}` **no** son recursos: son filtros/acciones/dependientes-del-caller. El *litmus test*: si `POST /books/bestRated` ("creá un best-rated") no tiene sentido, no es recurso. *(00 §1)*
- **El verbo lo aporta el método HTTP, no la URL.** `POST /rents/{id}/reviews`, nunca `/rents/{id}/review` como verbo. *(00 §2)*
- **Un atributo no es un recurso.** `password`/`role`/`status`/foto/`averageRating` → `PATCH` del padre. *(00 §1 R2)*
- **`PUT` vs `PATCH` vs `POST`:** `POST` crea (no idempotente), `PUT` reemplaza el recurso completo (idempotente), `PATCH` actualiza parcial (recibe el JSON con los campos presentes). **Decisión del proyecto: siempre `PATCH` para editar** (`00 §2 R8`).
- **Códigos:** `201`+`Location` sin body al crear; `200`+entidad al `PATCH`; `204` al `DELETE`; el HTTP status alcanza para saber si salió bien (nada de "siempre 200 con error en el body"). *(00 §2)*
- **HATEOAS:** el cliente **no construye URLs**; las descubre en `_links`. Sin esto, cambiar el esquema de URLs rompe al cliente. *(00 §3)*
- **Paginación:** metadata en el header `Link` (RFC 8288), **no** en el body; conteo con `COUNT`. *(00 §4)*
- **Content negotiation / versionado:** por vendor media type (`application/vnd.paw.<r>.v1+json`); el MIME type define **formato**, no la operación. *(00 §5)*
- **Statelessness:** sin `JSESSIONID`; token por header; access en `X-Access-Token`, requests con `Bearer`; refresh single-use que rota ambos; `401`→refrescar, `403`→no. *(00 §6)*
- **Imágenes:** binario + `Content-Type`, **nunca** base64 en JSON. *(00 §9)*

> **Q&A de defensa** (derivadas de las 9 correcciones, `00 §11/§13`): forma correcta de pedir reset de password; para qué sirve (y para qué no) un MIME type; dónde va la paginación; por qué la app es stateless; cómo se sirven imágenes; dónde vive la lógica/transaccionalidad/authz; por qué estos tests no son unitarios. Tenerlas listas.

---

## 2. Fase 0 — Infra Jersey

**Objetivo:** un recurso REST trivial responde por `/api/...` sin romper la app MVC existente, con JSON, validación y el filtro en el orden correcto.

### 2.1 Dependencias (padre `pom.xml`)

Property: `<jersey.version>2.43</jersey.version>` (última 2.x; `javax.*`, compatible con Spring 5 vía `jersey-spring5`). En `<dependencyManagement>`:

```xml
<!-- JERSEY (todas ${jersey.version}) -->
<dependency><groupId>org.glassfish.jersey.containers</groupId><artifactId>jersey-container-servlet-core</artifactId><version>${jersey.version}</version></dependency>
<dependency><groupId>org.glassfish.jersey.ext</groupId><artifactId>jersey-spring5</artifactId><version>${jersey.version}</version></dependency>
<dependency>
  <groupId>org.glassfish.jersey.core</groupId><artifactId>jersey-server</artifactId><version>${jersey.version}</version>
  <exclusions><exclusion><groupId>javax.validation</groupId><artifactId>validation-api</artifactId></exclusion></exclusions>
</dependency>
<dependency><groupId>org.glassfish.jersey.ext</groupId><artifactId>jersey-bean-validation</artifactId><version>${jersey.version}</version></dependency>
<dependency><groupId>org.glassfish.jersey.media</groupId><artifactId>jersey-media-json-jackson</artifactId><version>${jersey.version}</version></dependency>
<dependency><groupId>org.glassfish.jersey.media</groupId><artifactId>jersey-media-multipart</artifactId><version>${jersey.version}</version></dependency>
```

- **Excluir `javax.validation:validation-api` de `jersey-server`**: el proyecto ya maneja `2.0.1.Final` + Hibernate Validator 6.2.4; dos copias → `NoSuchMethodError`. *(concepts §5)*
- **JSON provider = Jackson** (`jersey-media-json-jackson`), NO MoXy — reusa el `ObjectMapper` de `WebConfig` (JavaTimeModule, sin timestamps). **No** agregar `jersey-media-moxy` al webapp o hay `MessageBodyWriter` ambiguo para `application/json`. (Si el enunciado pidiera XML, MoXy va aparte y con `@Produces` explícito.)

### 2.2 Dependencias (`webapp/pom.xml`) — solo groupId+artifactId (heredan versión)

```xml
<dependency><groupId>org.glassfish.jersey.containers</groupId><artifactId>jersey-container-servlet-core</artifactId></dependency>
<dependency><groupId>org.glassfish.jersey.ext</groupId><artifactId>jersey-spring5</artifactId></dependency>
<dependency><groupId>org.glassfish.jersey.core</groupId><artifactId>jersey-server</artifactId></dependency>
<dependency><groupId>org.glassfish.jersey.ext</groupId><artifactId>jersey-bean-validation</artifactId></dependency>  <!-- CRÍTICO: sin esto @Valid pasa de largo → 500 (00 §11 R40) -->
<dependency><groupId>org.glassfish.jersey.media</groupId><artifactId>jersey-media-json-jackson</artifactId></dependency>
<dependency><groupId>org.glassfish.jersey.media</groupId><artifactId>jersey-media-multipart</artifactId></dependency>
```

### 2.3 `ResourceConfig` (registro programático — preferido sobre package-scanning en web.xml)

Paquete dedicado **`ar.edu.itba.paw.webapp.api`** (recursos) + `...api.dto`, `...api.mapper`, `...api.provider`.

```java
// webapp/.../api/JerseyConfig.java
@Component
@ApplicationPath("/api")
public class JerseyConfig extends ResourceConfig {
    public JerseyConfig() {
        packages("ar.edu.itba.paw.webapp.api");           // recursos, mappers, providers
        register(MultiPartFeature.class);                  // uploads multipart
        register(JacksonFeature.class);                    // JSON con el ObjectMapper de Spring (via ContextResolver)
        property(ServerProperties.RESPONSE_SET_STATUS_OVER_SEND_ERROR, true); // deja pasar ExceptionMappers, no el error() del container
    }
}
```

> Se elige `ResourceConfig` (Java) sobre el package-scanning por `init-param` en `web.xml` porque hace falta `register(MultiPartFeature.class)` y un `ContextResolver<ObjectMapper>` que devuelva el bean de `WebConfig`. **No mezclar** ambos mecanismos.

### 2.4 `web.xml` — sacar `DispatcherServlet`, montar Jersey bajo `/api/*`

⚠ **Divergencia deliberada de los planes viejos** (`00 §8`): **no** `forwardOn404` sobre `/*` (rompe los 404 JSON de la API). Jersey va bajo **`/api/*`**; el SPA se sirve por precedencia de `servlet-mapping` (detalle de routing SPA en `02 §5`).

```xml
<!-- QUITAR: <servlet>dispatcher</servlet> + su <servlet-mapping> "/" -->
<!-- QUITAR (cuando el SPA reemplace las vistas): <error-page> 403/404/500 -->

<!-- Jersey como FILTRO, DETRÁS de OEMIV + Spring Security (00 §8 R32) -->
<filter>
  <filter-name>jersey</filter-name>
  <filter-class>org.glassfish.jersey.servlet.ServletContainer</filter-class>
  <init-param>
    <param-name>javax.ws.rs.Application</param-name>
    <param-value>ar.edu.itba.paw.webapp.api.JerseyConfig</param-value>
  </init-param>
</filter>
<filter-mapping><filter-name>jersey</filter-name><url-pattern>/api/*</url-pattern></filter-mapping>
```

**Orden de filtros (de aparición = de evaluación), sin tocar los 4 primeros:**
```
1. openEntityManagerInViewFilter   (/*)   ← survive
2. characterEncodingFilter         (/*)   ← survive
3. resourceUrlEncodingFilter       (/*)   ← survive (útil para assets del SPA)
4. springSecurityFilterChain       (/*)   ← survive; adentro va el JwtAuthenticationFilter (§3)
5. jersey                          (/api/*) ← NUEVO, último
```

### 2.5 `WebConfig` — qué muere y qué sobrevive

**Muere** (MVC/JSP-only; borrar cuando el SPA reemplace las vistas — en la transición se pueden dejar): `@EnableWebMvc`, `implements WebMvcConfigurer`, `viewResolver()` (L82), `multipartResolver()` (L89), `extendMessageConverters()` (L172), `addInterceptors()` (L243, locale + onboarding), `addResourceHandlers()` (L250, se re-hace para el SPA en `02`), override `getValidator()` (L109).

**Sobrevive intacto:** `dataSource`, `entityManagerFactory` (L212, `hbm2ddl.auto=validate`), `transactionManager`, `messageSource` (L99), `validator()` `LocalValidatorFactoryBean` (reusado por `jersey-bean-validation`), `flyway`, `passwordEncoder` (BCrypt), **`objectMapper()`** (L172 — exponer como `ContextResolver<ObjectMapper>` a Jersey), `mailSender`, `taskExecutor`, `propertySourcesPlaceholderConfigurer`. Anotaciones `@EnableTransactionManagement`, `@EnableAsync`, `@EnableScheduling` quedan.

```java
// webapp/.../api/provider/ObjectMapperContextResolver.java — Jersey usa el MISMO Jackson que MVC
@Provider
public class ObjectMapperContextResolver implements ContextResolver<ObjectMapper> {
    private final ObjectMapper mapper;
    @Autowired public ObjectMapperContextResolver(final ObjectMapper mapper) { this.mapper = mapper; }
    @Override public ObjectMapper getContext(final Class<?> type) { return mapper; }
}
```

### 2.6 Recurso PoC (probar el stack antes de migrar nada real)

Empezar por lo que **ya es JSON** hoy: `GET /products/{id}/quote` y `GET /images/{id}`. PoC mínimo:

```java
@Path("ping") @Component
public class PingResource {
    @GET @Produces(MediaType.APPLICATION_JSON)
    public Response ping() { return Response.ok(java.util.Map.of("status", "ok")).build(); }
}
```

### 2.7 ✅ Checkpoint Fase 0

```bash
mvn clean package                                  # compila, sin conflictos de validation-api
cd webapp && mvn jetty:run                          # levanta en :8080
curl -v http://localhost:8080/api/ping              # 200 {"status":"ok"}, Content-Type: application/json
curl -v http://localhost:8080/                      # la app MVC/JSP sigue viva (aún no migrada)
```
**No avanzar** hasta que `/api/ping` dé 200 JSON **y** la app vieja siga respondiendo.

---

## 3. Fase 1 — Auth JWT stateless

**Objetivo:** login por Basic devuelve tokens en headers; requests autenticadas por `Bearer`; se reusan `@PreAuthorize` + los 5 access handlers; `401`/`403` en JSON. *(reglas `00 §6, §7`)*

### 3.1 Config

`application.properties` (documentar en `application.example.properties`, sin valor real — patrón `mail.password`):
```properties
jwt.secret=                          # >= 32 bytes (openssl rand -base64 48)
jwt.access.expiration.seconds=900    # 15 min
jwt.refresh.expiration.seconds=2592000  # 30 días (equivalente al viejo remember-me)
```

### 3.2 `JwtTokenService` (`@Component`, en `webapp.auth` — es infra de seguridad, NO `@Service`)

```java
@Component
public class JwtTokenService {
    private final SecretKey key;      // Keys.hmacShaKeyFor(secret.getBytes()) ; HS256
    // generateAccess(AuthUser) / generateRefresh(AuthUser) → String
    // parse(String) → Optional<Jws<Claims>>
    // claims: sub=email, uid=userId, roles=List<ROLE_*>, locale=preferredLanguage, typ=access|refresh
}
```
Lib: `io.jsonwebtoken:jjwt-api/impl/jackson` `0.12.6` (`impl`+`jackson` scope `runtime`), versión por property `<jjwt.version>` en el padre.

### 3.3 `JwtAuthenticationFilter extends OncePerRequestFilter` (`@Component`)

- Lee `Authorization: Bearer <token>`; si es access válido → rehidrata `AuthUser` vía `UserDetailsService.loadUserByUsername(sub)` y puebla el `SecurityContext` con `UsernamePasswordAuthenticationToken`.
- **Rehidratar por email (Opción A)**: revalida el flag `enabled` en cada request → un ban surte efecto inmediato sin esperar el TTL. (Alternativa: confiar en los claims sin ir a la DB — más rápido, ban tarda hasta el TTL. Empezar con A.)
- Sin/`token` inválido → pasa de largo en silencio (no lanza; deja que el entry point decida).
- Registrar dentro de la cadena de Security: `http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)`. **No** es un filtro de `web.xml`.

### 3.4 `WebAuthConfig` → STATELESS

- **Agregar:** `.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))`; `http.addFilterBefore(jwtFilter, …)`; `authenticationEntryPoint` → **401 JSON**; `accessDeniedHandler` → **403 JSON** (mismo shape `ErrorDto`).
- **Quitar:** `formLogin(...)`, `rememberMe(...)`, `logout(...)`, el `invalidSessionStrategy`/`successHandler`/`failureHandler` de sesión (L104-191). El `AuthenticationManager` ahora se expone como `@Bean` explícito (`AuthenticationConfiguration.getAuthenticationManager()`), porque `formLogin` ya no lo auto-cablea.
- **Queda:** `@EnableWebSecurity`, `@EnableMethodSecurity(prePostEnabled=true)`, `@ComponentScan("...auth")`, `webSecurityCustomizer` (ignore estáticos), **`csrf disabled`** (correcto en stateless — `00 §6 R30`). Los matchers `authorizeHttpRequests` se re-expresan para paths `/api/**` (público: `POST /api/auth`, `POST /api/users`, `GET /api/products/**`, tokens; `/api/admin*` → `hasRole("ADMIN")`; `anyRequest().hasAnyRole("USER","ADMIN")`). **Públicos primero, `anyRequest()` al final** (first-match-wins).
- La lógica de `LoginFailureHandler` (clasifica no-verificado / desactivado / baneado) se extrae a un helper reusable (`DisabledReasonResolver.classify(email)`) que consume `AuthResource` en el catch de `DisabledException`.

### 3.5 `AuthResource` (`/api/auth`) y el patrón token = contraseña temporal

```java
@Path("auth") @Component
public class AuthResource {
    // POST /auth  — Basic email:password → 200 + headers X-Access-Token / X-Refresh-Token
    //   body mínimo: { "_links": { "self": "/api/users/{id}" } } — elección pragmática (el cliente necesita su propio id); R25 solo fija que los tokens van en headers
    // refresh: el cliente reintenta con Bearer <refresh> ante 401; el server ROTA ambos (00 §6 R27/R28)
    // DELETE /auth — logout (cliente descarta; opc. blacklist)
}
```

**Reset / verify (`00 §7`, backend ya existe en `PasswordResetServiceImpl`/`EmailVerificationServiceImpl`):**
- Disparo (primario, consulta): `POST /api/user` con MIME especial + `{email}` → genera token temporal + mail. *(Alternativa de defensa: `PATCH /users/{id}` blanqueando password — tener lista la justificación, `00 §7`.)*
- Redención: el front vuelve del mail con el token → `POST /api/auth` con **`Authorization: Basic base64(email:token)`** → el server reconoce la password temporal → devuelve access+refresh → el front hace `PATCH /users/{id}` con la password nueva.
- Verify de cuenta: idéntico (primer login con el token temporal). `@Scheduled` que limpia tokens vencidos (TTL corto, ya hay `EmailVerificationServiceImpl`).

### 3.6 ✅ Checkpoint Fase 1

```bash
# login → tokens en headers (NO en Authorization)
curl -v -u 'user@example.com:secret' -X POST http://localhost:8080/api/auth
#   → 200 ; X-Access-Token: eyJ... ; X-Refresh-Token: eyJ...
# request autenticada
curl -v -H 'Authorization: Bearer <ACCESS>' http://localhost:8080/api/users/1     # 200
# sin token en endpoint protegido
curl -v http://localhost:8080/api/users/1                                          # 401 JSON (no redirect a /login)
# token de otro user sobre recurso ajeno (ownership por @PreAuthorize)
curl -v -H 'Authorization: Bearer <OTRO>' -X PATCH http://localhost:8080/api/users/1 -d '{...}'  # 403 JSON
```
**Verificar:** el `AuthUser`/`UserDetailsService`/access handlers responden igual que en MVC (mismos 403). Un ban (`enabled=false`) corta el acceso en el request siguiente.

---

## 4. Fase 2 — DTOs, HATEOAS, ExceptionMappers, paginación y el arco de Bean Validation

### 4.1 DTOs (`webapp.api.dto`)

- Factory: `public static XxxDto fromEntity(UriInfo uriInfo, Entity e)` + overload `Function<Entity,XxxDto> fromEntity(UriInfo)` para `.map(...)`. Constructor no-arg público (deserialización).
- **Bloque `_links`** (`00 §3 R14`): `self` + relaciones como **URIs**, nunca la entidad embebida (evita `LazyInitializationException` + fuga de PII + duplicar recursos). Links condicionales por rol/estado → se **omiten** (`@JsonInclude(NON_NULL)`), no van en null.
- Sin `java.sql`, sin PII no pedida (nunca el email+flag admin de *todos*), sin agregados no-seteables. Enums por `.name()`, fechas ISO-8601. *(00 §11 R42)*
- Los DTOs de entrada implementan las **mismas interfaces de validación** que los forms (`PasswordsMatching`, `HasPickupSpotSelection`, `PriceRangeBounds`) → se reusan `@NewUser`, `@PasswordsMatch`, `@ProductSizeForCategory`, `@ValidProductImages`, `@ValidRentDateRange`, `@ValidPriceRange`, etc. con Validation Groups (`PublishGroup`/`EditGroup extends Default`).
- `Page<T>` **nunca** se serializa: `content` → `List<XxxDto>` (body), `pageNumber`/`totalCount` → header `Link`.

```java
@GET @Produces("application/vnd.paw.product.v1+json")
public Response list(@QueryParam("page") @DefaultValue("1") int page, @Context UriInfo uriInfo) {
    final Page<Product> p = productService.findByCriteria(criteria);           // 1+1 + clamp en el DAO
    final List<ProductDto> body = p.getContent().stream().map(ProductDto.fromEntity(uriInfo)).collect(toList());
    return PaginationLinks.attach(Response.ok(new GenericEntity<List<ProductDto>>(body){}), uriInfo, p).build();
}
```

### 4.2 `PaginationLinks` (helper, `00 §4`)

```java
public final class PaginationLinks {
    private PaginationLinks() {}
    public static <T> Response.ResponseBuilder attach(Response.ResponseBuilder rb, UriInfo uriInfo, Page<T> page) {
        // rels first/prev/next/last vía uriInfo.getRequestUriBuilder().replaceQueryParam("page", p)
        //   → PRESERVA los demás query params (search, filtros, pageSize) = equivalente REST de los hidden fields del JSP
        // + header X-Total-Count = page.getTotalCount()
        // El Page ya viene clampeado del DAO (Pagination.clamp) → acá NO se re-clampea
        return rb;
    }
}
```

### 4.3 `ExceptionMapper`s (portar `GlobalExceptionHandler` 1:1 → JSON; `00 §11 R39`)

JAX-RS elige el mapper más específico por jerarquía de tipos (igual que `@ExceptionHandler`). `ErrorDto { String field; String errorMessage; }`.

| Mapper (`@Provider`) | Status | Excepciones (refs en `service-contracts/.../exceptions/`) |
|---|---|---|
| `NotFoundExceptionMapper` | 404 | `ResourceNotFoundException`, `RentNotFoundException`, `MethodArgumentTypeMismatchException` |
| `ForbiddenExceptionMapper` | 403 | `ForbiddenException`, Spring `AccessDeniedException` |
| `ConflictExceptionMapper` | 409 | `ConflictException` (+ subclases `DuplicatePickupSpotException`, `MissingPickupSpotException`), `InvalidRentStateException`, `RentPeriodNotEndedException`, `ProviderCbuRequiredException`, `NoPriceForRentRangeException`, `PickupSpotInUseException`, `AlreadyReviewedException`, `ReviewAlreadyRepliedException`, **`VerificationCooldownException`** (hoy cae a 500 — asignarle 409) |
| `BadRequestExceptionMapper` | 400 | `MissingRequiredFieldException`, `InvalidUserException`, `InvalidBlockDateException` |
| `ConstraintViolationMapper` | 400 | `javax.validation.ConstraintViolationException` (fallas de `@Valid`) |
| `GoneExceptionMapper` | 410 | `InvalidPasswordResetTokenException`, `InvalidVerificationTokenException`, `InvalidAdminInviteTokenException` |
| `PayloadTooLargeExceptionMapper` | 413 | `MaxUploadSizeExceededException`, `MultipartException` |
| `GenericExceptionMapper` | 500 | catch-all `RuntimeException` (+ `EmailTemplateLoadException`, `UnexpectedRentStateException`, `ImageProcessingException`) |

- **405 Method Not Allowed = mejora gratis:** dejá que Jersey lo emita nativo (hoy MVC devuelve 404 al verbo no soportado).
- Cada mapper con `@Autowired MessageSource` va también `@Component`; loguea al mismo nivel que hoy (WARN reglas de negocio, ERROR inesperados).
- **Borrar** `CurrentPriceNotFoundException` y `EmailAlreadyUsedException` (código muerto).

**`ConstraintViolationMapper` — el arco del video (`00 §11 R40/R41`):**
```java
@Provider @Component
public class ConstraintViolationMapper implements ExceptionMapper<ConstraintViolationException> {
    @Autowired private MessageSource messageSource;
    @Context private HttpHeaders headers;   // Accept-Language directo — NUNCA LocaleContextHolder (NPE en Jersey)
    public Response toResponse(ConstraintViolationException ex) {
        // (a) leaf node del property path: "password", no "create.arg0.password"
        // (b) messageSource.getMessage(key, args, locale-de-Accept-Language)
        // → 400 [{"field":"password","errorMessage":"La contraseña debe tener al menos 8 caracteres."}]
    }
}
```
**No** overridear el `Validator` de Jersey (lo registra en HK2 e ignora el `ContextResolver` de JAX-RS); resolver localización + field name en el mapper es más simple.

### 4.4 ✅ Checkpoint Fase 2

```bash
# validación: password corto → 400 con field localizado (NO 500 → prueba que jersey-bean-validation está)
curl -v -H 'Content-Type: application/json' -H 'Accept-Language: es' -d '{"email":"a@b.com","password":"x"}' -X POST http://localhost:8080/api/users
#   → 400 [{"field":"password","errorMessage":"..."}]
# paginación: header Link presente
curl -v 'http://localhost:8080/api/products?page=1' | grep -i '^Link:'      # rel=first/next/last + X-Total-Count
# 404 de dominio → JSON, no HTML
curl -v http://localhost:8080/api/products/999999                            # 404 {"errorMessage":...}
# DTO sin PII
curl -s -H 'Authorization: Bearer <ACCESS>' http://localhost:8080/api/users/1 | grep -c password   # 0
```

---

## 5. Fase 3 — Rollout por recurso (5 olas)

Cada ola: escribir el/los recurso(s), sus DTOs, mapear en el rollout, y correr el checkpoint (curl) antes de seguir. **Tabla reconciliada a la consulta** (todo `PATCH`, favoritos/imágenes/reviews per `00 §9`). Divergencias vs. los planes viejos marcadas ⚠.

### Esqueleto canónico JAX-RS (copiar por recurso)

```java
@Path("products") @Component
public class ProductResource {
    @Context private UriInfo uriInfo;
    private final ProductService productService;
    @Autowired public ProductResource(ProductService productService) { this.productService = productService; }

    @GET @Produces("application/vnd.paw.product.v1+json")
    public Response list(/* @QueryParam filtros + page */) { /* Page → DTOs + PaginationLinks (§4.1) */ }

    @GET @Path("{id}") @Produces("application/vnd.paw.product.v1+json")
    public Response get(@PathParam("id") long id) { /* getProductById → 404 si no; ProductDto.fromEntity */ }

    @POST @Consumes(MediaType.MULTIPART_FORM_DATA) @Produces(...)
    public Response create(@Valid final PublishProductDto dto /* + @FormDataParam imgs */) {
        final Product p = productService.createProduct(/* del dto */);
        return Response.created(ProductDto.fromEntity(uriInfo, p).getLinks().getSelf()).build();  // 201 + Location, sin body
    }

    @PATCH @Path("{id}") @Consumes(...) @Produces(...)
    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")   // access handler REUSADO
    public Response patch(@PathParam("id") long id, final ProductPatchDto dto) { /* 200 + entidad */ }

    @DELETE @Path("{id}")
    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    public Response delete(@PathParam("id") long id) { productService.softDelete(id); return Response.noContent().build(); }
}
```
> JAX-RS no trae `@PATCH`: definir la anotación `@HttpMethod("PATCH") public @interface PATCH {}` una vez en `webapp.api`.

### Ola 0 — auth + users + tokens + images

| Actual (MVC) | REST (reconciliado) | Auth | ⚠ vs plan viejo |
|---|---|---|---|
| `POST /login` | `POST /auth` (Basic → 200 + `X-Access/Refresh-Token`) | público | tokens en headers, no en `Authorization` |
| `/logout` | `DELETE /auth` | USER | — |
| `POST /register` | `POST /users` → 201+Location | público | — |
| `GET /admin/users?search&page` | `GET /users?search=&page=` (Link) | ADMIN | — |
| `POST /profile/{name,surname,cbu,address,availability}` | **`PATCH /users/{id}`** | self | — |
| `POST /profile/password` | **`PATCH /users/{id}`** `{password}` | self | ⚠ era `PUT /users/{id}/password` — un atributo no es recurso (`00 §9`) |
| `POST /profile/photo` | `POST /images` (binario) → id · luego **`PATCH /users/{id}`** `{profilePictureImageId}` | self | ⚠ era `PUT /users/{id}/profile-picture`; foto = 2 pasos |
| `POST /admin/users/{id}/{promote,demote}` | **`PATCH /users/{id}`** `{role}` | ADMIN | ⚠ era sub-recurso de acción |
| `POST /admin/users/{id}/{deactivate,reactivate}`, `POST /profile/deactivate` | **`PATCH /users/{id}`** `{enabled}` | self/ADMIN | ⚠ era sub-recurso; campos por rol (`00 §9`) |
| `POST /admin/users/invite-admin` | `POST /users` `{email, role:ADMIN}` (password null + mail token) | ADMIN | ⚠ "invite" no es recurso (`00 §9`) |
| `POST /admin/users/{id}/reset-password` | disparo `POST /users` (MIME "reset" + `{email}`, `00 §7`); alternativa de defensa `PATCH /users/{id}` blanqueo | ADMIN | — |
| verify / forgot / reset / reactivate | **Patrón token = contraseña temporal (`00 §7`), NO noun-resources.** Disparo: `POST /users` (MIME reset + `{email}`) → mail. Redención: `POST /auth` con `Authorization: Basic base64(email:token)` → access+refresh → `PATCH /users/{id} {password}`. Verify y reactivación = mismo mecanismo (primer login con el token temporal). | público | ⚠ **NO** `/password-resets` / `/email-verifications` / `/account-reactivations`: la consulta (*"no podés tener un endpoint `/reset-password`"*) **y** la corrección (*"no es una entidad de dominio"*) los rechazan (`00 §7`) |
| `GET /images/{id}` | `GET /images/{id}` (binario + `Content-Type`, ACL) | público/ACL | nunca base64 (`00 §9`) |
| (subir imagen) | `POST /images` (binario) → 201+Location+`X-Rent-Slopes-Resource-Id` | USER | identidad fuerte, una vez |

### Ola 1 — products (+ quote, availability, statistics, pauses, images, favorites, pickup-spots)

| Actual | REST | Auth | ⚠ |
|---|---|---|---|
| `GET /catalog?...` | `GET /products?location=&category=&gender=&condition=&currency=&search=&minRating=&orderBy=&direction=&dateFrom=&dateTo=&minPrice=&maxPrice=&page=` (Link) | público | filtros = query params, no paths |
| `GET /products/{id}` | `GET /products/{id}` (+ MIME **decorated** para `averageRating` → header `X-Rent-Slopes-*`, `00 §5/§9`) | público | rating NO como atributo crudo |
| `POST /publish` | `POST /products` (multipart) → 201+Location | USER | — |
| `POST /products/{id}/edit` | **`PATCH /products/{id}`** | owner | ⚠ era `PUT`; editar = `PATCH` (`00 §2 R8`) |
| `POST /products/{id}/status`, `POST /admin/products/{id}/{pause,resume,delete}` | **`PATCH /products/{id}`** `{status}` · `DELETE /products/{id}` (soft) | owner/ADMIN | ⚠ status = atributo |
| `POST /products/{id}/replicate` | `POST /products` `{replicateFrom:id}` | owner origen | P8 — abierto (`00 §12`); alternativa `POST /products/{id}/replicate` |
| `GET /products/{id}/quote?from&to` | `GET /products/{id}/quote?from=&to=` | público | ya JSON |
| `GET /products/{id}/availability` | `GET /products/{id}/availability` | público | — |
| `GET /products/{id}/stats` | `GET /products/{id}/statistics` | owner | — |
| `GET/POST /products/{id}/pauses`, `.../{blockId}/delete` | `GET/POST /products/{id}/pauses` · `DELETE /products/{id}/pauses/{blockId}` | owner | la consulta sugirió también **`/blocks/{id}` top-level con `type=PAUSE\|RENT`** (`00 §9` rents) — elegir uno de los dos, no ambos (R3) |
| imágenes de producto (N–N) | `GET /products/{id}/images` (links a `/images/{id}`) · `POST /products/{id}/images {imageId}` · `DELETE /products/{id}/images/{imgId}` (borra la **conexión**) | owner | ⚠ pasar **id**, no link; DELETE no borra el binario (`00 §9`) |
| `GET /my-listings?page` | `GET /products?owner={id}&page=` (o `GET /users/{id}/products`) | USER | — |
| favoritos | `GET /users/{id}/favorites` (Link **a productos**) · `POST /favorites {productId}` · `DELETE /favorites/{id}` | USER | ⚠ favoritos = links, no productos; add=`POST`, no `PUT` (`00 §9`) |
| pickup spots | `GET/POST /users/{id}/pickup-spots` (Link o ≤10) · `GET/PATCH/DELETE /users/{id}/pickup-spots/{spotId}` | self | ⚠ paginar/limitar (`00 §4 R18`) |
| `GET /my-history` | `GET /users/{id}/history` (Link) | USER | — |

### Ola 2 — rents + reviews (la decisión central: transiciones por `PATCH`)

| Actual | REST | Quién | ⚠ |
|---|---|---|---|
| `POST /products/{id}/rent` | `POST /rents {productId, from, to, pickupSpotId, paymentMethod}` → 201 | renter | — |
| `GET /rents/{id}` | `GET /rents/{id}` | participante | — |
| `GET /dashboard/my-rents?filter&page` | `GET /rents?role=renter&filter=&page=` (Link) | renter | — |
| `GET /dashboard/my-products-rents?filter&page` | `GET /rents?role=provider&filter=&page=` (Link) | provider | — |
| `POST /rents/{id}/respond {accepted}` | **`PATCH /rents/{id}`** `{status:ACCEPTED\|REJECTED}` | provider | authz-primero → 403, luego validación, **campos por rol** (`00 §9`) |
| `POST /rents/{id}/initiate-payment` (proof) | `POST /images` (proof) → id · **`PATCH /rents/{id}`** `{paymentMethod, paymentImageId, status}` | renter | ⚠ era `PUT /rents/{id}/payment`; proof = imagen + PATCH |
| `POST /rents/{id}/accept-payment` | **`PATCH /rents/{id}`** `{status:ACTIVE}` | provider | — |
| `POST /rents/{id}/{cancel,cancel-payment,initiate-return,confirm-return}` | **`PATCH /rents/{id}`** `{status:...}` (409 si transición inválida) | participante | máquina de estados en el service (intacta) |
| `POST /rents/{id}/review` (multipart) | `POST /rents/{id}/reviews` (creación) → 201 + `Location: /reviews/{id}` | renter | ⚠ plural, verbo en HTTP; la review vive en su URN **canónico único** `/reviews/{id}` (patrón imágenes) |
| `GET /rents/{id}/review` | `GET /reviews/{id}` | participante | R3: **una sola** URL por review (no `/rents/{id}/reviews/{rid}` además) |
| `POST /rents/{id}/review/reply` | **`PATCH /reviews/{id}`** `{reply}` | provider | reply = **atributo** de la review; una URN, no `PUT` |
| `GET /products/{id}/reviews` | `GET /reviews?productId={id}` (vista filtrada) | público | producto por filtro, no path (`00 §9`) |

### Ola 3 — moderación (reports + conversation) + locations + admin-actions

| Actual | REST | Auth | ⚠ |
|---|---|---|---|
| `POST /products/{id}/report` | `POST /reports {productId, reason, comments}` → 201 | USER | `productId` en el **body** |
| `GET /admin/reports?...`, `/repeated` | `GET /reports?status=&reason=&product=&reporter=&from=&to=&page=` · `?groupBy=product` (Link) | ADMIN | — |
| `GET /my-listings/products/{id}/reports` | `GET /reports?product={id}` (ownership `@PreAuthorize` sobre `#product`) | owner | ⚠ `/products/{id}/reports` no existe (`00 §9`) |
| `GET /admin/reports/{id}` | `GET /reports/{id}` | ADMIN/provider-scoped | — |
| `POST /admin/reports/{id}/resolve`, `/start-review` | **`PATCH /reports/{id}`** `{resolution}` / `{status:UNDER_REVIEW}` | ADMIN (no provider del producto) | ⚠ resolver = PATCH |
| `POST /admin/reports/by-product/{id}/bulk-resolve` | el cliente hace **N × `PATCH /reports/{id}`** `{resolution}` (uno por reporte de la vista `?product={id}`) | ADMIN | ⚠ **NO** `PATCH /reports?product=` — un `PATCH` sobre un set filtrado = "PATCH global", rechazado por la consulta (`00 §2 R12b`) |
| `POST /admin/reports/{id}/ask`, `POST /my-listings/reports/{id}/respond` | `POST /reports/{id}/conversation {text}` · `GET /reports/{id}/conversation` (**sin DELETE**, por timestamp) | ADMIN/provider | ⚠ idas y vueltas = sub-recurso `conversation` (`00 §9`) |
| landing/catálogo locations | `GET /locations` (activas) | público | — |
| `POST /locations/request` | `POST /locations {status:PENDING, city, region}` (o `/location-requests`) | USER | — |
| `GET /admin/locations` | `GET /locations?status=PENDING` (**no-admin no puede filtrar por status**, `00 §9`) | ADMIN | — |
| `POST /admin/locations/{id}/{approve,reject}` | **`PATCH /locations/{id}`** `{status, slug}` | ADMIN | ⚠ estado = campo |
| `POST /admin/locations/create` | `POST /locations` | ADMIN | — |
| `GET /admin/actions?...` | `GET /admin-actions?actionType=&actor=&from=&to=&page=` (Link) | ADMIN | — |

### ✅ Checkpoint por ola
Tras cada ola: `mvn clean package` verde + `curl -v` de un GET, un POST (201+Location), un PATCH (200+entidad), un DELETE (204), un 403 (ownership) y un 400 (validación) del recurso migrado. La app vieja de esa vertical puede quedar viva hasta que el SPA la reemplace (`00 §12 P13`).

---

## 6. Alcance y orden (`00 §12 P14`)

- **Mínimo demostrable = Olas 0–3** (auth + catálogo + reserva + moderación) → cubre **todos** los patrones (HATEOAS, paginación, uploads, transiciones, roles, moderación). Es el corte natural si el tiempo aprieta.
- **Paridad total** = terminar todas las filas de las tablas. Las olas están ordenadas por dependencia; ninguna ola posterior bloquea el build de una anterior.
- Confirmar el corte con el equipo antes de arrancar la Ola 1 (condiciona cuánto del SPA se construye en `02`).

## 7. Gotchas consolidados (todos ya en `00`, acá el recordatorio operativo)

1. `jersey-bean-validation` **en `webapp/pom.xml`** o `@Valid` no corre → 500 (no 400). *(R40)*
2. `LocaleContextHolder.getLocale()` **NPE** en Jersey → leer `Accept-Language` de `@Context HttpHeaders`. *(R41)*
3. Excluir `javax.validation:validation-api` de `jersey-server` (doble validation-api → `NoSuchMethodError`).
4. Jersey **detrás** de OEMIV + Spring Security. *(R32)*
5. Nunca serializar entidades JPA (lazy + PII) → DTOs con links. *(R15/R42)*
6. Un solo JSON provider (Jackson) — no meter MoXy en webapp.
7. `@Transactional` solo en services; `ExceptionMapper` fuera del package de seguridad; `BadRequestException` fuera de módulos no-web. *(R43)*
8. La app **nunca** escribe archivos a disco; fechas ISO-8601. *(R44)*

## 8. Definition of Done (backend)

- [ ] `mvn clean package` verde; app levanta en Jetty; `/api/**` responde JSON.
- [ ] Todos los checkpoints de Fases 0–2 + de cada ola migrada pasan.
- [ ] Tests de services (Mockito) y persistencia (`JdbcTestUtils`) **siguen verdes** (no se tocó esa capa; ver `docs/testing.md`).
- [ ] Checklist de defensa de `00 §13` tildada.
- [ ] Ninguna decisión de los planes viejos (`PUT`, `forwardOn404` sobre `/*`, sub-recursos de acción) sobrevivió.

---

## Ver también
- [`00-decisiones-y-convenciones.md`](00-decisiones-y-convenciones.md) — el contrato (todas las reglas citadas acá).
- [`02-react-spa.md`](02-react-spa.md) — el cliente que consume esta API.
- Fuentes: `concepts/rest-api-jersey.md` (§5–§8 setup+validación) · `sources/clases-9-10-rest-jersey.md` · `sources/correcciones-finales-defensa.md`.
