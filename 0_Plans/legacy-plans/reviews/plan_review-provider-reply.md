# Plan — Provider reply to a product review

> **Tipo:** Feature
> **Tópico:** `reviews/`
> **Estado:** ✅ IMPLEMENTADO (2026-06-01)
> **Fecha:** 2026-06-01

## Objetivo

El **dueño del producto** (provider) puede **responder** la reseña que un renter dejó sobre una de sus
reservas. Cada reseña admite **una sola** respuesta del provider.

### Flujo de usuario (entry point)

1. El provider entra a `/dashboard/my-products-rents?filter=finalizadas`.
2. Toca el product-card de una reserva finalizada → navega a `/rents/{rentId}` (vista `rent/manage.jsp`).
3. En la sección `rent-review` (footer de la página de manage) ya se renderiza la reseña del renter
   (`reviewView`). Si el viewer es el provider y la reseña **no tiene respuesta todavía**, aparece un
   formulario inline para responder. Si ya respondió, se muestra la respuesta debajo de la reseña.

> No se crea ninguna vista nueva: la respuesta vive en la página de manage que ya existe y que ya es el
> destino del click en el product-card. El `RentAccessHandler.canAccessAsProvider` ya está implementado y
> en uso en `RentRequestController` (línea 108).

## Decisiones de diseño

| Decisión | Elección | Por qué |
|---|---|---|
| Modelado de la respuesta | 2 columnas nuevas en `reviews` (`reply`, `reply_created_at`), **no** tabla nueva | Relación 1:1 estricta reseña↔respuesta; una tabla aparte sería over-engineering |
| Una o varias respuestas | **Una sola** (rechaza segunda con 409) | El requerimiento es "responder", no "conversar". Back-and-forth es scope de moderación, no de reviews |
| ¿Editar la respuesta? | **Fuera de scope** (v1). Se documenta como extensión | Mantener el plan acotado; agregar edición es trivial después (relajar el guard de "ya respondida") |
| Ownership | Declarativo: `@PreAuthorize("@rentAccessHandler.canAccessAsProvider(...)")` en el controller | Regla de la cátedra (`docs/security.md`): la **decisión** de ownership vive en la capa web, nunca en el service |
| Dónde valida el texto | `ReviewReplyForm` con `@NotBlank @Size` | `docs/forms-and-validation.md`: toda validación de input va en Form classes |
| Notificación por email al renter | **No se implementa** | Fuera de scope |

## Invariantes / reglas de negocio

- Solo se puede responder una reseña que **existe** para ese `rentId` → si no existe, `ResourceNotFoundException` (404).
- Solo se puede responder **una vez** → si ya tiene `reply`, `ReviewAlreadyRepliedException` (409).
- El texto de la respuesta es obligatorio y ≤ 500 chars (mismo límite que el comment de la reseña).
- La autorización (ser el provider del producto de esa rent) la garantiza `@PreAuthorize`; el service
  **no** re-chequea ownership (a lo sumo confía en que llegó autorizado).

---

## Estado de implementación por fase

| Fase | Descripción | Estado |
|------|-------------|--------|
| 1 | Model & Contracts (`Review`, `ReviewDao`, `ReviewService`, `ReviewAlreadyRepliedException`) | ✅ |
| 2 | Persistencia (V38, `schema.sql`, `ReviewJpaDao.addReply`, populator, 3 tests DAO) | ✅ |
| 3 | Servicio (`ReviewServiceImpl.replyToReview`, imports, 3 tests Mockito) | ✅ |
| 4 | Controller + Form + Vista (`ReviewReplyForm`, `ReviewView` +2 campos, endpoint POST, `manage.jsp`, `detail.jsp`*, CSS, i18n 3 bundles, `GlobalExceptionHandler`) | ✅ |

> *`detail.jsp` no estaba en el plan original de la Fase 4. Se añadió porque el catálogo también lista reseñas y la reply del provider debe ser visible ahí. No requirió código nuevo: `ProductController` ya pasaba `Page<ReviewView>` y `ReviewView` ya tenía los campos tras la actualización de la Fase 4.

---

## FASE 1 — Model & Contracts

### 1.1 `models/.../Review.java` — agregar campos + método de dominio

