# Auditoría Forense — Vertical Slice: REVIEWS

**Branch:** main · **Commit:** d005ce61 · **Auditor:** vertical-REVIEWS · **Fecha:** 2026-06-03

Cobertura: envío de reseña por el renter, provider reply, fotos de review (V45 join table), rating derivado en cards/detalle. Endpoints: `GET/POST /rents/{rentId}/review`, `POST /rents/{rentId}/review/reply`, `GET /rents/{rentId}` (manage), `GET /products/{id}` (detail listing). Sin ReviewController dedicado: todo en `RentRequestController`.

---

## RESUMEN EJECUTIVO

| # | Sev | ID | Título | Archivo:línea |
|---|---|---|---|---|
| 1 | M | M-RV-01 | `replyToReview`: race condition entre `hasReply()` y UPDATE; falta UNIQUE / pessimistic guard | ReviewServiceImpl.java:191-201 |
| 2 | B | B-RV-01 | `RentRequestController.toReviewView` es transformación de dominio (Review → DTO) viviendo en el controller | RentRequestController.java:79-88 |
| 3 | B | B-RV-02 | `ReviewImagesValidator` no dedupe archivos idénticos; PK `(review_id, image_id)` violaría UNIQUE si Image entity es reutilizable | ReviewImagesValidator.java:23-60 + V45 |
| 4 | B | B-RV-03 | View name `error/400` para handlers `@ResponseStatus(409)` — inconsistencia semántica de view, no del status | GlobalExceptionHandler.java:119-131 |
| 5 | I | I-RV-01 | Comentario obsoleto en `Product.java:114` ("It used to be two correlated @Formula") — solo doc | Product.java:112-117 |

**Verdes notables (no son findings; documentación de no-incumplimientos):**
- TP1 nominal `computeReviewableRentIds`: **migrado** a `ReviewService.findReviewableRentIds` (DashboardController.java:41-42, ReviewServiceImpl.java:147-162). Cero lógica en controller.
- M-05 (audit H1-MODELS) `ReviewView`: **temporal types** `LocalDateTime` (ReviewView.java:14,16), no `String` pre-formateado. Param `DateTimeFormatter` eliminado.
- TP1 `RowMapper inline duplicado`: **N/A** — la migración a JPA reemplazó RowMappers por @Entity (`Review.java:24`); no hay reconstrucción manual de `User` en otro dominio.
- Plan `detail-rating-single-source`: **aplicado** — `getAverageRating`/`findAverageRatingByProductId` removidos del stack (grep confirma 0 hits en services/persistence/webapp main). El campo `rating`/`ratingCount` ahora se hidrata bulk (Product.java:118-122 transient, ProductServiceImpl.hydrateRatings vía `ReviewService.getRatingSummaries`).
- Modelo 1+1 anti-N+1 en review_images: implementado (`ReviewJpaDao.initializeImages` línea 58-65 con comentario explicando HHH000104).
- XSS limpio: `review.jsp` y `review-card.tag` usan `<c:out>` en todo dato de usuario (`reviewer.name`, `comment`, `reply`, etc.); `aria-label` con `fn:escapeXml` en `review-card.tag:39,63,67`.
- i18n parity OK: 39 keys de review en `messages.properties` (default ES) y `messages_fr.properties`; `messages_es.properties` vacío por convención (herencia desde default — ver docs/views-and-jsp.md).
- Tests: `ReviewServiceImplTest` (343 líneas, 21 tests) sin `Mockito.verify` ni `AtomicReference`, AAA puro; `ReviewJpaDaoTest` (453 líneas) usa `em.flush()` antes de asserts (línea 225) y `JdbcTestUtils.countRowsInTableWhere` (líneas 228-231, 263, 419).
- @PreAuthorize correctamente en controllers (RentRequestController.java:90,108,128 vía `rentAccessHandler`); cero `@PreAuthorize` en `ReviewServiceImpl`.
- Pre-check + `DataIntegrityViolationException` catch en `createReview` (ReviewServiceImpl.java:106-127) → 409 vía `AlreadyReviewedException` handler.
- Migraciones V17/V22/V23/V38/V44/V45 + paridad con `schema.sql` HSQLDB (líneas 195-215): coherente. Populator review fixtures (5 reviews + 2 review_images en `populator.sql:209-219`) presentes con default price para sus productos.

---

## 1 · MAPEO DE LA SLICE

