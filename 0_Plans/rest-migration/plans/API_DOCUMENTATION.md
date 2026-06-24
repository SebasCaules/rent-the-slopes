# Rent The Slopes — API REST · Documento de diseño y consulta

> **Propósito.** Documento para **consultar con los profes** la migración de la webapp Spring MVC + JSP a una **API REST (Jersey/JAX-RS)** consumida por una **SPA**. No es spec final: cada decisión abierta está marcada con **PREGUNTA** y consolidada en la **§10**. Cuando una decisión se cierre, este doc pasa a ser el contrato de la API.
>
> Basado en: `wiki/concepts/rest-api-jersey.md`, `wiki/concepts/spa-frontend.md`, `wiki/sources/clases-9-10-rest-jersey.md` (PDF + live coding del video de la clase final) y el inventario real de los 34 controllers del repo.
>
> Estado del repo (HEAD): Spring 5.3.33 · Spring Security 5.8.10 · Hibernate 5.6.15 · Java 21 · Jackson 2.15.2 · **sin Jersey ni JWT todavía**. Auth por sesión (formLogin + JSESSIONID + remember-me). 4 bundles i18n (es/en/fr/default).

---

## 0. Resumen ejecutivo (la migración en una pantalla)

| Capa | Hoy (Spring MVC + JSP) | Final (REST + SPA) |
|---|---|---|
| Vista | JSP/JSTL renderizado server-side | **SPA** (React+Vite o Angular) que consume JSON |
| Controllers | `@Controller` → `ModelAndView` (JSP) | **Jersey/JAX-RS** `@Path` → `Response` (JSON) |
| Routing HTTP | `DispatcherServlet` en `/` | **Filtro de Jersey** en `/*` (con `forwardOn404` para servir la SPA) |
| Auth | Sesión (formLogin, JSESSIONID, remember-me) | **Stateless + token (JWT)** en header `Authorization` |
| Errores | `@ControllerAdvice` + `@ExceptionHandler` → vista de error | **`ExceptionMapper<E>`** → JSON con status |
| Validación | `@Valid` + `BindingResult` + `<form:errors>` | `@Valid` en el recurso + **`ConstraintViolationMapper`** (requiere `jersey-bean-validation`) |
| Paginación | 3 forms con hidden fields + estado en URL | **Header `Link`** (`rel="next"/"prev"/"first"/"last"`) sobre el patrón 1+1 |
| i18n | `CookieLocaleResolver` + interceptor | Header **`Accept-Language`** (la SPA tiene sus propios bundles) |
| **Lo que NO cambia** | — | **services, persistence (JPA/Hibernate), models, Spring Security como motor de authz, MessageSource, transacciones.** Jersey reemplaza **solo la capa de controllers.** |

**Regla de oro de la cátedra:** *"Jersey reemplaza solo la capa de controllers; todo lo demás (security, services, persistencia) sigue en Spring."* (`wiki/concepts/rest-api-jersey.md §5`).

---

## 1. Alcance

- **In-scope:** rediseñar los ~70 endpoints actuales como recursos REST; setup de Jersey; auth stateless por token; DTOs; `ExceptionMapper`s; paginación por `Link`; content negotiation.
- **In-scope (downstream):** SPA que consume la API (plan `05-spa-frontend.md`).
- **Out-of-scope:** reescribir lógica de negocio (services/DAOs intactos), cambiar el modelo de dominio, tocar las migraciones Flyway de datos.

---

## 2. Principios REST adoptados

### 2.1 Verbos → semántica (de la pizarra de la clase final)

| Verbo | Uso en esta API | Idempotente |
|---|---|---|
| `GET` | Leer recurso/colección | Sí |
| `POST` | Crear recurso (no idempotente) → `201 Created` + `Location` | No |
| `PUT` | Reemplazar recurso completo / upsert idempotente (ej. favorito) | Sí |
| `PATCH` | Actualización **parcial** (ej. perfil, transición de estado) | No |
| `DELETE` | Borrar (soft delete en este dominio) → `204 No Content` | Sí |

### 2.2 Paths = recursos en jerarquía, **no acciones**

