# Plan 04 — Controller, Form & Vista

> **Feature:** Provider reply to review
> **Fase:** 4 de 4 — form de validación, endpoint POST, render en `manage.jsp` y `detail.jsp`, i18n, CSS, mapeo de excepción.
> **Pre-requisito:** Planes 02 + 03 completos (`replyToReview` disponible en el service).
> **Estado:** ✅ IMPLEMENTADO (2026-06-01)
> **Output:** feature funcionando en el browser; `mvn clean test` en verde.

---

## Archivos modificados / creados

| Archivo | Acción | Estado |
|---------|--------|--------|
| `webapp/.../form/ReviewReplyForm.java` | **Crear** | ✅ (ya existía del plan anterior) |
| `models/.../ReviewView.java` | +2 campos (`reply`, `replyCreatedAtFormatted`) + constructor 6-arg + getters | ✅ |
| `services/.../ReviewServiceImpl.getReviewViewsByProduct` | Pasar `reply` y `replyCreatedAtFormatted` al constructor de `ReviewView` | ✅ |
| `webapp/.../controller/RentRequestController.java` | `@ModelAttribute reviewReplyForm`, `toReviewView` actualizado, endpoint `POST /rents/{rentId}/review/reply` | ✅ |
| `webapp/.../controller/GlobalExceptionHandler.java` | `handleReviewAlreadyReplied` → 409 + `error/400` | ✅ |
| `webapp/.../views/rent/manage.jsp` | Flash `replySent`, i18n vars, bloque `<c:choose>` reply/form tras `</footer>` | ✅ |
| `webapp/.../views/products/detail.jsp` | Render de reply en el listado de reseñas del producto (**añadido fuera del plan original**) | ✅ |
| `webapp/.../css/reviews.css` | Clases `rent-review__reply*` y `rent-review__reply-form` al final del archivo | ✅ |
| `webapp/.../i18n/messages.properties` | +5 keys (`manage.review.reply.*`) | ✅ |
| `webapp/.../i18n/messages_en.properties` | +5 keys en inglés | ✅ |
| `webapp/.../i18n/messages_fr.properties` | +5 keys en francés | ✅ |

### Desviación respecto al plan original

**`products/detail.jsp`** no estaba en el plan. Se añadió porque el catálogo también muestra reseñas y el provider reply debe ser visible ahí. El controller ya pasaba `Page<ReviewView>` (con los campos `reply` disponibles tras actualizar `ReviewView`); solo faltaba el render JSP. Reutiliza las mismas clases CSS y keys i18n, sin código nuevo.

---

## 1. `ReviewReplyForm.java` — crear

Ruta: `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewReplyForm.java`

```java
package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class ReviewReplyForm {

    public static final int REPLY_MAX_LENGTH = 500;

    @NotBlank
    @Size(max = REPLY_MAX_LENGTH)
    private String reply;

    public String getReply() { return reply; }
    public void setReply(final String reply) { this.reply = reply; }
}
```

---

## 2. `ReviewView.java` — agregar campos de respuesta

Ruta: `models/src/main/java/ar/edu/itba/paw/models/ReviewView.java`

Agregar 2 campos al final de los existentes y actualizar el constructor:

```java
private final String reply;                   // null si no hay respuesta
private final String replyCreatedAtFormatted; // "" si no hay respuesta
```

Constructor actualizado (agrega 2 parámetros al final):

```java
public ReviewView(final User reviewer, final int rating, final String comment,
                  final String createdAtFormatted,
                  final String reply, final String replyCreatedAtFormatted) {
    this.reviewer = reviewer;
    this.rating = rating;
    this.comment = comment;
    this.createdAtFormatted = createdAtFormatted;
    this.reply = reply;
    this.replyCreatedAtFormatted = replyCreatedAtFormatted;
}
```

Getters:

```java
public String getReply()                   { return reply; }
public String getReplyCreatedAtFormatted() { return replyCreatedAtFormatted; }
```

> `ReviewView` es un data carrier puro (sin lógica). El constructor anterior tenía 4 parámetros — ahora tiene 6. Hay que actualizar **todos los call-sites** donde se construye un `ReviewView`:
> - `RentRequestController.toReviewView` (Plan 04 §3b).
> - `ReviewServiceImpl.getReviewViewsByProduct` — agregar `r.getReply()` y la fecha formateada con el mismo `dateFormatter`.

