# 04 — Rollout recurso-por-recurso: controllers Spring MVC → recursos JAX-RS

> **Plan de ejecución** de la migración de los ~70 endpoints Spring MVC a recursos **Jersey/JAX-RS**, en **olas priorizadas**. Cada ola compila, se prueba con `curl -v` y se mergea antes de empezar la siguiente.
>
> **Insumo principal:** [`API_DOCUMENTATION.md` §7](API_DOCUMENTATION.md) (catálogo old→new completo). Este plan **no re-deriva** el modelo de recursos — lo ejecuta. Donde el contrato deja una decisión abierta (`Pn`), acá se elige la opción recomendada y se documenta.
>
> **Dependencias:** este plan presupone el setup de Jersey + `web.xml` + `ExceptionMapper`s (planes `01`–`03`) y la auth stateless/JWT (plan `02`). La **Ola 0** coordina explícitamente con `02`.
>
> **Regla de oro (cátedra, `API_DOCUMENTATION.md §0`):** *"Jersey reemplaza solo la capa de controllers; todo lo demás (security, services, persistencia, models, MessageSource, transacciones) sigue en Spring."* Esto significa que cada recurso JAX-RS es una **traducción 1:1** del `@Controller` existente — **nunca** se reimplementa lógica de negocio; se borra la que el controller tenía de más (porque ya vive en el service).

---

## 0. Objetivo

Convertir los ~70 endpoints Spring MVC (`@Controller` → `ModelAndView`) en **recursos JAX-RS** (`@Path` → `Response` JSON), en olas incrementales priorizadas por dependencia:

- **Ola 0:** `auth` + `users` → desbloquea todo lo autenticado.
- **Ola 1:** `products` (catálogo público, detalle, quote, availability, images) → el corazón público.
- **Ola 2:** `rents` (+ reviews) → ciclo de vida; aquí se decide el modelo de transiciones.
- **Ola 3:** product management (publish/edit/status/replicate/pauses), favorites, pickup-spots, history, statistics.
- **Ola 4:** moderación (`reports`), `locations`, `admin-actions`, admin sobre users/products.

Cada ola: **compila** (`mvn clean package`), **arranca** (`mvn jetty:run`) y **se prueba con `curl -v`** verificando status + headers (`Link`, `Location`, `Content-Type`) + JSON.

**Prueba de concepto antes de la Ola 0:** los endpoints que **ya devuelven JSON** hoy (`GET /products/{id}/quote`, `GET /images/{id}`) son la migración más directa (no hay que diseñar DTO ni borrar render de JSP). Hacerlos primero como smoke-test del setup Jersey (ver §"Endpoints ya-JSON" abajo).

---

## 1. Patrón de recurso JAX-RS canónico

Esqueleto a copiar para **todo** recurso (basado en `wiki/concepts/rest-api-jersey.md §7` — versión real del video, con inyección por constructor):

```java
@Component                                   // integración con Spring (DI de services)
@Path("products")                            // path base del recurso (sin /api — P12; ver §reglas)
public class ProductResource {

    @Context
    private UriInfo uriInfo;                 // para construir Location / self / Link

    private final ProductService productService;   // SOLO services (interfaces de service-contracts), NUNCA DAOs

    @Autowired
    public ProductResource(final ProductService productService) {   // inyección por CONSTRUCTOR
        this.productService = productService;
    }

    // ---- Colección paginada (GET) ----
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response list(@QueryParam("search")  @DefaultValue("") final String search,
                         @QueryParam("location") final String location,
                         @QueryParam("page")     @DefaultValue("1")  final int page,
                         @QueryParam("pageSize") @DefaultValue("12") final int pageSize) {
        // El service normaliza el query (trim/blank→null) y fija su page-size policy.
        // El DAO clampa la página (Pagination.clamp) — acá NO se re-clampa.
        final Page<Product> result = productService.findByCriteria(/* criteria armado con los query params */);
        final List<ProductDto> dtos = result.getContent().stream()
                .map(ProductDto.fromEntity(uriInfo))             // entidad -> DTO con bloque links (self + relacionados)
                .collect(Collectors.toList());
        return PaginationLinks.attach(                            // helper §1.1: setea el header Link
                Response.ok(new GenericEntity<List<ProductDto>>(dtos) {}),
                uriInfo, result)
                .build();
    }

    // ---- Recurso por id (GET) ----
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public Response get(@PathParam("id") final long id) {        // @PathParam con nombre EXPLÍCITO
        final Product product = productService.getProductById(id);   // 404 lo tira el service vía ResourceNotFoundException → mapper
        return Response.ok(ProductDto.fromEntity(uriInfo, product)).build();
    }

    // ---- Crear (POST) → 201 + Location ----
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response create(@Valid final CreateProductDto dto,
                           @ModelAttribute("loggedUser") final User loggedUser /* o resuelto del SecurityContext en plan 02 */) {
        final Product created = productService.createProduct(/* dto.getX(), loggedUser.getId(), ... */);
        final ProductDto body = ProductDto.fromEntity(uriInfo, created);
        return Response.created(body.getLinks().get("self"))     // 201 + header Location = links.self del DTO
                       .entity(body).build();                    // (única fuente del self; no recomputar la URI a mano)
    }

    // ---- Reemplazo total (PUT) — owner ----
    @PUT
    @Path("/{id}")
    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")   // ownership DECLARATIVO, reusado tal cual
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response update(@PathParam("id") final long id, @Valid final EditProductDto dto) {
        productService.editProduct(/* id, dto... */);
        return Response.ok(ProductDto.fromEntity(uriInfo, productService.getProductById(id))).build();
    }

    // ---- Actualización parcial (PATCH) — transición de estado ----
    @PATCH
    @Path("/{id}")
    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response patch(@PathParam("id") final long id, @Valid final ProductPatchDto dto) {
        productService.updateStatus(id, dto.getStatus());        // el service valida la transición → 409 vía mapper
        return Response.ok(ProductDto.fromEntity(uriInfo, productService.getProductById(id))).build();
    }

    // ---- Borrar (soft delete) → 204 ----
    @DELETE
    @Path("/{id}")
    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    public Response delete(@PathParam("id") final long id) {
        productService.updateStatus(id, ProductStatus.DELETED);  // soft delete (dominio)
        return Response.noContent().build();                     // 204
    }
}
```

