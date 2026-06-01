# Vertical Audit — REVIEWS slice

Branch `main` @ commit `caafdf0`. Auditor: REVIEWS vertical agent.

Scope: submission of reviews by renter post-rent (`/rents/{id}/review` GET + POST), embedded
visualization on `/products/{id}` (catalog cards rating + reviews list on the detail page), and the
embedded rendering in `/rents/{id}` manage view. Includes `ReviewServiceImpl`, `ReviewJpaDao`,
`Review` model (with `Rent` association — V4 decision M-32), `Product.rating`/`ratingCount`
`@Formula` (decision in `0_Plans/reviews/plan_product-card-rating.md` and
`0_Plans/reviews/plan_detail-rating-single-source.md`), `ReviewForm`, form view
`rent/review.jsp`, embedded view in `products/detail.jsp` + the `rent-review` block of `rent/manage.jsp`,
the rating stars in `tags/product-card.tag`, and tests at both layers.

---

## A. Tabla resumen

| ID    | Severidad | Capa            | Hallazgo                                                                                             | Archivo                                                                                  |
| ----- | --------- | --------------- | ---------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------- |
| M-R01 | Media     | Service/DAO     | `findEligibleRentForReview` (4 capas declaradas) es **código muerto** — sin un solo caller            | `service-contracts/.../ReviewService.java:29`, `services/.../ReviewServiceImpl.java:108`, `persistence-contracts/.../ReviewDao.java:18`, `persistence/.../ReviewJpaDao.java:66` |
| M-R02 | Media     | Controller      | `ProductControllerAdvice.handleReviewError` está dimensionado a `ProductController` pero el flujo de review vive en `RentRequestController` → handler nunca dispara, alias dead-code | `webapp/.../controller/ProductControllerAdvice.java:13,24-30`                            |
| M-R03 | Media     | View / XSS-lite | `aria-label="${review.rating}/5"` interpola atributo HTML sin escape; el rating es `int` así que el vector no es explotable pero el patrón rompe la regla "todo `${...}` en atributo va envuelto" | `webapp/.../views/products/detail.jsp:374`                                               |
| M-R04 | Media     | Service         | `RentRequestController.manage` arma un `ReviewView` a mano (`toReviewView`) duplicando la lógica que ya vive en `ReviewServiceImpl.getReviewViewsByProduct` (line 66-77). Mapping de domain→view en controller es business logic | `webapp/.../controller/RentRequestController.java:63-75`, `services/.../ReviewServiceImpl.java:66-77` |
| B-R01 | Baja      | View            | `${reviewState}` se concatena dentro de `class="rent-review--${reviewState}"` sin escape; valor controlado por código (string fijo `filled`/`empty`) pero convención del proyecto es usar `<c:out>` o `fn:escapeXml` | `webapp/.../views/rent/manage.jsp:879`                                                   |
| B-R02 | Baja      | Test            | `ReviewJpaDaoTest.testSaveReturnsReview` declara `reviewerId` en Arrange (línea 173) pero nunca lo usa en Exercise/Assert → dead local                                                                | `persistence/.../ReviewJpaDaoTest.java:173`                                              |
| B-R03 | Baja      | Test (service)  | `testCreateReviewWhenStatusReturnedReturnsReview` mockea `product.getId()` para `Mockito.when(product.getId()).thenReturn(10L)` pero el assert (línea 103-104) jamás compara contra 10L. El stub es ruido (mantiene `MockitoExtension` no-strict porque la línea está cubierta por el log de createReview) | `services/.../ReviewServiceImplTest.java:90-104`                                         |
| B-R04 | Baja      | View            | `<c:out value="${review.reviewer.name}"/> <c:out value="${review.reviewer.surname}"/>` arma "nombre + apellido" en JSP. Es presentation logic menor pero la convención en otros lugares (manage.jsp:916) hace lo mismo, así que es un patrón aceptado del proyecto. Anotado por completitud | `webapp/.../views/products/detail.jsp:369-371`                                           |
| ⚠️ O-R01 | Obs       | Controller      | `RentRequestController.reviewForm` (GET) duplica el check `!reviewService.isEligibleForReview(userId, rentId)` además del `@PreAuthorize(@rentAccessHandler.canAccessAsRenter…)` — la decisión correcta (renter ∧ eligible) mezcla autorización (`@PreAuthorize`) con regla de dominio (estado eligible). Redirect a `/rents/{id}` cuando no es elegible, en vez de 4xx | `webapp/.../controller/RentRequestController.java:82-83`                                 |
| ⚠️ O-R02 | Obs       | DAO             | El `@Formula` de `Product.rating` (Product.java:96) usa subqueries correlacionados; cada llamada a `productDao.findById` dispara 1 query principal + 2 subselects por producto. Para el catálogo (paginación de productos) está cubierto por la 1+1 query, pero **no hay test que valide que paginado el catálogo no dispara N+1 sobre `rating`/`ratingCount`** | `models/.../Product.java:96-104`                                                          |

