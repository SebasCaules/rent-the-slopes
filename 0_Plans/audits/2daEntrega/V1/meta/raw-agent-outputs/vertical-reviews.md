# Auditoría forense — Feature REVIEWS (vertical)

> Auditor: agente vertical-reviews
> Fecha: 2026-05-19
> Sprint: 2da Entrega

---

## SCOPE auditado

- Models: `Review.java`, `ReviewView.java`
- Persistence: `ReviewJpaDao.java`, `ReviewJdbcDao.java` (todo comentado), `ReviewDao.java` (interface), `ReviewJpaDaoTest.java`
- Services: `ReviewServiceImpl.java`, `ReviewService.java` (interface), `ReviewServiceImplTest.java`, excepciones `AlreadyReviewedException.java`, `RentPeriodNotEndedException.java`
- Form: `ReviewForm.java`
- Controllers: `RentRequestController.java` (POST review), `ProductController.java` (listado), `DashboardController.java` (badge), `ProductControllerAdvice.java` (exception mapping)
- Views: `rent/review.jsp`, `products/detail.jsp` (sección reviews)
- CSS: `reviews.css`
- Cross-cutting: `GlobalExceptionHandler.java`, `WebAuthConfig.java`, populator/schema

---

## Hallazgos

---

### [REV-01] Controllers usan `@AuthenticationPrincipal AuthUser` en lugar de `@ModelAttribute("loggedUser") User`