---

## 3. `RentRequestController.java`

### a) Nuevo `@ModelAttribute` para el form

Agregar junto a los otros `@ModelAttribute` al inicio de la clase:

```java
@ModelAttribute("reviewReplyForm")
public ReviewReplyForm reviewReplyForm() {
    return new ReviewReplyForm();
}
```

> Esto garantiza que `reviewReplyForm` esté en el modelo en **todos** los renders de `rent/manage` sin necesidad de agregarlo manualmente en cada método. Si falta, `<form:form modelAttribute="reviewReplyForm">` en el JSP tira una excepción en runtime.

### b) Actualizar `toReviewView`

Localizar el método estático privado `toReviewView` y extenderlo:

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

### c) Nuevo endpoint POST

Agregar después del endpoint `POST /rents/{rentId}/review` existente:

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

**Reglas aplicadas:**
- `BindingResult` **inmediatamente** después del `@Valid` (`docs/forms-and-validation.md`).
- Validación fallida → devuelve la vista del form (no redirect, para que los errores lleguen al JSP).
- Éxito → PRG redirect con flash param `replySent`.
- El controller no hace try-catch de `ReviewAlreadyRepliedException` ni `ResourceNotFoundException` — las maneja `GlobalExceptionHandler`.
- `@PathVariable("rentId")` con nombre explícito (`docs/guidelines.md`).

Import a agregar:

```java
import ar.edu.itba.paw.webapp.form.ReviewReplyForm;
```

---

## 4. `GlobalExceptionHandler.java` — mapear `ReviewAlreadyRepliedException` a 409

`GlobalExceptionHandler` usa **un método `@ExceptionHandler` separado por excepción** (no un array compartido). Verificado: `handleConflict(ConflictException)`, `handleAlreadyReviewed(AlreadyReviewedException)`, `handleInvalidRentState(InvalidRentStateException)` son métodos independientes, cada uno → 409 + `error/400` + `LOGGER.warn`.

Agregar un **método nuevo** espejando el `handleAlreadyReviewed` existente (~línea 118):

```java
@ExceptionHandler(ReviewAlreadyRepliedException.class)
@ResponseStatus(HttpStatus.CONFLICT)
public ModelAndView handleReviewAlreadyReplied(final ReviewAlreadyRepliedException ex) {
    LOGGER.warn("Reply rejected: {}", ex.getMessage());
    return new ModelAndView("error/400");
}
```

> No tocar ni convertir a array los handlers existentes — solo sumar este método nuevo, igual estilo que los demás.

Import a agregar:

```java
import ar.edu.itba.paw.services.exceptions.ReviewAlreadyRepliedException;
```

---

## 5. `rent/manage.jsp` — render de respuesta + form

Ruta: `webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp`

### a) Labels i18n al inicio de la sección review (junto a los otros `<spring:message>` ~línea 876)

```jsp
<spring:message code="manage.review.reply.label"      var="replyLabel"/>
<spring:message code="manage.review.reply.form.label" var="replyFormLabel"/>
<spring:message code="manage.review.reply.button"     var="replyButton"/>
```

### b) Flash de éxito para `replySent` (~línea 33, junto al flash de `reviewSent`)

```jsp
<c:if test="${not empty param.replySent}">
    <spring:message code="manage.review.reply.sent.title" var="replySentTitle"/>
    <span class="d-none rts-flash" data-type="success"><c:out value="${replySentTitle}"/></span>
</c:if>
```

### c) Bloque de respuesta + form (dentro de la rama `<c:when test="${not empty reviewView}">`, después del `</footer>` de la reseña, ~línea 924)

El `<c:choose>` garantiza que **el form nunca coexiste con la respuesta ya publicada**: si hay reply, muestra el bloque de respuesta y el form no existe en el DOM. Si no hay reply y el viewer es el provider, muestra el form. Un renter nunca ve el form (rama `view.viewerProvider` es false).

