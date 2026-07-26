# Feature F — Reviews and Reputation (Sprint 5)

> Plan de planificación (overseer). No toca código fuente. Diseña la base de reputación
> que consumen la **Feature B** (PAW20-211 filtrar por rating mínimo, PAW20-212 ordenar por
> rating) y la **Feature D** (PAW20-242 rating del provider).

## Estado actual del dominio (verificado contra el código, no contra los planes viejos)

Los planes en `0_Plans/reviews/` están **desactualizados**: describen JDBC + `Review` con
`productId`/`reviewer`/`rentId` pelados. El código real ya está **mucho más adelantado**:

- `models/.../Review.java` — `@Entity`, `@ManyToOne(LAZY) Rent rent` (FK `rent_id` UNIQUE), `short rating`,
  `String comment`, `LocalDateTime createdAt`. Getters delegantes `getProductId()`/`getReviewer()` vía `rent`.
- `models/.../ReviewView.java` — DTO inmutable (reviewer, rating, comment, createdAtFormatted) listo para la vista.
- `persistence/.../ReviewJpaDao.java` (`ReviewJdbcDao.java` es legacy sin usar). Ya tiene:
  `findByProductId` (paginado, JOIN FETCH rent/renter/product), `findAverageRatingByProductId` (`AVG`),
  `countByProductId` (`COUNT`), `findByRentId`, `findEligibleRentForReview`, `isEligibleForReview`,
  `findReviewedRentIds`, `save(rentId, rating, comment)`.
- `services/.../ReviewServiceImpl.java` — `getReviewsByProduct`, `getReviewViewsByProduct`, `getAverageRating`,
  `countByProductId`, `createReview` (ownership: renter dueño + estado RETURN_PENDING/RETURNED + anti-duplicado),
  `findReviewableRentIds`. `@Transactional` correcto (write sin flags, reads readOnly).
- Escritura de review: `RentRequestController` con `GET/POST /rents/{rentId}/review` → vista `rent/review.jsp`.
- Lectura de reviews + promedio: `ProductController.productDetail` → `products/detail.jsp` (ya muestra estrellas + promedio + lista paginada).
- Consumidor existente del agregado: `ProductStatisticsServiceImpl` (usa `getAverageRating` + `countByProductId`).
- Catálogo: `CatalogController` → `productService.searchCatalog(criteria)` → `Page<CatalogItem>`.
  `searchCatalog` usa el **patrón 1+1**: `productDao.findByCriteria` devuelve IDs paginados (native `SELECT p.id ... ORDER BY ...`),
  luego hidrata en batch con `productImageService.findByProductIds(ids)` y `priceService.getEffectivePricesMap(ids, hoy)`
  (ambos devuelven `Map<Long, X>`). `CatalogItem` = `{ Product product, RentPriceResult rentTotal }`.
- `product-card.tag` — la card del catálogo. **Hoy NO muestra rating.**
- Schema reviews (`schema.sql` test, V23 ya removió columnas redundantes): `reviews(id, rent_id UNIQUE FK→rents, rating SMALLINT, comment, created_at)`.
- Última migración Flyway: **V35**. Las nuevas empiezan en **V36**.
- Subida de **una sola imagen** ya tiene patrón canónico: `Rent.paymentImage` (`@ManyToOne Image` vía FK `payment_image_id`),
  form `InitiatePaymentForm` con `MultipartFile` + validator `@ValidPaymentProof(required, maxSizeMb)` (PNG/JPEG/PDF, size).
  Persistencia vía `imageService.createImage(bytes)` / `createRestrictedImage(...)`. Servido por `ImageController` (`GET /images/{id}`).

### Implicación para este plan

Las 4 stories son **incrementos** sobre infraestructura existente, no construcción desde cero.
La pieza realmente nueva y de mayor impacto es **PAW20-213**: hoy `getAverageRating`/`countByProductId`
son por-producto (1 query cada uno). Para mostrar rating en el catálogo paginado **sin N+1**, hay que
exponer un **agregado batch** `Map<Long, ProductRating>` por lista de IDs, y ese es el **contrato base** para B y D.

---

## Tabla resumen

| Story | Pts | Qué agrega | Bloqueante schema | Estimación |
|---|---|---|---|---|
| PAW20-213 — avg rating en cards | 3 | Agregado batch `Map<Long, ProductRating>` + `ProductRating` DTO + rating en `product-card.tag` | No (solo lectura) | **M** |
| PAW20-214 — breakdown de ratings | 5 | Query `COUNT GROUP BY rating` + `RatingBreakdown` DTO + sección en `detail.jsp` | No (solo lectura) | **M** |
| PAW20-216 — provider responde reviews | 5 | Columnas `reply`/`replied_at` en `reviews` + ownership en service + form + UI | ⚠️ Sí — V36 | **M** |
| PAW20-215 — renter adjunta foto a review | 8 | FK `image_id` en `reviews` + multipart en `ReviewForm` + validator + servido por `ImageController` | ⚠️ Sí — V37 | **L** |

> **Orden recomendado de implementación:** 213 → 214 → 216 → 215.
> 213 primero porque es la base de B y D. 215 último porque es el que cambia más capas
> (multipart, validator, schema, persistencia binaria).

---

## CONTRATO DE REPUTACIÓN expuesto a B y D (leer primero)

Este es el entregable transversal. B y D **deben** consumir esto, no recalcular.

### DTO `ProductRating` (nuevo, en `service-contracts/.../services/dto/`)

```java
public final class ProductRating {
    private final long productId;
    private final Double average;   // null cuando no hay reviews (NO usar 0.0 como centinela)
    private final long count;       // 0 cuando no hay reviews
    // constructor + getters; sin lógica de negocio (data carrier puro)
}
```

Regla de ausencia (alineada con `docs/guidelines.md`): "sin reviews" se expresa con
`average == null` y `count == 0`. **Nunca** `average = 0.0` como centinela (rompería filtros de B).