```
/products            /products/34            /products/34/pauses        /products/34/pauses/9
/rents               /rents/12               /rents/12/review
/users               /users/34/favorites     /users/34/pickup-spots
/reports             /reports/7              /locations
```

Nada de `/getProduct`, `/products/create`, `/pauseProduct`. → `GET /products/34`, `POST /products`, `PATCH /products/34 {status:PAUSED}`.

#### Una entidad = una URN canónica (regla anti-duplicación)

Cada recurso tiene **un solo** hogar de path. El corolario que más se viola: **un segmento de path crea un recurso nuevo; un query param solo crea una vista/filtro del mismo recurso.** Por eso una relación "X es sobre / pertenece a Y" **no** se modela anidando el path — eso da dos hogares para la misma colección:

- ✗ `/reports` **y** `/products/{id}/reports` → la misma colección de reportes con dos URN. Duplicación.
- ✓ `/reports` (hogar canónico) + `/reports?product={id}` (vista filtrada). El producto es un **filtro**, no un segmento.

**Dónde va el id del recurso relacionado** (la decisión que originó la duplicación):

| Va en… | Cuándo | Ejemplo |
|---|---|---|
| **Body** | Es **estado del recurso que se crea/reemplaza** (atributo propio) | `POST /reports {productId,…}` — el reporte *es sobre* ese producto |
| **Query** | Es **criterio de selección** sobre una colección existente | `GET /reports?product={id}`, `PATCH /reports?product={id}` — filtra *cuáles* reportes ya existentes leer/tocar |
| **Path** | Identifica al **recurso mismo** de la operación | `/reports/{id}` |

Anidar (`/products/{id}/…`) se reserva para sub-recursos que **solo existen dentro del padre** y no tienen colección global propia (`/products/{id}/pauses`, `/products/{id}/quote`, `/products/{id}/availability`). Los reportes tienen identidad y vida propias (cola de moderación global, `/reports/{id}`, estado, resolución, preguntas/respuestas), así que su hogar es **top-level `/reports`**, nunca anidado.

### 2.3 Status codes

`200` lectura/actualización OK · `201 Created` + header **`Location`** al crear · `204 No Content` al borrar/acciones sin body · `400` validación · `401` sin token / token inválido · `403` sin permiso (ownership) · `404` no existe · `405` verbo no soportado · `409` conflicto de estado (máquina de estados de Rent, reporte ya resuelto, etc.) · `413` upload demasiado grande.

### 2.4 Content negotiation y **versionado por media type**

La cátedra marcó como mejor práctica versionar por **content-type custom**, no por URL:

```
Accept: application/vnd.paw.product.v1+json
Content-Type: application/vnd.paw.rent.v1+json
```

> **PREGUNTA 1 (versionado).** ¿Quieren media types versionados (`application/vnd.paw.<recurso>.v1+json`) en **todos** los endpoints desde el día 1, o alcanza con `application/json` y dejamos el versionado documentado como evolución? (GitHub API citada como referencia en clase.)

---

## 3. Autenticación stateless (JWT)

Una API REST de verdad es **stateless** → **no** sesiones/cookies para auth (`wiki §4`). Se reemplaza el flujo de sesión de Spring Security por **token en header**:

`/auth` es la **autenticación como recurso** (sustantivo): el verbo lo da el método HTTP, no la URL. Nada de `/auth/login` (`login` es un verbo en el path).

```
POST   /auth        body: {email, password}      → 201 {token, user:{...}}   (token también en header)   ← crear (login)
PUT    /auth        body: {refreshToken}          → 200 {token, ...}                                       ← reemplazar (refresh, P2)
DELETE /auth                                       → 204                                                    ← destruir (logout, P3)
Authorization: Bearer <JWT>     ← en cada request subsiguiente
```