**Puntos no-negociables del esqueleto:**

| Elemento | Regla |
|---|---|
| `@Component` + constructor `@Autowired` | DI de Spring; **inyección por constructor** (no field), igual que el video |
| Inyección | **solo services** (interfaces de `service-contracts`); jamás DAOs (regla `docs/domain-and-layering.md`) |
| `@Context UriInfo` | único punto para armar `Location`, `self`, `Link` |
| `@PathParam("id")` / `@QueryParam("x")` | **nombre explícito siempre** (`docs/guidelines.md`; no depender de `-parameters`) |
| `@QueryParam` + `@DefaultValue` | toda paginación/filtro opcional con default; valor inválido de enum → se ignora (no 500), igual que hoy en el catálogo |
| `Response.ok(new GenericEntity<List<Dto>>(...){})` | clase anónima `{}` obligatoria para conservar el genérico (type erasure) |
| `Response.created(uri)` | 201 + `Location` al crear |
| `Response.noContent()` | 204 al borrar / acción sin body |
| `@PreAuthorize(...)` + access handler | ownership **declarativo**, reusado tal cual de los controllers (ver §reglas) |
| **No `try/catch` de negocio** | las excepciones de service suben a los `ExceptionMapper`s del plan `03` |
| DTOs en la frontera | nunca entidad JPA (evita filtrar `password`/`cbu` y `LazyInitializationException`) |

### 1.1 Helper de paginación — header `Link` (una sola vez, reutilizable)

El header `Link` (`rel="first"/"prev"/"next"/"last"`) se arma **una sola vez** en un helper estático, alimentado por un `Page<T>` (que ya trae `pageNumber`/`pageSize`/`totalCount`/`totalPages` clampados por el DAO) + el `UriInfo`. Nunca se concatena a mano en cada recurso.

```java
public final class PaginationLinks {

    private PaginationLinks() { /* util no instanciable */ }

    /** Setea el header Link en el ResponseBuilder a partir del Page y la URI actual. */
    public static <T> Response.ResponseBuilder attach(final Response.ResponseBuilder rb,
                                                      final UriInfo uriInfo,
                                                      final Page<T> page) {
        final int last    = Math.max(page.getTotalPages(), 1);   // Page ya viene clampado del DAO
        final int current = page.getPageNumber();
        final UriBuilder base = uriInfo.getRequestUriBuilder();  // preserva search/filtros/pageSize

        final List<Link> links = new ArrayList<>();
        links.add(pageLink(base, 1,    "first"));
        if (current > 1)    links.add(pageLink(base, current - 1, "prev"));
        if (current < last) links.add(pageLink(base, current + 1, "next"));
        links.add(pageLink(base, last, "last"));

        // (opcional P4) rb.header("X-Total-Count", page.getTotalCount());
        return rb.links(links.toArray(new Link[0]));
    }

    private static Link pageLink(final UriBuilder base, final int p, final String rel) {
        return Link.fromUriBuilder(base.clone().replaceQueryParam("page", p)).rel(rel).build();
    }
}
```

**Notas:**
- `replaceQueryParam("page", p)` **preserva los demás query params** (search, location, category, pageSize…) → el cliente puede seguir el link sin perder el estado de filtro. Es el equivalente REST de los hidden-fields del JSP.
- El **clamp ya lo hizo el DAO** (patrón `Pagination.clamp`, `docs/pagination-and-search.md`). El recurso forwardea `page` crudo y **no re-clampa**; `Page.getPageNumber()` ya viene corregido (un `?page=999` devuelve la última página, no una fantasma).
- La query subyacente sigue el patrón **1+1** de JPA (`wiki/concepts/hibernate-jpa.md §Paginación`): query 1 native pagina IDs, query 2 JPQL `WHERE id IN (:ids)` rehidrata con `JOIN FETCH`. **Esto ya está implementado en los DAOs paginados** — el recurso no lo toca.
- `P4` (open): si el corrector pide total count explícito, descomentar `X-Total-Count`. Default del plan: solo `Link`.