Agregar dos columnas mapeadas y un método de mutación (la mutación vive en la entidad, manejada por el
DAO; ni controller ni vista la tocan):

```java
@Column(name = "reply")
private String reply;

@Column(name = "reply_created_at")
private LocalDateTime replyCreatedAt;
```

Getters:

```java
public String getReply() { return reply; }
public LocalDateTime getReplyCreatedAt() { return replyCreatedAt; }
public boolean hasReply() { return reply != null; }
```

Método de dominio (lo invoca el DAO sobre la entidad managed):

```java
public void addReply(final String reply, final LocalDateTime repliedAt) {
    this.reply = reply;
    this.replyCreatedAt = repliedAt;
}
```

> No tocar el constructor público `Review(rent, rating, comment, createdAt)` — `reply` nace `null`.

### 1.2 `persistence-contracts/.../ReviewDao.java` — nuevo método

```java
/** Adds the provider's reply to an existing review. Returns the updated review. */
Review addReply(Long reviewId, String reply, LocalDateTime repliedAt);
```

### 1.3 `service-contracts/.../ReviewService.java` — nuevo método

```java
/**
 * Adds the product owner's reply to the review of the given rent.
 * Authorization (caller == provider) is enforced by @PreAuthorize on the controller, not here.
 * @throws ResourceNotFoundException     if the rent has no review
 * @throws ReviewAlreadyRepliedException if the review already has a reply
 */
Review replyToReview(Long rentId, String reply);
```

### 1.4 Nueva excepción de dominio `ReviewAlreadyRepliedException`

Archivo: `service-contracts/.../services/exceptions/ReviewAlreadyRepliedException.java`
(misma ubicación que `AlreadyReviewedException`, `RentNotFoundException`).

```java
public class ReviewAlreadyRepliedException extends RuntimeException {
    public ReviewAlreadyRepliedException() {
        super("Review already has a provider reply");
    }
}
```

> Plain `RuntimeException`; el mapeo HTTP va en `GlobalExceptionHandler`, **no** con `@ResponseStatus`
> (convención `docs/architecture.md`).

**Riesgos Fase 1:** ninguno; cambios aditivos. Hibernate mapea las columnas nuevas como nullable.

---

## FASE 2 — Persistencia

### 2.1 Migración Flyway `V38__add_review_reply.sql`

Archivo: `persistence/src/main/resources/db/migration/V38__add_review_reply.sql`
(V37 es la última; V38 es el próximo libre — verificado).

```sql
ALTER TABLE reviews ADD COLUMN reply            TEXT;
ALTER TABLE reviews ADD COLUMN reply_created_at TIMESTAMP;
```

### 2.2 Paridad HSQLDB `schema.sql`

Archivo: `persistence/src/test/resources/schema.sql` (tabla `reviews`, ~línea 182).
Agregar las dos columnas dentro del `CREATE TABLE reviews (...)`:

```sql
CREATE TABLE IF NOT EXISTS reviews (
    id               BIGINT  GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    rent_id          BIGINT  NOT NULL UNIQUE,
    rating           SMALLINT NOT NULL,
    comment          VARCHAR(2000),
    created_at       TIMESTAMP NOT NULL DEFAULT NOW(),
    reply            VARCHAR(2000),          -- nuevo
    reply_created_at TIMESTAMP,              -- nuevo
    FOREIGN KEY (rent_id) REFERENCES rents(id) ON DELETE CASCADE,
    CONSTRAINT chk_review_rating CHECK (rating BETWEEN 1 AND 5)
);
```

> `docs/setup.md`: toda migración que cambia estructura debe actualizar `schema.sql` para que HSQLDB
> matchee. `TEXT` (PG) ↔ `VARCHAR(2000)` (HSQLDB) es la equivalencia ya usada para `comment`.

### 2.3 `ReviewJpaDao.java` — implementar `addReply`

```java
@Override
public Review addReply(final Long reviewId, final String reply, final LocalDateTime repliedAt) {
    final Review review = em.find(Review.class, reviewId);
    review.addReply(reply, repliedAt);
    em.flush();
    return review;
}
```

> El `findByRentId` existente ya hace `SELECT r ...` sobre la entidad completa, así que las columnas
> nuevas viajan solas — no hay que tocar esa query.

