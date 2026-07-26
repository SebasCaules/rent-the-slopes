# Feature D — Provider Discovery (Sprint 5)

> Plan de **planificación únicamente** (overseer). No toca `src/`. Este doc es el contrato de implementación para `/implementation`.
>
> Marketplace de alquiler de equipo de nieve · Spring MVC + JSP/JSTL · JDBC→JPA/Hibernate.

## Tabla resumen

| Story | Pts | Qué agrega | Service (lógica) | Controller | Vista | Schema | Estimación |
|---|---|---|---|---|---|---|---|
| **PAW20-240** | 3 | Link al perfil público del provider desde la página de producto + **perfil público nuevo** (ruta/controller/vista) | `UserService.getPublicProviderProfile` (DTO) | **nuevo** `ProviderController` (`GET /providers/{id}`) | **nueva** `providers/profile.jsp` + bloque "by X" en `detail.jsp` | No | **M** |
| **PAW20-241** | 3 | "Otros productos del mismo provider" en la página de producto + en el perfil público | `ProductService.getOtherActiveProductsByProvider` | `ProductController.productDetail` (1 línea) + `ProviderController` | bloque en `detail.jsp` + `providers/profile.jsp` (reusa `product-card.tag`) | No | **S/M** |
| **PAW20-242** | 5 | Rating promedio + total de reviews **del provider** (agregación sobre todas sus reviews) | `ReviewService.getProviderRatingSummary` (DTO) sobre nueva query DAO | `ProviderController` + `ProductController` (para el bloque "by X") | bloque en `providers/profile.jsp` + `detail.jsp` | No | **M** |

**Dependencia cross-feature crítica:** PAW20-242 comparte base con la **Feature F (PAW20-213, avg rating por producto)**. La agregación por-producto **YA EXISTE** en el código actual (`ReviewService.getAverageRating(productId)` + `ReviewDao.findAverageRatingByProductId`). Esta story la **extiende a nivel provider** con una query agregada nueva (`r.rent.product.provider.id`), NO itera productos. Ver §PAW20-242 → Riesgos.

**Estado verificado del repo (no asumido):**
- `ReviewJpaDao` es el bean activo (`@Repository`). `ReviewJdbcDao` está **completamente comentado** — ignorarlo.
- **NO existe** perfil público de provider: no hay ruta `/providers/**` ni `/users/{id}`; `ProfileController` es solo el perfil **propio** (`/profile`, requiere login). Hay que crearlo.
- `/products/{id}` es `permitAll` (público, anónimo permitido) — `WebAuthConfig.java:95`.
- `detail.jsp` **no muestra hoy el nombre del provider** en ningún lado (solo `isOwner` y `location`). El bloque "by X" es nuevo.
- Agregación por-producto ya navega `r.rent.product.id` en JPQL → extender a `r.rent.product.provider.id` es trivial y sin N+1.

---

## PAW20-240 — As a renter, I want to view the provider profile from a product page so I can know who I'm renting from

### Análisis

**Qué ya existe:**
- `models/.../User.java` — el provider ES un `User`. Campos públicos candidatos: `name`, `surname`, `profilePicture`, `address` (⚠️ dirección de retiro: ¿pública?), `availabilityFrom/To`. Campos **sensibles que NO se exponen**: `email`, `cbu`, `password`, todos los tokens, `role`, flags de deactivation/admin-invite, `preferredLanguage`.
- `UserService.findById(Long)` → `Optional<User>` (service-contracts `UserService.java:18`).
- `Product.getProvider()` / `getProviderId()` (`Product.java:123-124`). El provider está mapeado como `@ManyToOne(fetch=LAZY)` — ya se hidrata con `JOIN FETCH p.provider` en el catálogo (`ProductJpaDao.java:294`).
- `detail.jsp` recibe `${publication}` (un `Product` completo) → `${publication.provider}` está disponible (mientras la sesión Hibernate esté abierta; `getProductDetail` corre en `@Transactional(readOnly=true)` y devuelve el Product ya hidratado).