---

## 2. Olas de migración

> Cada tabla usa los endpoints **exactos** de `API_DOCUMENTATION.md §7`. Columna "controller actual → qué se borra" = lógica que el `@Controller` tenía y que en el recurso desaparece porque ya vive en el service (regla "nada de negocio en el recurso").

### Ola 0 — `auth` + `users` (desbloquea todo lo autenticado · coord. plan 02)

**Recursos:** `AuthResource`, `UserResource`, + recursos de token. Auth handler: ninguno propio (la authn la da el filtro JWT del plan 02; authz por `@PreAuthorize`/rol).

| Endpoint REST | Verbo | DTO in / out | Auth | Pag.? | Transformación (qué se borra del controller) |
|---|---|---|---|---|---|
| `POST /auth` | POST | `LoginDto` / `{token, UserDto}` | público | — | Crea la autenticación (login). Reemplaza el formLogin de Spring; el token lo emite el filtro/endpoint del plan 02. `LoginController` desaparece. `/auth` es sustantivo: el verbo lo da el método HTTP, no la URL |
| `DELETE /auth` *(opc. P3)* | DELETE | — / 204 | auth | — | Destruye la autenticación (logout). Stateless: por default el cliente descarta el token; no hay `POST /logout` propio (era de Spring) |
| `POST /users` | POST | `CreateUserDto` / 201+Location | público | — | `RegisterController`: el armado de `User`/validación queda en `@Valid` DTO + `UserService.register`. Se borra el manejo de `BindingResult`/redirect PRG |
| `GET /users` | GET | — / `List<UserDto>` | ADMIN | sí (`Link`) | `AdminController` (`/admin/users?search&page`): el clamp/paginado ya está en `UserService`/DAO; recurso solo arma `Link` |
| `GET /users/{id}` | GET | — / `UserDto` | self/ADMIN | — | Reemplaza la resolución de `loggedUser` de `CurrentUserAdvice`. **Sin `/users/me`** (viola la canonicidad de la URI): el id propio sale de la respuesta de `POST /auth` (`{token, user}`) / claim `sub` del JWT; `@PreAuthorize` compara `#id` contra el token |
| `PATCH /users/{id}` | PATCH | `UserPatchDto` (parcial: name/surname/cbu/address/availability) / `UserDto` | self | — | `ProfileController.name/surname/cbu/address/availability`: 5 POSTs → 1 PATCH parcial. Validación cross-field (availability range) ya es validador de form → DTO `@Valid` |
| `PUT /users/{id}/password` | PUT | `ChangePasswordDto` / 200 | self | — | `ProfileController.password`: `@PasswordMatch` se reusa sobre el DTO |
| `PUT /users/{id}/profile-picture` | PUT | multipart (P11) / 200 | self | — | `ProfileController.photo`: multipart vía `jersey-media-multipart`; el `ImageService` ya guarda el blob |
| `PATCH /users/{id}` `{enabled:false}` | PATCH | `UserPatchDto` / `UserDto` | self | — | `ProfileController.deactivate` (soft delete recuperable). P6 — modelo `PATCH {enabled}` |
| `POST /users/{id}/password-reset` | POST | — / 201 | ADMIN | — | `AdminController` reset-password: crea token; `PasswordResetService` intacto |
| `POST /admin-invites` | POST | `AdminInviteDto` / 201 | ADMIN | — | `AdminController` invite-admin: la lógica stub-row/normalización de email ya vive en `UserService.inviteAdmin` |
| `PATCH /users/{id}` `{role}` / `{enabled}` | PATCH | `UserPatchDto` / `UserDto` | ADMIN | — | `AdminController` promote/demote/deactivate/reactivate → un PATCH con authz ADMIN. P6 |
| `GET /users/{id}/favorites` | GET | — / `List<ProductDto>` | USER | sí | (ver Ola 3 — favorites; listado aquí solo si conviene) |
| `GET /users/{id}/history` | GET | — / `List<...>` | USER | sí (`Link`) | `HistoryController` (`/my-history`): paginado ya en service/DAO |
| **Tokens** | | | | | |
| `POST /email-verifications` `{token}` | POST | `TokenDto` / 200 | público | — | `VerifyEmailController` (era `GET ?token`): pasa a POST con token en body; `EmailVerificationService` intacto. Token inválido → 410 (mapper plan 03) |
| `POST /users/{id}/email-verification` | POST | — / 200 | público | — | `VerifyEmailController.resend` |
| `POST /password-resets` `{email}` | POST | `EmailDto` / 200 | público | — | `PasswordResetController.forgot` (anti-enumeración: 200 siempre) |
| `POST /password-resets/{token}` | POST | `ResetPasswordDto` / 200 | público | — | `PasswordResetController.reset` (era `GET/POST ?token`); `@PasswordMatch` reusado. Token inválido/expirado → 410 |
| `POST /account-reactivations` `{email,password}` | POST | `ReactivateDto` / 200 | público | — | `AccountReactivateController` |