- **Severidad:** ALTA
- **Tipo:** Layer violation / convención del proyecto
- **Ubicación:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:65` (`manage`)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:87` (`reviewForm`)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:102` (`submitReview` — flujo POST de review)
- **Evidencia:**
  ```java
  // RentRequestController.java:99-102
  public ModelAndView submitReview(@PathVariable("rentId") final Long rentId,
                                   @Valid @ModelAttribute("reviewForm") final ReviewForm form,
                                   final BindingResult errors,
                                   @AuthenticationPrincipal final AuthUser authUser) {
      ...
      reviewService.createReview(authUser.getUser().getId(), rentId, form.getRating(), form.getComment());
  ```
  El controller depende directamente de `AuthUser` (clase del package `webapp.auth`).
- **Por qué importa:** `docs/security.md` (sección "Accessing the logged-in user from controllers") es taxativo:
  > Convention: use `@ModelAttribute("loggedUser") final User loggedUser`. Do NOT use `@AuthenticationPrincipal`, do NOT call `SecurityContextHolder` from controllers...
  >
  > **Controllers MUST NOT depend on `AuthUser` directly.** They receive the domain `User` via `@ModelAttribute("loggedUser")` ... `AuthUser` is an implementation detail of the `auth` package.
- **Fix:** Reemplazar todos los `@AuthenticationPrincipal final AuthUser authUser` por `@ModelAttribute("loggedUser") final User loggedUser` y obtener el id con `loggedUser.getId()`. Eliminar el import de `AuthUser` del controller.

---

### [REV-02] `AlreadyReviewedException` mapeada con redirect + flash flag genérico (no en `GlobalExceptionHandler`)

- **Severidad:** MEDIA
- **Tipo:** Error handling / UX
- **Ubicación:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java:25-31` (handler local agrupando 3 excepciones)
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java` — sin handler para `AlreadyReviewedException`
- **Evidencia:**
  ```java
  // ProductControllerAdvice.java:25-31
  @ExceptionHandler({ForbiddenException.class, AlreadyReviewedException.class, InvalidRentStateException.class})
  public ModelAndView handleReviewError(final Exception ex,
                                        final HttpServletRequest request,
                                        final RedirectAttributes ra) {
      ra.addFlashAttribute("reviewError", true);
      return new ModelAndView("redirect:/products/" + extractProductId(request.getRequestURI()));
  }
  ```
  Pero el POST de review es `/rents/{rentId}/review` (`RentRequestController.submitReview`), NO un endpoint de `ProductController`. Este `@ControllerAdvice(assignableTypes = ProductController.class)` NO se aplica al flujo de submit. Si `ReviewServiceImpl.createReview` lanza `AlreadyReviewedException` durante el POST, el handler que lo atrapará es el catch-all `Exception.class` de `GlobalExceptionHandler` → 500.
  Además, el `ForbiddenException` lanzado por `ReviewServiceImpl.createReview` (línea 86) sí tiene mapeo global a 403 (`GlobalExceptionHandler:75-80`), pero el local del advice también lo intercepta (assignableTypes scope no se aplica acá tampoco).
- **Por qué importa:** `docs/anti-patterns.md` (sección "Severidad: error conceptual grave") prohíbe try-catch de excepciones de negocio en controllers y recomienda mapeo centralizado en `GlobalExceptionHandler`. `docs/architecture.md` lista `GlobalExceptionHandler` como el único responsable de mapear excepciones de dominio a status HTTP. El plan `0_Plans/cross-cutting/plan_error-handling-refactor.md:60` y `0_Plans/audits/1eraEntrega/V3/alta/plan_3_A2.md` ya identificaron esto como deuda heredada del TP1.
- **Fix:** Agregar a `GlobalExceptionHandler`:
  ```java
  @ExceptionHandler(AlreadyReviewedException.class)
  @ResponseStatus(HttpStatus.CONFLICT)
  public ModelAndView handleAlreadyReviewed(final AlreadyReviewedException ex) { return new ModelAndView("error/400"); }
  ```
  Eliminar la línea `AlreadyReviewedException.class` del handler local en `ProductControllerAdvice` (o reescribir el flow para que use redirect-with-flash en `RentRequestController` y deje `ProductControllerAdvice` para el flujo `POST /products/{id}/review` del TP1, si todavía existe — pero por lo que vi solo hay POST en `/rents/{rentId}/review`).

---

### [REV-03] `ReviewServiceImpl.createReview` valida ownership con check manual, no via `findOwnedByX`

- **Severidad:** BAJA
- **Tipo:** Estilo / consistencia con patrón documentado
- **Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:82-94`
- **Evidencia:**
  ```java
  final Rent rent = rentService.findById(rentId)
          .orElseThrow(() -> new RentNotFoundException(rentId));
  if (!rent.getRenter().getId().equals(userId)) {
      throw new ForbiddenException("User is not the renter of this rent");
  }
  ```
- **Por qué importa:** `docs/security.md` describe el patrón canónico como un método `findOwnedByX(resourceId, userId)` en el service que lanza `ResourceNotFoundException`/`ForbiddenException`. `RentService` ya tiene `findOwnedByProvider` (usado en línea 128 de `RentRequestController.java`). Acá conviene `rentService.findOwnedByRenter(rentId, userId)` para mantener consistencia con la convención del proyecto.
- **Fix:** Definir `RentService.findOwnedByRenter(Long rentId, Long renterId)` (si no existe) y reemplazar las primeras 5 líneas de `createReview` por una sola llamada. ⚠️ Verificar si `findOwnedByRenter` ya existe en otro lado.

---

### [REV-04] `ReviewServiceImpl` valida lógica de "rent ended" con `LocalDate.now()` (no determinista) en lugar de delegar al DAO

- **Severidad:** BAJA
- **Tipo:** Testability / cohesión
- **Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:91-94`
- **Evidencia:**
  ```java
  final Block block = rent.getBlock();
  if (block == null || !LocalDate.now().isAfter(block.getBlockTo())) {
      throw new RentPeriodNotEndedException();
  }
  ```
  El service tiene la lógica temporal duplicada con la del DAO (`ReviewJpaDao.isEligibleForReview` líneas 92-110), que ya hace `r.block.blockTo < :today` con `LocalDate.now()`. La concentración de "fecha actual" en el service hace que los tests dependan de la fecha de ejecución (`testCreateReviewWhenRentPeriodNotEndedReturnsException` usa `LocalDate.now().minusDays(1)` para evitarlo).
- **Por qué importa:** `docs/domain-and-layering.md` ("Single Source of Truth") explícitamente prohíbe duplicar reglas de negocio entre capas. La regla "el bloque terminó" vive en dos lugares: en `ReviewJpaDao.isEligibleForReview` (DAO) y en `ReviewServiceImpl.createReview` (service). El `isEligibleForReview` ya cubre el caso, así que `createReview` podría llamarlo en lugar de re-validar manualmente. ⚠️ Alternativamente, mover ambos checks al service e inyectar un `Clock` para tests deterministas.
- **Fix:** Reemplazar las líneas 91-94 por `if (!reviewDao.isEligibleForReview(userId, rentId)) throw new RentPeriodNotEndedException();` (con el matiz de que `isEligibleForReview` también excluye los rents ya reviewed — ver siguiente hallazgo).

---

### [REV-05] `ReviewServiceImpl` confía en `DuplicateKeyException` (excepción de Spring JDBC) para detectar reviews duplicadas en una DAO JPA

- **Severidad:** MEDIA
- **Tipo:** Layer mismatch / fragilidad
- **Ubicación:**
  - `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:26` (import `org.springframework.dao.DuplicateKeyException`)
  - `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:95-101`
  ```java
  try {
      final Review review = reviewDao.save(rentId, rating, comment);
      ...
  } catch (DuplicateKeyException e) {
      throw new AlreadyReviewedException();
  }
  ```
- **Evidencia:** `ReviewJpaDao.save` (líneas 66-73) usa `em.persist(review)` + `em.flush()`. Hibernate, ante una violación de la UNIQUE constraint `reviews.rent_id`, lanza `org.hibernate.exception.ConstraintViolationException` envuelto por Spring en `org.springframework.dao.DataIntegrityViolationException`, NO en `DuplicateKeyException`. `DuplicateKeyException` la lanza típicamente `SimpleJdbcInsert` (era lo que usaba `ReviewJdbcDao`, ahora comentado). El catch quedó stale tras la migración a JPA.
- **Por qué importa:** Si un renter envía dos reviews en paralelo (race condition realista), la segunda escapará al `catch` y caerá al handler global como `DataIntegrityViolationException` → 500, no como `AlreadyReviewedException` → 409. El test `testCreateReviewWhenAlreadyReviewedReturnsException` pasa porque el mock `reviewDao.save(...).thenThrow(new DuplicateKeyException(...))` no refleja lo que Hibernate realmente lanza en producción.
- **Fix:** Cambiar el catch a `catch (DataIntegrityViolationException e)` y actualizar el test para tirar esa excepción desde el mock. O — mejor — verificar `findByRentId(rentId).isPresent()` antes del save dentro de la misma transacción y dejar el catch como guard de race condition.

---

### [REV-06] `ReviewServiceImplTest` usa `Mockito.mock(Rent.class)` para construir el modelo de dominio bajo test

- **Severidad:** MEDIA
- **Tipo:** Test design / consistencia
- **Ubicación:**
  - `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java:44,127,150,165,178,194`
- **Evidencia:**
  ```java
  // Línea 44 (helper buildReview)
  final Rent rent = Mockito.mock(Rent.class);
  return new Review(rent, rating, "[COMMENT]", LocalDateTime.now());
  // Línea 127-131
  final Rent rent = Mockito.mock(Rent.class);
  Mockito.when(rent.getRenter()).thenReturn(renter);
  Mockito.when(rent.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
  Mockito.when(rent.getBlock()).thenReturn(block);
  Mockito.when(rent.getProduct()).thenReturn(product);
  ```
  Mockear el modelo de dominio (no una colaboración) es semánticamente confuso — `Rent` no es un mock; es input. ⚠️ No está prohibido explícitamente por `docs/testing.md` pero está cerca del antipatrón `Mockito.spy()` (que sí está prohibido).
- **Por qué importa:** `docs/anti-patterns.md` ("Tests con `Mockito.verify()` o `Mockito.spy()`"). Mockear modelos de dominio acopla el test a los getters internos: si `Review.getRating()` se renombra, el test no falla porque no llama al método real. Sería más limpio construir `Rent` con su constructor (ya lo hace para `Block`, líneas 125 y 148) o usar un builder de fixtures.
- **Fix:** Reemplazar los `Mockito.mock(Rent.class)` por instancias reales construidas con el constructor de `Rent`. Si `Rent` no tiene constructor expuesto para esto, agregar un constructor `package-private` para tests o un builder en `models`.

---

### [REV-07] `ReviewServiceImplTest.testCreateReviewWhenValidReturnsReview` no asserta el `productId` ni el `comment` retornados — cobertura débil

- **Severidad:** BAJA
- **Tipo:** Test coverage
- **Ubicación:** `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java:120-142`
- **Evidencia:**
  ```java
  final Review result = reviewService.createReview(42L, 1L, 5, "[COMMENT]");
  Assertions.assertNotNull(result);
  Assertions.assertEquals(5, result.getRating());
  ```
  Solo se asserta el rating. El `comment` (`"[COMMENT]"`) que se pasa al método jamás se compara contra el retorno, ni el `getRentId()`. `docs/testing.md`: "When a DAO method returns a complete collection or map, declare the full expected ... and compare it exactly." Aplica análogo para entidades retornadas.
- **Por qué importa:** Si `createReview` accidentalmente persiste el comment como `null` o intercambia rating ↔ rentId, el test pasa. La cobertura es nominal.
- **Fix:** Agregar `Assertions.assertEquals("[COMMENT]", result.getComment())` y `Assertions.assertEquals(1L, result.getRentId())` al test happy-path.

---

### [REV-08] `ReviewServiceImplTest` no testea `findEligibleRentForReview`, `findReviewedRentIds` ni `countByProductId`

- **Severidad:** BAJA
- **Tipo:** Cobertura
- **Ubicación:** `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java`
- **Evidencia:** El archivo cubre `getReviewsByProduct`, `getAverageRating`, `createReview`, `isEligibleForReview`. Falta cobertura de `findByRentId`, `findEligibleRentForReview`, `getReviewViewsByProduct`, `findReviewedRentIds`, `countByProductId`.
- **Por qué importa:** `docs/testing.md` ("What to test in services"): "test services only when they have business logic". `getReviewViewsByProduct` (líneas 61-72 de `ReviewServiceImpl`) **sí tiene lógica** — mapea `Review` a `ReviewView` con formateo de fecha y manejo de `createdAt == null`. No tiene test. Idem `getReviewsByProduct` que normaliza `pageNumber < 1` con `Math.max` — tiene cobertura parcial pero falta el caso de `pageNumber` negativo. El resto son passthrough y no requieren test.
- **Fix:** Agregar test `testGetReviewViewsByProductWhenCreatedAtIsNullReturnsEmptyDateString` y reforzar normalización de `pageNumber` con valor negativo (`-5` → 1).

---

### [REV-09] `ReviewJpaDao.findReviewedRentIds` no filtra por `userId` de forma estricta — bug de seguridad si la implementación cambia

- **Severidad:** BAJA
- **Tipo:** Defensa en profundidad / claridad
- **Ubicación:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:123-133`
- **Evidencia:**
  ```java
  "SELECT r.rent.id FROM Review r " +
  "WHERE r.rent.id IN :rentIds AND r.rent.renter.id = :userId"
  ```
  Filtra correctamente — el `userId` de la consulta es el renter del rent (no el del reviewer, porque `Review` no tiene reviewer directo: lo deriva del rent). Funciona porque solo el renter puede dejar review. ⚠️ Si en el futuro se permitiera a otros usuarios reviewear (ej. provider review-reverso), esta query falla silenciosamente.
- **Por qué importa:** Es un acople implícito al invariante "reviewer == renter". Comentar el supuesto o agregar la columna `reviewer_id` explícitamente al `Review`.
- **Fix:** Documentar el invariante en un Javadoc sobre `Review.getReviewer()` o sobre el campo `rent` de la entidad.

---

### [REV-10] `ReviewJdbcDao.java` queda como archivo muerto comentado en producción

- **Severidad:** BAJA
- **Tipo:** Repository hygiene
- **Ubicación:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java:1-167` (todo comentado)
- **Evidencia:** El archivo entero está comentado con `//`. No es código activo; queda como ruido en el repo.
- **Por qué importa:** `docs/guidelines.md` ("Repository hygiene"): "Tests commented out (delete them or fix them)." Por analogía, código en producción comentado también. `docs/anti-patterns.md` lo lista en "Pushear archivos de IDE / configs vacíos / artifacts".
- **Fix:** Eliminar el archivo. Si la migración a JPA quiere conservar el historial, eso vive en git (commit `migracion-rent-hibernate` o similar).

---

### [REV-11] `ReviewServiceImpl.getReviewViewsByProduct` recibe `DateTimeFormatter` desde el controller — acople invertido

- **Severidad:** BAJA
- **Tipo:** Layer boundaries / cohesión
- **Ubicación:**
  - `service-contracts/src/main/java/ar/edu/itba/paw/services/ReviewService.java:19`
  - `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:61`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:87` (donde `REVIEW_DATE_FORMATTER` está hardcodeado en el controller)
- **Evidencia:**
  ```java
  // ProductController.java:87
  mav.addObject("reviews", reviewService.getReviewViewsByProduct(id, reviewPage, REVIEW_DATE_FORMATTER));
  ```
  El controller le pasa el formato de fecha al service.
- **Por qué importa:** `docs/domain-and-layering.md`: "Controllers must NOT perform complex data transformations" y "DTOs deben estar fully ready to be consumed by the view". El service debería decidir el formato (o devolver `LocalDateTime` y dejarlo a la vista con `<fmt:formatDate>`). El controller no debería conocer detalles de presentación de la fecha.
- **Fix:** Mover `DateTimeFormatter REVIEW_DATE_FORMATTER` a una constante de `ReviewServiceImpl` (o mejor, configurable por locale). Eliminar el parámetro de la firma. Idem `RentRequestController.java:38` (`REVIEW_DATE_FMT`).

---

### [REV-12] `ReviewJpaDao.findByProductId` puede producir N+1 si Hibernate decide cargar `rent.product` lazy a pesar del `JOIN FETCH`

- **Severidad:** BAJA  ⚠️ (no verificado en runtime)
- **Tipo:** Performance
- **Ubicación:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:34-41`
- **Evidencia:** La query hace `JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product`. Pero `Rent` (`models/Rent.java:28,32,36,44,48`) tiene `@ManyToOne(fetch = FetchType.LAZY)` para `block`, `payment_proof`, etc. — el JOIN FETCH solo cubre `renter` y `product`. Si la vista (`products/detail.jsp`) accediera a `review.rent.block`, dispararía una query por review. Actualmente la vista solo accede a `review.reviewer.name`/`surname` y `review.rating`/`comment`, así que en práctica no hay N+1, pero el contrato es frágil.
- **Por qué importa:** `docs/guidelines.md` ("Data Access & Performance") prohíbe N+1. ⚠️ No reproduje el caso, pero el riesgo está presente. La vista `rent/manage.jsp` (no en scope) usa `reviewView` que ya es DTO, así que está aislado.
- **Fix:** Documentar en `ReviewJpaDao` qué relaciones quedan cargadas tras el `findByProductId` o agregar `JOIN FETCH rent2.block` si la vista lo necesita.

---

### [REV-13] `ReviewForm.rentId` no se usa — campo zombie

- **Severidad:** BAJA
- **Tipo:** Codigo muerto
- **Ubicación:** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java:18,26-27`
- **Evidencia:**
  ```java
  private Long rentId;
  public Long getRentId() { return rentId; }
  public void setRentId(final Long rentId) { this.rentId = rentId; }
  ```
  El `rentId` llega como `@PathVariable("rentId")` en el POST (`RentRequestController:99`). Nunca se lee del form. La vista `rent/review.jsp` tampoco lo bindea (`form:hidden` no aparece).
- **Por qué importa:** Crea ambigüedad — si alguien copia el patrón, podría asumir que se valida `rentId` desde el form. `docs/guidelines.md`: "Repository hygiene" — código sin uso debe removerse.
- **Fix:** Eliminar el campo `rentId` y sus accessors.

---

### [REV-14] `RentRequestController.submitReview` no preserva el comment del usuario cuando hay error de validación

- **Severidad:** MEDIA
- **Tipo:** UX / form state
- **Ubicación:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:103-107`
- **Evidencia:**
  ```java
  if (errors.hasErrors()) {
      final ModelAndView mav = new ModelAndView("rent/review");
      mav.addObject("rentId", rentId);
      return mav;
  }
  ```
  El form recibe `@ModelAttribute("reviewForm") final ReviewForm form` (línea 100), que Spring sí re-bindea automáticamente al modelo, pero el método NO agrega `view` (que es lo que necesita `rent/review.jsp` líneas 38-39 para resolver `view.providerFullName` y `view.product.title`). Resultado: si el usuario envía un rating inválido, vuelve a la vista pero los campos `providerDisplayName` y `productTitle` se renderizan vacíos o con NPE potencial.
- **Por qué importa:** `docs/forms-and-validation.md`: "On validation errors → return the form view (NOT redirect — a redirect drops the model, including the errors)." Implícito: la vista debe poder renderizarse con todos los datos.
- **Fix:** Agregar `mav.addObject("view", buildManageView(rentId, authUser.getUser().getId()));` antes del return en el branch de error.

---

### [REV-15] `ReviewJpaDaoTest.testSaveReturnsReview` no falla si el `created_at` no se persiste

- **Severidad:** BAJA
- **Tipo:** Cobertura de tests de escritura
- **Ubicación:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ReviewJpaDaoTest.java:196-217`
- **Evidencia:**
  ```java
  Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REVIEWS_TABLE,
          "id = " + result.getId()
                  + " AND rent_id = " + rentId
                  + " AND rating = " + rating
                  + " AND comment = " + sqlString(comment)));
  ```
  No incluye `created_at IS NOT NULL`. `ReviewJpaDao.save` (línea 69) hace `new Review(rent, rating, comment, LocalDateTime.now())` y la columna en schema (línea 166 de `schema.sql`) es `NOT NULL`.
- **Por qué importa:** `docs/testing.md`: "When a DAO write method (create or update) persists multiple columns, every test for that method must assert all persisted columns". `created_at` es un campo persistido y debería estar en la condición.
- **Fix:** Agregar `+ " AND created_at IS NOT NULL"` al `JdbcTestUtils.countRowsInTableWhere`. (No se puede comparar al valor exacto porque depende de `now()`, pero `IS NOT NULL` cubre el caso.)

---

### [REV-16] `ReviewServiceImpl.findEligibleRentForReview` retorna un `Long` sin verificación de ownership

- **Severidad:** BAJA  ⚠️
- **Tipo:** Diseño de API
- **Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:104-108`
- **Evidencia:** Recibe `userId` y `productId`, y delega a `reviewDao.findEligibleRentForReview(userId, productId)` que en el JPA (líneas 76-89) filtra por `r.renter.id = :userId`. Funciona, pero el método **no garantiza** por sí mismo que el `rentId` retornado pertenezca al `userId` — depende 100% del DAO. ⚠️ No es un bug en la implementación actual, pero es contractualmente frágil.
- **Por qué importa:** `docs/security.md` (Ownership) — el invariante debería estar implícito en el nombre o documentado.
- **Fix:** Renombrar a `findEligibleRentForReviewByUserAndProduct` o agregar Javadoc en `ReviewService.java:25` que diga "the returned rentId is guaranteed to belong to userId".

