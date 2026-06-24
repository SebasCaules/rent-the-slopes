# Plan 03 — DTOs, Validación y ExceptionMappers (REST / Jersey)

> Parte de la migración a API REST con Jersey/JAX-RS (ver [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md) §5/§6/§8.2 y `wiki/concepts/rest-api-jersey.md` §7/§8). Este plan cubre **la frontera de datos**: qué se serializa hacia afuera (DTOs), cómo se valida lo que entra (Bean Validation en el recurso) y cómo se traducen las excepciones de dominio a respuestas HTTP (`ExceptionMapper`). **No** cubre el setup de Jersey en sí (plan 01), ni auth/JWT (plan 02), ni la SPA (plan 05).

---

## Objetivo

1. **Exponer DTOs, nunca entidades JPA** en la frontera REST. Convención del video de la clase final: factory estática `XxxDto.fromEntity(uriInfo, entity)` que arma los links HATEOAS (`self` + recursos relacionados) en un campo **`links`** (objeto), todos construidos con `UriInfo`. Esto evita filtrar `password`/`cbu`/tokens, desacopla la representación de la wire de las entidades Hibernate, y **evita serializar relaciones lazy** (la trampa TP2 — ver abajo).
2. **Validar los DTOs de entrada con Bean Validation** (`@Valid` + Validation Groups) **en el recurso**, reusando los grupos del proyecto. Requiere `jersey-bean-validation` en `webapp/pom.xml` (sin esto, `@Valid` se ignora → 500 en vez de 400 — el gotcha del video).
3. **Reemplazar `GlobalExceptionHandler` por `ExceptionMapper<E>` JAX-RS.** Las ~26 excepciones que hoy mapea el `@ControllerAdvice` se portan 1:1 al mismo status, devolviendo JSON en vez de una vista de error.

**Lo que NO cambia:** services, persistence (JPA/Hibernate), models, las excepciones de dominio en `service-contracts/.../services/exceptions/`, el `MessageSource` de Spring, las transacciones. Jersey reemplaza solo la capa de controllers; los `ExceptionMapper` y DTOs viven todos en `webapp`.

> **Regla de capas (cátedra).** DTOs son data carriers: sin lógica de negocio, sin servicios/DAOs adentro, fully-ready para el cliente (ver `docs/domain-and-layering.md` §DTOs). Toda computación (effective price, rating, etc.) ya la hizo el service antes de construir el DTO.

---

## Fase 1 — DTOs

### 1.1 Convención

Cada recurso expone un `XxxDto` en `ar.edu.itba.paw.webapp.dto` con esta forma (espejo del `UserDto` del video, `wiki/concepts/rest-api-jersey.md` §7). **Todos los links HATEOAS — `self` + los recursos relacionados — viven agrupados en un único campo `links`** (un objeto `{ "self": URI, "<rel>": URI, ... }`), no dispersos como campos sueltos del DTO:

```java
public class ProductDto {

    private Long id;
    private String title;
    // ... campos planos (nunca la entidad JPA) ...
    private Links links;          // objeto tipado con propiedades concretas, NO Map<String,URI>

    public ProductDto() {}     // constructor vacío — JAX-RS/MOXy lo necesita para deserializar

    // factory: entidad -> DTO, arma el bloque links con uriInfo
    public static ProductDto fromEntity(final UriInfo uriInfo, final Product p) {
        if (p == null) return null;
        final ProductDto dto = new ProductDto();
        dto.id = p.getId();
        dto.title = p.getTitle();
        // ... resto de campos planos ...
        dto.links = Links.of(uriInfo, p);   // relaciones como URI, NUNCA el UserDto/LocationDto embebido
        return dto;
    }

    // para listas: Function que cierra sobre el UriInfo
    public static Function<Product, ProductDto> fromEntity(final UriInfo uriInfo) {
        return p -> fromEntity(uriInfo, p);
    }

    // solo getters (+ setters si el DTO se usa también como body de entrada)
    public Long getId() { return id; }
    public Links getLinks() { return links; }
    // ...

    /** Links HATEOAS del producto: una propiedad concreta por recurso relacionado. */
    public static class Links {
        @Schema(example = "/products/{id}")
        private URI self;
        @Schema(example = "/users/{providerId}")
        private URI provider;
        @Schema(example = "/locations/{locationId}")
        private URI location;
        @Schema(example = "/products/{id}/images")
        private URI images;
        @Schema(example = "/products/{id}/quote")
        private URI quote;
        @Schema(example = "/products/{id}/availability")
        private URI availability;
        @Schema(example = "/products/{id}/pauses")
        private URI pauses;
        @Schema(example = "/products/{id}/statistics", nullable = true)
        private URI statistics;   // solo owner — omitido para no-owner
        @Schema(example = "/reports?product={id}", nullable = true)
        private URI reports;      // solo owner — omitido para no-owner

        static Links of(final UriInfo uriInfo, final Product p) {
            final String id = String.valueOf(p.getId());
            final Links l = new Links();
            l.self         = base(uriInfo).path("products").path(id).build();
            l.provider     = base(uriInfo).path("users").path(String.valueOf(p.getProviderId())).build();
            l.location     = base(uriInfo).path("locations").path(String.valueOf(p.getLocationId())).build();
            l.images       = base(uriInfo).path("products").path(id).path("images").build();
            l.quote        = base(uriInfo).path("products").path(id).path("quote").build();
            l.availability = base(uriInfo).path("products").path(id).path("availability").build();
            l.pauses       = base(uriInfo).path("products").path(id).path("pauses").build();
            // statistics + reports solo para el owner; un overload of(uriInfo, p, isOwner)
            // los setea y los deja null (→ omitidos del JSON) cuando el caller no es el dueño.
            l.statistics   = base(uriInfo).path("products").path(id).path("statistics").build();
            l.reports      = base(uriInfo).path("reports").queryParam("product", id).build();  // /reports?product={id}
            return l;
        }

        private static UriBuilder base(final UriInfo uriInfo) {
            return uriInfo.getBaseUriBuilder();   // builder fresco por link (UriBuilder es mutable)
        }

        public URI getSelf() { return self; }
        public URI getProvider() { return provider; }
        public URI getLocation() { return location; }
        public URI getImages() { return images; }
        public URI getQuote() { return quote; }
        public URI getAvailability() { return availability; }
        public URI getPauses() { return pauses; }
        public URI getStatistics() { return statistics; }
        public URI getReports() { return reports; }
    }
}
```