### Método batch en `ReviewService` (el contrato para listas paginadas)

```java
/** Rating agregado por producto, en una sola consulta GROUP BY (NO N+1).
 *  Productos sin reviews NO aparecen en el mapa (el caller usa getOrDefault con un
 *  ProductRating "vacío"). Empty input → empty output. */
Map<Long, ProductRating> getRatingsByProductIds(Collection<Long> productIds);
```

Respaldado por `ReviewDao.findRatingsByProductIds(Collection<Long>)` con:

```sql
SELECT r.rent.product.id, AVG(r.rating), COUNT(r)
FROM Review r
WHERE r.rent.product.id IN :ids
GROUP BY r.rent.product.id
```

### Método por-producto (ya existe; B/D lo reusan para vistas de 1 producto)

`getAverageRating(productId): Optional<Double>` y `countByProductId(productId): long` ya están.
Conviene **además** exponer `getRating(productId): ProductRating` (envoltorio que combina ambos) para
que D (rating del provider mostrado en 1 lugar) y el detalle de producto usen un único objeto.

### Cómo lo consume cada feature

- **PAW20-213 (esta feature):** `searchCatalog` arma `ids` (ya lo hace), llama `getRatingsByProductIds(ids)`,
  y pasa el `ProductRating` (con default vacío) a cada `CatalogItem` → `product-card.tag` lo renderiza.
- **PAW20-211 (B, filtrar por rating mínimo):** **NO** filtra en Java sobre el mapa (rompería la paginación:
  el total y el offset se calculan en SQL). Debe agregar el filtro **en `ProductJpaDao.findByCriteria`**:
  un `LEFT JOIN (SELECT rent...product_id, AVG(rating) avg FROM reviews ... GROUP BY ...)` y
  `WHERE COALESCE(avg, 0) >= :minRating` dentro del `SELECT p.id ... ` paginado, más el campo `minRating`
  en `CatalogCriteria`. El mapa de 213 es solo para **mostrar**; el filtro de 211 vive en el WHERE paginado.
  → **Dependencia documentada:** 213 expone el DTO/contrato de display; 211 agrega su propio predicado SQL.
- **PAW20-212 (B, ordenar por rating):** agrega `CatalogOrderBy.RATING("rating")` y, en `buildOrderBy` de
  `ProductJpaDao`, ordena por la columna `avg` del mismo `LEFT JOIN` agregado (con `NULLS LAST` /
  `COALESCE(avg,0)` para productos sin reviews). De nuevo: el sort vive en SQL paginado, no en Java.
- **PAW20-242 (D, rating del provider):** rating del **provider** = agregación sobre **todos sus productos**.
  Nuevo método `ReviewService.getProviderRating(providerId): ProductRating` respaldado por
  `ReviewDao.findProviderRating(providerId)` (`AVG/COUNT WHERE r.rent.product.provider.id = :pid`).
  Reusa el mismo DTO `ProductRating` (renombrado conceptualmente "rating agregado"; el nombre del DTO
  puede quedar genérico `RatingSummary` para no atar a producto — ver ❓).

> **Resumen del contrato:** un único DTO de rating (`average:Double` nullable + `count:long`),
> un método **batch** por IDs para listas, un método **single** por id para vistas de detalle, y la
> regla de que **filtros/orden por rating se resuelven en SQL paginado (DAO), nunca en Java**.

---

## PAW20-213 — Average product rating en las cards del catálogo (3 pts) ⇐ BASE

### Análisis

Hoy el promedio solo se muestra en `products/detail.jsp` (1 producto, 1 query vía `getAverageRating`).
El catálogo (`product-card.tag`) no muestra rating. Calcular el promedio por card llamando
`getAverageRating(id)` en un loop sería **N+1** (antipatrón grave, `docs/anti-patterns.md`).

El catálogo ya tiene el patrón 1+1 listo: `searchCatalog` tiene `final List<Long> ids = ...` y enriquece con
mapas batch. Solo falta sumar **un mapa más** de rating.

### Alternativas

1. **Agregado batch `Map<Long, ProductRating>` en el service, query `GROUP BY` (RECOMENDADA).**
   - Una sola query extra por página (≤ pageSize productos). Cero N+1.
   - Reusa exactamente el patrón de `getEffectivePricesMap`/`findByProductIds`.
   - `CatalogItem` suma un campo `ProductRating rating` (data carrier, sin lógica). La card lo renderiza.
   - Tradeoff: un campo más en el DTO y un método más en DAO/service. Mínimo.
2. **`@Formula("(SELECT AVG(rating) FROM reviews ...)")` en `Product`.**
   - El promedio viaja con la entidad sin query manual.
   - Tradeoff: `Product` ya tiene `@Transient` hidratados a mano (`effectivePrice`, etc.); meter una `@Formula`
     mezcla dos estrategias de hidratación en la misma entidad. Además, una `@Formula` correlacionada se
     evalúa por fila al cargar productos (`loadProducts`), lo que con `JOIN FETCH images` puede multiplicarse.
     `docs/anti-patterns.md` permite `@Formula` para contadores, pero acá la opción 1 es más explícita y
     testeable a nivel service (Mockito). **Descartada por consistencia con el resto del catálogo.**
3. **Columna materializada `products.avg_rating` actualizada por triggers/DAO.**
   - Lectura O(1) trivial.
   - Tradeoff: **ANTIPATRÓN** explícito (`docs/anti-patterns.md` §contador por varios DAOs): consistencia manual,
     dos DAOs escribiendo, drift. **Descartada.**

**Recomendada: opción 1.** Es la conservadora, sigue el patrón existente del catálogo y deja el agregado
testeable en service y persistencia por separado.

### Archivos a tocar