**Qué cambiar / por qué:**
1. **Crear perfil público nuevo** (ruta + controller + vista): no existe. Es de **lectura**, accesible para anónimos y logueados (consistente con `/products/{id}` que es `permitAll`).
2. **Agregar bloque "Publicado por <nombre> <apellido>"** en `detail.jsp` (que hoy no muestra al provider) con link a `GET /providers/{id}`.
3. **Decidir el contrato de datos públicos.** REGLA DURA: no exponer `email`/`cbu`/tokens. El perfil público debe construirse vía un **DTO `ProviderProfile`** (data carrier, sin lógica) que el `UserService` arma, NO pasando el `User` crudo a la vista (evita que la JSP acceda por accidente a `${provider.email}` / `${provider.cbu}`).

### Alternativas

**Alt A (RECOMENDADA — conservadora): DTO `ProviderProfile` + controller dedicado.**
- `service-contracts/dto/ProviderProfile.java` con solo: `id`, `name`, `surname`, `profilePictureId` (para `<img>` vía `/images/{id}`), `memberSince` (opcional — ver ❓), `ratingSummary` (de PAW20-242), `productsPage` (de PAW20-241).
- `UserService.getPublicProviderProfile(Long providerId)` → `ProviderProfile`, lanza `ResourceNotFoundException` si no existe o si el usuario está deshabilitado (`!enabled`) — un provider deshabilitado no debe tener perfil público navegable (consistencia con C-01: catálogo oculta productos de providers deshabilitados, `ProductJpaDao.java:352`).
- `ProviderController` nuevo: `GET /providers/{id}` → arma `ModelAndView("providers/profile")`.
- **Tradeoff:** un DTO más + un método de orquestación en el service. A favor: ningún dato sensible llega a la vista; la lógica de "qué es público" vive en UN lugar (service), no se filtra a la JSP.

**Alt B: pasar el `User` crudo a la vista y que la JSP renderice solo los campos públicos.**
- **Tradeoff:** menos código, pero rompe la regla de DTOs listos-para-vista y deja la decisión "qué es público" en la JSP (frágil — un dev futuro imprime `${provider.cbu}` sin querer). **Rechazada** por riesgo de fuga de PII y por `docs/domain-and-layering.md` (DTOs listos para consumir).

**Alt C: reusar `/profile` con un parámetro `?userId=`.**
- **Tradeoff:** mezcla el perfil propio (editable, con forms de cambio de datos) con el público (solo lectura). El `ProfileController` actual está cargado de forms de edición y prerequisites de publicación. **Rechazada** — semánticas distintas, riesgo de exponer acciones de edición.

### Archivos a tocar
- **NUEVO** `service-contracts/.../services/dto/ProviderProfile.java` — DTO (id, name, surname, profilePictureId, ratingSummary, productsPage; ver ❓ memberSince).
- `service-contracts/.../services/UserService.java` — agregar `ProviderProfile getPublicProviderProfile(Long providerId)`.
- `services/.../UserServiceImpl.java` — implementar; `@Transactional(readOnly = true)`; orquesta `userService` (propio) + `reviewService.getProviderRatingSummary` (PAW20-242) + `productService.getOtherActiveProductsByProvider` (PAW20-241). ⚠️ Para evitar ciclo de dependencias service↔service, ver ❓ sobre dónde vive la orquestación (`UserService` vs un `ProviderService` nuevo).
- **NUEVO** `webapp/.../controller/ProviderController.java` — `GET /providers/{id}` con `@PathVariable("id")`.
- **NUEVA** `webapp/.../WEB-INF/views/providers/profile.jsp`.
- `webapp/.../WEB-INF/views/products/detail.jsp` — bloque "Publicado por …" con link (insertar cerca del `product-detail__location`, ~línea 217).
- `webapp/.../config/WebAuthConfig.java` — agregar `.requestMatchers(HttpMethod.GET, "/providers/{id}").permitAll()` **antes** de `anyRequest()` (first-match-wins, `docs/security.md`).
- i18n (4 archivos) — ver §i18n.
- Posible reuso: `back-link.tag`, `page-header.tag`, `product-card.tag`, `h1/h2.tag`.