- **Se mantiene Spring Security** como motor de authn/authz, pero con `SessionCreationPolicy.STATELESS` + un **filtro JWT** que puebla el `SecurityContext` por request a partir del token. Los `@PreAuthorize` y los access handlers (`ProductAccessHandler`, `RentAccessHandler`, `ReportAccessHandler`, `ImageAccessHandler`, `PickupSpotAccessHandler`) **se reutilizan tal cual**.
- **Logout:** stateless ⇒ el cliente descarta el token. (Opcional: blacklist server-side si se quiere revocación — ver PREGUNTA 3.)
- **Esquemas mencionados en clase:** OAuth, **JWT (recomendado para nuestro caso)**, o HMAC firmando el request.
- **Trade-off de storage del token en la SPA:** Local Storage (vulnerable a XSS) vs Cookie (vulnerable a MITM, manda token en todos los requests incluidos assets). Decisión del lado SPA.

> **PREGUNTA 2 (auth).** ¿JWT con `jjwt` está OK? ¿Esperan **refresh token** (equivalente al remember-me de 30 días actual) o un solo access token con TTL largo?
> **PREGUNTA 3 (logout/revocación).** Siendo stateless, ¿alcanza con que el cliente descarte el token, o quieren revocación server-side (blacklist / token versioning)?

---

## 4. Paginación (header `Link`)

En vez de hidden fields + estado en URL (JSP), la paginación viaja en el header **`Link`** con `rel` tipados:

```
Link: <https://host/products?page=1>; rel="first",
      <https://host/products?page=3>; rel="next",
      <https://host/products?page=1>; rel="prev",
      <https://host/products?page=9>; rel="last"
```

Se arma con `@QueryParam("page") @DefaultValue("1")` + `@QueryParam("pageSize")`, seteando los links en el `Response`. La query subyacente sigue siendo el patrón **1+1** de JPA (ya implementado en los DAOs paginados — ver `docs/pagination-and-search.md`). El clamp de página sigue viviendo en el DAO.

> **PREGUNTA 4 (paginación).** ¿Solo header `Link`, o además quieren metadata en headers (`X-Total-Count`, `X-Page`) o un envelope en el body `{content:[...], page, totalCount}`? La clase mostró `Link`; algunos correctores piden total count explícito.

---

## 5. Manejo de errores (`ExceptionMapper`)

`ExceptionMapper<E>` es el equivalente JAX-RS al `@ControllerAdvice`/`@ExceptionHandler`. El `GlobalExceptionHandler` actual mapea ~26 excepciones; se portan 1:1 a mappers (mismo status, body JSON en vez de vista). Cuerpo de error estándar (del video): lista de `ErrorDto {field, errorMessage}`.

Mapeo actual a preservar (de `GlobalExceptionHandler` + `web.xml` error-pages):

| Excepción (services.exceptions / Spring) | Status | Mapper destino |
|---|---|---|
| `ResourceNotFoundException`, `RentNotFoundException`, `MethodArgumentTypeMismatch` | 404 | `NotFoundExceptionMapper` |
| `ForbiddenException`, `AccessDeniedException` | 403 | `ForbiddenExceptionMapper` |
| `ConflictException`, `InvalidRentStateException`, `RentPeriodNotEndedException`, `ProviderCbuRequiredException`, `NoPriceForRentRangeException`, `MissingPickupSpotException`, `PickupSpotInUseException`, `AlreadyReviewedException`, `ReviewAlreadyRepliedException` | 409 | `ConflictExceptionMapper` |
| `MissingRequiredFieldException`, `InvalidUserException`, `InvalidBlockDateException` | 400 | `BadRequestExceptionMapper` |
| `ConstraintViolationException` (`@Valid`) | 400 | **`ConstraintViolationMapper`** (ver §8.2) |
| `InvalidPasswordResetTokenException`, `InvalidVerificationTokenException`, `InvalidAdminInviteTokenException` | 410 Gone | `GoneExceptionMapper` |
| `MaxUploadSizeExceededException`, `MultipartException` | 413 | `PayloadTooLargeExceptionMapper` |
| `ImageProcessingException`, `EmailTemplateLoadException`, `UnexpectedRentStateException`, catch-all | 500 | `GenericExceptionMapper` |

> Nota: hoy `HttpRequestMethodNotSupportedException` devuelve **404** (no 405). En REST conviene **405 Method Not Allowed** (Jersey lo hace solo). → mejora gratis.