| Capa | Archivo | Acción |
|---|---|---|
| DTO | `service-contracts/.../services/dto/ProductRating.java` (o `RatingSummary.java`, ver ❓) | Crear |
| DTO | `service-contracts/.../services/dto/CatalogItem.java` | Modificar — sumar `ProductRating rating` |
| DAO contract | `persistence-contracts/.../ReviewDao.java` | Modificar — `Map<Long,...> findRatingsByProductIds(Collection<Long>)` |
| DAO impl | `persistence/.../ReviewJpaDao.java` | Modificar — query `GROUP BY` |
| Service contract | `service-contracts/.../ReviewService.java` | Modificar — `getRatingsByProductIds`, `getRating(productId)` |
| Service impl | `services/.../ReviewServiceImpl.java` | Modificar — implementar (readOnly) |
| Service impl | `services/.../ProductServiceImpl.java` | Modificar — `searchCatalog` enriquece `CatalogItem` con rating batch |
| Service contract | `service-contracts/.../ProductService.java` | (sin cambio de firma — `searchCatalog` ya existe) |
| Vista | `webapp/.../WEB-INF/tags/product-card.tag` | Modificar — bloque de estrellas + count |
| Vista | `webapp/.../WEB-INF/views/catalog/catalog.jsp` | Modificar si pasa `item.rating` al tag (verificar cómo invoca `product-card`) |
| CSS | `webapp/.../css/components.css` (o donde vivan estilos de card) | Modificar — `.product-card__rating` etc. (sin `!important`, sin CSS en JSP) |
| i18n | `messages*.properties` (×4) | Modificar |

> **Inyección en `ProductServiceImpl`:** `ProductServiceImpl` no debe inyectar `ReviewDao` directo
> (`docs/domain-and-layering.md`: un service solo inyecta su propio DAO; para datos de otro agregado,
> depende del **service** dueño). Por lo tanto `ProductServiceImpl` inyecta **`ReviewService`**.
> ⚠️ Verificar que no se cree un ciclo `ProductService ↔ ReviewService`: `ReviewServiceImpl` hoy inyecta
> `RentService` (no `ProductService`), así que `ProductService → ReviewService` es acíclico. OK.

### i18n (es/en/fr + default)

```
productCard.rating.aria   = "Calificación promedio {0} de 5, {1} reseñas" / "Average rating {0} of 5, {1} reviews" / "Note moyenne {0} sur 5, {1} avis"
productCard.rating.none   = "Sin reseñas" / "No reviews" / "Pas d'avis"
```
(El número de estrellas se renderiza con iconos; el texto del count puede reusar `reviews.count.single/many` ya existentes.)

### Tests (`docs/testing.md`)

- **DAO (`ReviewJpaDaoTest`, HSQLDB + populator):**
  - `testFindRatingsByProductIdsWhenMultipleProductsReturnsAvgAndCountPerProduct` — declara el **Map completo esperado**
    (productId → avg, count) y comparalo exacto (no size+contains). Usa productos del populator con reviews conocidas.
  - `testFindRatingsByProductIdsWhenProductHasNoReviewsIsAbsentFromMap` — producto sin reviews no aparece en el mapa.
  - `testFindRatingsByProductIdsWhenEmptyInputReturnsEmptyMap`.
- **Service (`ReviewServiceImplTest`, Mockito, sin verify/spy):**
  - `testGetRatingsByProductIdsWhenDaoReturnsMapReturnsSameMap`.
  - `testGetRatingWhenNoReviewsReturnsEmptyRating` (`average == null`, `count == 0`).
  - `testGetRatingsByProductIdsWhenEmptyInputReturnsEmpty`.
  - **No** testear `searchCatalog` por el rating si es passthrough; sí testear la composición si agrega lógica
    (default vacío para productos ausentes del mapa) — assertear que `CatalogItem` de un producto sin reviews
    tenga `rating.count == 0` y `average == null`.

### Riesgos

- N+1 si alguien llama `getAverageRating(id)` por card en vez del batch. Mitigación: el plan obliga a usar el mapa batch.
- Que B/D recalculen el rating por su cuenta en vez de consumir el contrato. Mitigación: contrato documentado arriba.

### Verificación manual

1. Catálogo con productos con y sin reviews: las cards muestran estrellas + número; las sin reviews muestran "Sin reseñas".
2. Abrir DevTools/log de SQL (DEBUG): una sola query de rating por página (no una por card).
3. Cambiar de página: el rating sigue correcto, sin queries extra por card.

---

## PAW20-214 — Breakdown de la distribución de ratings (5 pts)

### Análisis

"Breakdown" = cuántas reseñas hay de 1, 2, 3, 4 y 5 estrellas para un producto (las barras típicas de e-commerce).
Hoy `detail.jsp` muestra promedio + lista, pero no la distribución. **Prohibido** traer todas las reviews y contar
en Java (`docs/anti-patterns.md`: `.size()` / conteo en memoria). Debe ser una query `COUNT ... GROUP BY rating`.

### Alternativas

1. **Query `GROUP BY rating` → `RatingBreakdown` DTO con `Map<Integer,Long>` normalizado a 1..5 (RECOMENDADA).**
   - Una query. El service rellena los 5 buckets (incluyendo los que dan 0) para que la vista solo itere 1..5.
   - DTO listo para la vista (`docs/domain-and-layering.md`: DTO sin lógica; el relleno de buckets lo hace el service).
2. **Reusar la lista de reviews ya cargada en `detail.jsp` y contar en JSP/JS.**
   - Tradeoff: lógica de negocio en la vista + solo cuenta la página visible (5 de N) → **incorrecto y antipatrón**. Descartada.
3. **`@Formula` por cada bucket en `Product`.**
   - 5 subqueries correlacionadas por fila. Caro y mezcla estrategias de hidratación. Descartada.

**Recomendada: opción 1.**

### Forma del DTO (data carrier puro, en `service-contracts/.../services/dto/`)