**Checkpoint Ola 0:** login devuelve token; `GET /users/{id}` (con el id del login) con `Authorization: Bearer` devuelve el usuario; `POST /users` con DTO inválido devuelve **400** (no 500 → confirma que `jersey-bean-validation` está en el classpath, `wiki §8`).

### Ola 1 — `products` (catálogo público, detalle, quote, availability, images)

**Recursos:** `ProductResource` (catálogo + detalle), `ProductQuoteResource`, `ProductAvailabilityResource`, `ImageResource`. Auth handler: `ProductAccessHandler`, `ImageAccessHandler`.

| Endpoint REST | Verbo | DTO in / out | Auth | Pag.? | Transformación (qué se borra del controller) |
|---|---|---|---|---|---|
| `GET /products?location=&category=&gender=&condition=&currency=&search=&minRating=&orderBy=&direction=&dateFrom=&dateTo=&minPrice=&maxPrice=&page=` | GET | — / `List<ProductDto>` | público | sí (`Link`) | `CatalogController`: **se borra todo `buildFilterQueryString` y `parseCategoryFilters`** (finding TP1 §2.1) — el armado de `CatalogCriteria` ya está en `CatalogService`/`ProductService`; los query params se mapean al criteria y listo. El escape de `%`/`_` del `LIKE` ya está en el service/DAO |
| `GET /products/{id}` | GET | — / `ProductDto` | público | — | `ProductController`: el `effectivePrice`/`images`/`rating` ya los hidrata el service; el recurso solo serializa |
| `GET /products/{id}/quote?from=&to=` | GET | — / `QuoteDto` | público | — | **Ya es JSON** → migración casi directa (ver §PoC). El desglose por segmento ya lo calcula `PriceService`/`ProductService` |
| `GET /products/{id}/availability` | GET | — / `AvailabilityDto` | público | — | **Ya es JSON embebido** → directo. Blocks/pauses solapados los resuelve el service |
| `GET /products/{id}/images` | GET | — / `List<Long>` (ids) | público/ACL | — | El agregado `Product` lleva `imageIds`, no bytes (plan `product-image-ids`); el recurso devuelve ids |
| `GET /images/{id}` | GET | — / binario | público/ACL | — | **Ya es binario JSON-agnóstico** → directo. **Se borra `ImageController.detectContentType`** (finding TP1 §2.1 — magic bytes) si todavía vive en el controller: ya está en `ImageService`. ACL vía `ImageAccessHandler` |

**Checkpoint Ola 1:** `curl -v 'http://localhost:8080/products?location=BARILOCHE&page=2'` devuelve 200 + header `Link` con `first/prev/next/last` y JSON de productos ACTIVE; `?page=999` clampa a la última página (no vacío); `?location=XXXX` inválido ignora el filtro (no 500).

### Ola 2 — `rents` (+ reviews) · DECISIÓN de transiciones de estado

**Recursos:** `RentResource`, `RentReviewResource`. Auth handler: `RentAccessHandler` (`canCreateRent`, `canAccessAsProvider/Renter/Participant`).

**Decisión de transiciones (`API_DOCUMENTATION.md §7.4`, P5): se recomienda el MODELO B (híbrido).**

- **Modelo A** (`PATCH /rents/{id} {status}` para todo): muy RESTful pero esconde la intención (quién puede ir a qué estado) y mezcla en un endpoint transiciones que llevan payload (pago) con las que no.
- **Modelo C** (`POST /rents/{id}/actions/accept`): legible pero es "acción", lo que la cátedra desaconseja.
- **Modelo B (elegido):** **sub-recurso con payload** donde hay datos (pago, reseña, reply) + **`PATCH`** para las transiciones simples sin payload (aceptar/rechazar/cancelar/iniciar-devolución/confirmar). El service valida la transición de la máquina de estados y tira `409` (`InvalidRentStateException`) si es inválida — esa lógica **no se toca**, ya existe en `RentService`.