---

## 6. DTOs

Se exponen **DTOs**, nunca entidades JPA (evita filtrar `password`/`cbu`, desacopla la representación del modelo, y evita serializar relaciones lazy → `LazyInitializationException`). Convención del video: factory estática `Dto.fromEntity(uriInfo, entity)`. Cada DTO de salida lleva un campo **`links`** (objeto `{ "self": URI, "<rel>": URI, ... }`) que agrupa el `self` y los links a los recursos relacionados de esa entidad, todos construidos con `UriInfo`. El bloque se modela como **objeto tipado con propiedades concretas** (preferido para los DTOs principales, contrato explícito + `@Schema(example=...)`) o como `Map<String,URI>` genérico (para los DTOs con pocos links). `UserDto` y `ProductDto` usan la variante tipada: `UserDto.links = { self:/users/{id}, favorites:/users/{id}/favorites, profilePicture:/images/{id}, pickupSpots:/users/{id}/pickup-spots, products:/products?owner={id}, history:/users/{id}/history }`; `ProductDto.links = { self:/products/{id}, provider:/users/{providerId}, location:/locations/{locationId}, images:/products/{id}/images, quote:/products/{id}/quote, availability:/products/{id}/availability, pauses:/products/{id}/pauses, statistics:/products/{id}/statistics (owner), reports:/reports?product={id} (owner), reviews:/rents/reviews?productId={id} }`. Las relaciones van como URI dentro de `links`, **nunca** como objeto anidado (corta el riesgo de tocar una relación lazy al serializar). Validación con Bean Validation + Validation Groups (igual que los forms actuales). Detalle por DTO y la implementación en [`03-dtos-and-exception-mappers.md`](03-dtos-and-exception-mappers.md) §1.1/§1.4.

> **No confundir** el campo `links` del body (navega recursos **relacionados con la entidad**) con el header `Link` de §4 (navega **páginas de una colección**). Conviven en un `GET` de colección.

> **PREGUNTA 7 (HATEOAS).** Adoptamos el campo `links` con `self` + relacionados en cada DTO (hipermedia self + relaciones). ¿Alcanza así, o esperan además links a **acciones disponibles según estado** (p.ej. en un `RentDto` exponer solo `accept`/`reject` cuando el estado lo permite)?

---

## 7. Catálogo de recursos y endpoints (mapeo actual → REST)

> Verbos/paths propuestos. Donde hay decisión abierta, se marca ****. **No usamos `/me`**: una URI debe ser una representación **canónica** (un recurso fijo), y `/me` devuelve algo distinto según quién seas, violando esa identidad (y rompiendo cacheabilidad). El cliente obtiene su propio `id` de la respuesta de `POST /auth` (`{token, user}`) y/o del claim `sub` del JWT, y usa `/users/{id}` como cualquier otro usuario (ownership por `@PreAuthorize` sobre `#id`).

### 7.1 `auth` — sesión

| Actual | REST propuesto | Notas |
|---|---|---|
| `POST /login` (Spring formLogin) | `POST /auth` → `201 {token, user}` (crear autenticación) | Devuelve token en body + header. `/auth` es sustantivo: el verbo lo da el método, no la URL (nada de `/auth/login`) |
| `/logout` (Spring) | `DELETE /auth` (cliente descarta token; opc. blacklist server-side) | P3 |
| remember-me cookie | `PUT /auth` con `{refreshToken}` (reemplaza la autenticación, si hay refresh token) | P2 |

### 7.2 `users` — cuentas, perfil, sub-recursos