```java
public final class RatingBreakdown {
    private final long total;                 // suma de los 5 buckets
    private final Double average;             // null si total == 0 (reusa lo de 213, ver ❓ unificación)
    private final List<RatingBucket> buckets; // exactamente 5, de 5★ a 1★ (orden de display), cada uno con count y percentage
    // RatingBucket { int stars; long count; int percentage; } — percentage pre-calculado por el service
}
```

El **porcentaje** lo calcula el **service** (no la vista). Si `total == 0`, todos los buckets en 0% (sin división por cero).

### Archivos a tocar

| Capa | Archivo | Acción |
|---|---|---|
| DTO | `service-contracts/.../services/dto/RatingBreakdown.java` + `RatingBucket.java` | Crear |
| DAO contract | `persistence-contracts/.../ReviewDao.java` | Modificar — `Map<Integer,Long> countByRating(Long productId)` (o `List<Object[]>` mapeado) |
| DAO impl | `persistence/.../ReviewJpaDao.java` | Modificar — `SELECT r.rating, COUNT(r) ... GROUP BY r.rating` |
| Service contract | `service-contracts/.../ReviewService.java` | Modificar — `RatingBreakdown getRatingBreakdown(Long productId)` |
| Service impl | `services/.../ReviewServiceImpl.java` | Modificar — rellenar 5 buckets + porcentajes (readOnly) |
| Controller | `webapp/.../controller/ProductController.java` | Modificar — `mav.addObject("ratingBreakdown", reviewService.getRatingBreakdown(id))` en `productDetail` (y `renderProductDetail`) |
| Vista | `webapp/.../WEB-INF/views/products/detail.jsp` | Modificar — barras de distribución junto al resumen de promedio |
| CSS | `webapp/.../css/reviews.css` | Modificar — `.review-breakdown__bar` etc. |
| i18n | `messages*.properties` (×4) | Modificar |

### i18n (es/en/fr + default)

```
reviews.breakdown.title   = "Distribución de calificaciones" / "Rating breakdown" / "Répartition des notes"
reviews.breakdown.stars   = "{0} estrellas" / "{0} stars" / "{0} étoiles"   (ICU plural recomendado, ver docs/views-and-jsp.md)
reviews.breakdown.bar.aria= "{0} estrellas: {1} reseñas ({2}%)" / ... / ...
```

### Tests (`docs/testing.md`)

- **DAO (`ReviewJpaDaoTest`):**
  - `testCountByRatingWhenProductHasReviewsReturnsCountPerRating` — declara el **Map completo esperado** (rating→count)
    y comparalo exacto. Usar producto del populator con ratings variados.
  - `testCountByRatingWhenProductHasNoReviewsReturnsEmptyMap`.
- **Service (`ReviewServiceImplTest`, Mockito):**
  - `testGetRatingBreakdownFillsAllFiveBucketsIncludingZeros` — el DAO mockeado devuelve `{5:2, 3:1}` → el DTO tiene
    los 5 buckets, con 4★/2★/1★ en 0 y total=3.
  - `testGetRatingBreakdownComputesPercentages` — `{5:3, 1:1}` → 75% / 25%, resto 0%.
  - `testGetRatingBreakdownWhenNoReviewsAllZeroNoDivisionByZero` — DAO devuelve mapa vacío → total 0, buckets 0%, sin excepción.

### Riesgos

- División por cero si `total == 0` → cubierto por test.
- Buckets faltantes (ratings que no aparecen en el GROUP BY) → el service los rellena; cubierto por test.

### Verificación manual

1. Producto con reviews variadas: las 5 barras reflejan la distribución correcta y suman el total.
2. Producto sin reviews: empty state o barras en 0 (sin error).

---

## PAW20-216 — El provider responde reviews (5 pts) ⚠️ BLOQUEANTE schema

### Análisis

El provider dueño del producto reseñado quiere responder públicamente a una review (1 respuesta por review).
Hoy no existe persistencia para respuestas. Ownership: solo el **provider dueño del producto** de esa review
puede responder, vía chequeo en el **service** que tira `ForbiddenException` (`docs/security.md`,
`docs/anti-patterns.md`: nada de ownership manual en controller).

### Cardinalidad (decisión propuesta, confirmar ❓)

**1 respuesta por review** (back-and-forth no pedido por la story). Se modela como **columnas en `reviews`**
(`reply TEXT`, `replied_at TIMESTAMP`), no como tabla aparte. Razón: 1:1 con la review, sin historial → tabla
sería sobre-ingeniería. Si en el futuro se quiere editar/borrar/hilo, migrar a tabla `review_replies`.

### ⚠️ BLOQUEANTE — Schema (migración V36)

```sql
-- V36__add_review_reply.sql (PostgreSQL)
ALTER TABLE reviews ADD COLUMN reply       TEXT;
ALTER TABLE reviews ADD COLUMN replied_at  TIMESTAMP;
```

```sql
-- persistence/src/test/resources/schema.sql (HSQLDB) — agregar al CREATE TABLE reviews:
    reply       VARCHAR(1000),
    replied_at  TIMESTAMP,
```

`populator.sql` — agregar `reply`/`replied_at` a alguna review existente para tests de lectura
(y dejar otra sin respuesta para el caso negativo). Mantener parity HSQLDB↔PostgreSQL.

### Alternativas (modelado)

1. **Columnas `reply`/`replied_at` en `reviews` (RECOMENDADA).** 1:1, simple, una sola tabla, un solo DAO (`ReviewDao` sigue siendo dueño de `reviews`).
2. **Tabla `review_replies` (id, review_id UNIQUE FK, body, created_at).** Permite extender a edición/historial.
   Tradeoff: tabla + DAO extra para una relación 1:1 que la story no pide variar. Sobre-ingeniería hoy.
3. **Reusar el patrón "back-and-forth" de reports (V32).** Ese patrón ya existe para reports, pero es admin↔provider
   con campos en `reports`; acá es provider→renter sobre una review. Conceptualmente distinto. Descartada.