```jsp
<%-- Provider reply: muestra la respuesta si ya existe, o el form si aún no respondió --%>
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
                   cssClass="rent-review__reply-form" novalidate="novalidate">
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

**Reglas JSP aplicadas:**
- **`<form:form>` es obligatorio** (no `<form>` HTML puro). Spring Security requiere el token CSRF en todo POST; `<form:form>` lo inyecta automáticamente como campo hidden — igual que el form de reseña existente en `review.jsp`. Si se usara `<form>` plain, habría que agregar el token a mano (`<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>`), lo cual es propenso a error. El patrón del proyecto usa siempre `<form:form>`.
- `<form:textarea path="reply">` y `<form:errors path="reply">` vinculan al campo del `ReviewReplyForm` y muestran los errores de validación (`@NotBlank`, `@Size`) sin lógica en el JSP.
- `<c:out>` en todo dato de usuario (`reviewView.reply`, `reviewView.replyCreatedAtFormatted` vía `replyPostedText`). Previene XSS.
- `<c:url>` para la action del form. Nunca hardcodear el path.
- `<spring:message>` para todos los textos visibles. Ningún string en español hardcodeado.
- `modelAttribute="reviewReplyForm"` debe coincidir exactamente con el nombre del `@ModelAttribute` del controller.
- Lógica cero en el JSP: las decisiones "tiene reply" y "es provider" son evaluaciones de datos ya resueltos por el server — no hay cómputo ni reglas de negocio en el JSP.

---

## 6. CSS — `reviews.css`

Ruta: `webapp/src/main/webapp/WEB-INF/css/reviews.css` (o el path real del archivo).

Agregar al final:

```css
/* Provider reply block */
.rent-review__reply {
    margin-top: 1rem;
    padding: 0.75rem 1rem;
    border-left: 3px solid var(--color-primary, #0d6efd);
    background: var(--surface-secondary, #f8f9fa);
    border-radius: 0 0.375rem 0.375rem 0;
}

.rent-review__reply-label {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    font-weight: 600;
    font-size: 0.85rem;
    margin-bottom: 0.35rem;
    color: var(--color-primary, #0d6efd);
}

.rent-review__reply-text {
    margin: 0 0 0.35rem;
    font-size: 0.95rem;
}

.rent-review__reply-date {
    font-size: 0.8rem;
    color: var(--text-muted, #6c757d);
}

/* Provider reply form */
.rent-review__reply-form {
    margin-top: 1rem;
    display: flex;
    flex-direction: column;
    gap: 0.5rem;
}
```

> Sin `!important`, sin colores HEX hardcodeados donde hay variables CSS (`docs/guidelines.md`). Los `var()` con fallback garantizan que funcione aunque la variable no esté definida.

---

## 7. i18n — 3 bundles

### `messages.properties` (español, default)

```properties
# --- Provider reply to a review ---
manage.review.reply.label=Respuesta del propietario
manage.review.reply.posted=Respondida el {0}
manage.review.reply.form.label=Respondé esta reseña
manage.review.reply.button=Responder
manage.review.reply.sent.title=Respuesta publicada
```

### `messages_en.properties`

```properties
# --- Provider reply to a review ---
manage.review.reply.label=Owner reply
manage.review.reply.posted=Replied on {0}
manage.review.reply.form.label=Reply to this review
manage.review.reply.button=Reply
manage.review.reply.sent.title=Reply published
```

### `messages_fr.properties`

```properties
# --- Provider reply to a review ---
manage.review.reply.label=Réponse du propriétaire
manage.review.reply.posted=Répondu le {0}
manage.review.reply.form.label=Répondre à cet avis
manage.review.reply.button=Répondre
manage.review.reply.sent.title=Réponse publiée
```

> `messages_es.properties` queda vacío y hereda del default — no agregar nada (`docs/views-and-jsp.md`).

---

## Verificación

```bash
# 1. Compila y tests
mvn clean test -q

# 2. Levantar la app
cd webapp && mvn jetty:run
```

**Checklist manual:**

| Caso | Resultado esperado |
|---|---|
| Provider, rent con reseña sin reply → `/rents/{rentId}` | Ver reseña + form de respuesta |
| Provider escribe respuesta y envía | Redirect, toast "Respuesta publicada", reply renderizada, form desaparece |
| Provider recarga la página | Reply persistida, form no aparece |
| Provider intenta POST de nuevo (curl/form duplicado) | 409, vista `error/400` |
| Renter intenta POST `/rents/{rentId}/review/reply` | 403 vía `@PreAuthorize` |
| Provider, rent sin reseña | Sección de reseña vacía, sin form de respuesta |
| Reply vacía y submit | Error inline de validación, re-render del form |
| Cambiar locale a EN/FR | Textos en el idioma correcto |