| Actual | REST propuesto | Auth |
|---|---|---|
| `POST /register` | `POST /users` → `201 + Location` | público |
| `GET /admin/users?search&page` | `GET /users?search=&page=` (`Link`) | ADMIN |
| (resolución de loggedUser) | `GET /users/{id}` (el `id` propio viene del login / claim `sub` del JWT) | self/ADMIN |
| `POST /profile/name`, `/surname`, `/cbu`, `/address`, `/availability` | `PATCH /users/{id}` (body parcial) | self |
| `POST /profile/password` | `PUT /users/{id}/password` | self |
| `POST /profile/photo` | `PUT /users/{id}/profile-picture` (multipart P5) | self |
| `POST /profile/deactivate` | `PATCH /users/{id} {enabled:false, reason}` P6 | self |
| `POST /admin/users/{id}/promote`/`demote` | `PATCH /users/{id} {role}` P6 | ADMIN |
| `POST /admin/users/{id}/deactivate`/`reactivate` | `PATCH /users/{id} {enabled}` P6 | ADMIN |
| `POST /admin/users/{id}/reset-password` | `POST /users/{id}/password-reset` (crea token) | ADMIN |
| `POST /admin/users/invite-admin` | `POST /admin-invites` | ADMIN |
| `GET/POST /favorites`, `/favorites/{pid}/add`,`/remove` | `GET /users/{id}/favorites` · `PUT /users/{id}/favorites/{pid}` (idempotente) · `DELETE …` | USER |
| `POST /profile/pickup-spots`, `/{id}/edit`, `/{id}/delete` | `GET/POST /users/{id}/pickup-spots` · `GET/PUT/DELETE /users/{id}/pickup-spots/{spotId}` | self |
| `GET /my-history` | `GET /users/{id}/history` (`Link`) | USER |

**Tokens (email / password / reactivación):**

| Actual | REST propuesto |
|---|---|
| `GET /verify-email?token` | `POST /email-verifications {token}` → confirma |
| `POST /verify-email/resend` | `POST /users/{id}/email-verification` (reenvía) |
| `POST /forgot-password` | `POST /password-resets {email}` |
| `GET/POST /reset-password?token` | `POST /password-resets/{token}` (aplica nueva pass) |
| `POST /account/reactivate` | `POST /account-reactivations {email,password}` |

### 7.3 `products` — catálogo, publicación, sub-recursos

| Actual | REST propuesto | Auth |
|---|---|---|
| `GET /catalog?...` | `GET /products?location=&category=&gender=&condition=&currency=&search=&minRating=&orderBy=&direction=&dateFrom=&dateTo=&minPrice=&maxPrice=&page=` (`Link`) | público |
| `GET /products/{id}` | `GET /products/{id}` | público |
| `POST /publish` | `POST /products` → `201 + Location` (multipart P5) | USER |
| `POST /products/{id}/edit` | `PUT /products/{id}` (metadata) | owner |
| `POST /products/{id}/status` | `PATCH /products/{id} {status}` · `DELETE /products/{id}` (soft) | owner / ADMIN |
| `POST /products/{id}/replicate` | `POST /products` con `{replicateFrom:id}` P8 | owner del origen |
| `POST /admin/products/{id}/pause`/`resume`/`delete` | `PATCH /products/{id} {status}` (authz ADMIN) | ADMIN |
| `GET /products/{id}/quote?from&to` (ya JSON) | `GET /products/{id}/quote?from=&to=` | público |
| `GET /products/{id}/availability` (JSON embebido) | `GET /products/{id}/availability` | público |
| `GET /products/{id}/stats` | `GET /products/{id}/statistics` | owner |
| `GET/POST /products/{id}/pauses`, `/{blockId}/delete` | `GET/POST /products/{id}/pauses` · `DELETE /products/{id}/pauses/{blockId}` | owner |
| (imágenes en `/images/{id}`) | `GET /products/{id}/images` (ids) · `GET /images/{id}` (binario) | público/ACL |
| `GET /my-listings?page` | `GET /products?owner={id}&page=` o `GET /users/{id}/products`  | USER |
| `GET /my-listings/products/{id}/reports` | `GET /reports?product={id}` (vista filtrada — ver §2.2 y §7.5) | owner |
| `POST /profile/pickup-spots/setup` (onboarding) | `POST /users/{id}/pickup-spots` (primer spot + backfill lo hace el service) | USER |

### 7.4 `rents` — reservas y ciclo de vida ( decisión central)