- `self` → `/products/{id}` · `provider` → `/users/{providerId}` · `location` → `/locations/{locationId}` · `images` → `/products/{id}/images` · `quote` → `/products/{id}/quote` · `availability` → `/products/{id}/availability` · `pauses` → `/products/{id}/pauses` · `statistics` → `/products/{id}/statistics` (solo owner) · `reports` → **`/reports?product={id}`** (solo owner; vista filtrada de la colección global, no un sub-recurso anidado — §2.2 del contrato).

Reglas:
- **Constructor público vacío** (MOXy/JAXB instancia el DTO al deserializar el body de un POST/PUT).
- **Factory estática `fromEntity(UriInfo, entity)`** (+ overload `fromEntity(UriInfo)` que devuelve `Function<E, Dto>` para `.map(...)` en listas) — única vía de construcción desde una entidad.
- **Campo `links` obligatorio** en todo DTO de salida; agrupa el `self` y los links a los recursos relacionados, todas URIs absolutas construidas con `uriInfo.getBaseUriBuilder()`. Siempre incluye `self`. Hay dos formas de modelarlo:
  - **Objeto tipado con propiedades concretas** (una por recurso relacionado) — contrato explícito y autodocumentado, anotable con `@Schema(example=...)`. Lo usan **`ProductDto`** (arriba) y **`UserDto`** (§1.1.1). Es la forma preferida para los DTOs principales.
  - **`Map<String, URI>`** (serializa igual como objeto JSON) con `LinkedHashMap` para orden estable — más simple, no obliga a una clase de links por recurso. Opción válida para los DTOs con pocos links donde no se quiere un objeto tipado dedicado (`RentDto`, `ReviewDto`, `ReportDto`, `LocationDto`, `PickupSpotDto`); se llena con `links.put("self", base.clone()...build())` clonando el `UriBuilder` entre `put` y `put`.

  En ambas, cada link es un `URI` absoluto; clonar/reusar un `UriBuilder` **fresco** por link porque `UriBuilder` es mutable.
- **`self` se usa como header `Location` al crear**: `Response.created(dto.getLinks().getSelf())` (objeto tipado) o `...get("self")` (Map).
- **Relaciones por URI dentro de `links`, no embebidas.** Un `ProductDto` lleva `links.provider`/`links.location` (a `/users/{id}` y `/locations/{id}`), **no** un `UserDto`/`LocationDto` anidado. Esto corta de raíz el riesgo de tocar una relación lazy al serializar, mantiene los DTOs chatos y deja la decisión de "traer el provider" en manos del cliente (HATEOAS — P7 del contrato; con el bloque `links` ya cubrimos hipermedia self + relacionados, no solo `self`).
- **Links condicionales por estado/rol.** Una relación que solo aplica a veces se omite cuando no corresponde (no se pone `null` visible): en el objeto tipado se deja la propiedad en `null` y se omite con `@JsonInclude(NON_NULL)` (`ProductDto.links.statistics`/`reports` solo para el owner; `UserDto.links.profilePicture` solo si hay foto); en el `Map` simplemente no se agrega la clave (`links.paymentImage` solo si el rent tiene comprobante; `links.reporter` solo para ADMIN). El cliente descubre qué puede hacer mirando qué links están presentes.
- **Enums** se serializan con `.name()` (string exacto del dominio); el cliente/SPA traduce. No exponer `getMessageCode()` ni `getDisplayName()` (este último está prohibido — `docs/architecture.md`).
- **Fechas** como ISO-8601 (`LocalDate`/`LocalDateTime`/`Instant` → string ISO); no formatear en el DTO (eso es presentación, vive en la SPA).

### 1.1.1 `UserDto` — links tipados (propiedades concretas)

`UserDto` usa la **variante tipada**: en vez del `Map` genérico, su bloque `links` es un objeto con una propiedad por recurso relacionado, cada una construida con `UriInfo` apuntando a su recurso. Esto deja el contrato explícito (la SPA sabe que existe `links.history` sin adivinar claves).

```java
public class UserDto {

    private Long id;
    private String email;
    // ... resto de campos planos (nunca password/cbu/tokens) ...
    private Links links;          // objeto tipado, NO Map<String,URI>

    public UserDto() {}

    public static UserDto fromEntity(final UriInfo uriInfo, final User u) {
        if (u == null) return null;
        final UserDto dto = new UserDto();
        dto.id = u.getId();
        dto.email = u.getEmail();
        // ... resto de campos planos ...
        dto.links = Links.of(uriInfo, u);
        return dto;
    }

    public static Function<User, UserDto> fromEntity(final UriInfo uriInfo) {
        return u -> fromEntity(uriInfo, u);
    }

    public Long getId() { return id; }
    public Links getLinks() { return links; }

    /** Links HATEOAS del usuario: una propiedad concreta por recurso relacionado. */
    public static class Links {
        // @Schema (io.swagger.v3.oas.annotations.media.Schema) → Swagger UI muestra una URL real
        // como ejemplo en cada link, en vez del placeholder genérico "string".
        @Schema(example = "/users/{id}")
        private URI self;
        @Schema(example = "/users/{id}/favorites")
        private URI favorites;
        @Schema(example = "/images/{id}", nullable = true)
        private URI profilePicture;   // null si el usuario no tiene foto (se omite del JSON)
        @Schema(example = "/users/{id}/pickup-spots")
        private URI pickupSpots;
        @Schema(example = "/products?owner={id}")
        private URI products;
        @Schema(example = "/users/{id}/history")
        private URI history;

        static Links of(final UriInfo uriInfo, final User u) {
            final String id = String.valueOf(u.getId());
            final Links l = new Links();
            l.self        = base(uriInfo).path("users").path(id).build();
            l.favorites   = base(uriInfo).path("users").path(id).path("favorites").build();
            l.pickupSpots = base(uriInfo).path("users").path(id).path("pickup-spots").build();
            l.history     = base(uriInfo).path("users").path(id).path("history").build();
            l.products    = base(uriInfo).path("products").queryParam("owner", id).build();  // /products?owner={id}
            if (u.getProfilePictureId() != null) {
                l.profilePicture = base(uriInfo).path("images")
                        .path(String.valueOf(u.getProfilePictureId())).build();
            }
            return l;
        }

        private static UriBuilder base(final UriInfo uriInfo) {
            return uriInfo.getBaseUriBuilder();   // builder fresco por link (UriBuilder es mutable)
        }

        public URI getSelf() { return self; }
        public URI getFavorites() { return favorites; }
        public URI getProfilePicture() { return profilePicture; }
        public URI getPickupSpots() { return pickupSpots; }
        public URI getProducts() { return products; }
        public URI getHistory() { return history; }
    }
}
```