**Recomendada: opción 1**, con nota de que migrar a tabla es trivial si crece el alcance.

### Modelo / capas

- `models/.../Review.java` — agregar `@Column(name="reply") String reply` y `@Column(name="replied_at") LocalDateTime repliedAt`
  + getters; `getReply()` puede exponerse como `Optional<String>` vía getter (`docs/guidelines.md`: opcional → `Optional.ofNullable`).
  Mantener entidad: la mutación la hace el DAO/service, no la vista.
- `persistence-contracts/.../ReviewDao.java` — `Review saveReply(Long reviewId, String reply)` (o `addReply`).
- `persistence/.../ReviewJpaDao.java` — cargar la review (managed), setear `reply` + `repliedAt = now()`, flush.
- `service-contracts/.../ReviewService.java` — `Review replyToReview(Long reviewId, Long providerId, String reply)`.
- `services/.../ReviewServiceImpl.java`:
  1. cargar review (`findById` nuevo en DAO, o reusar). Si no existe → `ResourceNotFoundException`.
  2. **ownership:** `review.getProductId()`'s provider == `providerId`. Para resolver el provider del producto sin
     inyectar `ProductDao`, depender de `ProductService.findById(productId)` (`docs/domain-and-layering.md`).
     Si no es dueño → `ForbiddenException` (403, no 404 — `docs/security.md` regla de no-disclosure).
  3. si ya tiene `reply != null` → `AlreadyRepliedException` (nueva, en `service-contracts/.../exceptions/`) — 1 respuesta por review.
  4. validar `reply` no vacío (el form ya valida; el service confía pero puede defender).
  5. `reviewDao.saveReply(...)`; `LOGGER.info("Review reply added reviewId={} providerId={}", ...)` (sin PII; sin el texto).
     Rechazos → `LOGGER.warn(...)`.
- ⚠️ `ProductService → ... ` no se involucra; el ciclo a vigilar es `ReviewService → ProductService`.
  Hoy `ReviewServiceImpl` inyecta `RentService`. Sumar `ProductService` no crea ciclo si `ProductService`
  no inyecta `ReviewService`... **pero 213 hace que `ProductServiceImpl` inyecte `ReviewService`** →
  `ProductService → ReviewService → ProductService` = **CICLO**. ⚠️ **Resolver:** o (a) `ReviewServiceImpl`
  resuelve el provider vía `rent.getProduct().getProvider()` ya disponible en la entidad `Review` (la review
  tiene `rent`, el rent tiene `product`, el product tiene `provider`) — **sin inyectar `ProductService`**,
  evitando el ciclo; o (b) `@Lazy` en uno de los lados. **Recomendado (a):** navegar `review.getRent().getProduct().getProviderId()`
  dentro de la transacción (sesión abierta). Esto evita el ciclo y es la opción limpia. Documentar que el JOIN
  FETCH de `findById` traiga `rent→product→provider` para no disparar lazy fuera de sesión.

### Validación (form)

`ReplyReviewForm` (`webapp/.../form/`): `@NotBlank @Size(max=1000) String reply`, `Long reviewId` (hidden).
El controller usa `@Valid` + `BindingResult`. Ownership y "ya respondida" → **service**, no validator (requieren
estado transaccional; el `AlreadyRepliedException`/`ForbiddenException` los mapea `GlobalExceptionHandler`).

### Controller / UI

- ¿Dónde responde el provider? La review se ve en `products/detail.jsp` (público) y el provider gestiona su
  producto desde el dashboard/manage. **Propuesta:** botón "Responder" visible solo para el provider dueño,
  dentro de cada `review-card` en `detail.jsp` (con `<sec:authorize>` + condición `loggedUser.id == publication.providerId`),
  que abre un form inline / modal. POST a **`/products/{productId}/reviews/{reviewId}/reply`** (ID en path, identidad de entidad — `docs/guidelines.md`).
  - Handler en `ProductController` (o nuevo `ReviewController`, ver ❓): `@Valid ReplyReviewForm` + `BindingResult`,
    llama `reviewService.replyToReview(reviewId, loggedUser.getId(), form.getReply())`, PRG → `redirect:/products/{id}#review-{reviewId}`.
- `detail.jsp`: mostrar la respuesta del provider bajo el comentario (`<c:if test="${not empty review.reply}">` con `<c:out>`),
  con etiqueta "Respuesta del proveedor" y fecha. `ReviewView` debe sumar `reply` + `repliedAtFormatted`
  (hoy `ReviewView` no los tiene) → modificar `ReviewView` y el mapeo en `getReviewViewsByProduct`.

### Archivos a tocar

| Capa | Archivo | Acción |
|---|---|---|
| Migración | `persistence/src/main/resources/db/migration/V36__add_review_reply.sql` | Crear |
| Schema test | `persistence/src/test/resources/schema.sql` | Modificar |
| Populator | `persistence/src/test/resources/populator.sql` | Modificar — reply en una review |
| Modelo | `models/.../Review.java` | Modificar — `reply`, `repliedAt` + getters |
| Modelo | `models/.../ReviewView.java` | Modificar — `reply`, `repliedAtFormatted` |
| Excepción | `service-contracts/.../services/exceptions/AlreadyRepliedException.java` | Crear |
| DAO contract | `persistence-contracts/.../ReviewDao.java` | Modificar — `findById`, `saveReply` |
| DAO impl | `persistence/.../ReviewJpaDao.java` | Modificar |
| Service contract | `service-contracts/.../ReviewService.java` | Modificar — `replyToReview` |
| Service impl | `services/.../ReviewServiceImpl.java` | Modificar — ownership + anti-doble-respuesta |
| Service impl | `services/.../ReviewServiceImpl.java` (`getReviewViewsByProduct`) | Modificar — mapear reply/fecha al ReviewView |
| Form | `webapp/.../form/ReplyReviewForm.java` | Crear |
| Controller | `webapp/.../controller/ProductController.java` (o `ReviewController`) | Modificar/Crear — POST reply |
| Vista | `webapp/.../WEB-INF/views/products/detail.jsp` | Modificar — botón + form + render de respuesta |
| CSS | `webapp/.../css/reviews.css` | Modificar |
| i18n | `messages*.properties` (×4) | Modificar |