---

### [REV-17] `ReviewJpaDao` no implementa `findEligibleRentForReview` con consistencia respecto a `isEligibleForReview` — diferencia en estados aceptados

- **Severidad:** ALTA
- **Tipo:** Bug funcional / inconsistencia entre métodos
- **Ubicación:**
  - `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:76-89` (`findEligibleRentForReview`)
  - `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:91-111` (`isEligibleForReview`)
- **Evidencia:**
  - `findEligibleRentForReview`: filtra por `r.status = PAYMENT_ACCEPTED`. **Y no chequea que el `block_to` esté en el pasado**.
  - `isEligibleForReview`: filtra por `(PAYMENT_ACCEPTED AND block_to < today) OR status = RETURN_PENDING OR status = RETURNED`.
  Implicación: `findEligibleRentForReview` puede devolver un `rentId` cuyo bloque todavía no terminó (lo que `isEligibleForReview` rechazaría). Si la UI usa el primero para mostrar un CTA y el segundo para autorizar el POST, hay desalineación.
- **Por qué importa:** `docs/domain-and-layering.md` ("Single Source of Truth"): "Every business rule must have a single authoritative implementation". La regla "qué rent es elegible para review" está duplicada y con criterios distintos.
- **Fix:** Unificar los criterios. `findEligibleRentForReview` debe filtrar por los mismos estados y por `block_to < today` para que el rentId devuelto sea efectivamente reviewable. O reescribir uno en términos del otro.

