# 4. Reseñas y precios

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md) · 🧩 [Parte A — Hibernate/JPA](00-hibernate-jpa.md). Citas como `Archivo.java:línea`.

## Ver reseñas + rating — paginación 1+1 + 3ª query para imágenes; avg vía agregación
**Endpoints / capas:** `ProductController.renderProductDetail` → `reviewService.getReviewViewsByProduct` → `ReviewJpaDao.findByProductId` → `ReviewView` DTO.

**Qué pasa en el back:**
- **1+1:** (1) `COUNT`; (2) `SELECT r ... JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product` paginado.
- **3ª query:** `hydrateImageIds` (`:60-80`) hace native query sobre `review_images` que trae solo `(review_id, image_id)` y rellena el `@Transient imageIds` — **nunca toca `images`** ni los BLOBs.
- **Avg rating: NO usa `@Formula`.** `findRatingSummariesByProductIds` (`:137-165`) hace **una** agregación batch `GROUP BY product.id`; el service defaultea a `(0.0, 0)`. En el detalle individual el avg viene del subquery `AVG_RATING_SUBQUERY` (`ProductJpaDao.java:54-57`).
- Clamp de paginación: página > totalPages → refetch de la última.

**Hibernate / JPA:**
- La `@ManyToMany images` de `Review` es **WRITE-ONLY**; los reads usan `imageIds`.
- `AVG(rating * 1.0)`: `rating` es `SMALLINT`; sin el `*1.0` HSQLDB trunca a entero.

**Preguntas anticipadas:**
- *¿Por qué no un solo JOIN FETCH de imágenes?* Cada `Image` lleva su BLOB; la 3ª query trae solo ids.
- *¿El JOIN FETCH con `setMaxResults` no pagina en memoria?* No: rent/renter/product son to-one, no multiplican filas.
- *¿Por qué el avg no es `@Formula`?* Era per-row (N+1); ahora agregación batch `GROUP BY`.

## Enviar reseña — elegibilidad + fotos opcionales + anti-duplicado de doble candado
**Endpoints / capas:** `GET/POST /rents/{rentId}/review` → `ReviewService.createReview` → `ReviewJpaDao.save`.

**Qué pasa en el back:**
- Elegibilidad: rent en `RETURN_PENDING`/`RETURNED` y sin review (`r.status IN (...) AND NOT EXISTS (SELECT 1 FROM Review rv WHERE rv.rent.id=r.id)`).
- En el POST, `createReview` revalida estado + **pre-check** `findByRentId(...).isPresent()` → `AlreadyReviewedException`.
- Fotos opcionales: `imageService.createImages(...)` + `review.addImages(imgs)` mutan la `@ManyToMany` managed → Hibernate inserta las filas de `review_images` en el flush.

**Hibernate / JPA:**
- `@ManyToMany + @OrderColumn(position) + @ListIndexBase(1)` → join table `review_images` (V45, `CHECK (position > 0)`).
- `@OneToOne` lógico vía `@ManyToOne(... unique=true)` sobre `rent_id` → garantiza 1 review por rent.
- Anti-duplicado de doble candado: pre-check **+** catch `DataIntegrityViolationException` → `AlreadyReviewedException` (ambos → 409).

**Preguntas anticipadas:**
- *¿Por qué pre-check Y catch si hay UNIQUE?* El pre-check da el caso normal con mensaje limpio; el catch cubre la race entre el check y el INSERT (JPA no expone `DuplicateKeyException`).
- *¿`@OrderColumn` base 1?* `@ListIndexBase(1)` → `position` arranca en 1, alineado con `CHECK (position > 0)`.
- *¿La `@ManyToMany images` no rompe los reads?* Es write-only; los reads usan `imageIds`.

## Respuesta del provider — UPDATE JPQL condicional que devuelve boolean (anti-race)
**Endpoints / capas:** `POST /rents/{rentId}/review/reply` → `ReviewService.replyToReview` → `ReviewJpaDao.addReply`.