| Actual | REST propuesto | Quién |
|---|---|---|
| `POST /products/{id}/rent` | `POST /rents {productId, from, to, pickupSpotId, paymentMethod}` → `201` | renter |
| `GET /rents/{id}` | `GET /rents/{id}` | participante |
| `GET /dashboard/my-rents?filter&page` | `GET /rents?role=renter&filter=&page=` (`Link`) | renter |
| `GET /dashboard/my-products-rents?filter&page` | `GET /rents?role=provider&filter=&page=` (`Link`) | provider |
| `POST /rents/{id}/respond {accepted}` | `PATCH /rents/{id} {status:ACCEPTED|REJECTED}` | provider |
| `POST /rents/{id}/initiate-payment` (proof multipart) | `PUT /rents/{id}/payment {method, proof}` | renter |
| `POST /rents/{id}/accept-payment` | `PATCH /rents/{id} {status:ACTIVE}` o `PATCH /rents/{id}/payment {accepted:true}` | provider |
| `POST /rents/{id}/cancel`, `/cancel-payment` | `PATCH /rents/{id} {status:CANCELLED}` / revertir pago | participante |
| `POST /rents/{id}/initiate-return` | `PATCH /rents/{id} {status:RETURN_INITIATED}` | renter |
| `POST /rents/{id}/confirm-return` | `PATCH /rents/{id} {status:COMPLETED}` | provider |
| `GET/POST /rents/{id}/review` (multipart) | `GET/POST /rents/{id}/review` | renter |
| `POST /rents/{id}/review/reply` | `PUT /rents/{id}/review/reply` | provider |
| `GET /products/{id}/reviews` | `GET /rents/reviews?productId={id}` (vista filtrada — ver nota) | público |

> **Reseñas — hogar canónico único bajo `/rents`.** Una reseña *pertenece a una reserva*, no a un producto: su URN canónica es `/rents/{id}/review` (item) y la colección vive en `/rents/reviews`. **No existe `/products/{id}/reviews`** — anidar la reseña bajo el producto le daría un segundo hogar de URN (duplicación, exactamente lo que prohíbe §2.2). "Reseñas de un producto" se modela como **filtro** sobre la colección canónica: `GET /rents/reviews?productId={id}` (`productId` = selector en query, no segmento de path). Mismo patrón que los reportes (§7.5). El segmento literal `reviews` tiene precedencia de ruteo sobre `/rents/{id}`.

> **PREGUNTA 5 (transiciones de estado).** Las acciones de Rent (aceptar/rechazar/pagar/cancelar/devolver) son intrínsecamente *acciones* sobre una máquina de estados, pero la cátedra pide "recursos no acciones". **¿Cuál de estos modelos prefieren?**
> - **(A) `PATCH /rents/{id}` con `{status: NUEVO_ESTADO}`** — el servidor valida la transición (409 si inválida). Una sola entrada, muy RESTful, pero esconde la intención (¿quién puede ir a qué estado?).
> - **(B) Sub-recursos con payload** donde hay datos (`PUT /rents/{id}/payment`, `POST /rents/{id}/review`) + `PATCH` para las transiciones simples (aceptar/cancelar/confirmar). **Híbrido — nuestra recomendación.**
> - **(C) Sub-recursos de acción explícitos** (`POST /rents/{id}/actions/accept`) — pragmático y legible, pero es "acción", lo que el doc de la cátedra desaconseja.

### 7.5 `reports` — moderación

**Hogar canónico único: `/reports`** (colección) y `/reports/{id}` (item). La relación con el producto se expresa como **filtro** (`?product={id}`) al leer/operar en lote, y como **campo del body** (`{productId}`) al crear — **nunca** como segmento de path. **No existe `/products/{id}/reports`.** Ver el principio "una entidad = una URN canónica" en §2.2.