### 2.4 Populator — fixtures para tests de lectura

Archivo: `persistence/src/test/resources/populator.sql` (~línea 184).
Agregar una respuesta a **una** reseña existente para cubrir el caso "reseña con respuesta" en tests de
lectura, dejando las demás sin respuesta para el caso "sin respuesta":

```sql
INSERT INTO reviews (id, rent_id, rating, comment, created_at, reply, reply_created_at) VALUES
    (1, 1,  3, '[COMMENT_1]', '2024-01-01 10:00:00', NULL,          NULL),
    (2, 2,  5, '[COMMENT_2]', '2024-06-01 10:00:00', NULL,          NULL),
    (3, 3,  4, '[COMMENT_3]', '2024-05-01 10:00:00', NULL,          NULL),
    (4, 11, 4, '[COMMENT_4]', '2024-07-01 10:00:00', NULL,          NULL),
    (5, 27, 4, '[COMMENT_5]', '2025-01-01 10:00:00', '[REPLY_5]',   '2025-01-02 09:00:00');
```

> Mapa de ownership para los tests (cadena verificada en populator):
> review id=1 → rent 1 → product 1 → provider `userId=1` → **sin** reply → fixture del write-test `addReply`.
> review id=5 → rent 27 → product 16 → provider `userId=4`, status **RETURNED** → **con** reply → fixture del read-test.

### 2.5 Tests de persistencia `ReviewJpaDaoTest.java`

Constantes de clase: `REVIEWS_TABLE = "reviews"`, ids existentes.

- **`testAddReplyWhenReviewExistsPersistsReply`** (write):
  - Arrange: `REVIEW_ID = 1L` (sin reply en populator), `REPLY = "[REPLY]"`, `REPLIED_AT = LocalDateTime`.
  - Exercise: `reviewDao.addReply(REVIEW_ID, REPLY, REPLIED_AT)`.
  - Assert: `em.flush()` ya en el DAO. Validar contra BD con
    `JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REVIEWS_TABLE, "id = 1 AND reply = " + sqlString(REPLY) + " AND reply_created_at = '2025-06-01 10:00:00'")` == 1.
    `reply_created_at` se compara **exacto** (no `IS NOT NULL`): `docs/testing.md` lo exige cuando el valor se pasa explícito en Arrange. El DAO recibe `repliedAt` como parámetro; el `LocalDateTime.now()` lo genera el service, no el DAO.
- **`testFindByRentIdWhenReviewHasReplyReturnsReply`** (read, solo populator):
  - Arrange: `RENT_ID_WITH_REPLY = 27L`.
  - Exercise: `reviewDao.findByRentId(RENT_ID_WITH_REPLY)`.
  - Assert: `result.isPresent()`, `result.get().getReply()` == `"[REPLY_5]"`, `getReplyCreatedAt()` no null.
- **`testFindByRentIdWhenReviewHasNoReplyReturnsNullReply`** (read):
  - Arrange: `RENT_ID_NO_REPLY = 1L`.
  - Exercise + Assert: `getReply()` == `null`, `hasReply()` == false.

**Riesgos Fase 2:** `em.find` devuelve null si el id no existe → en el write-test usamos un id de populator,
así que no aplica; el caso "review inexistente" se cubre en el service (no llega `null` al DAO porque el
service primero busca por `rentId`).

---

## FASE 3 — Servicio

### 3.1 `ReviewServiceImpl.java` — implementar `replyToReview`

```java
@Transactional
@Override
public Review replyToReview(final Long rentId, final String reply) {
    final Review review = reviewDao.findByRentId(rentId)
            .orElseThrow(() -> new ResourceNotFoundException("No review for rent " + rentId));
    if (review.hasReply()) {
        LOGGER.warn("Reply rejected rentId={} reason=already-replied", rentId);
        throw new ReviewAlreadyRepliedException();
    }
    final Review updated = reviewDao.addReply(review.getId(), reply, LocalDateTime.now());
    LOGGER.info("Review reply added rentId={} reviewId={}", rentId, review.getId());
    return updated;
}
```

- `@Transactional` (write) — regla `docs/architecture.md`.
- Log `INFO` en mutación, `WARN` en rechazo de regla de negocio — `docs/logging.md`. Sin PII (solo ids).
- Imports nuevos: `ResourceNotFoundException`, `ReviewAlreadyRepliedException`, `LocalDateTime`.