### i18n (es/en/fr + default)

```
reviews.reply.cta            = "Responder" / "Reply" / "Répondre"
reviews.reply.providerLabel  = "Respuesta del proveedor" / "Provider's reply" / "Réponse du fournisseur"
reviews.reply.placeholder    = "Escribe tu respuesta…" / "Write your reply…" / "Écrivez votre réponse…"
reviews.reply.submit         = "Enviar respuesta" / "Send reply" / "Envoyer la réponse"
reviews.reply.error.already   = "Ya respondiste esta reseña." / "You already replied to this review." / "Vous avez déjà répondu à cet avis."
NotBlank.replyReviewForm.reply= ...
Size.replyReviewForm.reply    = ...
```

### Tests (`docs/testing.md`)

- **DAO (`ReviewJpaDaoTest`):**
  - `testSaveReplyWhenReviewExistsPersistsReplyAndTimestamp` — write test: assert con
    `JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, "reviews", "id = <id> AND reply = '<...>' AND replied_at IS NOT NULL")`.
    (Recordar `em.flush()` antes del assert si el DAO no lo hace internamente — `docs/anti-patterns.md` TP2.)
  - `testFindByIdWhenExistsReturnsReviewWithReply` / `...WhenNotExistsReturnsEmpty` (orden Exists primero).
- **Service (`ReviewServiceImplTest`, Mockito, sin verify):**
  - `testReplyToReviewWhenOwnerReturnsRepliedReview` — happy path; assert sobre el retorno (`getReply()`).
  - `testReplyToReviewWhenNotOwnerThrowsForbidden` — `assertThrows(ForbiddenException.class, ...)`.
  - `testReplyToReviewWhenReviewNotFoundThrowsResourceNotFound`.
  - `testReplyToReviewWhenAlreadyRepliedThrowsAlreadyReplied`.

### Riesgos / dependencias

- ⚠️ **Ciclo `ProductService ↔ ReviewService`** introducido por 213. Resolver navegando la entidad
  (`review.getRent().getProduct().getProvider()`) en vez de inyectar `ProductService` (ver arriba).
- Lazy fuera de sesión: el ownership navega `rent→product→provider`; resolverlo dentro de `@Transactional`
  con JOIN FETCH en el `findById` del DAO.

### Verificación manual

1. Como provider dueño: botón "Responder" visible, enviar respuesta, aparece bajo la review en el detalle.
2. Reintentar responder la misma review → error "ya respondiste".
3. Como otro usuario / no dueño: sin botón; POST directo → 403.

---

## PAW20-215 — El renter adjunta una foto a la review (8 pts) ⚠️ BLOQUEANTE schema

> **OBSOLETO / SUPERSEDED (2026-06-02).** Esta sección bosquejaba **1 foto / FK `image_id` / V37**.
> Se implementó distinto: **multi-foto pública** con join table `review_images` (migración **V41**, no V37)
> **mapeada en la entidad `Review`** con `@ManyToMany @OrderColumn @ListIndexBase(1)` (Hibernate puro,
> single-owner, modelo 1+1 anti-N+1). Ver el plan vigente: [[plan_review-photos]]
> (`0_Plans/reviews/plan_review-photos.md`). Lo de abajo queda sólo como registro histórico.

### Análisis

El renter quiere subir una foto que muestre la condición real del producto al dejar la review (opcional, 1 foto — confirmar ❓).
Ya existe el patrón canónico de **una imagen por fila** (`Rent.paymentImage` → FK `payment_image_id`,
`ValidPaymentProof`, `imageService.createImage`, servido por `ImageController`). Lo replicamos para `reviews`.

### Cardinalidad (decisión propuesta, confirmar ❓)

**1 foto opcional por review** (FK `image_id` en `reviews`). Razón: la story habla de "a photo" (singular) y
el patrón de imagen-única ya existe (cero código nuevo de tabla join). Si se quisieran varias fotos → tabla
`review_images(review_id, image_id, position)` (patrón de `product_images`), pero es alcance mayor no pedido.

### ⚠️ BLOQUEANTE — Schema (migración V37)

```sql
-- V37__add_review_image.sql (PostgreSQL)
ALTER TABLE reviews ADD COLUMN image_id BIGINT REFERENCES images(id);
```

```sql
-- persistence/src/test/resources/schema.sql (HSQLDB) — al CREATE TABLE reviews:
    image_id    BIGINT,
    ... FOREIGN KEY (image_id) REFERENCES images(id)
```

`populator.sql` — una review con `image_id` apuntando a una imagen existente del populator (para test de lectura).
Parity HSQLDB↔PostgreSQL.

### Alternativas (modelado)

1. **FK `image_id` nullable en `reviews` (`@ManyToOne Image`) — RECOMENDADA.** 1:1 opcional, replica `Rent.paymentImage`.
2. **Tabla `review_images`.** Para múltiples fotos; no pedido. Descartada por alcance.
3. **Guardar la foto como `restricted` (image_access).** No corresponde: la foto de la review es **pública**
   (se ve en el detalle del producto, como las fotos del producto). Usar `imageService.createImage(bytes)` (pública), no `createRestrictedImage`.

**Recomendada: opción 1, imagen pública.**

### Validación (form / validator)

- `ReviewForm` (existente) suma `MultipartFile photo`.
- Validar con un validator dedicado **`@ValidReviewPhoto(required=false, maxSizeMb=10)`** (count=1, MIME PNG/JPEG, size),
  mirando `ValidPaymentProof`/`PaymentProofValidator`. **No** reusar `@ValidProductImages` (espera `List<MultipartFile>`
  y permite hasta 7; acá es 1 imagen, no PDF). La validación va en el **validator**, no en el controller
  (`docs/forms-and-validation.md`, `docs/anti-patterns.md`).