| Capa | Archivo |
|---|---|
| Controller | `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` (review handlers líneas 52-145), `DashboardController.java` (reviewable IDs línea 41-42), `ProductController.java` (review listing línea 71-82, 135) |
| Service contract | `service-contracts/src/main/java/ar/edu/itba/paw/services/ReviewService.java` |
| Service impl | `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java` |
| DAO contract | `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ReviewDao.java` |
| DAO impl | `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java` |
| Models | `models/src/main/java/ar/edu/itba/paw/models/Review.java`, `ReviewView.java`, `RatingSummary.java` |
| Forms | `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java`, `ReviewReplyForm.java` |
| Validators | `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/ValidReviewImages.java`, `validators/ReviewImagesValidator.java` |
| Exceptions | `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/AlreadyReviewedException.java`, `ReviewAlreadyRepliedException.java` |
| Exception handlers | `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java:119-131` |
| Views | `webapp/src/main/webapp/WEB-INF/views/rent/review.jsp`, `WEB-INF/views/rent/manage.jsp` (líneas 893-967, review footer + reply form), `WEB-INF/views/products/detail.jsp` (líneas 388-425, review section) |
| Tags | `webapp/src/main/webapp/WEB-INF/tags/review-card.tag`, `product-card.tag` (rating display líneas 165-191) |
| Migraciones | `persistence/src/main/resources/db/migration/V17__add_reviews.sql`, `V22__widen_all_ids_to_bigint.sql`, `V23__remove_redundant_reviews_columns.sql` (drop redundant `product_id`/`reviewer_id`), `V38__add_review_reply.sql`, `V44__add_fk_indexes.sql`, `V45__add_review_images.sql` |
| Schema test | `persistence/src/test/resources/schema.sql:195-215` |
| Populator | `persistence/src/test/resources/populator.sql:209-219` |
| Tests | `persistence/src/test/java/ar/edu/itba/paw/persistence/ReviewJpaDaoTest.java`, `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java` |

---

## 2 · FINDINGS

### M-RV-01 · `replyToReview`: race condition entre check y UPDATE — Severidad MEDIA

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:191-201`
**Fuente:** `docs/correcciones-cohorte.md` §4.1.2 + comentario explícito del propio repo en `createReview` (línea 103-105) que explica por qué se necesita ambos pre-check Y catch.

**Detalle.** `replyToReview` solo aplica pre-check `if (review.hasReply()) throw ...` (línea 194) y luego UPDATE (línea 198). Dos requests concurrentes del mismo provider pasan `hasReply()==false`, ambos pisan `reply` (last-writer-wins, sin error) — el primer reply se pierde silenciosamente. A diferencia de `createReview` (líneas 103-127) que combina pre-check + `try/catch (DataIntegrityViolationException)`, acá no hay defensa de segunda línea porque la columna `reply` en V38 es TEXT nullable, sin UNIQUE ni constraint.

**Cómo se nota.** No hay error visible — el segundo POST sobrescribe el primero y devuelve 302 redirect normal. El renter ve el último reply, el primer reply queda perdido sin log de WARN.

**Fix sugerido (cualquiera vale):**
- (A) Hacer `addReply` un UPDATE condicional: `UPDATE reviews SET reply=:r, reply_created_at=:t WHERE id=:id AND reply IS NULL`; si `executeUpdate()==0` → throw `ReviewAlreadyRepliedException`. Cero migración, single round trip.
- (B) `em.lock(review, LockModeType.PESSIMISTIC_WRITE)` antes del `hasReply()` check. Más caro, más explícito.
- (C) Constraint DB: `ALTER TABLE reviews ADD CONSTRAINT chk_reply_once CHECK (reply_created_at IS NULL OR reply IS NOT NULL)` no cubre el caso. Necesitaría una columna `replied=BOOLEAN UNIQUE` o trigger — costo > beneficio.

Recomendado (A).

---

### B-RV-01 · `RentRequestController.toReviewView`: transformación Review→DTO viviendo en el controller — Severidad BAJA

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:79-88`
**Fuente:** `docs/domain-and-layering.md` §Controllers ("Controllers must NOT contain business logic ... must not perform complex data transformations"); `docs/correcciones-cohorte.md` §2.1 (mismo patrón TP1 castigado para `DashboardController.computeReviewableRentIds`).