### 3.2 Tests de servicio `ReviewServiceImplTest.java` (Mockito)

- **`testReplyToReviewWhenValidReturnsUpdatedReview`** — happy path:
  - Arrange: `reviewDao.findByRentId(RENT_ID)` → `Optional.of(review)` con `getReply()==null`;
    `reviewDao.addReply(...)` → review con reply seteado.
  - Exercise: `reviewService.replyToReview(RENT_ID, REPLY)`.
  - Assert: `assertEquals(REPLY, result.getReply())` (assert sobre el **valor de retorno**, no `verify`).
- **`testReplyToReviewWhenNoReviewThrowsResourceNotFound`**:
  - Arrange: `findByRentId` → `Optional.empty()`.
  - Assert: `assertThrows(ResourceNotFoundException.class, ...)`.
- **`testReplyToReviewWhenAlreadyRepliedThrowsAlreadyReplied`**:
  - Arrange: `findByRentId` → review con `hasReply()==true`.
  - Assert: `assertThrows(ReviewAlreadyRepliedException.class, ...)`.

> Cero `Mockito.verify`/`spy` (`docs/testing.md`). Mock review: como `Review` no tiene setter de reply,
> en el test se puede construir con un `Review` real y llamar `addReply(...)` para el caso "ya respondida",
> o mockear `Review` con `Mockito.mock(Review.class)` y stubbear `hasReply()`/`getReply()`. Preferir
> instancias reales para no acoplar a la implementación.

---

## FASE 4 — Controller, Form & Vista

### 4.1 Nuevo `ReviewReplyForm.java`

Archivo: `webapp/.../webapp/form/ReviewReplyForm.java`

```java
public class ReviewReplyForm {
    public static final int REPLY_MAX_LENGTH = 500;

    @NotBlank
    @Size(max = REPLY_MAX_LENGTH)
    private String reply;

    public String getReply() { return reply; }
    public void setReply(final String reply) { this.reply = reply; }
}
```

### 4.2 `ReviewView.java` — exponer la respuesta a la vista

Agregar dos campos al DTO de presentación (es un data carrier, sin lógica):

```java
private final String reply;                  // null si no hay respuesta
private final String replyCreatedAtFormatted; // "" si no hay respuesta
```

Actualizar el constructor + getters `getReply()` / `getReplyCreatedAtFormatted()`.

### 4.3 `RentRequestController.java` — wiring

**a)** `@ModelAttribute` para el form:

```java
@ModelAttribute("reviewReplyForm")
public ReviewReplyForm reviewReplyForm() {
    return new ReviewReplyForm();
}
```

**b)** Actualizar `toReviewView` para incluir la respuesta:

```java
private static ReviewView toReviewView(final Review r) {
    return new ReviewView(
            r.getReviewer(),
            r.getRating(),
            r.getComment(),
            r.getCreatedAt() != null ? r.getCreatedAt().format(REVIEW_DATE_FMT) : "",
            r.getReply(),
            r.getReplyCreatedAt() != null ? r.getReplyCreatedAt().format(REVIEW_DATE_FMT) : "");
}
```

**c)** Nuevo endpoint POST (identidad de la rent en el path, no query param — `docs/guidelines.md`):

```java
@PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId)")
@PostMapping("/rents/{rentId}/review/reply")
public ModelAndView replyToReview(@PathVariable("rentId") final Long rentId,
                                  @Valid @ModelAttribute("reviewReplyForm") final ReviewReplyForm form,
                                  final BindingResult errors,
                                  @ModelAttribute("loggedUser") final User loggedUser) {
    if (errors.hasErrors()) {
        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("view", rentService.buildRentManageView(rentId, loggedUser.getId()));
        mav.addObject("reviewView", reviewService.findByRentId(rentId)
                .map(RentRequestController::toReviewView).orElse(null));
        mav.addObject("canReview", false);
        return mav;
    }
    reviewService.replyToReview(rentId, form.getReply());
    return new ModelAndView("redirect:/rents/" + rentId + "?replySent=true");
}
```