- `self` → `/users/{id}` · `favorites` → `/users/{id}/favorites` · `pickupSpots` → `/users/{id}/pickup-spots` · `history` → `/users/{id}/history` · `products` → **`/products?owner={id}`** (vista filtrada de la colección global, no un sub-recurso anidado — coherente con §2.2 del contrato) · `profilePicture` → `/images/{id}` (solo si el usuario tiene foto; si no, queda `null` y no se serializa con la config Jackson `NON_NULL`).
- El `self` se usa como `Location` al crear: `Response.created(dto.getLinks().getSelf())`.
- Una propiedad concreta `null` (p.ej. `profilePicture` sin foto) se omite del JSON (config `@JsonInclude(NON_NULL)` / `MOXy` equivalente), igual que la omisión de claves en el `Map`.
- **`@Schema(example = "…")`** (de `io.swagger.v3.oas.annotations.media.Schema`, dep `io.swagger.core.v3:swagger-annotations` — agregar al `<dependencyManagement>` del pom padre, versión por property) anota cada link con una URL real de ejemplo, así Swagger UI la muestra en vez del genérico `string`. Si la spec OpenAPI se mantiene a mano (como `swagger-ui/openapi.yaml` hoy), replicar el `example:` en el YAML; si se genera desde el código (`swagger-jaxrs2`), las anotaciones la producen solas.

### 1.2 Por qué DTO y no la entidad — la trampa TP2

Serializar la entidad JPA directamente tiene dos problemas graves que el corrector busca:

1. **Filtra campos sensibles.** `User` tiene `password`, `cbu`, `verificationToken`, `resetToken`, `adminInviteToken`. Serializar `User` los manda al cliente. El DTO **lista explícitamente** qué se expone — todo lo demás queda afuera por construcción.
2. **`LazyInitializationException` / trampa `@Async` + lazy.** `User.favorites` es `@ManyToMany(FetchType.LAZY)`, `Product.provider`/`location` son `@ManyToOne(LAZY)`. Jersey serializa la respuesta **después** de que el recurso retorna — el `OpenEntityManagerInViewFilter` (que va delante de Jersey en `web.xml`, ver plan 01) mantiene la sesión abierta durante el render, pero **apenas** la serialización toca una relación lazy fuera de ese alcance (o un campo lazy que el service no materializó) explota con `LazyInitializationException`, o peor, dispara N+1 silencioso al recorrer la colección. Es exactamente la trampa **"`@Async` accediendo a relaciones lazy sin materializar"** documentada en `docs/correcciones-cohorte.md §4.1.1` y `docs/anti-patterns.md` (error conceptual grave, corrector B grupos 2/3/5): el thread de serialización no tiene garantizada la sesión que cargó la entidad. **El DTO chato (relaciones como URI, no como objeto) elimina el problema**: nunca se navega una relación lazy al serializar porque el DTO ya tiene solo ids/URIs/escalares que el service resolvió dentro de su `@Transactional`.

> Comentar esta razón en el Javadoc de la factory de cada DTO (sirve de defensa en la demo / Q&A del profe).

### 1.3 Validation Groups

Reusar los grupos que ya existen en `webapp/.../validation/groups/`:
- `PublishGroup extends Default` — restricciones del alta de producto.
- `EditGroup extends Default` — restricciones de la edición.

Patrón (idéntico al `UserDto` del video, que define `interface UserValidationUpdate {}` como marker):
```java
public class ProductDto {
    @NotBlank(groups = { PublishGroup.class, EditGroup.class })
    @Size(max = 255)
    private String title;

    // solo obligatorio al crear, no al editar
    @ValidProductImages(groups = PublishGroup.class)
    private List<...> images;
}
```
En el recurso se activa el grupo con `@Convert`/`@Valid @ConvertGroup` o, más simple, anotando el parámetro con el grupo via `@Valid` + `@NotNull` y dejando que los `groups=` del DTO decidan. (Detalle de cómo se dispara un grupo no-`Default` en Jersey: con `@org.glassfish.jersey.server.validation.internal`… → en la práctica, declarar las constraints con `groups = { Default.class, EditGroup.class }` y validar con `@Valid` cubre el caso porque ambos grupos extienden `Default`.)

Los **custom validators** del proyecto (`@NewUser`, `@PasswordsMatch`, `@ProductSizeForCategory`, `@ValidProductImages`, `@ValidRentDateRange`, `@ValidPriceRange`, etc. — inventario completo en `docs/forms-and-validation.md`) **se reusan tal cual** sobre los DTOs: son `ConstraintValidator` agnósticos del form, inyectan servicios (no DAOs) y ya operan contra interfaces-contrato (`PasswordsMatching`, `HasPickupSpotSelection`, `PriceRangeBounds`…). Que el "form" pase a llamarse `XxxDto` no los afecta — esa fue precisamente la razón de desacoplarlos del form concreto (TP1 finding grupo 14). **Migración recomendada:** los DTOs de entrada reusan/implementan las mismas interfaces-contrato que hoy implementan los forms, así el validator no cambia ni una línea.