### Cambios de modelo/schema/migración
**Ninguno.** Todos los datos salen de columnas existentes de `users` + agregación de `reviews`. (Si se decide mostrar "miembro desde", ver ❓ — `users` no tiene `created_at` hoy → sería `⚠️ BLOQUEANTE`, queda fuera del MVP.)

### i18n (es/en/fr + default `messages.properties`)
- `provider.profile.title` = "Perfil de {0}" / "{0}'s profile" / "Profil de {0}"
- `provider.profile.publishedBy` = "Publicado por {0}" (bloque en detail.jsp)
- `provider.profile.viewProfile` = "Ver perfil del proveedor" (aria-label del link)
- `provider.profile.products.title` = "Publicaciones de {0}"
- `provider.profile.notFound` = (reusar 404 existente; no key nueva)

### Tests (`docs/testing.md`)
- **Service** (`UserServiceImplTest`, Mockito, **sin verify/spy**): `getPublicProviderProfile` con provider existente y habilitado → DTO con campos esperados (assert field-by-field); provider inexistente → `assertThrows(ResourceNotFoundException)`; provider deshabilitado (`enabled=false`) → `assertThrows(ResourceNotFoundException)`. Mockear `UserDao.findById` + (si orquesta) `ReviewService`/`ProductService`.
- **No** hay test de persistencia nuevo para esta story (usa `findById` existente, ya cubierto).
- El controller no se testea (orquestación pura).

---

## PAW20-241 — As a renter, I want to see other products from the same provider so I can discover more equipment

### Análisis

**Qué ya existe:**
- `ProductService.getProductsByProvider(Long userId, int pageNumber)` (service-contracts `ProductService.java:54`) y la variante filtrada — **pero ambas devuelven todos los estados ≠ DELETED** (incluye PAUSED, UNDER_REVIEW, PENDING_LOCATION). Para discovery por un renter hay que mostrar **solo ACTIVE** (invariante de catálogo, `docs/pagination-and-search.md`). → **NO se puede reusar tal cual.**
- `ProductDao.findByProvider(...)` (persistence-contracts `ProductDao.java:25-40`) — la variante paginada usa modelo 1+1 (query de IDs + `loadProducts(ids)` con `JOIN FETCH` de provider/location/price), `ProductJpaDao.java:76-94`. Buen patrón a copiar para el método nuevo.
- `product-card.tag` (`WEB-INF/tags/product-card.tag`) renderiza un `Product` + `price` (atributo `publication` tipo `Product`, `price` tipo Object). Reusable directo.

**Qué cambiar / por qué:**
- Necesitamos un método que liste **solo productos ACTIVE de un provider, excluyendo el producto actual**. Eso es lógica de selección de dominio → vive en el **SERVICE** (no en controller ni JSP).

### Alternativas

**Alt A (RECOMENDADA — conservadora): top-N sin paginar en el detalle; paginado en el perfil público.**
- En la **página de producto** (`detail.jsp`): mostrar **top N (ej. 4)** otros productos ACTIVE del provider, excluyendo el actual, ordenados (ver ❓ orden: más recientes / más vistos / aleatorio). Es un "discovery teaser", no una lista exhaustiva → un `List<Product>` limitado, una sola query, sin N+1.
- En el **perfil público** (`providers/profile.jsp`): lista **paginada** completa de productos ACTIVE del provider (reusa `pagination.tag` + modelo 1+1).
- Métodos service:
  - `List<Product> getOtherActiveProductsByProvider(Long providerId, Long excludeProductId, int limit)` — para el teaser del detalle.
  - `Page<Product> getActiveProductsByProvider(Long providerId, int pageNumber)` — para el perfil público.
- **Tradeoff:** dos métodos. A favor: el teaser es barato (1 query con `LIMIT`), el perfil es completo y paginado. Respeta el invariante ACTIVE y evita N+1.

**Alt B: una sola lista paginada, reusada en ambos lados.**
- **Tradeoff:** la página de producto tendría paginación inline (más markup, más estado en URL compartido con la paginación de reviews → colisión de `?page=`). **Rechazada** salvo que se quiera unificar — si se hace, usar nombres de query param distintos (`reviewPage` ya existe; usaría `provProductsPage`), por `docs/pagination-and-search.md` (múltiples paginaciones = params distintos).