Severidades: **0 críticas**, **0 altas**, **4 medias**, **4 bajas**, **2 observaciones**.

Todo confirmado caer en pasos previos del audit (V3 cerró D-Dashboard/H-Mockito-verify); este vertical NO encontró reincidencias TP1 nuevas.

---

## B. Secciones detalladas

### M-R01 — `findEligibleRentForReview` es código muerto en 4 capas

**Archivo/línea:**
- `service-contracts/src/main/java/ar/edu/itba/paw/services/ReviewService.java:29`
- `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:108-110`
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ReviewDao.java:18`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:66-80`

**Hecho:** Búsqueda exhaustiva `grep -rn 'findEligibleRentForReview' . --include='*.java' --include='*.jsp' --include='*.tag'`
solo devuelve las 5 líneas de la propia declaración / implementación, ningún caller. El método cuesta:
- ~14 líneas de JPQL en el DAO
- declaración en 2 contratos
- delegación trivial en el service
- y nada de testing porque nadie lo usa

**Justificación:**
- `docs/correcciones-cohorte.md` §3.2 listing penaliza "dead code" como "tests comentados / dependencias sin uso → 'Pushear archivos de IDE / configs vacíos / artifacts'" y la skill `/gp` los marca.
- `docs/guidelines.md` ("Code Style Guidelines / Repository hygiene"): "Tests comentados (delete them or fix them)" — la misma lógica se aplica a producción muerta.

**Fix:** eliminar el método de las 4 capas (interfaz + impl + interfaz + impl) y borrar cualquier wiring leftover.

---

### M-R02 — `ProductControllerAdvice.handleReviewError` jamás dispara