> `BindingResult` **inmediatamente** después del `@Valid` (regla Spring). Éxito → PRG redirect.
> El controller no hace try-catch de las excepciones de negocio: las mapea `GlobalExceptionHandler`.

### 4.4 `GlobalExceptionHandler.java` — mapear la nueva excepción a 409

`GlobalExceptionHandler` usa **un método `@ExceptionHandler` separado por excepción** (no un array
compartido). Agregar un método nuevo espejando el `handleAlreadyReviewed` existente:

```java
@ExceptionHandler(ReviewAlreadyRepliedException.class)
@ResponseStatus(HttpStatus.CONFLICT)
public ModelAndView handleReviewAlreadyReplied(final ReviewAlreadyRepliedException ex) {
    LOGGER.warn("Reply rejected: {}", ex.getMessage());
    return new ModelAndView("error/400");
}
```

### 4.5 `rent/manage.jsp` — render de respuesta + form

En la sección `rent-review` (rama `<c:when test="${not empty reviewView}">`, después del `<footer>` de la
reseña, ~línea 924), agregar:

```jsp
<%-- Provider reply: muestra la respuesta si existe; si no y el viewer es el provider, ofrece el form --%>
<c:choose>
    <c:when test="${not empty reviewView.reply}">
        <spring:message code="manage.review.reply.posted"
                        arguments="${reviewView.replyCreatedAtFormatted}" var="replyPostedText"/>
        <div class="rent-review__reply">
            <span class="rent-review__reply-label">
                <i class="bi bi-reply-fill" aria-hidden="true"></i>
                <c:out value="${replyLabel}"/>
            </span>
            <p class="rent-review__reply-text"><c:out value="${reviewView.reply}"/></p>
            <span class="rent-review__reply-date"><c:out value="${replyPostedText}"/></span>
        </div>
    </c:when>
    <c:when test="${view.viewerProvider}">
        <c:url var="replyActionUrl" value="/rents/${view.rentId}/review/reply"/>
        <form:form modelAttribute="reviewReplyForm" action="${replyActionUrl}" method="post"
                   cssClass="rent-review__reply-form">
            <form:label path="reply"><c:out value="${replyFormLabel}"/></form:label>
            <form:textarea path="reply" maxlength="500" rows="3" cssClass="form-control"/>
            <form:errors path="reply" element="p" cssClass="formError"/>
            <button type="submit" class="rent-review__cta">
                <i class="bi bi-reply rent-review__cta-icon" aria-hidden="true"></i>
                <c:out value="${replyButton}"/>
            </button>
        </form:form>
    </c:when>
</c:choose>
```

Resolver las labels arriba (junto a las otras `<spring:message ... var=...>` de la sección):

```jsp
<spring:message code="manage.review.reply.label"      var="replyLabel"/>
<spring:message code="manage.review.reply.form.label" var="replyFormLabel"/>
<spring:message code="manage.review.reply.button"     var="replyButton"/>
```

Flash de éxito (replicar el patrón de `reviewSent`, ~línea 33): leer `param.replySent` y disparar el toast.

> Taglibs: `manage.jsp` ya importa `form`, `c`, `spring`, `fn`, `sec`. `<c:out>` obligatorio en todo dato
> de usuario (`reviewView.reply`). Cero lógica de negocio en el JSP: la decisión "puede responder" es
> simplemente "es provider y no hay reply" — presentación pura sobre datos ya resueltos.

### 4.6 CSS

Agregar clases `rent-review__reply`, `rent-review__reply-form`, etc. en `webapp/.../css/reviews.css`
(no inline, sin `!important` — `docs/guidelines.md`). Estilo coherente con el `rent-review` existente.

### 4.7 i18n — 3 bundles (`messages.properties`, `_en`, `_fr`; `_es` hereda)

```properties
# Provider reply to a review (manage page)
manage.review.reply.label=Respuesta del propietario
manage.review.reply.posted=Respondida el {0}
manage.review.reply.form.label=Respondé esta reseña
manage.review.reply.button=Responder
manage.review.reply.sent.title=Respuesta publicada
```

Traducir real en `_en` y `_fr` (no dejar español). `messages_es.properties` queda heredando del default.

**Riesgos Fase 4:** asegurarse de que el `reviewReplyForm` esté en el modelo en **todos** los renders de
`rent/manage` (el `@ModelAttribute` a nivel método lo garantiza). Si falta, `<form:form>` tira excepción.