**Alt C: reusar `getProductsByProvider` existente y filtrar ACTIVE en la JSP/controller.**
- **Rechazada** — filtrar por status en la vista/controller es lógica de dominio fuera del service (`docs/domain-and-layering.md`, error grave del corrector). El filtro ACTIVE debe estar en el SQL del DAO.

### Archivos a tocar
- `service-contracts/.../services/ProductService.java` — `getOtherActiveProductsByProvider(...)` y `getActiveProductsByProvider(...)`.
- `services/.../ProductServiceImpl.java` — implementar; `@Transactional(readOnly = true)`; `private static final int OTHER_PRODUCTS_LIMIT = 4;` y `PROVIDER_PUBLIC_PAGE_SIZE` como constantes (no magic numbers).
- `persistence-contracts/.../ProductDao.java` — `findActiveByProviderExcluding(Long providerId, Long excludeId, int limit)` + `findActiveByProvider(Long providerId, int pageNumber, int pageSize)`.
- `persistence/.../ProductJpaDao.java` — implementar copiando el patrón 1+1 de `findByProvider`; `WHERE p.provider_id = :pid AND p.status = 'ACTIVE' AND p.id <> :exclude` (⚠️ paréntesis explícitos si se combinan OR/AND, `docs/anti-patterns.md`). Reusar `loadProducts(ids)`.
- `webapp/.../controller/ProductController.java` — en `productDetail`, agregar `mav.addObject("otherProducts", productService.getOtherActiveProductsByProvider(product.getProviderId(), id, OTHER_PRODUCTS_LIMIT_CONST))` (1 línea, sin lógica). ⚠️ NO recalcular precios en el controller — el `Product` que devuelve el service ya viene con `effectivePrice` hidratado (ver §Riesgos).
- `webapp/.../controller/ProviderController.java` — pasar la `Page<Product>` al modelo.
- `webapp/.../WEB-INF/views/products/detail.jsp` — sección "Otros productos de este proveedor" con `<c:forEach>` sobre `${otherProducts}` → `<paw:product-card publication="${p}" price="${p.effectivePrice}" noFavorite="true"/>` (envuelto en `<c:if test="${not empty otherProducts}">`).
- `webapp/.../WEB-INF/views/providers/profile.jsp` — grid de cards + `<paw:pagination>`.
- i18n (4 archivos).

### Cambios de modelo/schema/migración
**Ninguno.** Solo nuevos métodos de query sobre tablas existentes.

### i18n
- `provider.products.otherFromProvider` = "Otros productos de este proveedor"
- `provider.products.empty` = "Este proveedor no tiene otras publicaciones activas"
- `provider.products.viewAll` = "Ver todas las publicaciones" (link del teaser al perfil público)

### Tests (`docs/testing.md`)
- **Persistencia** (`ProductJpaDaoTest`, HSQLDB + populator, `em.flush()` antes del assert si hay writes — acá son reads, no aplica):
  - `findActiveByProviderExcluding`: WhenExists (provider con varios ACTIVE) → lista esperada **exacta** (IDs ordenados declarados en Arrange), excluye el `excludeId`, excluye PAUSED/DELETED/UNDER_REVIEW; respeta `limit`. WhenNotExists (provider sin otros ACTIVE) → vacío.
  - `findActiveByProvider` (paginado): los 8 escenarios de `docs/testing.md` con `private static final int PAGE_SIZE = 2;` (primera/segunda página, con/sin matches, metadata exacta + IDs de contenido exactos). Filtro = "solo ACTIVE de ese provider".
  - **Precondición populator:** asegurar que existe un provider con ≥3 productos ACTIVE + ≥1 PAUSED + ≥1 DELETED para cubrir la exclusión por status. Si falta, **agregar fixtures a `populator.sql`** (cada product nuevo necesita su default price, invariante del populator).