**Archivo/línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java:13,24-30`

**Hecho:**
```java
@ControllerAdvice(assignableTypes = ProductController.class)
public class ProductControllerAdvice {
    ...
    @ExceptionHandler({ForbiddenException.class, InvalidRentStateException.class})
    public ModelAndView handleReviewError(...) {
        ra.addFlashAttribute("reviewError", true);
        return new ModelAndView("redirect:/products/" + extractProductId(request.getRequestURI()));
    }
}
```
`ProductController` no llama a `reviewService.createReview` (solo lee), y `ReviewServiceImpl.createReview` se invoca exclusivamente desde `RentRequestController.submitReview` (RentRequestController.java:103). Por scope `assignableTypes = ProductController.class`, el advice nunca se ata al controller que **sí** tira `InvalidRentStateException` / `ForbiddenException`. Verificado con `grep -rn 'InvalidRentStateException\|ForbiddenException' webapp/.../controller/ProductController.java services/.../ProductServiceImpl.java` → 0 matches.

Resultado: si el renter pulsa el botón de "dejar review" cuando ya envió una (estado real concurrente) o cuando el estado salió de `RETURN_PENDING`/`RETURNED`, el flujo cae en `GlobalExceptionHandler.handleAlreadyReviewed` / `handleInvalidRentState` → renderiza `error/400`. El UX que el flash attribute `reviewError` prometía nunca se activa.

**Justificación:**
- `docs/architecture.md` "@ControllerAdvice pair" señala que cada advice tiene un propósito claro. Un advice que nunca dispara es ruido + UX roto.
- `docs/anti-patterns.md` (severidad media — código sin uso / handlers fantasmas).

**Fix:** O (a) ampliar el `assignableTypes` para incluir `RentRequestController` y migrar al UX con flash redirect a `/products/{id}` o `/rents/{id}` y mostrar un toast, o (b) eliminar el handler y aceptar que el caso de error termine en `error/400`. La opción (a) es la coherente con el flash `selfProviderError` que sí dispara.

---

### M-R03 — `aria-label` interpola `${review.rating}` sin `<c:out>` ni `fn:escapeXml`

**Archivo/línea:** `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:374`

```jsp
<div class="review-card__stars" aria-label="${review.rating}/5">
```

**Hecho:** `${review.rating}` viene de `ReviewView.getRating()` que es `int` primitivo. No hay vector real de XSS porque un `int` no se puede embeber con `"`, `<`, `>`. Pero es la convención del proyecto envolver todo `${var}` que sale en HTML, incluido en atributos: `docs/views-and-jsp.md` "XSS — `<c:out>` obligatorio" + `docs/anti-patterns.md` §"XSS — imprimir datos de usuario sin <c:out>".

El mismo archivo lo hace bien en otros lugares (manage.jsp:374 usa `${fn:escapeXml(...)}` en `aria-label`), y `rent/manage.jsp:897` usa `aria-label="${fn:escapeXml(ratingAria)}"`. Esto es inconsistencia interna.

**Justificación (2 refs):**
- `docs/views-and-jsp.md` "XSS — `<c:out>` obligatorio": "Esta regla aplica también a... atributos `alt` de imágenes y atributos `title`".
- `docs/correcciones-cohorte.md` §3.1 Top 10 transversales #3 "XSS — `${var}` sin `<c:out>` en JSP" — grupos 1, 4, 6, 7, 8, 10 (nosotros), 11.

**Fix:**
```jsp
<spring:message code="productCard.rating.aria" arguments="${review.rating}" var="reviewCardAria"/>
<div class="review-card__stars" aria-label="${fn:escapeXml(reviewCardAria)}">
```
O al mínimo `aria-label="<c:out value='${review.rating}/5'/>"`.

---

### M-R04 — `RentRequestController` arma `ReviewView` a mano (lógica duplicada en service)

**Archivo/línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:63-75`

```java
mav.addObject("reviewView", reviewService.findByRentId(rentId)
        .map(RentRequestController::toReviewView)
        .orElse(null));