**Qué pasa en el back:**
- Pre-check `review.hasReply()` → `ReviewAlreadyRepliedException`.
- Segunda defensa: `addReply` es **UPDATE JPQL condicional** `... WHERE r.id=:id AND r.reply IS NULL` que devuelve filas afectadas; si 0 (otro thread ganó) → `ReviewAlreadyRepliedException`. Devuelve `boolean`, no `void`.

**Hibernate / JPA:**
- El `WHERE reply IS NULL` actúa como compare-and-set a nivel SQL → no necesita lock pesimista. → 409.

**Preguntas anticipadas:**
- *¿Por qué un bulk UPDATE y no setear el campo?* Para el check-and-set atómico; con un setter habría ventana entre read y flush donde dos providers pisan la respuesta.
- *¿No alcanzaba el pre-check?* No bajo concurrencia: dos requests pasan ambos `hasReply()==false`; el `WHERE reply IS NULL` garantiza que solo uno gane.

## Precio default + especiales por rango — `Price`, comparador `EFFECTIVE_ORDER`
**Endpoints / capas:** entidad `Price` · `PriceJpaDao` · `PriceServiceImpl.getPriceBundle`/`selectEffectivePrice` · validadores `@NoOverlappingSpecialPrices` + `@NoSpecialMatchingDefault`.

**Qué pasa en el back:**
- `price_to` **nullable** → default tiene `priceTo==null`; `isSpecial()` = `priceTo != null`.
- **`Price.EFFECTIVE_ORDER`** (`Price.java:31-34`) es la SSOT de precedencia: (1) **especial le gana al default** (compara `isSpecial` **antes** de `insertedAt`, así desempata aunque compartan `insertedAt` — era el bug de demo TP1); (2) `insertedAt` más reciente; (3) tiebreaker por `id`.
- `selectEffectivePrice` filtra a los que cubren la fecha y aplica `.max(EFFECTIVE_ORDER)`; un especial cuyo rango no cubre la fecha no puede pisar al default.
- Invariante "todo producto tiene default": garantizado en publish/edit, que siempre inserta un default `price_to=null`. Las capas de abajo confían en el invariante.

**Hibernate / JPA:**
- `Price.product` `@ManyToOne(LAZY, optional=false)`; `insertedAt` `@Column(insertable=false, updatable=false)` (DB `DEFAULT NOW()`).
- `EFFECTIVE_ORDER` Comparator `public static final` reusado por DAO/service/`computeRentPrice`.

**Preguntas anticipadas:**
- *¿Cómo evitás que el default pise al especial con el mismo `insertedAt`?* El comparador mira `isSpecial` antes que `insertedAt`. Era el bug de TP1.
- *¿Por qué un Comparator en el modelo?* SSOT de la precedencia: lo usan DAO/service/`computeRentPrice`.
- *¿Dónde se garantiza que siempre hay default?* En publish/edit (inserta default `priceTo=null`).

## Total de la reserva + endpoint quote — cálculo por segmentos
**Endpoints / capas:** `GET /products/{id}/quote` → `ProductServiceImpl.computeRentPrice`/`computeRentPriceFromPrices`.

**Qué pasa en el back:**
- Algoritmo por **segmentos**: arma breakpoints (inicios/fines de especiales en el rango), por cada tramo elige el precio efectivo con `.max(Price.EFFECTIVE_ORDER)`, multiplica `amount * días`, acumula.
- Sin precio efectivo en algún tramo → `NoPriceForRentRangeException`.
- El endpoint valida `from <= to` a mano (es GET); el modal del detalle **no calcula en JS**, hace fetch a `/quote` (SSOT con el server).

**Preguntas anticipadas:**
- *¿Por qué un endpoint de quote y no calcular en el front?* "Qué precio aplica cada día" es regla de negocio; el modal pide el quote al server.
- *¿Un especial que cubre solo parte del rango?* Por segmentos: corta breakpoints en los bordes y cobra cada tramo con su precio efectivo.