- **Service**: `getOtherActiveProductsByProvider` y `getActiveProductsByProvider` son **passthrough al DAO** → según `docs/testing.md` ("si el service solo llama al DAO, NO se testea") **no llevan service test**; el DAO test los cubre. (Si la impl agrega lógica — ej. clamp de página, default cuando providerId nulo — entonces sí test de esa rama.)

---

## PAW20-242 — As a renter, I want to view the provider's average rating and total reviews so I can evaluate their reputation before booking

### Análisis

**Qué ya existe (verificado):**
- **Agregación por-producto** ya implementada: `ReviewService.getAverageRating(productId)` → `Optional<Double>` (`ReviewServiceImpl.java:80-84`) sobre `ReviewDao.findAverageRatingByProductId` → JPQL `SELECT AVG(r.rating) FROM Review r WHERE r.rent.product.id = :productId` (`ReviewJpaDao.java:56-62`).
- `ReviewService.countByProductId(productId)` (`ReviewServiceImpl.java:151-155`) → total de reviews por producto.
- El modelo permite navegar `Review → rent → product → provider` (`Review.java:62` usa `rent.getProduct().getId()`; `Product.provider` existe). Es decir, la query provider-level es la **misma estructura** extendida un nivel: `r.rent.product.provider.id`.

**Esta story = extender la agregación de producto a provider.** Es la pieza que comparte base con Feature F (PAW20-213). Como la agregación por-producto YA existe, esta story NO depende de que F termine; **la extiende**. Documentar la relación: si F refactoriza `getAverageRating` a un DTO compartido (`RatingSummary {avg, count}`), esta story debería reusar ese DTO en vez de duplicar.

**Cálculo correcto del promedio del provider:** "promedio sobre TODAS las reviews del provider" = `AVG(rating)` de todas las reviews cuyo producto pertenece al provider — **una sola query agregada**. NO es el promedio de promedios por producto (eso sería un promedio ponderado distinto y además N+1 si se itera). REGLA DURA: una query agregada, no iterar productos.

### Alternativas

**Alt A (RECOMENDADA — conservadora): query agregada provider-level + DTO `ProviderRatingSummary`.**
- `ReviewDao.findProviderRatingSummary(Long providerId)` → en UNA query: `SELECT AVG(r.rating), COUNT(r) FROM Review r WHERE r.rent.product.provider.id = :providerId`. Devuelve un par (avg nullable, count). (Implementar como un `Object[]` mapeado a DTO, o dos queries triviales si se prefiere claridad — sigue siendo O(1) queries, no N+1.)
- DTO `ProviderRatingSummary { Double average; long totalReviews; }` (en `service-contracts/dto/`). `average` nullable cuando no hay reviews (`totalReviews == 0`).
- `ReviewService.getProviderRatingSummary(Long providerId)` → `ProviderRatingSummary`; `@Transactional(readOnly = true)`.
- **Tradeoff:** un DTO + un método DAO. A favor: cero N+1, promedio correcto sobre todas las reviews, reusable en detail.jsp y en el perfil.

**Alt B: `@Formula` en `User` para `providerAverageRating` / `providerReviewCount`.**
- **Tradeoff:** `@Formula` se evalúa **cada vez que se carga un User** (incluido login, listados, etc.) → costo en todas las cargas de User aunque no se necesite el rating. `docs/anti-patterns.md` recomienda `@Formula` para contadores derivados, pero acá el User se carga en muchísimos flujos. **Rechazada para el MVP** — query bajo demanda (Alt A) es más barata en agregado. (Mencionar como opción futura si el rating se necesita en muchas vistas.)

**Alt C: cachear `avg_rating`/`review_count` en columnas de `users`, actualizadas por trigger/service al crear review.**
- ⚠️ **BLOQUEANTE** (requiere migración V36+ y mantener consistencia desde `ReviewService.createReview`). Riesgo de columna desincronizada modificada por varios flujos (`docs/anti-patterns.md`: "contador modificado por varios DAOs"). **Rechazada** salvo problema de performance real medido. **Alternativa conservadora recomendada = Alt A (query agregada bajo demanda).**