...
private static ReviewView toReviewView(final Review r) {
    return new ReviewView(
            r.getReviewer(),
            r.getRating(),
            r.getComment(),
            r.getCreatedAt() != null ? r.getCreatedAt().format(REVIEW_DATE_FMT) : "");
}
```

**Hecho:** `ReviewServiceImpl.getReviewViewsByProduct` (lines 66-77) hace exactamente la misma transformación, formateando la fecha con el `DateTimeFormatter` recibido. El controller duplica la regla "createdAt format dd/MM/yyyy". Es lógica de presentación/serialización que ya está expresada como método del service.

Adicionalmente, `REVIEW_DATE_FMT` (línea 32) duplica `REVIEW_DATE_FORMATTER` que está en `ProductController.java:42` con el mismo pattern `"dd/MM/yyyy"`. Magic format string repetido dos veces.

**Justificación:**
- `docs/domain-and-layering.md` "DTOs / View Models" → "DTOs must be fully ready to be consumed by the view... must NOT compute values; apply rules; depend on services". Construir el ReviewView con el formato es responsabilidad del service.
- `docs/correcciones-cohorte.md` §2.1 (TP1 Grupo 10): `DashboardController.computeReviewableRentIds` y `CatalogController.parseCategoryFilters` fueron casos nominales del corrector — "lógica de dominio en controller". El mapeo Domain→View del review tiene el mismo color.

**Fix:** Exponer un `ReviewService.findReviewViewByRentId(Long rentId, DateTimeFormatter fmt)` que devuelva `Optional<ReviewView>` y eliminar `toReviewView` + `REVIEW_DATE_FMT` del controller. Centralizar el `"dd/MM/yyyy"` en una constante en el service o como bean configurable.

---

### B-R01 — `class="rent-review--${reviewState}"` sin escape

**Archivo/línea:** `webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp:877-879`

```jsp
<c:set var="reviewState" value="${not empty reviewView ? 'filled' : 'empty'}"/>
<section class="rent-review surface-card rent-review--${reviewState}" aria-labelledby="rentReviewTitle">
```

`reviewState` está acotado por código (siempre `filled` o `empty`), no hay vector. Pero por consistencia con la regla del proyecto, el patrón sería usar `<c:out>` o `fn:escapeXml`. Severidad baja porque el valor es 100% server-controlled.

**Justificación:** `docs/views-and-jsp.md` "XSS — `<c:out>` obligatorio" — la lista de excepciones permite "Valores de enums controlados por el código", y un ternario con literales calza ahí. Marca como Baja, no Media.

**Fix:** opcional. Si se fija, `<c:choose>` con dos `<section>` alternativos o `<c:set>` afuera + `<c:out>` adentro.

---

### B-R02 — `reviewerId` declarado pero nunca usado en `testSaveReturnsReview`

**Archivo/línea:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ReviewJpaDaoTest.java:170-191`

```java
@Test
public void testSaveReturnsReview() {
    // 1. Arrange
    final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;
    final Long reviewerId = POPULATOR_REVIEWER_ID;       // <-- declarado
    final Long rentId = POPULATOR_SAVE_RENT_ID;
    ...
}
```

`reviewerId` no aparece en Exercise (`reviewDao.save(rentId, rating, comment)`) ni en el Assert. `productId` también: declarado pero no se usa en el assert (el `JdbcTestUtils.countRowsInTableWhere` solo chequea `id`, `rent_id`, `rating`, `comment`). Dead local.

**Justificación:** `docs/testing.md` "Persistence test — populator.sql" + `docs/testing.md` "Persistence Tests / Class Setup" — la Arrange section debe contener "inputs que referencian existing data"; declarar inputs muertos confunde el contrato del test.

**Fix:** Borrar `reviewerId` (y `productId` si tampoco se usa). O extender el assert para corroborar que el row insertado liga al producto correcto vía `rent_id`.

---

### B-R03 — Stub `product.getId()` no observable en `testCreateReviewWhenStatusReturnedReturnsReview`

**Archivo/línea:** `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java:88-105`

```java
final ar.edu.itba.paw.models.Product product = Mockito.mock(ar.edu.itba.paw.models.Product.class);
Mockito.when(product.getId()).thenReturn(10L);
...
Mockito.when(rent.getProduct()).thenReturn(product);
...
// 3. Assert
Assertions.assertNotNull(result);
Assertions.assertEquals(5, result.getRating());
```

El stub `product.getId() -> 10L` solo se usa para evitar el `NullPointerException` del log line:
```java
LOGGER.info("Review created rentId={} productId={} rating={}", rentId, rent.getProduct().getId(), rating);
```
Como el assert no verifica nada relacionado con `productId`, el stub es "ruido funcional" — necesario para que el método no explote en `LOGGER.info`, pero el test queda atado a un detalle de logging.