**Detalle.** El método estático `toReviewView` mapea `Review` (entidad JPA con `Rent` lazy y `images` lazy) a `ReviewView` (DTO inmutable) directamente en el controller, repitiendo además la misma lógica que ya está en `ReviewServiceImpl.getReviewViewsByProduct` líneas 80-89. Es exactamente la trampa "datos de la entidad → DTO listo para vista" que pertenece al service según docs/domain-and-layering.md §DTOs ("All computations must be done before constructing the DTO ... DTOs must be fully ready to be consumed by the view"). El controller llama dos veces a `toReviewView` (líneas 73, 138) — fuente de duplicación.

**Fix.** Agregar `ReviewService.findReviewViewByRentId(Long rentId): Optional<ReviewView>` (mismo mapeo que `getReviewViewsByProduct` ya hace), borrar el `toReviewView` privado del controller, y reemplazar los dos call-sites por la llamada al service. Cero impacto funcional.

---

### B-RV-02 · `ReviewImagesValidator` no dedupe archivos idénticos — Severidad BAJA

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ReviewImagesValidator.java:23-60` + `persistence/src/main/resources/db/migration/V45__add_review_images.sql:5-10`
**Fuente:** `docs/forms-and-validation.md` §Current validators inventory + `docs/anti-patterns.md` §Severidad: error grave (errores de precedencia / consistencia de datos).

**Detalle.** El PK de `review_images` es `(review_id, image_id)` (V45 línea 9, schema test 211), por lo que un mismo `image_id` no puede aparecer dos veces en la misma review. Sin embargo, `ReviewForm.extractImages` (línea 55-65) genera N `byte[]` y `ImageServiceImpl.createImages` inserta N filas nuevas en `images` con IDs distintos, así que **subir dos archivos físicos idénticos NO rompe nada** (resultan en dos `images.id` distintos). El finding es defensivo: el contrato deja entrever que el PK podría dispararse si en algún momento se reutilizara una `Image` existente vía la entidad (`review.addImages(em.getReference(Image.class, id))` — patrón que el propio test usa en línea 222-224). Hoy no es exploit, mañana puede serlo.

**Cómo verificarlo / fixearlo.** O bien (A) documentar en `ValidReviewImages` que solo se aceptan archivos nuevos (sin reutilización), o (B) agregar dedup por content-hash en el validator. (A) es suficiente y sin costo.

---

### B-RV-03 · View `error/400` para handlers `@ResponseStatus(409)` — inconsistencia semántica — Severidad BAJA

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java:119-131`
**Fuente:** `docs/architecture.md` §`@ControllerAdvice` pair (mapping table).

**Detalle.** `handleAlreadyReviewed` (línea 119-124) y `handleReviewAlreadyReplied` (línea 126-131) responden HTTP 409 (correcto) pero renderean la vista `error/400`. Para el usuario es transparente porque ambas vistas suelen ser genéricas, pero la inconsistencia confunde a quien lea el código (¿es 400 o 409?). El mismo handler `handleConflict` (línea 112-117) ya hace lo mismo, así que el patrón es preexistente — sólo conviene crear `error/409.jsp` específico, o renombrar `error/400.jsp` a `error/conflict.jsp` y reusarlo desde los tres handlers.

**Fix.** Crear `error/409.jsp` con un mensaje genérico de "operación duplicada / conflicto" + i18n, y apuntar los 3 handlers ahí.

---