### Archivos a tocar
- **NUEVO** `service-contracts/.../services/dto/ProviderRatingSummary.java` — DTO (`average` Double nullable, `totalReviews` long).
- `service-contracts/.../services/ReviewService.java` — `ProviderRatingSummary getProviderRatingSummary(Long providerId)`.
- `services/.../ReviewServiceImpl.java` — implementar; `@Transactional(readOnly = true)`; delega al DAO. (Si hay lógica de presentación — ej. redondeo a 1 decimal — hacerla acá o en el DTO; NO en la JSP.)
- `persistence-contracts/.../ReviewDao.java` — `findProviderRatingSummary(Long providerId)` (devuelve el par avg/count) **o** dos métodos `findAverageRatingByProviderId` + `countByProviderId`.
- `persistence/.../ReviewJpaDao.java` — implementar JPQL agregado navegando `r.rent.product.provider.id`.
- `webapp/.../views/providers/profile.jsp` — bloque rating (estrellas + "{count} reseñas").
- `webapp/.../views/products/detail.jsp` — junto al "Publicado por …", mostrar el rating del provider (estrellas + count). Reusar la representación de estrellas ya usada para `averageRating` de producto si existe un fragmento/tag.
- `webapp/.../controller/ProductController.java` — agregar `mav.addObject("providerRating", reviewService.getProviderRatingSummary(product.getProviderId()))` (1 línea).
- `webapp/.../controller/ProviderController.java` — incluir el summary en el modelo (idealmente vía el DTO `ProviderProfile` de PAW20-240).
- i18n (4 archivos).

### Cambios de modelo/schema/migración
**Ninguno** con la Alt A recomendada. (Alt C sería V36+ → `⚠️ BLOQUEANTE`, descartada.)

### i18n
- `provider.rating.average` = "{0} de 5" / "{0} out of 5" / "{0} sur 5"
- `provider.rating.count` = "{0} reseñas" (usar ICU plural: `{0} {0, plural, one{reseña} other{reseñas}}`, `docs/views-and-jsp.md`)
- `provider.rating.none` = "Sin reseñas todavía"
- `provider.rating.label` = "Reputación del proveedor" (aria-label)

### Tests (`docs/testing.md`)
- **Persistencia** (`ReviewJpaDaoTest`, HSQLDB + populator):
  - `findProviderRatingSummary` WhenProviderHasReviews → avg y count **exactos** sobre todas las reviews de TODOS los productos del provider (declarar el resultado esperado en Arrange computado a mano desde el populator). Cubrir provider con reviews en ≥2 productos distintos para validar que agrega cross-product.
  - WhenProviderHasNoReviews → avg null / count 0 (provider existente sin reviews **o** providerId inexistente; declarar el id en Arrange).
  - **Precondición populator:** un provider con ≥2 productos, cada uno con ≥1 rent RETURNED + review (la cadena rent→review ya existe en `populator.sql`, líneas 139/178 — verificar que un mismo provider tenga reviews en >1 producto; si no, agregar fixtures respetando la cadena product→rent→review y el invariante de default price por product).
- **Service**: si `getProviderRatingSummary` es passthrough → no se testea (el DAO test cubre). Si redondea/transforma → test de esa lógica con Mockito (sin verify), asertando el DTO devuelto.

---

## Riesgos y dependencias (transversal)

1. **Dependencia con Feature F (PAW20-213).** La agregación por-producto YA existe; PAW20-242 la extiende a provider. **Coordinar:** si F introduce un DTO `RatingSummary {avg, count}` compartido, PAW20-242 debe reusarlo (no duplicar `ProviderRatingSummary` vs `RatingSummary`). Single source of truth del cálculo de rating = **`ReviewService`** (nunca controller/JSP). Acordar nombre/ubicación del DTO con quien haga F **antes** de implementar. ❓ abajo.
2. **N+1 (error conceptual grave del corrector).**
   - Rating del provider: UNA query agregada (`AVG`/`COUNT` con `WHERE ... provider.id`). Prohibido iterar productos llamando `getAverageRating` por cada uno.
   - "Otros productos": modelo 1+1 (query de IDs + `loadProducts` con `JOIN FETCH` de provider/location/price), copiando `ProductJpaDao.findByProvider`. Prohibido `findById` en loop.