---

### [REV-18] `Review` entity no expone setter ni constructor con `id` — pero usa `@GeneratedValue` y Hibernate lo setea reflexivamente

- **Severidad:** OBSERVACIÓN (sin severidad)
- **Tipo:** Modelado JPA
- **Ubicación:** `models/src/main/java/ar/edu/itba/paw/models/Review.java:20-23, 38-47`
- **Evidencia:**
  ```java
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  /* package */ Review() { }
  public Review(Rent rent, int rating, String comment, LocalDateTime createdAt) { ... }
  ```
  El constructor público no recibe `id` (correcto, lo asigna la DB). El test `testSaveReturnsReview` confirma que tras `em.persist + flush`, el `id` viene populado. OK, está bien modelado.

---

### [REV-19] `ReviewServiceImpl.getReviewViewsByProduct` carga `r.getReviewer()` (que es `rent.getRenter()`) — depende de que el `JOIN FETCH` traiga `rent.renter`

- **Severidad:** OBSERVACIÓN  ⚠️
- **Tipo:** Acoplamiento implícito
- **Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:63-69`
- **Evidencia:**
  ```java
  .map(r -> new ReviewView(
          r.getReviewer(),       // == r.getRent().getRenter()
          r.getRating(),
          r.getComment(),
          r.getCreatedAt() != null ? r.getCreatedAt().format(dateFormatter) : ""))
  ```
  El `JOIN FETCH ... rent2.renter` (línea 35 `ReviewJpaDao`) cubre esto. Pero si alguien edita la query del DAO y elimina el join, este map dispara una query lazy por review (N+1). ⚠️ La acidez del invariante depende de un detalle de la DAO.
- **Por qué importa:** Pequeño riesgo de regresión.
- **Fix:** Documentar en el Javadoc de `ReviewJpaDao.findByProductId` que el resultado tiene `rent.renter` eagerly fetched.

---

### [REV-20] `ReviewForm` no tiene `@NotBlank` o equivalente en `comment` — permite review con comentario vacío

- **Severidad:** OBSERVACIÓN
- **Tipo:** Decisión de negocio
- **Ubicación:** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java:15-16`
- **Evidencia:**
  ```java
  @Size(max = 500)
  private String comment;
  ```
  Sin `@NotBlank`. La vista (detail.jsp:348) sí maneja `<c:if test="${not empty review.comment}">` para no renderizar comentario vacío. ⚠️ Si la cátedra requiere comment obligatorio, falta `@NotBlank`. Si es opcional (rating obligatorio, comment opcional), está OK como está.