| Endpoint REST | Verbo | DTO in / out | Auth (handler) | Pag.? | Cómo se ve la transición (Modelo B) |
|---|---|---|---|---|---|
| `POST /rents` `{productId, from, to, pickupSpotId, paymentMethod}` | POST | `CreateRentDto` / 201+Location | renter (`canCreateRent`) | — | `RentRequestController`: el chequeo self-provider ya lo deniega `@PreAuthorize canCreateRent` antes del recurso (`fix-remove-duplicate-self-provider-validator`). El cálculo de total/snapshot ya está en el service |
| `GET /rents/{id}` | GET | — / `RentDto` | participante (`canAccessAsParticipant`) | — | `RentRequestController.show` |
| `GET /rents?role=renter&filter=&page=` | GET | — / `List<RentDto>` | renter | sí (`Link`) | `DashboardController.my-rents`: el filtro por estado/rol ya está en el service. **Sub-tabs/filtros NO se computan en el recurso** |
| `GET /rents?role=provider&filter=&page=` | GET | — / `List<RentDto>` | provider | sí (`Link`) | `DashboardController.my-products-rents` |
| `PATCH /rents/{id}` `{status:ACCEPTED\|REJECTED}` | PATCH | `RentPatchDto` / `RentDto` | provider (`canAccessAsProvider`) | — | **Transición simple sin payload** → PATCH. `RentRequestController.respond` (`@RequestParam accepted` → DTO). Service valida estado → 409 si inválido |
| `PUT /rents/{id}/payment` `{method, proof}` | PUT | multipart `PaymentDto` (P11) / `RentDto` | renter | — | **Transición con payload (comprobante)** → sub-recurso `PUT`. `RentRequestController.initiate-payment` |
| `PATCH /rents/{id}/payment` `{accepted:true}` | PATCH | `PaymentReviewDto` / `RentDto` | provider | — | `RentRequestController.accept-payment` (provider acepta el comprobante → estado ACTIVE) |
| `PATCH /rents/{id}` `{status:CANCELLED}` | PATCH | `RentPatchDto` / `RentDto` | participante | — | `RentRequestController.cancel` / `cancel-payment` |
| `PATCH /rents/{id}` `{status:RETURN_INITIATED}` | PATCH | `RentPatchDto` / `RentDto` | renter | — | `RentRequestController.initiate-return` |
| `PATCH /rents/{id}` `{status:COMPLETED}` | PATCH | `RentPatchDto` / `RentDto` | provider | — | `RentRequestController.confirm-return` |
| `GET /rents/reviews?productId={id}` | GET | — / `ReviewDto[]` (`Link`) | público | — | Reemplaza `GET /products/{id}/reviews`. Colección canónica de reseñas (viven bajo `/rents`, no bajo `/products`); `productId` = filtro. El literal `reviews` rutea antes que `/rents/{id}`. Delega en `ReviewService.findByProductId` paginado |
| `GET /rents/{id}/review` | GET | — / `ReviewDto` | participante | — | `RentRequestController.review` (GET) |
| `POST /rents/{id}/review` | POST | multipart `CreateReviewDto` (fotos, P11) / 201+Location | renter | — | **Reseña lleva payload** → sub-recurso `POST`. `@ValidReviewImages` reusado. La regla "rent reseñable" ya está en `ReviewService` (finding TP1 §2.1 — se borró de `DashboardController.computeReviewableRentIds`) |
| `PUT /rents/{id}/review/reply` | PUT | `ReviewReplyDto` / `ReviewDto` | provider | — | `RentRequestController.review.reply`; `ReviewAlreadyRepliedException` → 409 |

**Checkpoint Ola 2:** crear rent (201+Location); `PATCH {status:ACCEPTED}` sobre un rent en estado inválido → **409**; provider que no es dueño → **403** (`canAccessAsProvider`); listar `?role=renter` paginado con `Link`.

### Ola 3 — product management, favorites, pickup-spots, history, statistics

**Recursos:** ampliación de `ProductResource` (POST/PUT/PATCH/DELETE/replicate), `ProductPausesResource`, `ProductStatisticsResource`, `FavoritesResource`, `PickupSpotResource`, (history ya en Ola 0). Auth handlers: `ProductAccessHandler`, `PickupSpotAccessHandler`.

| Endpoint REST | Verbo | DTO in / out | Auth (handler) | Pag.? | Transformación (qué se borra del controller) |
|---|---|---|---|---|---|
| `POST /products` | POST | multipart `CreateProductDto` (P11) / 201+Location | USER | — | `PublishProductController`: validación de size/category (`@ProductSizeForCategory`) y payment methods (`@ValidProductPaymentMethods`) reusadas; redirect PRG desaparece |
| `PUT /products/{id}` | PUT | `EditProductDto` / `ProductDto` | owner (`isOwner`) | — | `EditProductController`: reemplaza `POST /products/{id}/edit`. Gestión async de imágenes ya en service |
| `PATCH /products/{id}` `{status}` | PATCH | `ProductPatchDto` / `ProductDto` | owner | — | `MyListingsController.status`: `@ProviderSettableStatus` reusado; el service revalida (defensa en profundidad) y tira 409 |
| `DELETE /products/{id}` | DELETE | — / 204 | owner / ADMIN | — | Soft delete. Auto-conclusión de reports PENDING ya en el service (`auto-conclude-reports-on-product-deletion`) |
| `POST /products` `{replicateFrom:id}` (P8) | POST | `ReplicateDto` / 201+Location | owner del origen | — | `ReplicateProductController`: el `copyImage` in-DB + threading de availability/spots ya está en el service (`fix-replicate-*`). `BaseProductFormController` desaparece como base de `@Controller` |
| `PATCH /products/{id}` `{status}` (admin) | PATCH | `ProductPatchDto` / `ProductDto` | ADMIN | — | `AdminController` pause/resume/delete → mismo PATCH con authz ADMIN |
| `GET /products/{id}/statistics` | GET | — / `StatisticsDto` | owner | — | `ProductStatisticsController`: todo el cálculo ya está en `ProductStatistics` (models) / `ProductStatisticsService` |
| `GET /products/{id}/pauses` | GET | — / `List<PauseDto>` | owner | — | `PausesController` |
| `POST /products/{id}/pauses` | POST | `CreatePauseDto` / 201+Location | owner | — | `PausesController.create`; validación de rango (`@ValidAvailabilityRange`) reusada |
| `DELETE /products/{id}/pauses/{blockId}` | DELETE | — / 204 | owner | — | `PausesController.delete` |
| `GET /users/{id}/products` (o `GET /products?owner={id}`)  | GET | — / `List<ProductDto>` | USER | sí (`Link`) | `MyListingsController.list`: el badge "30+ días sin reservas" ya lo computa el service/`@Formula` |
| `GET /users/{id}/favorites` | GET | — / `List<ProductDto>` | USER | sí (`Link`) | `FavoritesController.list` |
| `PUT /users/{id}/favorites/{pid}` | PUT | — / 200 | USER | — | `FavoritesController.add`: **idempotente** → `PUT` (no POST). El self-favorite lo deniega `@PreAuthorize` (`fix-m-h3-02`). El service ya no decide ownership |
| `DELETE /users/{id}/favorites/{pid}` | DELETE | — / 204 | USER | — | `FavoritesController.remove` |
| `GET /users/{id}/pickup-spots` | GET | — / `List<PickupSpotDto>` | self | — | `ProfileController.pickup-spots` |
| `POST /users/{id}/pickup-spots` | POST | `CreatePickupSpotDto` / 201+Location | self | — | `ProfileController` + `PickupSpotSetupController` (onboarding): el primer-spot+backfill (`createFirstPickupSpotWithBackfill`) ya está en el service. Unicidad catálogo-level la tira `PickupSpotServiceImpl.addSpot` → 409 |
| `PUT /users/{id}/pickup-spots/{spotId}` | PUT | `EditPickupSpotDto` / `PickupSpotDto` | self (`PickupSpotAccessHandler`) | — | `ProfileController.pickup-spots.edit` |
| `DELETE /users/{id}/pickup-spots/{spotId}` | DELETE | — / 204 | self | — | `ProfileController.pickup-spots.delete` (soft delete; `PickupSpotInUseException` → 409) |