> Nota messages: los `message = "{key}"` de las constraints se resuelven contra `messages*.properties` por el `ConstraintViolationMapper` (Fase 2), no por Hibernate Validator default.

### 1.4 Inventario de DTOs principales a crear

Para cada uno: **expone** (campos planos) vs **`links`** (bloque HATEOAS, claves `rel`→URI) vs **oculta**. (`me` = usuario del token.) Todo DTO de salida lleva el bloque `links` con al menos `self`; las relaciones van ahí como URI, nunca embebidas.

| DTO | Expone (campos planos) | `links` (self + relacionados) | Oculta (NUNCA serializar) |
|---|---|---|---|
| **`UserDto`** | `id`, `email`, `name`, `surname`, `role` (`.name()`), `enabled`, `verified`, `address`, `availabilityFrom/To`, `hasCbu` (bool derivado, **no** el CBU), `preferredLanguage` | **objeto tipado** (propiedades concretas, no `Map` — ver §1.1.1): `self`→`/users/{id}`, `favorites`→`/users/{id}/favorites`, `pickupSpots`→`/users/{id}/pickup-spots`, `products`→`/products?owner={id}`, `history`→`/users/{id}/history`, `profilePicture`→`/images/{id}` (solo si tiene foto) | `password`, `cbu` (solo `hasCbu`), `verificationToken`(+exp/issuedAt), `resetToken`(+exp), `adminInviteToken`(+exp), `deactivatedBy`/`deactivationReason`/`deactivationSource` (solo para ADMIN o el propio `/users/{id}`) |
| **`ProductDto`** | `id`, `title`, `description`, `category`/`gender`/`condition`/`size` (`.name()`), `brand`, `status` (`.name()`), `paymentPreference` (`.name()`), `createdAt`, `rating`+`ratingCount` (ya hidratados por el service), `effectivePrice` (PriceDto plano o monto+moneda) | **objeto tipado** (propiedades concretas, no `Map` — ver §1.1): `self`→`/products/{id}`, `provider`→`/users/{providerId}`, `location`→`/locations/{locationId}`, `images`→`/products/{id}/images`, `quote`→`/products/{id}/quote`, `availability`→`/products/{id}/availability`, `pauses`→`/products/{id}/pauses`, `statistics`→`/products/{id}/statistics` (solo owner), `reports`→`/reports?product={id}` (solo owner), `reviews`→`/rents/reviews?productId={id}` (vista filtrada de la colección canónica de reseñas, que vive bajo `/rents` — una reseña pertenece a una reserva, no al producto) | la entidad `provider`/`location` lazy, los BLOBs de imagen (solo ids→URI), `statusBeforeReview` |
| **`RentDto`** | `id`, `status` (`.name()`), `from`/`to` (del `Block`), `totalPrice`+`currency`, `paymentMethod`/`paymentPreference` (snapshot, `.name()`) | `self`→`/rents/{id}`, `product`→`/products/{productId}`, `renter`→`/users/{renterId}`, `pickupSpot`→`/users/{providerId}/pickup-spots/{spotId}` (si elegido), `review`→`/rents/{id}/review`, `paymentImage`→`/images/{id}` (solo si hay comprobante) | `block`/`product`/`renter` entidades lazy, `reminderSent`/`returnReminderSent` (interno del cron) |
| **`ReviewDto`** | `id`, `rating`, `comment`, `createdAt`, `reply`+`replyCreatedAt`, `reviewer` (nombre del reviewer — el URI va en `links`) | `self`→`/rents/{rentId}/review`, `rent`→`/rents/{rentId}`, `product`→`/products/{productId}`, `reviewer`→`/users/{reviewerId}`, `images`→lista de URIs a `/images/{id}` | `rent` entidad lazy, BLOBs (solo URIs) |
| **`ReportDto`** | `id`, `reason` (`.name()`), `comments`, `status`/`resolution` (`.name()`), `createdAt`/`resolvedAt`, `adminQuestion`+`At`, `providerResponse`+`At` | `self`→`/reports/{id}`, `product`→`/products/{productId}`, `reporter`→`/users/{reporterId}` (**solo ADMIN** — se omite del mapa para no-admin) | `reporter`/`resolvedBy`/`adminQuestionBy` entidades; `reporter` link omitido para no-admin (anti-doxing) |
| **`LocationDto`** | `id`, `name`, `countryRegion`, `slug`, `status` (`.name()`), `featured` | `self`→`/locations/{id}` | `requester` (entidad; link `requester`→`/users/{id}` solo para ADMIN en `/location-requests`), `requestedAt` (solo ADMIN) |
| **`PickupSpotDto`** | `id`, `description`, `availabilityFrom/To` | `self`→`/users/{userId}/pickup-spots/{id}`, `owner`→`/users/{userId}` | `user` entidad lazy, `active` (interno del soft-delete) |
| **`PriceDto`** | `id`, `amount`, `currency` (`.name()`), `priceFrom`, `priceTo` (nullable) | embebido en `ProductDto`/`QuoteDto` → **sin `links`** (no es recurso direccionable propio); si algún día se expone en `/prices/{id}`, agregar `self` | `product` entidad lazy (solo URI/id), `insertedAt` |
| **`ErrorDto`** | `field` (leaf node del property path), `errorMessage` (localizado) | — (objeto de error, no recurso → sin `links`) | — (objeto de error estándar; ver Fase 2/3) |
| **Paginación** | **No es un DTO de body** — la metadata viaja en el **header `Link`** (`rel=first/prev/next/last`) sobre el patrón 1+1 (ver `04`/plan de paginación). El body es la lista de `XxxDto` (cada uno con su propio `links`). P4 decide si además se agrega `X-Total-Count`/envelope `PageDto<T>{content,page,totalCount}` | — | — |