---

## FASE 5 — Integración / verificación manual

1. `mvn clean test` — persistence + services en verde.
2. `cd webapp && mvn jetty:run`.
3. Como provider (userId=1), entrar a `/dashboard/my-products-rents?filter=finalizadas`, abrir una rent
   con reseña → ver la reseña + el form de respuesta.
4. Responder → redirect con toast, la respuesta se renderiza, el form desaparece.
5. Recargar / volver a entrar → la respuesta persiste; ya no aparece el form (one-reply).
6. Edge cases:
   - Reenviar el POST a una reseña ya respondida (curl) → 409 (`error/400`), no 500.
   - Provider sobre una rent sin reseña → no se muestra form (rama `not empty reviewView`).
   - Otro usuario (no provider) hace POST al endpoint → 403 vía `@PreAuthorize`.
   - Reply vacío → error de validación inline, re-render del form.
7. Verificar i18n cambiando locale (es/en/fr).

---

## Checklist de archivos

**Creados:**
- ✅ `persistence/src/main/resources/db/migration/V38__add_review_reply.sql`
- ✅ `service-contracts/.../services/exceptions/ReviewAlreadyRepliedException.java`
- ✅ `webapp/.../webapp/form/ReviewReplyForm.java`

**Modificados:**
- ✅ `models/.../Review.java` (campos + `addReply` + getters)
- ✅ `persistence-contracts/.../ReviewDao.java` (+`addReply`)
- ✅ `persistence/.../ReviewJpaDao.java` (impl `addReply`)
- ✅ `persistence/src/test/resources/schema.sql` (columnas en `reviews`)
- ✅ `persistence/src/test/resources/populator.sql` (reply en review id=5)
- ✅ `persistence/.../ReviewJpaDaoTest.java` (+3 tests)
- ✅ `service-contracts/.../ReviewService.java` (+`replyToReview`)
- ✅ `services/.../ReviewServiceImpl.java` (impl + imports `LocalDateTime`, `ResourceNotFoundException`, `ReviewAlreadyRepliedException`)
- ✅ `services/.../ReviewServiceImplTest.java` (+3 tests, constantes `RENT_ID`, `REVIEW_ID`, `REPLY`)
- ✅ `models/.../ReviewView.java` (+2 campos reply, constructor 6-arg, getters)
- ✅ `services/.../ReviewServiceImpl.getReviewViewsByProduct` (pasa reply al constructor de `ReviewView`)
- ✅ `webapp/.../controller/RentRequestController.java` (`@ModelAttribute reviewReplyForm`, `toReviewView` +reply, endpoint POST)
- ✅ `webapp/.../controller/GlobalExceptionHandler.java` (`handleReviewAlreadyReplied` → 409)
- ✅ `webapp/.../views/rent/manage.jsp` (flash `replySent`, i18n vars, bloque reply/form)
- ✅ `webapp/.../views/products/detail.jsp` (render reply en listado de reseñas — añadido fuera del plan)
- ✅ `webapp/.../css/reviews.css` (clases `rent-review__reply*`, `rent-review__reply-form`)
- ✅ `webapp/.../i18n/messages.properties`, `messages_en.properties`, `messages_fr.properties` (+5 keys)

## Cumplimiento de best-practices (chequeo anti-cátedra)

- ✅ Ownership **declarativo** en el controller (`@PreAuthorize`), no en el service.
- ✅ Validación en Form class, no en controller.
- ✅ `@Transactional` en el write del service; `findByRentId` read ya es `readOnly`.
- ✅ Test de persistencia con `JdbcTestUtils.countRowsInTableWhere`; tests de service con Mockito sin `verify`.
- ✅ `schema.sql` actualizado en paridad con la migración Flyway.
- ✅ Excepción de dominio plain + mapeo en `GlobalExceptionHandler` (sin `@ResponseStatus`).
- ✅ JSP: `<c:out>` en datos de usuario, `<c:url>`, `<spring:message>`, sin lógica de negocio.
- ✅ ID de la rent en el **path** (`/rents/{rentId}/review/reply`), no en query param.
- ✅ Logs SLF4J parametrizados, sin PII, INFO/WARN según corresponda.