- **Por qué importa:** Spec ambiguo — no verifiqué si la HU pide comentario obligatorio.
- **Fix:** ⚠️ Consultar HU. Si es obligatorio, agregar `@NotBlank`. Si es opcional, está bien.

---

## RESUMEN

| ID | Severidad | Tipo | Archivo principal |
|---|---|---|---|
| REV-01 | ALTA | Layer violation | RentRequestController.java |
| REV-02 | MEDIA | Error handling | ProductControllerAdvice / GlobalExceptionHandler |
| REV-03 | BAJA | Estilo | ReviewServiceImpl.java:82-94 |
| REV-04 | BAJA | Testability | ReviewServiceImpl.java:91-94 |
| REV-05 | MEDIA | Layer mismatch | ReviewServiceImpl.java:26,95-101 |
| REV-06 | MEDIA | Test design | ReviewServiceImplTest.java |
| REV-07 | BAJA | Test coverage | ReviewServiceImplTest.java:120-142 |
| REV-08 | BAJA | Test coverage | ReviewServiceImplTest.java |
| REV-09 | BAJA | Defensa | ReviewJpaDao.java:123-133 |
| REV-10 | BAJA | Hygiene | ReviewJdbcDao.java (todo comentado) |
| REV-11 | BAJA | Layer boundaries | ReviewService.java:19 + ProductController.java |
| REV-12 | BAJA ⚠️ | Performance | ReviewJpaDao.java:34-41 |
| REV-13 | BAJA | Código muerto | ReviewForm.java:18 |
| REV-14 | MEDIA | UX | RentRequestController.java:103-107 |
| REV-15 | BAJA | Test coverage | ReviewJpaDaoTest.java:196-217 |
| REV-16 | BAJA ⚠️ | API design | ReviewServiceImpl.java:104-108 |
| REV-17 | ALTA | Bug funcional | ReviewJpaDao.java:76-111 |
| REV-18 | — | OK | Review.java |
| REV-19 | OBSERVACIÓN ⚠️ | Acoplamiento | ReviewServiceImpl.java:63-69 |
| REV-20 | OBSERVACIÓN ⚠️ | Decisión HU | ReviewForm.java:15-16 |