> **`links` (HATEOAS del recurso) vs header `Link` (paginación de la colección) — no confundir.** El campo `links` del body navega los recursos *relacionados con una entidad* (`self`, `provider`, `images`, …). El header `Link` navega las *páginas de una colección* (`first`/`prev`/`next`/`last`). Conviven: un `GET /products` devuelve el header `Link` (paginación) y cada item del array lleva su `links` propio.

> El `Page<T>` del modelo (`content`/`pageNumber`/`pageSize`/`totalCount`) **no se serializa**; el recurso lo desarma: el `content` mapeado a DTOs va al body, y `pageNumber`/`totalCount` alimentan los `Link` headers. Si P4 pide envelope, se crea `PageDto<T>` en `webapp.dto` (genérico, con `content` ya mapeado a DTOs).

---

## Fase 2 — Bean Validation en Jersey (el gotcha)

### 2.1 `@Valid` NO se enforced sin `jersey-bean-validation`

El gotcha del video (`wiki/concepts/rest-api-jersey.md §8`, `API_DOCUMENTATION.md §8.2`): al agregar `@Valid final UserDto dto` al `POST`, un `curl` con `password:"s"` (corto) devuelve **500 en vez de 400** — la validación **pasa de largo**. Causa: `jersey-bean-validation` está en el `<dependencyManagement>` del pom padre pero **falta en `<dependencies>` de `webapp/pom.xml`** → la feature de validación de Jersey no se carga.

**Fix (webapp/pom.xml, sin versión — hereda del padre):**
```xml
<dependency>
  <groupId>org.glassfish.jersey.ext</groupId>
  <artifactId>jersey-bean-validation</artifactId>
</dependency>
```
> Coordinar con plan 01: el padre ya excluye `javax.validation:validation-api` de `jersey-server` para evitar choque de versiones de Bean Validation.

### 2.2 `ConstraintViolationMapper`

`jersey-bean-validation` lanza `javax.validation.ConstraintViolationException` cuando `@Valid` falla. Sin un mapper propio, Jersey devuelve un 400 con un body genérico feo (`[{"errorMessage":"{Size.userForm.password}","field":"create.arg0.password"}]` — key sin interpolar + path ejecutable completo). El mapper hace dos cosas:

```java
@Provider
@Component                       // bean Spring → puede @Autowired el MessageSource
public class ConstraintViolationMapper implements ExceptionMapper<ConstraintViolationException> {

    @Autowired
    private MessageSource messageSource;

    @Context
    private HttpHeaders headers;     // para leer Accept-Language

    @Override
    public Response toResponse(final ConstraintViolationException ex) {
        final Locale locale = resolveLocale(headers);   // de Accept-Language, con fallback (es)
        final List<ErrorDto> errors = ex.getConstraintViolations().stream()
                .map(v -> new ErrorDto(
                        leafNode(v.getPropertyPath()),               // (a) "password", no "create.arg0.password"
                        localize(v.getMessage(), locale)))           // (b) interpola la key con MessageSource
                .collect(Collectors.toList());
        return Response.status(Response.Status.BAD_REQUEST)
                .type(MediaType.APPLICATION_JSON)
                .entity(new GenericEntity<List<ErrorDto>>(errors) {})
                .build();
    }
}
```

- **(a) Leaf node del property path.** El path de una violación de método es `create.arg0.password`; quedarse con el último segmento (`password`) hace que el `field` del `ErrorDto` matchee el nombre del campo que la SPA muestra. Iterar `v.getPropertyPath()` y tomar el último `Path.Node`.
- **(b) Localización con el `MessageSource` de Spring.** El `v.getMessage()` puede venir como la key cruda `{Size.userForm.password}` (o ya interpolada por defecto en el locale de la JVM). Resolver explícitamente con `messageSource.getMessage(key, args, locale)` leyendo el `Locale` del header **`Accept-Language`**. Resultado final (del video):
  ```
  [{"errorMessage":"La contraseña debe tener al menos 8 caracteres.","field":"password"}]   # default es
  [{"errorMessage":"Password must be at least 8 characters.","field":"password"}]            # Accept-Language: en
  ```

`ErrorDto { String field; String errorMessage; }` — constructor vacío + constructor `(field, errorMessage)` + getters.

### 2.3 El NPE de `LocaleContextHolder` — resolver el locale a mano

Escollo del video: **`LocaleContextHolder.getLocale()` puede tirar NPE en el contexto Jersey** — el `LocaleContext` de Spring no se puebla como en MVC (no hay `LocaleChangeInterceptor`/`CookieLocaleResolver` corriendo en la cadena Jersey). **No** depender de `LocaleContextHolder` dentro del mapper. En su lugar, leer el `Locale` directo del header `Accept-Language` (`headers.getAcceptableLanguages()` de `HttpHeaders`, primer elemento con fallback a `es`). Opcional: un `ContainerRequestFilter` que setee el `LocaleContextHolder` por request si algún service downstream lo necesita (los mails ya usan `recipient.getPreferredLanguage()`, no el holder — `docs/logging.md`).

### 2.4 Por qué NO overridear el `Validator` de Jersey (HK2)

`jersey-bean-validation` registra **su propio `Validator`** en el inyector **HK2** por default, **ignorando** el `ContextResolver<Validator>` de JAX-RS. Para que use el `Validator` de Spring (y así resolver mensajes vía el `LocalValidatorFactoryBean` existente) habría que armar un `ResourceConfig` en Java con package scanning + binders HK2 custom — **complejidad innecesaria**. La solución simple y self-contained es resolver localización + field names **directo en el `ConstraintViolationMapper`** (2.2). (Existe la opción de un `JerseyValidatorContextResolver implements ContextResolver<Validator>` como puente con Spring, pero por lo anterior el mapper es el camino elegido.)

---

## Fase 3 — ExceptionMappers (reemplazo del `GlobalExceptionHandler`)