| Actual | REST propuesto | Auth |
|---|---|---|
| `POST /products/{id}/report` | `POST /reports {productId, reason, comments}` → `201 + Location` (`productId` = atributo del reporte, va en el **body**) | USER (no owner) |
| `GET /admin/reports?...` | `GET /reports?status=&reason=&product=&reporter=&from=&to=&page=` | ADMIN |
| `GET /admin/reports/repeated` | `GET /reports?groupBy=product` | ADMIN |
| `GET /my-listings/products/{id}/reports` | `GET /reports?product={id}` (vista filtrada; ownership por `@PreAuthorize` sobre `#product`) | owner |
| `GET /admin/reports/{id}` | `GET /reports/{id}` | ADMIN/provider-scoped |
| `POST /admin/reports/{id}/resolve` | `PATCH /reports/{id} {resolution}` | ADMIN (no provider del producto) |
| `POST /admin/reports/{id}/start-review` | `PATCH /reports/{id} {status:UNDER_REVIEW}` | ADMIN |
| `POST /admin/reports/{id}/ask` | `POST /reports/{id}/questions {text}` | ADMIN |
| `POST /my-listings/reports/{id}/respond` | `POST /reports/{id}/responses {text}` | provider |
| `POST /admin/reports/by-product/{id}/bulk-resolve` | `PATCH /reports?product={id} {resolution}` (bulk; `product` = **selector** en query, body = nuevo estado — ver PREGUNTA 15) | ADMIN |

### 7.6 `locations`, `admin-actions`, `images`, `i18n`

| Actual | REST propuesto | Auth |
|---|---|---|
| (locations en catálogo/landing) | `GET /locations` (activas) | público |
| `POST /locations/request` | `POST /location-requests {city, region}` | USER |
| `GET /admin/locations` | `GET /location-requests?status=PENDING` + `GET /locations` | ADMIN |
| `POST /admin/locations/{id}/approve`/`reject` | `PATCH /location-requests/{id} {status, slug}` | ADMIN |
| `POST /admin/locations/create` | `POST /locations` | ADMIN |
| `GET /admin/actions?...` | `GET /admin-actions?actionType=&actor=&from=&to=&page=` | ADMIN |
| `GET /images/{id}` | `GET /images/{id}` (binario, ACL) | público/ACL |
| (i18n por cookie) | header `Accept-Language`; bundles en la SPA P9 | — |

---

## 8. Setup técnico de Jersey (resumen — detalle en los planes 01–03)

### 8.1 Dependencias y `web.xml`
- POM: `jersey-container-servlet-core`, `jersey-spring5`, `jersey-server` (excluyendo `javax.validation:validation-api`), `jersey-media-moxy`, `jersey-media-jaxb`, **`jersey-bean-validation`** (¡clave para `@Valid`!), y `jersey-media-multipart` si se usa multipart. `jersey.version = 2.43`.
- `web.xml`: **se saca el `DispatcherServlet`** y se mete Jersey como **filtro** en `/*` con `forwardOn404=true`. El `filter-mapping` de Jersey va **detrás** de `openEntityManagerInViewFilter` y de `springSecurityFilterChain` (ambos ya existen en el `web.xml` actual, en ese orden) para que apliquen primero.

### 8.2 El arco de Jersey Bean Validation (gotcha del video)
`@Valid` en el recurso **no se enforced** si falta `jersey-bean-validation` en `webapp/pom.xml` (un POST con datos inválidos da 500 en vez de 400). Fix: agregar la dep + un `ConstraintViolationMapper` que (a) extraiga el **leaf node** del property path (`password`, no `create.arg0.password`) y (b) **localice** el mensaje con el `MessageSource` de Spring (`Accept-Language`). Cuidado: `LocaleContextHolder.getLocale()` puede tirar **NPE** en el contexto Jersey — asegurar el locale en la cadena de filtros.

---

## 9. SPA (resumen — detalle en `05-spa-frontend.md`)

- **Framework:** la cátedra descarta **NextJS** (Pampero solo tiene Tomcat, sin Node en runtime). Quedan **React + Vite** o **Angular**. P10.
- **Hosting:** se sirve desde el WAR (build con `frontend-maven-plugin`), con `Cache-Control` + **file revving** (hash en nombres) y un `UnconditionalCacheFilter`. Jersey `forwardOn404` deja que los estáticos/la SPA se sirvan cuando la API devuelve 404.
- **i18n:** bundles propios de la SPA (`react-i18next` / `@angular/localize`); el server localiza solo los mensajes de error vía `Accept-Language`.
- **Auth:** token en Local Storage (riesgo XSS) o cookie (riesgo MITM) — ver §3.