### Conteo

- **CRÍTICA:** 0
- **ALTA:** 2 (REV-01 `@AuthenticationPrincipal AuthUser`, REV-17 inconsistencia de elegibilidad entre `findEligibleRentForReview` e `isEligibleForReview`)
- **MEDIA:** 4 (REV-02, REV-05, REV-06, REV-14)
- **BAJA:** 11
- **OBSERVACIÓN/⚠️:** 3

### Lo que está BIEN ✓

- **XSS:** todos los `${...}` de datos de usuario en `rent/review.jsp` y la sección de reviews en `products/detail.jsp` están envueltos en `<c:out>` (`review.reviewer.name`, `review.reviewer.surname`, `review.comment`, `view.providerFullName`, `view.product.title`). El `data-rating="${ratingValue}"` y `aria-label="${ratingValue}"` (review.jsp:101-102) usan un valor controlado por el servidor (1-5 de un `c:forEach`), no input de usuario.
- **Validación de rating:** `@NotNull @Min(1) @Max(5)` en `ReviewForm.java:10-13` + `CHECK (rating BETWEEN 1 AND 5)` en `schema.sql:168`. Doble defensa correcta.
- **`@Transactional`:** todos los métodos de `ReviewServiceImpl` tienen `@Transactional` o `@Transactional(readOnly = true)` apropiadamente. `createReview` usa la write transaction (línea 80).
- **Ownership en DAO:** `ReviewJpaDao.isEligibleForReview` filtra por `r.renter.id = :userId` (línea 95) — el usuario solo puede reviewear sus propios rents.
- **PRG pattern:** el POST de review redirige (`RentRequestController.java:109`) en el happy path.
- **Logging:** `ReviewServiceImpl.java:97` loguea con SLF4J parameterizado (`LOGGER.info("Review created rentId={} ...", ...)`), sin PII, sin concatenación. Cumple `docs/logging.md`.
- **Tests:** los tests de DAO usan `populator.sql` correctamente, declaran constantes para IDs, `PAGE_SIZE = 2`, `sqlString()` helper, asserts exactos de contenido paginado. Cumplen `docs/testing.md`.
- **Excepciones:** `AlreadyReviewedException` y `RentPeriodNotEndedException` son `RuntimeException`s plain en `service-contracts/.../exceptions/` (sin `@ResponseStatus`), siguiendo la convención de `docs/architecture.md`.
- **CSS:** `reviews.css` no usa `!important`. JSP no tiene `<style>` ni `style="..."` inline. Cumple `docs/guidelines.md` (CSS Guidelines).

### Reglas que NO se pudieron verificar (⚠️)

- Si HU pide `comment` obligatorio o opcional (REV-20).
- Comportamiento de Hibernate ante UNIQUE violation en runtime real (REV-05) — solo inspección estática.
- Si la vista de manage (`rent/manage.jsp`) carga datos que disparen N+1 sobre `JOIN FETCH` incompleto (REV-12) — está fuera del scope auditado.