`ExceptionMapper<E>` es el equivalente JAX-RS al `@ControllerAdvice`/`@ExceptionHandler`. Cada mapper:
- está anotado `@Provider` (y `@Component` si necesita `@Autowired MessageSource`),
- implementa `toResponse(E ex)` devolviendo un `Response` con el **mismo status** que hoy tiene el `GlobalExceptionHandler`,
- devuelve **JSON** (`.type(MediaType.APPLICATION_JSON)`, idealmente un `ErrorDto` o un objeto error con `{message}` localizado) en vez de una vista,
- **loguea al mismo nivel** que hoy (WARN para reglas de negocio rechazadas, ERROR para fallos inesperados — `docs/logging.md`).

> **Regla cátedra:** no try/catch de excepciones de negocio en el recurso — el `ExceptionMapper` las captura (igual que hoy el controller no las catchea). `docs/guidelines.md` §Error Handling.

### 3.1 Tabla de mapeo (porting 1:1 del `GlobalExceptionHandler` + `web.xml` error-pages)

| Excepción (dominio / Spring) | Status | Mapper destino |
|---|---|---|
| `ResourceNotFoundException`, `RentNotFoundException`, `MethodArgumentTypeMismatchException` | **404** | `NotFoundExceptionMapper` |
| `ForbiddenException`, `org.springframework.security.access.AccessDeniedException` | **403** | `ForbiddenExceptionMapper` |
| `ConflictException`, `InvalidRentStateException`, `RentPeriodNotEndedException`, `ProviderCbuRequiredException`, `NoPriceForRentRangeException`, `MissingPickupSpotException`, `PickupSpotInUseException`, `AlreadyReviewedException`, `ReviewAlreadyRepliedException`, `DuplicatePickupSpotException`, `EmailAlreadyUsedException`, `IdentityConflictException`, `VerificationCooldownException`, `CurrentPriceNotFoundException` | **409** | `ConflictExceptionMapper` |
| `MissingRequiredFieldException`, `InvalidUserException`, `InvalidBlockDateException`, `InvalidEmailException` | **400** | `BadRequestExceptionMapper` |
| `javax.validation.ConstraintViolationException` (`@Valid`) | **400** | **`ConstraintViolationMapper`** (Fase 2) |
| `InvalidPasswordResetTokenException`, `InvalidVerificationTokenException`, `InvalidAdminInviteTokenException` | **410 Gone** | `GoneExceptionMapper` |
| `MaxUploadSizeExceededException`, `MultipartException` | **413** | `PayloadTooLargeExceptionMapper` |
| `ImageProcessingException`, `EmailTemplateLoadException`, `UnexpectedRentStateException` | **500** | `InternalErrorExceptionMapper` |
| `RuntimeException` (catch-all) | **500** | `GenericExceptionMapper` |

> **Inventario verificado** de `service-contracts/.../services/exceptions/` (26 clases): `AlreadyReviewed`, `Conflict`, `CurrentPriceNotFound`, `DuplicatePickupSpot`, `EmailAlreadyUsed`, `EmailTemplateLoad`, `Forbidden`, `IdentityConflict`, `InvalidAdminInviteToken`, `InvalidBlockDate`, `InvalidEmail`, `InvalidPasswordResetToken`, `InvalidRentState`, `InvalidUser`, `InvalidVerificationToken`, `MissingPickupSpot`, `MissingRequiredField`, `NoPriceForRentRange`, `PickupSpotInUse`, `ProviderCbuRequired`, `RentNotFound`, `RentPeriodNotEnded`, `ResourceNotFound`, `ReviewAlreadyReplied`, `UnexpectedRentState`, `VerificationCooldown`. Las 5 que hoy NO están en el `GlobalExceptionHandler` (`CurrentPriceNotFound`, `DuplicatePickupSpot`, `EmailAlreadyUsed`, `IdentityConflict`, `InvalidEmail`, `VerificationCooldown`) hoy caen al catch-all 500 o se manejan inline en el controller; **al portar conviene asignarlas explícitamente** (todas son 409 o 400 según semántica — ver tabla). Confirmar jerarquía: si `DuplicatePickupSpot`/`EmailAlreadyUsed`/`IdentityConflict`/`VerificationCooldown` extienden `ConflictException`, el `ConflictExceptionMapper` las cubre por herencia. Si `InvalidEmail` extiende `InvalidUserException`, cae en el `BadRequestExceptionMapper`. Verificar `extends` de cada una al implementar.

### 3.2 Estrategia: agrupar por status (un mapper por familia)

Recomendación: **un mapper por familia/status** apoyado en la **jerarquía de excepciones**, no 26 mappers triviales. Como `ResourceNotFoundException`/`ForbiddenException`/`ConflictException` son los tipos base y las demás extienden de ellos (verificar), bastan ~6 mappers:

- `NotFoundExceptionMapper implements ExceptionMapper<ResourceNotFoundException>` → 404 (+ uno específico para `MethodArgumentTypeMismatchException` si Jersey no la traduce sola — en REST un path var mal tipado da `NotFoundException`/`ParamException` de Jersey, mapear a 404).
- `ForbiddenExceptionMapper implements ExceptionMapper<ForbiddenException>` (+ `AccessDeniedException` de Spring Security, que dispara el filtro JWT del plan 02 — mapearla a 403).
- `ConflictExceptionMapper implements ExceptionMapper<ConflictException>` → 409 (cubre toda la familia por herencia; si alguna 409 NO hereda de `ConflictException`, agregar su mapper o hacerla heredar).
- `BadRequestExceptionMapper` → 400 (las `Invalid*`/`MissingRequiredField`).
- `GoneExceptionMapper` → 410 (los 3 tokens inválidos).
- `PayloadTooLargeExceptionMapper` → 413.
- `InternalErrorExceptionMapper implements ExceptionMapper<RuntimeException>` → 500 (catch-all; loguea ERROR con stack trace).