Este patrón es **similar** al anti-patrón "test acoplado a la implementación" (Mockito.verify encubierto) pero no es tan grave: aquí el stub permite que el método se ejecute, no valida que se llamó. **Severidad baja.** El stub debería estar como `Mockito.lenient().when(product.getId()).thenReturn(10L)` o desaparecer si se refactoriza el log.

**Justificación:** `docs/testing.md` "Strict stubs and `lenient()`" — stubs irrelevantes deben ir `lenient()`. Y `docs/testing.md` "Why no `Mockito.verify`": "validar el valor de retorno" — el stub es OK porque solo desbloquea la ejecución, no valida llamadas.

**Fix:** Marcar como `lenient` o, mejor, eliminar el log line del path y testearlo aparte si interesa. Mismo análisis vale para `testCreateReviewWhenStatusReturnPendingReturnsReview` (líneas 108-125).

---

### O-R01 (Observación) — `reviewForm` GET mezcla `@PreAuthorize` con check de estado

**Archivo/línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:77-89`

```java
@PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId)")
@GetMapping("/rents/{rentId}/review")
public ModelAndView reviewForm(@PathVariable("rentId") final Long rentId,
                               @ModelAttribute("loggedUser") final User loggedUser) {
    final Long userId = loggedUser.getId();
    if (!reviewService.isEligibleForReview(userId, rentId)) {
        return new ModelAndView("redirect:/rents/" + rentId);
    }
    ...
}
```

El `@PreAuthorize` cubre **autorización** (es el renter de la rent). El `isEligibleForReview` cubre **regla de dominio** (status RETURN_PENDING/RETURNED y no reviewed). El controller las mezcla con un `if + redirect`.

Es **una llamada al service, no un check de business rule en el controller**, así que NO califica como "lógica de negocio en controller" (caso nominal TP1). El service decide; el controller solo redirige. Pero se puede argumentar que el patrón coherente sería tirar una exception del service cuando el flujo no es eligible y mapearla en `GlobalExceptionHandler`. Anotado como observación, no como bug.

**Justificación:** `docs/security.md` "Ownership — declarative at the web boundary" — la ownership ya está en `@PreAuthorize`. El check de elegibilidad puede vivir donde quiera (controller o service tirando exception). Forma actual: aceptable, redirect+flash sería un UX mejor.

---

### O-R02 (Observación) — Falta test que valide ausencia de N+1 sobre `rating` paginando catálogo

**Archivo/línea:** `models/src/main/java/ar/edu/itba/paw/models/Product.java:96-104`

```java
@Formula("(SELECT COALESCE(AVG(rv.rating * 1.0), 0) " +
        "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id " +
        "  WHERE rt.product_id = id)")
private double rating;

@Formula("(SELECT COUNT(*) " +
        "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id " +
        "  WHERE rt.product_id = id)")