- Registrar el nuevo validator en el inventario de `docs/forms-and-validation.md` (tabla de validators) al implementar.

### Multipart en el form de review

⚠️ `rent/review.jsp` hoy es `<form:form ... method="post">` **sin** `enctype="multipart/form-data"`.
Para subir foto hay que cambiarlo a multipart. El `CommonsMultipartResolver` ya está configurado (`WebConfig`),
y el límite duro de Spring sigue mapeando a `error/413` vía `GlobalExceptionHandler`.

### Capas

- `models/.../Review.java` — `@ManyToOne(fetch=LAZY, optional=true) @JoinColumn(name="image_id") Image image` + getter
  (`Optional<Image>` o `getImageId()` delegante para la vista, igual que `Rent.getPaymentImage()`).
- `models/.../ReviewView.java` — sumar `Long imageId` (la vista arma `<c:url value="/images/{imageId}"/>`).
- `persistence/.../ReviewJpaDao.java` — `save(...)` suma `imageId` (vía `em.getReference(Image.class, imageId)` cuando no es null).
  `findByProductId` JOIN FETCH ya trae rent/renter/product; la imagen puede quedar LAZY pero la vista solo necesita el `id`
  → exponer `getImageId()` que no fuerza fetch del blob (el `id` del proxy no dispara la carga). Confirmar que
  `getImageId()` use el id sin tocar `getBytes()`.
- `service-contracts/.../ReviewService.java` — `createReview(Long userId, Long rentId, int rating, String comment, byte[] photoBytes)`
  (firma extendida; `photoBytes` null = sin foto). El service crea la imagen vía `imageService.createImage(bytes)`
  y pasa su id al DAO. ⚠️ `ReviewServiceImpl` debe inyectar `ImageService` (interface; OK, es service de otro agregado de imágenes).
- `services/.../ReviewServiceImpl.createReview` — antes del `reviewDao.save`, si `photoBytes != null` → `imageId = imageService.createImage(photoBytes).getId()`.
  Log `INFO` con `imageId` (sin PII).
- `RentRequestController.submitReview` — leer bytes del `MultipartFile` (como `readBytes` de `initiatePayment`) y pasarlos al service.

### Servir la foto

`ImageController` (`GET /images/{id}`) ya sirve blobs públicos con cache. La foto de review es pública → cero cambios en el controller.
`detail.jsp` y `rent/manage.jsp` (reseña existente) muestran `<img src="<c:url value='/images/${reviewView.imageId}'/>" alt="<spring:message .../>"/>`
con `alt` i18n + `<c:out>` donde haya texto de usuario. `loading="lazy"`.

### Archivos a tocar

| Capa | Archivo | Acción |
|---|---|---|
| Migración | `persistence/src/main/resources/db/migration/V37__add_review_image.sql` | Crear |
| Schema test | `persistence/src/test/resources/schema.sql` | Modificar |
| Populator | `persistence/src/test/resources/populator.sql` | Modificar — review con image_id |
| Modelo | `models/.../Review.java` | Modificar — `Image image` |
| Modelo | `models/.../ReviewView.java` | Modificar — `imageId` |
| DAO contract/impl | `persistence-contracts/.../ReviewDao.java`, `persistence/.../ReviewJpaDao.java` | Modificar — `save` con imageId |
| Service contract/impl | `service-contracts/.../ReviewService.java`, `services/.../ReviewServiceImpl.java` | Modificar — `createReview` con bytes + `ImageService` |
| Form | `webapp/.../form/ReviewForm.java` | Modificar — `MultipartFile photo` + `@ValidReviewPhoto` |
| Validator | `webapp/.../validation/annotations/ValidReviewPhoto.java` + `validators/ReviewPhotoValidator.java` | Crear |
| Controller | `webapp/.../controller/RentRequestController.java` | Modificar — leer bytes, pasar al service |
| Vista | `webapp/.../WEB-INF/views/rent/review.jsp` | Modificar — `enctype=multipart` + input file (reusar `image-upload.tag` si encaja) |
| Vista | `webapp/.../WEB-INF/views/products/detail.jsp` + `rent/manage.jsp` | Modificar — render de la foto |
| CSS | `webapp/.../css/reviews.css` | Modificar |
| i18n | `messages*.properties` (×4) | Modificar |
| Doc | `docs/forms-and-validation.md` (inventario de validators) | Modificar al implementar |

### i18n (es/en/fr + default)

```
reviews.photo.label       = "Agregar una foto (opcional)" / "Add a photo (optional)" / "Ajouter une photo (facultatif)"
reviews.photo.hint        = "Mostrá la condición real del producto" / "Show the product's real condition" / "Montrez l'état réel du produit"
reviews.photo.alt         = "Foto de la reseña de {0}" / "Review photo by {0}" / "Photo de l'avis de {0}"
validation.reviewPhoto.type = "Formato no permitido (PNG o JPEG)." / "Unsupported format (PNG or JPEG)." / ...
validation.reviewPhoto.size = "La imagen supera el tamaño máximo." / "The image exceeds the maximum size." / ...
```

### Tests (`docs/testing.md`)

- **DAO (`ReviewJpaDaoTest`):**
  - `testSaveWithImageIdPersistsImageReference` — write test: `countRowsInTableWhere(jdbcTemplate, "reviews", "rent_id = <r> AND image_id = <img>")`.
    Precondición (imagen + rent) vía `JdbcTemplate` directo si no está en populator. `em.flush()` antes del assert.
  - `testSaveWithoutImageIdPersistsNullImage` — `... AND image_id IS NULL`.
  - `testFindByProductIdWhenReviewHasImageReturnsImageId` (lectura, desde populator).