**Checkpoint Ola 3:** publicar producto multipart (201+Location); `PATCH {status:PENDING_LOCATION}` (estado no settable por provider) → **400** (`@ProviderSettableStatus`) o **409** (defensa en profundidad); `PUT /favorites/{pid}` dos veces → idempotente (200 ambas); favoritear producto propio → **403**.

### Ola 4 — moderación (`reports`), `locations`, `admin-actions`, admin

**Recursos:** `ReportResource`, `ProductReportsResource`, `LocationResource`, `LocationRequestResource`, `AdminActionResource`. Auth handler: `ReportAccessHandler` (+ conflict-of-interest guard).

| Endpoint REST | Verbo | DTO in / out | Auth (handler) | Pag.? | Transformación (qué se borra del controller) |
|---|---|---|---|---|---|
| `POST /reports` `{productId, reason, comments}` (o `POST /products/{id}/reports`)  | POST | `CreateReportDto` / 201+Location | USER (no owner) | — | `ReportController.create`: `@ReportReasonRequired` reusado |
| `GET /reports?status=&reason=&product=&reporter=&from=&to=&page=` | GET | — / `List<ReportDto>` | ADMIN | sí (`Link`) | `AdminController.reports`: `ReportCriteria` ya consolida los filtros (plan `report-criteria`); recurso solo mapea query params → criteria |
| `GET /reports?groupBy=product` | GET | — / `List<...>` | ADMIN | sí | `AdminController.repeated` |
| `GET /reports/{id}` | GET | — / `ReportDto` | ADMIN/provider-scoped (`ReportAccessHandler`) | — | `AdminController.reportDetail` / `MyListingsProductReportsController` |
| `PATCH /reports/{id}` `{resolution}` | PATCH | `ResolveReportDto` / `ReportDto` | ADMIN, no provider del producto | — | `AdminController.resolve`: `@AdminSelectableResolution` reusado; conflict-of-interest guard (`isProviderOfReport`) → 403. Service revalida → 409 |
| `PATCH /reports/{id}` `{status:UNDER_REVIEW}` | PATCH | `ReportPatchDto` / `ReportDto` | ADMIN | — | `AdminController.start-review` (snapshot `status_before_review` ya en service) |
| `POST /reports/{id}/questions` `{text}` | POST | `AskDto` / 201 | ADMIN | — | `AdminController.ask` (back-and-forth admin↔provider) |
| `POST /reports/{id}/responses` `{text}` | POST | `RespondDto` / 201 | provider | — | `MyListingsReportsController.respond` |
| `PATCH /products/{id}/reports` `{resolution}` (bulk)  | PATCH | `BulkResolveDto` / 200 | ADMIN | — | `AdminController.bulk-resolve`: `@AdminSelectableResolution` reusado |
| `GET /locations` | GET | — / `List<LocationDto>` | público | — | locations activas (landing/catálogo) |
| `POST /location-requests` `{city, region}` | POST | `LocationRequestDto` / 201+Location | USER | — | `RequestLocationController` |
| `GET /location-requests?status=PENDING` | GET | — / `List<...>` | ADMIN | sí | `AdminLocationController.list` |
| `PATCH /location-requests/{id}` `{status, slug}` | PATCH | `LocationRequestPatchDto` / `...` | ADMIN | — | `AdminLocationController.approve/reject`: usa `findByIdWithRequester` (JOIN FETCH, `fix-b-cat-b06`); estado no-PENDING → 409 (`fix-m-h3-01`) |
| `POST /locations` | POST | `CreateLocationDto` / 201+Location | ADMIN | — | `AdminLocationController.create` |
| `GET /admin-actions?actionType=&actor=&from=&to=&page=` | GET | — / `List<AdminActionDto>` | ADMIN | sí (`Link`) | `AdminController.actions`: los filtros (actionType+targetType+rango) ya están en el service/DAO (plan `admin-actions-filters`) |