3. **EAGER cascada.** No cambiar fetch types. `Product.provider` y `Product.images` ya son LAZY; las cards se hidratan con `JOIN FETCH` explícito en el DAO. No agregar EAGER.
4. **PII / seguridad (REGLA DURA).** El perfil público NO expone `email`, `cbu`, tokens, `role`, datos de deactivation. Se logra con el DTO `ProviderProfile` (no pasar `User` crudo a la vista). ❓ sobre si `address`/`availability` son públicos. Provider deshabilitado (`enabled=false`) → 404 en su perfil público (consistencia con C-01).
5. **`<c:out>` / `<c:url>` / `<spring:message>`** obligatorios en todo el markup nuevo (nombre del provider, títulos, links). Sin lógica de negocio en JSP.
6. **Lazy + sesión Hibernate.** `${publication.provider.name}` en `detail.jsp` funciona porque el Product viene hidratado dentro del `@Transactional(readOnly=true)` del service. Si hubiera `LazyInitializationException`, materializar el provider en el service (no en la vista). No es un flujo `@Async`, así que el riesgo es bajo.
7. **Colisión de `?page=`.** `detail.jsp` ya usa `?page=` para reviews (`reviewPage`). Si el perfil público o el teaser agregan paginación, usar un query param distinto (ej. `provProductsPage`) — `docs/pagination-and-search.md`.
8. **`@PathVariable("id")` con nombre explícito** en `ProviderController` (finding nominal del Grupo 10).

## Pasos de verificación manual

1. Levantar (`cd webapp && mvn jetty:run`), abrir un `/products/{id}` de un producto con provider que tenga varias publicaciones y reviews.
2. Verificar que aparece "Publicado por <nombre>" con link, el rating del provider (estrellas + N reseñas) y el bloque "Otros productos de este proveedor" (solo ACTIVE, sin el producto actual).
3. Click en el provider → `/providers/{id}`: ver perfil público con rating, total reviews y grid paginado de productos ACTIVE. Confirmar que NO aparece email/CBU.
4. Probar como **anónimo** (logout): `/products/{id}` y `/providers/{id}` deben ser accesibles (permitAll).
5. Provider sin reviews → "Sin reseñas todavía"; provider sin otras publicaciones → estado vacío.
6. Provider deshabilitado por admin → `/providers/{id}` devuelve 404.
7. Cambiar idioma (es/en/fr) y verificar todos los textos nuevos.
8. Revisar logs de Hibernate (DEBUG) en la carga del perfil: confirmar que el rating sale en 1 query agregada y los productos en 1+1 (no una query por producto).

## ❓ Preguntas para el equipo

1. **DTO de rating compartido con Feature F:** ¿F (PAW20-213) va a crear un `RatingSummary {avg, count}`? Si sí, ¿lo reusamos para provider en vez de `ProviderRatingSummary`? ¿Quién define el nombre/ubicación y cuándo (para no duplicar)?
2. **Campos públicos del provider:** ¿`address` (dirección de retiro) y `availabilityFrom/To` son públicos en el perfil, o solo nombre + foto + rating + productos? (Impacta qué pone el DTO `ProviderProfile`.)
3. **"Miembro desde":** ¿se quiere mostrarlo? `users` **no tiene** columna `created_at` hoy → requeriría migración V36 (`⚠️ BLOQUEANTE`). Propuesta: dejarlo fuera del MVP.
4. **Orden y cantidad del teaser "otros productos"** en la página de producto: ¿top 4? ¿orden por más recientes (id desc), más vistos, o aleatorio? (Más-vistos requiere join con `product_views`.)
5. **¿El perfil público pagina productos** o muestra un grid limitado? (Recomendado: paginado en el perfil, teaser top-N en la página de producto.)
6. **Promedio del provider:** confirmar que es `AVG` sobre **todas las reviews** del provider (no promedio de promedios por producto). ¿Redondeo a 1 decimal en el DTO o en la vista? (Recomendado: en el DTO/service, no en la JSP.)