> JAX-RS elige el mapper **más específico** para el tipo lanzado (igual que Spring elige el `@ExceptionHandler` más específico), así que un mapper sobre `ConflictException` captura todas las subclases salvo que haya un mapper más específico para una subclase puntual. Donde hoy el `GlobalExceptionHandler` distingue `MissingPickupSpotException` para agregar un mensaje dedicado (`pickupSpotConflict`), en REST se resuelve poniendo el código/mensaje específico en el body del 409 (el cliente decide la copy) — **no** hace falta un mapper aparte salvo que el status difiera.

Cada mapper devuelve un cuerpo JSON consistente, p.ej. `{"message": "<localizado>"}` o `List<ErrorDto>` (alinear con el formato del `ConstraintViolationMapper` para que la SPA parsee un solo shape). `@Produces(MediaType.APPLICATION_JSON)` en todos. Mensajes localizados vía `MessageSource` + `Accept-Language` (mismo helper que el `ConstraintViolationMapper`) — **no** hardcodear strings (trampa TP2 grupos B7/B10: mensajes hardcodeados en el exception handler, error que requiere `MessageSource`).

### 3.3 Mejora gratis: `405 Method Not Allowed`

Hoy `HttpRequestMethodNotSupportedException` mapea a **404** (decisión consciente en MVC: un GET a un endpoint POST-only no tiene página que servir). En REST, **Jersey devuelve 405 solo** cuando el verbo no está soportado para el recurso — **no portar** ese handler a 404. Dejar que Jersey emita el 405 nativo (con el header `Allow`). Es una mejora de corrección REST sin costo (checklist `API_DOCUMENTATION.md §11`).

### 3.4 Registro de los providers

Los `@Provider` se autodescubren por el package scanning de Jersey (`jersey.config.server.provider.packages` apuntando a `ar.edu.itba.paw.webapp.*`, plan 01). Si se usa `ResourceConfig`, registrarlos con `.register(...)`. **`GlobalExceptionHandler` se elimina** junto con el `DispatcherServlet` (ya no hay `@ControllerAdvice` porque no hay controllers Spring MVC). Las vistas de error JSP (`error/404`, `error/409`, …) y los `<error-page>` de `web.xml` quedan solo para servir la SPA / errores del contenedor; los errores de la API son JSON.

---

## Fase 4 — Multipart (uploads)

El proyecto tiene 3 superficies de upload binario: **imágenes de producto** (publish/edit/replicate), **comprobante de pago** del rent (`initiate-payment`), y **foto de perfil**. En una API JSON hay que decidir cómo entran (**P11** del contrato — pregunta abierta para los profes).

**Opción A — `multipart/form-data` con `jersey-media-multipart` (recomendada para archivos):**
```xml
<!-- webapp/pom.xml -->
<dependency>
  <groupId>org.glassfish.jersey.media</groupId>
  <artifactId>jersey-media-multipart</artifactId>
</dependency>
```
```java
@POST @Path("{id}/images")
@Consumes(MediaType.MULTIPART_FORM_DATA)
public Response uploadImages(@PathParam("id") final long id,
                             @FormDataParam("file") final InputStream in,
                             @FormDataParam("file") final FormDataContentDisposition meta) { ... }
```
Pros: no infla el payload (base64 = +33%), es el verbo natural para archivos, reusa los validators de tamaño/MIME (`@ValidProductImages`/`@ValidReviewImages`). Contra: el endpoint mezcla `multipart` con el resto JSON. **Hay que registrar `MultiPartFeature`** en Jersey.

**Opción B — base64 dentro del JSON:** el `ProductDto`/`ReviewDto` lleva el archivo como string base64. Pros: un solo content-type (`application/json`), DTO uniforme. Contra: +33% de tamaño, hay que decodificar/validar a mano, no apto para archivos grandes (los límites de upload de `web.xml` siguen aplicando).

**Opción C — endpoint binario aparte:** `PUT /products/{id}/images/{n}` con `@Consumes("image/*")` y el body crudo. Limpio para subir 1 archivo; engorroso para multi-imagen ordenada.

**Límites de tamaño** (las dos capas existentes, `docs/forms-and-validation.md`): el límite duro del contenedor sigue lanzando `MaxUploadSizeExceededException`/`MultipartException` → `PayloadTooLargeExceptionMapper` (413, Fase 3); el límite de negocio (`@ValidProductImages` 10MB/archivo) sigue en el validator → 400 vía `ConstraintViolationMapper`. **La descarga** de imágenes no cambia: `GET /images/{id}` devuelve el binario con su MIME (ACL vía `ImageAccessHandler`, plan 02).

> Recomendación a llevar a los profes (P11): **Opción A** para los 3 uploads (multipart), JSON puro para todo lo demás. Documentar el content-type de cada endpoint de upload.

---

## Cómo probarlo (curl)

Todo se prueba con `curl -v` contra Jetty local (`mvn jetty:run`, `localhost:8080`) — **no** contra el deploy (regla del proyecto).

```bash
# 1. POST con body inválido → 400 + JSON [{field, errorMessage}] localizado (default es)
curl -v -H 'Content-Type: application/json' \
     -d '{"email":"x","password":"s"}' \
     http://localhost:8080/users
#   → HTTP/1.1 400 Bad Request
#   → [{"errorMessage":"La contraseña debe tener al menos 8 caracteres.","field":"password"}]

# 2. Mismo POST con Accept-Language: en → mensaje en inglés
curl -v -H 'Content-Type: application/json' -H 'Accept-Language: en' \
     -d '{"email":"x","password":"s"}' \
     http://localhost:8080/users
#   → [{"errorMessage":"Password must be at least 8 characters.","field":"password"}]

# 3. GET de un id inexistente → 404 JSON (no la vista error/404)
curl -v http://localhost:8080/products/999999          # → 404 + {"message":"..."}

# 4. Acción no permitida (sin token / sin ownership) → 401 / 403 JSON
curl -v -X PATCH http://localhost:8080/rents/1          # → 401 sin token / 403 sin permiso

# 5. Conflicto de estado (máquina de Rent) → 409 JSON
curl -v -X PATCH -H 'Authorization: Bearer <jwt>' -H 'Content-Type: application/json' \
     -d '{"status":"COMPLETED"}' http://localhost:8080/rents/1   # → 409 si la transición es inválida

# 6. Verbo no soportado → 405 + header Allow (mejora gratis, Jersey nativo)
curl -v -X DELETE http://localhost:8080/products        # → 405 Method Not Allowed, Allow: GET, POST

# 7. GET de colección → 200 + JSON de DTOs (sin password/cbu/tokens) + header Link
curl -v http://localhost:8080/users                     # verificar que NO aparezca "password"/"cbu"

# 8. Upload multipart (Opción A) → 201 / 400 si excede tamaño/MIME
curl -v -F 'file=@foto.jpg' -H 'Authorization: Bearer <jwt>' \
     http://localhost:8080/products/1/images
```