---

## 10.  Preguntas abiertas para los profes (consolidado)

1. **Versionado** — ¿`application/vnd.paw.<recurso>.v1+json` en todos los endpoints desde el inicio, o `application/json` y versionado documentado a futuro?
2. **Auth/JWT** — ¿JWT (`jjwt`) OK? ¿Refresh token (equivalente al remember-me 30d) o un solo access token?
3. **Logout/revocación** — stateless puro (cliente descarta) vs blacklist server-side.
4. **Paginación** — ¿solo header `Link`, o además `X-Total-Count` / envelope en el body?
5. **Transiciones de estado de Rent/Report** — modelo A (`PATCH {status}`), B (híbrido sub-recurso+PATCH, recomendado), o C (sub-recursos de acción). ¿Cuál acepta el corrector?
6. **Mutaciones admin sobre users** (promote/demote/deactivate) — ¿`PATCH /users/{id}` con `{role}`/`{enabled}`, o sub-recursos de acción?
7. **HATEOAS** — adoptamos el campo `links` (`self` + recursos relacionados) en cada DTO. ¿Alcanza, o esperan además links a acciones disponibles por estado?
8. **Replicar producto** — ¿`POST /products {replicateFrom:id}` o un sub-recurso dedicado?
9. **i18n** — ¿bundles solo en la SPA + `Accept-Language` para errores, o exponer un endpoint `GET /messages?lang=`?
10. **SPA framework** — ¿React+Vite o Angular? ¿`frontend-maven-plugin` para hostear desde el WAR está OK?
11. **Multipart vs base64** — ¿cómo manejar upload de imágenes (producto, comprobante de pago, foto de perfil) en una API JSON? ¿`multipart/form-data` (jersey-media-multipart) o base64 en JSON, o endpoint binario aparte?
12. **`/api` namespace** — ¿paths de recurso al top level (como el ejemplo de la cátedra: `@Path("users")`) o bajo `/api`?
13. **Coexistencia** — ¿migración big-bang (la SPA reemplaza todo el front de una) o conviven JSP + API durante la transición (lo permite `forwardOn404`)?
14. **Alcance del final** — ¿hace falta cubrir el 100% de los ~70 endpoints, o un subconjunto representativo (catálogo + reserva + auth + moderación) alcanza para la nota?
15. **Bulk-resolve de reportes** — fijamos `/reports` como hogar canónico único (no reintroducir `/products/{id}/reports`). El reemplazo del viejo `by-product/{id}/bulk-resolve` es `PATCH /reports?product={id} {resolution}` (query = selector de cuáles reportes tocar, body = nuevo estado). ¿Lo aceptan así, o prefieren un sub-recurso de acción explícito para el lote?

---

## 11. Checklist REST (de la cátedra)

- [ ] Paths modelan recursos en jerarquía, nunca acciones.
- [ ] Verbo correcto por operación (`POST` crear / `PUT` reemplazar / `PATCH` parcial / `DELETE` borrar).
- [ ] Status codes correctos (`201`+`Location`, `204`, `404`/`403`/`405`/`409`).
- [ ] Paginación por `Link` header sobre el patrón 1+1.
- [ ] Content negotiation + media types versionados.
- [ ] DTOs en la frontera, no entidades JPA; cada DTO de salida con campo `links` (`self` + recursos relacionados como URI).
- [ ] API stateless con token (JWT), no sesión/cookies.
- [ ] `ExceptionMapper` por excepción (no try/catch en el recurso).
- [ ] `jersey-bean-validation` en el pom si se usa `@Valid` + `ConstraintViolationMapper` localizado.
- [ ] `filter-mapping` de Jersey detrás de OpenEntityManagerInView y Spring Security.

---

## Apéndice — Ver también
- Planes de ejecución: [`00-index.md`](00-index.md) → `01`–`05`.
- Wiki: `concepts/rest-api-jersey.md`, `concepts/spa-frontend.md`, `sources/clases-9-10-rest-jersey.md`, `concepts/hibernate-jpa.md` (patrón 1+1), `concepts/spring-security.md`.