### I-RV-01 · Comentario obsoleto en `Product.java:114` — Severidad INFO (cosmético)

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Product.java:112-117`

**Detalle.** El comentario en líneas 112-117 explica "It used to be two correlated @Formula subqueries", correcto, pero refiere al "old" como si fuera el estado pasado dentro del mismo commit. Hoy el field es `@Transient` hidratado por service. El comentario es excelente como contexto histórico — solo conviene mantenerlo así. No es un finding accionable, pero futuros lectores podrían pensar que falta migrar algo. Dejar como `[I]` (info).

---

## 3 · CROSS-CHECKS CONTRA HALLAZGOS DE TP1 / OTROS AGENTES

| Finding TP1 | Estado | Evidencia |
|---|---|---|
| Lógica de negocio en controller (`computeReviewableRentIds`) | ✅ **CORREGIDO** | `DashboardController.java:41-42` → `ReviewService.findReviewableRentIds`; impl en `ReviewServiceImpl.java:147-162` |
| RowMapper duplicado / reconstrucción inline de `User` | ✅ **N/A** | Migración a JPA; `Review.java:33-35` mapea `Rent` por relación; `JOIN FETCH renter` en queries (`ReviewJpaDao.java:39,70`) — Hibernate hidrata, sin RowMapper |
| Tests con `AtomicReference + doAnswer` | ✅ **LIMPIO** | `ReviewServiceImplTest.java` — cero `verify`, cero `doAnswer`, cero `AtomicReference`; AAA puro con mocks |
| `aria-label` hardcodeado en inglés | ✅ **LIMPIO** | `review.jsp:112` usa `${ratingValue}` (numérico); `review-card.tag:19-20` usa `<spring:message>` con `arguments` |
| `@RequestMapping` sin `method=` | ✅ **LIMPIO** | Todos usan `@GetMapping`/`@PostMapping` |
| `getAverageRating` (plan_detail-rating-single-source) | ✅ **APLICADO** | Grep en services/persistence/webapp main: 0 hits. Solo aparece en `ProductStatisticsServiceImplTest` (campo de `ProductStatistics` DTO, distinto método) |
| `DateTimeFormatter` parameter (M-05 audit) | ✅ **APLICADO** | `ReviewService.getReviewViewsByProduct(Long, int)` (línea 21) — sin `DateTimeFormatter`; `ReviewView` línea 14,16 usa `LocalDateTime` |

| Trampas TP2 (`docs/correcciones-cohorte.md` §4.1) | Estado |
|---|---|
| `@Async` accediendo a relaciones lazy | ✅ N/A en esta slice — no hay `@Async` en review flow |
| Paginación con relaciones sin modelo 1+1 | ✅ Implementado `ReviewJpaDao.initializeImages` (líneas 52-65) con comentario explicando HHH000104 |
| `FetchType.EAGER` en cascada | ✅ Todo `LAZY` (`Review.java:33,56`) |
| FK con `Long xId` pelado | ✅ `Review` mapea `Rent rent` (no `Long rentId`) — derivados expuestos vía getters delegantes (`getRentId`, `getProductId`, `getReviewer`) |
| `.size()` sobre colección lazy | ✅ N/A — `countByProductId` y `findRatingSummariesByProductIds` usan `COUNT(r)` |
| Tests Hibernate sin `em.flush()` | ✅ Aplicado (`ReviewJpaDaoTest.java:225`) |
| `@PreAuthorize` en services | ✅ Cero en `ReviewServiceImpl`; `@PreAuthorize` en controllers vía `rentAccessHandler` |
| Mensajes hardcodeados en `GlobalExceptionHandler` | ⚠️ N/A en review handlers (no usan mensajes — solo renderean vista) |
| `lang="es"` hardcodeado | ✅ `review.jsp:10` usa `${pageContext.response.locale}` |
| `hsqldb` con scope `compile` | (fuera de slice; ver auditoría POMs) |
| Cron sin idempotencia | ✅ N/A en review flow |

---

## 4 · APÉNDICE — Evidencia clave

**Pre-check + DataIntegrityViolation catch en createReview** (`ReviewServiceImpl.java:103-127`):
```
// Pre-check inside the same transaction: avoids the race-window ...
if (reviewDao.findByRentId(rentId).isPresent()) { ... throw new AlreadyReviewedException(); }
try { ... reviewDao.save(...); ... } catch (DataIntegrityViolationException e) { throw new AlreadyReviewedException(); }
```

**Modelo 1+1 anti-N+1** (`ReviewJpaDao.java:30-65`): page 1 (sin `JOIN FETCH images`) + initializeImages 2da query (`LEFT JOIN FETCH r.images WHERE r.id IN :ids`).

**Review entity 1+1 / single-owner / `@ListIndexBase(1)`** (`Review.java:53-64`): comentario explica diseño write-once para evitar el churn de `@OrderColumn` que llevó a `product_images` a native SQL.

**Schema parity** (`schema.sql:195-215` ↔ Postgres post-V23/V38/V45): match.

**Populator review_images** (`populator.sql:209-219`): review 1 con 2 fotos, review 5 con reply — cubre los casos del DAO test.

---

**Conclusión.** La slice REVIEWS está **muy limpia** desde la migración a JPA + V45 + plan_detail-rating-single-source. Los findings residuales son medio-bajos: 1 race en `replyToReview` (M-RV-01, único accionable urgente), 1 transformación menor mal ubicada en controller (B-RV-01), y dos defensivos cosméticos. TP1 está completamente desactivado, M-05 cerrado, sin reincidencias.