**Checkpoint Ola 4:** admin lista reports filtrados con `Link`; admin que es provider del producto reportado intenta `PATCH /reports/{id}` → **403** (conflict-of-interest); resolver un report ya resuelto → **409**.

---

## 3. Endpoints que ya son JSON — prueba de concepto (hacer PRIMERO)

`GET /products/{id}/quote?from&to` y `GET /images/{id}` **ya devuelven JSON/binario hoy** (no rinden JSP). Migrarlos antes de la Ola 0 valida el setup de Jersey sin tener que diseñar DTOs ni borrar render:

- `GET /products/{id}/quote` → `ProductQuoteResource.quote(...)` devolviendo `Response.ok(quoteDto)`. El desglose por segmento ya lo calcula el service.
- `GET /images/{id}` → `ImageResource.get(...)` devolviendo `Response.ok(bytes).type(contentType)` con ACL vía `ImageAccessHandler`. El `detectContentType` ya vive en `ImageService` (no re-introducir el magic-bytes del controller — finding TP1 §2.1).

Smoke-test: `curl -v 'http://localhost:8080/products/1/quote?from=2026-07-01&to=2026-07-05'` → 200 + `Content-Type: application/json` + JSON. Si esto anda, el filtro de Jersey + DI de services + serialización están OK.

---

## 4. Reglas a respetar (CLAUDE.md / docs)

Se aplican **idénticas** a como hoy aplican a los `@Controller` — el recurso JAX-RS es solo otra forma de la capa web:

- **Ownership declarativo:** `@PreAuthorize` en el método del recurso + access handler de `webapp.auth` (`ProductAccessHandler`/`RentAccessHandler`/`ReportAccessHandler`/`ImageAccessHandler`/`PickupSpotAccessHandler`). **Nunca** decidir ownership dentro del service ni con `if` manual en el recurso. (`docs/security.md`; finding TP1 reincidente). El SpEL (`#id`, `#productId`) resuelve por nombre gracias a `<parameters>true</parameters>` ya configurado.
- **Cero lógica de negocio en el recurso** (igual que en controllers): nada de filtrar/ordenar/deduplicar colecciones, decidir precios, computar "rent reseñable", parsear filtros de catálogo o serializar query strings a mano. Todo eso ya está en services (los 4 findings nominales de `correcciones-cohorte.md §2.1` ya se movieron). El recurso: recibe params/DTO → llama al service → arma `Response`.
- **Paginación con clamp en el DAO:** el recurso forwardea `page`/`pageSize` crudos; el DAO clampa (`Pagination.clamp`, ambos bounds). **No re-clampear** en el recurso ni en el service (`docs/pagination-and-search.md`).
- **N+1 / patrón 1+1:** las colecciones paginadas usan el patrón 1+1 ya implementado en los DAOs (query IDs + query `IN (:ids)` con `JOIN FETCH`). El recurso no itera `findById`. DTOs se construyen sobre entidades ya hidratadas en la sesión (cuidado con lazy: hidratar en el service/DAO antes de mapear al DTO fuera de la transacción).
- **`@PathParam`/`@QueryParam` con nombre explícito** siempre (`docs/guidelines.md`).
- **DTOs en la frontera, nunca entidad JPA:** evita filtrar `password`/`cbu` y `LazyInitializationException` al serializar relaciones lazy. Factory estática `Dto.fromEntity(uriInfo, entity)` que arma el bloque `links` (`self` + recursos relacionados como URI).
- **No `try/catch` de negocio en el recurso:** las excepciones de service suben a los `ExceptionMapper`s (plan `03`). Mismo principio que el `@ControllerAdvice` de hoy.
- **`@Valid` enforced** solo si `jersey-bean-validation` está en `webapp/pom.xml` (gotcha del video, plan `01`); validadores custom y validation groups se reusan tal cual sobre los DTOs.

---

## 5. Cómo probarlo (por ola)

Por ola, con la app en Jetty (`mvn jetty:run`, `localhost:8080`), `curl -v` verificando **status + headers + JSON**:

```bash
# --- Ola 0 ---
curl -v -H 'Content-Type: application/json' -d '{"email":"a@b.com","password":"secret123"}' \
     http://localhost:8080/auth                             # 201 + {token,user}
TOKEN=...   # del paso anterior
UID=...     # user.id de la respuesta del login (no hay /users/me — la URI debe ser canónica)
curl -v -H "Authorization: Bearer $TOKEN" http://localhost:8080/users/$UID   # 200 + UserDto
curl -v -H 'Content-Type: application/json' -d '{"email":"x","password":"s"}' \
     http://localhost:8080/users                            # 400 (NO 500 → jersey-bean-validation OK)
curl -v -H 'Content-Type: application/json' -d '{...válido...}' \
     http://localhost:8080/users                            # 201 + Location: /users/{id}

# --- Ola 1 ---
curl -v 'http://localhost:8080/products?location=BARILOCHE&page=2'         # 200 + Link: ...rel="next"/"last"
curl -v 'http://localhost:8080/products?page=999'                          # 200 clampado a la última (no vacío)
curl -v 'http://localhost:8080/products?location=NOEXISTE'                 # 200 filtro ignorado (no 500)
curl -v 'http://localhost:8080/products/1/quote?from=2026-07-01&to=2026-07-05'  # 200 + JSON (PoC)
curl -v http://localhost:8080/images/1                                     # 200 + Content-Type: image/...

# --- Ola 2 ---
curl -v -X POST -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"productId":1,"from":"2026-07-01","to":"2026-07-05","pickupSpotId":3,"paymentMethod":"CASH"}' \
     http://localhost:8080/rents                            # 201 + Location: /rents/{id}
curl -v -X PATCH -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"status":"ACCEPTED"}' http://localhost:8080/rents/12             # 200 ó 409 (transición inválida)
curl -v -X PATCH -H "Authorization: Bearer $OTRO" ... /rents/12            # 403 (no es el provider)

# --- Ola 3 ---
curl -v -X PUT -H "Authorization: Bearer $TOKEN" http://localhost:8080/users/$UID/favorites/5   # 200 (idempotente)
curl -v -X DELETE -H "Authorization: Bearer $TOKEN" http://localhost:8080/users/$UID/favorites/5 # 204

# --- Ola 4 ---
curl -v -H "Authorization: Bearer $ADMIN" 'http://localhost:8080/reports?status=PENDING&page=1'  # 200 + Link
curl -v -X PATCH -H "Authorization: Bearer $ADMIN_PROVIDER" -d '{"resolution":"DISMISSED"}' \
     http://localhost:8080/reports/7                        # 403 (conflict of interest)
```

Verificar en cada respuesta: `< HTTP/1.1 <status>`, `< Link: ...`, `< Location: ...`, `< Content-Type: application/json`, y el body JSON (sin `password`/`cbu`).

---

## 6. Checklist por ola

Para cada ola, antes de mergear:

- [ ] `mvn clean package` compila (toda la ola).
- [ ] `mvn jetty:run` levanta sin error (filtro Jersey detrás de OpenEntityManagerInView + Spring Security).
- [ ] Cada recurso: `@Component` + constructor `@Autowired` + `@Context UriInfo`; inyecta **solo services**, jamás DAOs.
- [ ] Verbo correcto por operación (`POST` crear / `PUT` reemplazar-o-idempotente / `PATCH` parcial / `DELETE` borrar).
- [ ] `201 Created` + header `Location` en cada creación; `204 No Content` en cada borrado/acción sin body.
- [ ] Colecciones paginadas: header `Link` (`first/prev/next/last`) vía `PaginationLinks.attach`; clamp en el DAO (no re-clampear); patrón 1+1.
- [ ] `@PathParam`/`@QueryParam` con **nombre explícito** + `@DefaultValue` en los opcionales.
- [ ] Ownership: `@PreAuthorize` + access handler reusado; cero ownership en service, cero `if` manual en el recurso.
- [ ] DTOs en la frontera (nunca entidad JPA); sin `password`/`cbu` en la salida; sin `LazyInitializationException`.
- [ ] Cero lógica de negocio en el recurso (sin filtrar/ordenar/deduplicar/parsear filtros/serializar query strings); confirmar que los findings TP1 §2.1 no reaparecen.
- [ ] Cero `try/catch` de negocio en el recurso; las excepciones suben a los `ExceptionMapper`s.
- [ ] `@Valid` enforced (DTO inválido → 400, no 500) → confirma `jersey-bean-validation`.
- [ ] Pruebas `curl -v` de la ola pasan (status + headers + JSON correctos).
- [ ] Mensajes de error localizados (`Accept-Language`) vía `ConstraintViolationMapper` + `MessageSource` (es/en/fr).
- [ ] El `@Controller` Spring MVC equivalente queda **borrado** (o detrás de `forwardOn404` solo si se decide coexistencia — P13).

---

## Apéndice — Ver también

- [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md) — contrato (§7 catálogo old→new, §2 verbos/status, §4 `Link`, §7.4 transiciones Rent).
- Planes hermanos: `00-index.md`, `01` (setup Jersey + `web.xml`), `02` (auth stateless/JWT), `03` (`ExceptionMapper`s), `05` (SPA).
- Wiki: `concepts/rest-api-jersey.md` (§3 `Link`, §6–§7 `UserController` real + `GenericEntity`, §8 Jersey Bean Validation), `concepts/hibernate-jpa.md` (§Paginación 1+1).
- Reglas: `docs/security.md` (ownership declarativo), `docs/pagination-and-search.md` (clamp en DAO), `docs/domain-and-layering.md` (cero negocio en la capa web), `docs/correcciones-cohorte.md` §2.1 (findings TP1 a no reincidir).