Verificar en cada caso: **status code**, **`Content-Type: application/json`**, que el body sea el shape acordado (`[{field,errorMessage}]` para validación, `{message}` para el resto), y que **ningún DTO de salida filtre** `password`/`cbu`/`*Token`.

---

## Checklist

### DTOs (Fase 1)
- [ ] Todo recurso expone `XxxDto`, **nunca** la entidad JPA.
- [ ] Cada DTO: constructor público vacío + factory `fromEntity(UriInfo, entity)` (+ overload `Function`).
- [ ] Campo `links` (objeto `rel`→URI) en todo DTO de salida, con al menos `self`; `self` usado como `Location` al crear (`Response.created(dto.getLinks().get("self"))`).
- [ ] Todas las URIs de `links` construidas con `uriInfo.getBaseUriBuilder()` (absolutas); `UriBuilder` clonado entre links (es mutable).
- [ ] Links condicionales (por rol/estado: `reporter` solo ADMIN, `paymentImage` solo si hay comprobante) se **omiten** del mapa cuando no aplican (no `null`).
- [ ] Relaciones expuestas como **URI dentro de `links`** (link al sub-recurso), no como objeto anidado → 0 navegación de relación lazy al serializar (cierra la trampa TP2 `@Async`/lazy).
- [ ] `UserDto` NO serializa `password`, `cbu` (solo `hasCbu`), `verificationToken`, `resetToken`, `adminInviteToken`.
- [ ] `ProductDto`/`ReviewDto`/`RentDto` exponen imágenes como URIs a `/images/{id}`, nunca BLOBs.
- [ ] Enums serializados con `.name()`; fechas en ISO-8601; sin formateo de presentación en el DTO.
- [ ] Validation Groups (`PublishGroup`/`EditGroup`) reusados; custom validators reusados vía interfaces-contrato (DTOs implementan los mismos contratos que los forms).
- [ ] `ErrorDto {field, errorMessage}` definido; `PageDto<T>` solo si P4 lo pide.

### Validación (Fase 2)
- [ ] `jersey-bean-validation` en `webapp/pom.xml` (sin `@Valid` → 500, con dep → 400).
- [ ] `ConstraintViolationMapper`: extrae **leaf node** del property path + **localiza** con `MessageSource` y `Accept-Language`.
- [ ] **No** se usa `LocaleContextHolder` en el mapper (NPE en Jersey); el locale sale del header `Accept-Language` con fallback.
- [ ] **No** se overridea el `Validator` de Jersey (HK2); localización resuelta en el mapper.

### ExceptionMappers (Fase 3)
- [ ] `GlobalExceptionHandler` eliminado (junto al `DispatcherServlet`).
- [ ] ~6 mappers por familia/status; todas las 26 excepciones de dominio cubiertas (incluidas las 5-6 que hoy caen al catch-all).
- [ ] Verificada la jerarquía `extends` de cada excepción para que el mapper de la familia las capture.
- [ ] Cada mapper: status correcto (404/403/409/400/410/413/500), `@Produces(APPLICATION_JSON)`, body JSON con mensaje **localizado** (no hardcodeado — trampa TP2 B7/B10), log al mismo nivel que hoy (WARN/ERROR).
- [ ] `405` nativo de Jersey para verbo no soportado (NO portar el handler→404 de MVC).
- [ ] Sin try/catch de excepciones de negocio en los recursos.

### Multipart (Fase 4)
- [ ] Decidido el enfoque de upload con los profes (P11) — recomendado multipart (`jersey-media-multipart` + `MultiPartFeature`) para las 3 superficies.
- [ ] Límite duro → 413 (`PayloadTooLargeExceptionMapper`); límite de negocio → 400 (`@ValidProductImages` via `ConstraintViolationMapper`).
- [ ] `GET /images/{id}` sigue sirviendo binario con MIME + ACL.

### Verificación final
- [ ] `curl` de body inválido → 400 + `[{field,errorMessage}]` localizado (es por default, en con `Accept-Language: en`).
- [ ] Ningún DTO de salida filtra `password`/`cbu`/`*Token` (grep en la respuesta).
- [ ] Build verde + recursos arrancan en Jetty.

---

## Ver también
- [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md) — contrato general (§5 errores, §6 DTOs, §8.2 Bean Validation, §10 preguntas abiertas P4/P7/P11).
- `wiki/concepts/rest-api-jersey.md` §7 (UserController + UserDto reales del video) y §8 (arco completo de ConstraintViolationMapper + ErrorDto + localización).
- `webapp/.../controller/GlobalExceptionHandler.java` — el `@ControllerAdvice` que estos mappers reemplazan 1:1.
- `service-contracts/.../services/exceptions/` — las 26 excepciones de dominio a mapear.
- `docs/forms-and-validation.md` — inventario de custom validators a reusar sobre los DTOs.
- `docs/correcciones-cohorte.md §4.1` / `docs/anti-patterns.md` — trampa TP2 `@Async`+lazy (justifica DTO chato) y mensajes hardcodeados en el exception handler.
- Planes hermanos: `01` (setup Jersey + `web.xml`), `02` (auth JWT + access handlers), `04`/paginación (`Link` header), `05` (SPA).