- **Service (`ReviewServiceImplTest`, Mockito):**
  - `testCreateReviewWithPhotoCreatesImageAndAssociates` — `imageService.createImage(any)` mock devuelve `Image(99)`;
    assertear sobre el retorno (la review creada referencia la imagen). **Sin** `verify` — assertar el resultado/estado.
  - `testCreateReviewWithoutPhotoDoesNotCreateImage` — `photoBytes == null` → la review no tiene imagen (assert sobre retorno).
  - Reusar los tests existentes de ownership/estado de `createReview` (siguen valiendo con la firma extendida).
- **Validator** (opcional, simple): `ReviewPhotoValidator` con MIME inválido / size excedido → `isValid == false`.

### Riesgos / dependencias

- Cambiar `rent/review.jsp` a multipart sin romper el binding del `reviewForm` (Spring soporta multipart + `@ModelAttribute`).
- No cargar el blob al listar reviews (N+1 / memoria): exponer solo `imageId` (proxy id, no `getBytes()`).
- Límite de Spring (413) ya cubierto por `GlobalExceptionHandler`; el validator cubre el límite de negocio (10 MB).

### Verificación manual

1. Dejar una review con foto: aparece la imagen en el detalle del producto y en `rent/manage`.
2. Dejar una review sin foto: funciona igual, sin imagen rota.
3. Subir un archivo no-imagen / > límite: error de validación en el form (no 500).

---

## Riesgos y dependencias globales

- **Sos la BASE de B y D.** El contrato `ProductRating`/`RatingSummary` + método batch + regla "filtro/orden por
  rating en SQL paginado" deben estar definidos antes de empezar B. Si B/D recalculan rating en Java → N+1 y
  paginación rota. Documentado arriba.
- ⚠️ **Ciclo de dependencias `ProductService ↔ ReviewService`:** 213 hace que `ProductServiceImpl` inyecte
  `ReviewService`. Por eso 216 (ownership) **no** debe inyectar `ProductService` en `ReviewServiceImpl`; resolver
  el provider navegando la entidad `review.getRent().getProduct().getProvider()` dentro de la transacción.
- **N+1 en cards:** prohibido `getAverageRating(id)` por card; usar el mapa batch.
- **Cardinalidades a confirmar:** 1 respuesta por review, 1 foto por review (ver ❓).
- **Schema:** dos migraciones (V36 reply, V37 image). Coordinar números con otras features del Sprint 5 que
  toquen schema (varias lo hacen). Parity `schema.sql` + `populator.sql` obligatoria.
- **Reincidencia TP1 (Grupo 10):** nada de lógica de dominio en controllers (el cálculo de breakdown/percentages
  y la decisión de elegibilidad/ownership van al service); `<c:out>` en todo texto de usuario (comentario, reply,
  nombre del reviewer, alt de la foto); `<c:url>` para `/images/{id}`; i18n es/en/fr en todo; tests sin `verify`/`spy`.

## Pasos de verificación manual (end-to-end de la feature completa)

1. `mvn clean package` desde la raíz — compila limpio.
2. `mvn test -pl persistence` y `mvn test -pl services` — verde (nuevos DAO/service tests incluidos).
3. `cd webapp && mvn jetty:run`:
   - Catálogo: cards con estrellas + count; sin reviews → "Sin reseñas"; una sola query de rating por página (log DEBUG).
   - Detalle de producto: promedio + breakdown (5 barras correctas) + lista paginada.
   - Como provider dueño: responder una review; aparece la respuesta; reintento bloqueado; no dueño → 403.
   - Como renter elegible: dejar review con foto; la foto se ve en detalle y en `rent/manage`; sin foto funciona igual.
   - i18n: cambiar locale es/en/fr — todos los textos nuevos traducidos.

## Estimación global

- PAW20-213 — **M** (DTO + DAO query + service + tag + tests; el riesgo está en el contrato para B/D).
- PAW20-214 — **M** (DTO + 1 query + service + vista + tests).
- PAW20-216 — **M** (migración + 2 columnas + ownership + form + UI + tests; cuidado con el ciclo).
- PAW20-215 — **L** (migración + multipart + validator + persistencia binaria + 3 vistas + tests).
- **Feature F total: L** (4 stories, 2 migraciones, base transversal de reputación).

## ❓ Preguntas para el equipo

1. **Respuesta del provider:** ¿1 sola respuesta por review (modelo recomendado: columnas `reply`/`replied_at`)?
   ¿Se puede **editar** o **borrar** la respuesta después? ¿Hace falta back-and-forth (hilo) o alcanza 1 turno?
2. **Foto de review:** ¿1 sola foto o varias? (recomendado 1, FK `image_id`). ¿Obligatoria u opcional? (recomendado opcional).
   ¿Pública (visible en el detalle del producto, recomendado) o restringida?
3. **DTO de rating unificado:** ¿un único DTO `RatingSummary` (`average:Double` nullable + `count:long`) reusado por
   213 (por producto), 214 (dentro del breakdown), D-242 (por provider)? ¿O DTOs separados? (recomiendo unificar en `RatingSummary`).
4. **Sort/filtro por rating (Feature B):** ¿el valor de un producto **sin reviews** se trata como 0 (aparece al final
   en sort asc, y nunca pasa un filtro `min >= 1`) o se excluye del listado cuando hay filtro de rating? (recomiendo `COALESCE(avg,0)` = tratar como 0).
5. **¿Dónde responde el provider** la review: inline en `products/detail.jsp` (recomendado) o desde una vista de
   gestión en el dashboard? ¿Conviene un `ReviewController` nuevo en vez de sumar el endpoint a `ProductController`?
6. **Rating del provider (D-242):** ¿promedio sobre **todas las reviews de todos sus productos**, o promedio de los
   promedios por producto? (recomiendo el primero: `AVG(rating) WHERE provider = ?`).