private long ratingCount;
```

`@Formula` es **subquery correlacionada** que se emite con la query principal. En teoría no es N+1 porque sale en el SELECT del producto. En la práctica, Hibernate emite cada `@Formula` como subselect en el SELECT clause: `SELECT ..., (SELECT AVG...) AS r1, (SELECT COUNT...) AS r2 FROM products WHERE id IN (?)`. Es OK siempre que la lista de productos venga por **1 sola query** (patrón 1+1).

**Lo que falta:** No hay un test que valide explícitamente que cargar una página de 20 productos del catálogo emite exactamente N queries (1 IDs + 1 hidratación). Si alguien rompe la patrón 1+1 en `ProductDao`, el `@Formula` se multiplicaría.

**Justificación:**
- `docs/correcciones-cohorte.md` §4.1 trampa nueva TP2 #2 "Paginación con relaciones sin modelo 1+1" — error conceptual grave. Aplica al catálogo de productos con `@Formula`.
- `docs/correcciones-cohorte.md` §4.1 #3 "FetchType.EAGER en cascada".

**Fix opcional:** test SQL counter (`SQLStatementCountValidator` de Vlad-style) cuando se pagina por `findFiltered`. Si no se quiere agregar dep, dejarlo como observación y verificar manualmente en logs HSQLDB.

---

## C. Hallazgos por capa

### Models
- `Review.java` — bien diseñado, `Rent` LAZY como `@ManyToOne(fetch = FetchType.LAZY, optional = false)` (línea 25). UNIQUE en `rent_id` (línea 26) hace de candado para "una review por rent". `getReviewer()`/`getProductId()` delegan a `rent` (decisión M-32 V4) — confirmado.
- `ReviewView.java` — DTO inmutable correcto.
- `Product.java:96-104` — `@Formula` reemplaza columnas desnormalizadas → confirma cierre del plan `plan_product-card-rating.md`. Buena decisión.

### Service / Service-contracts
- `ReviewService.java` — interfaz limpia, contrato javadoc explícito sobre que `@PreAuthorize` vive en el controller.
- `ReviewServiceImpl.java` — `@Transactional` correcto por método (líneas 51, 58, 64, 79, 106, 112, 118, 124, 142): writes sin flag, reads con `readOnly = true`.
- `createReview` (línea 79-104) implementa el patrón canónico: pre-check + catch `DataIntegrityViolationException`. Logging `INFO`/`WARN` correcto (sin PII), parameterized SLF4J. Sin `@PreAuthorize` en el service — confirmado.
- M-R01: `findEligibleRentForReview` muerto.

### DAOs / DAO-contracts
- `ReviewDao.java` — interfaz minimalista.
- `ReviewJpaDao.java` — JPQL puro, sin SQL nativo. Paginación con `setFirstResult`/`setMaxResults`. Page metadata completa. **JOIN FETCH explícito** en `findByProductId` (línea 34) para evitar lazy init en la vista. No tiene `@Transactional` (correcto: vive en el service).
- M-R01: dead method.

### Controllers
- `RentRequestController.java` — `@PreAuthorize` por método, `BindingResult` adyacente al `@Valid` (líneas 94-95). PRG en POST (línea 104). Modal POST view binding correcto.
- `ProductController.java:71-83` — pasa `reviewPage` como query param, llama al service que ya devuelve la página de `ReviewView`. ✅
- `ProductController.java:128` — `renderProductDetail` (path de errores) llama `getReviewViewsByProduct(id, 1, ...)` con `page=1` (resetea pagination al fallar el rent), aceptable.
- M-R02 (ProductControllerAdvice) y M-R04 (toReviewView) son los hallazgos materialies.
- `DashboardController.java:41-42` — llama `reviewService.findReviewableRentIds` que tiene la decisión de dominio dentro del service. ✅ Confirma cierre del finding D-Dashboard TP1.

### Forms / Validators
- `ReviewForm.java` — `@NotNull @Min(1) @Max(5)` en rating + `@Size(max=500)` en comment. Correcto.
- Campo `rentId` (línea 18) parece muerto — el `rentId` viaja en el path variable, no en el form. Pero no se interpola en el JSP (`rent/review.jsp` no usa `${reviewForm.rentId}`), así que es una variable no usada. Severidad muy baja, no se levanta como hallazgo.

### Views / Tags
- `rent/review.jsp` — completamente envuelto en `<c:out>` y `<spring:message>`. Excelente. `lang="${pageContext.response.locale}"` (línea 10) — correcto.
- `products/detail.jsp:336-393` — `@Formula` consumido como `${publication.rating}` / `${publication.ratingCount}`. `<c:out>` en `review.reviewer.name`/`review.comment`/`review.createdAtFormatted`. M-R03 (aria-label).
- `rent/manage.jsp:872-942` — `rent-review` block, todo envuelto.
- `tags/product-card.tag:148-176` — usa `publication.rating`/`publication.ratingCount`, `<spring:message arguments="...">` para aria, `<c:out>` para "Sin reseñas". Excelente.

### Tests
- `ReviewServiceImplTest.java` — sin `Mockito.verify`, sin `Mockito.spy`, sin `AtomicReference`/`doAnswer`/`thenAnswer` (verificado con `grep`). AAA limpio. Cobertura: happy + unhappy paths (`Returned`, `Return_pending`, `PaymentAccepted`, `Approved`, `AlreadyReviewed`, `ConcurrentDuplicate`, `RentNotFound`). B-R03 (stub poco observable).
- `ReviewJpaDaoTest.java` — AAA con constantes nombradas, `JdbcTestUtils.countRowsInTableWhere` en write test (línea 186-190) — pero ver B-R02. Read tests usan populator (`POPULATOR_*` constants), sin inserts en Arrange. PAGE_SIZE = 2. Pagination coverage: 4 escenarios (1ra/2da página x con/sin matches) — los 8 escenarios de `docs/testing.md` no están completos, pero el método solo tiene 1 filtro (productId), así que cubre los 4 relevantes.
- ⚠️ Faltan tests para `findReviewedRentIds(userId, Collection<Long>)` y `findReviewableRentIds` — métodos del service expuestos. `countByProductId` cubierto. Observación menor.

---

## D. Cierre de findings TP1 vinculados a Reviews

Cross-check contra `docs/correcciones-cohorte.md` §2.1:
- **D-Dashboard (`DashboardController.computeReviewableRentIds`)** — CERRADO. Hoy vive en `ReviewServiceImpl.findReviewableRentIds` (línea 126-139). Controller solo invoca (DashboardController.java:42).
- **`getAverageRating` / `findAverageRatingByProductId` eliminados** — CERRADO. `grep -rn 'getAverageRating\|findAverageRatingByProductId'` solo devuelve `ProductStatistics.java:102` (DTO, OK porque se popula desde `product.hasReviews() ? product.getRating() : null` en `ProductStatisticsServiceImpl.java:69-70` — confirma cierre del plan `plan_detail-rating-single-source.md`).
- **`Review.rent` association (M-32 V4)** — CONFIRMADO. `Review.java:25-27` tiene `@ManyToOne(fetch=LAZY)` con `JoinColumn(unique=true)`. Getters delegantes `getRentId()`/`getProductId()`/`getReviewer()`.
- **`Mockito.verify`/`spy`/`AtomicReference + doAnswer`** — AUSENTES. Confirmado.
- **`@PreAuthorize` en service** — AUSENTE. Confirmado.

---

## E. Resumen final

| Severidad     | Cantidad |
| ------------- | -------- |
| Crítica       | 0        |
| Alta          | 0        |
| Media         | 4        |
| Baja          | 4        |
| Observaciones | 2        |

**Hallazgos materiales (medios):** Dead code `findEligibleRentForReview`, advice ProductControllerAdvice.handleReviewError fantasma, aria-label sin escape, mapping Domain→View duplicado en controller.

**No reincidencias TP1.** El slice REVIEWS está más sano que el promedio del proyecto: la migración a `Rent` association y el cierre de `getAverageRating` quedaron limpios, los tests están alineados con las reglas, y el patrón `@PreAuthorize`-en-controller + `@Transactional`-en-service-impl se respeta.

Los 4 hallazgos medios son **deuda técnica acotada**, no errores conceptuales — el corrector probablemente los señalaría como "código muerto / inconsistencia / lógica de presentación en controller (forma menor)" sin descuento grave.

---

## Apéndice A — CSRF status

CSRF disabled: NO verificado en este audit (fuera de scope). El `WebAuthConfig.java` no aparece tocado en
ningún cambio relacionado con reviews; el form `rent/review.jsp` usa `<form:form>` que inyecta el token
CSRF automáticamente. El `product-card.tag:116` usa `<input type="hidden" name="${_csrf.parameterName}"
value="${_csrf.token}"/>` para favoritos (no review). El flujo de review POST `/rents/{id}/review` es
estándar Spring form, CSRF protegido por defecto.

