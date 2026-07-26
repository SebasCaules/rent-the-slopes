# Plan — M-05: `ReviewView` debe exponer tipos temporales, no `String` pre-formateado

> **Origen:** Auditoría H1-MODELS, HALLAZGO **M-05** (severidad MEDIA).
> `0_Plans/audits/2daEntrega/V5/meta/raw-agent-outputs/horizontal-H1-MODELS.md:162`
> Parte del patrón **P-M1** (modelos guardan fechas pre-formateadas como `String`).

---

## 1. Problema

`ReviewView` guarda la fecha de la reseña (y la del reply) ya formateada como `String`
(`createdAtFormatted`, `replyCreatedAtFormatted`). Esto fuerza dos cosas malas:

1. **El contrato del service se contamina con presentación.** `ReviewService.getReviewViewsByProduct`
   recibe un `DateTimeFormatter` como parámetro — un detalle de la vista metido en la capa de servicios.
   - `service-contracts/.../ReviewService.java:21`
   - `services/.../ReviewServiceImpl.java:69,76,78`
2. **El modelo decide el formato.** El formateo de fechas es responsabilidad de la vista
   (`docs/views-and-jsp.md:228` — *"Modelos del dominio con fechas formateadas como `String` … el
   formateo es responsabilidad de la vista, no del modelo."*; `docs/domain-and-layering.md` — las views
   hacen *"simple UI transformations (formatting)"*).

Cada controller que llama al service tiene que inventar y pasar un formatter:
- `ProductController.java:40` declara `REVIEW_DATE_FORMATTER` y lo pasa en `:80` y `:120`.
- `RentRequestController.java:33` declara `REVIEW_DATE_FMT` y lo usa en `toReviewView` (`:80,:82`).

Dos constantes idénticas (`dd/MM/yyyy`) duplicadas en dos controllers — magia de presentación esparcida.

### Dato clave que habilita el fix limpio

`Review` ya expone los temporales crudos: `getCreatedAt()` y `getReplyCreatedAt()` devuelven
`LocalDateTime` (`models/.../Review.java:83,88`). No hay que tocar el modelo `Review`.

---

## 2. Objetivo

- `ReviewView` expone `LocalDateTime createdAt` y `LocalDateTime replyCreatedAt` (sin formatear).
- `ReviewService.getReviewViewsByProduct` pierde el parámetro `DateTimeFormatter`.
- Las constantes de formato salen de ambos controllers.
- El formateo `dd/MM/yyyy` vive **solo en el JSP**.
- Comportamiento visible idéntico: las fechas siguen mostrándose `dd/MM/yyyy`.

---

## 3. Inventario de cambios (todos los call sites)

| Archivo | Qué cambia |
|---|---|
| `models/.../ReviewView.java` | Campos/ctor/getters `String …Formatted` → `LocalDateTime createdAt` / `replyCreatedAt` |
| `service-contracts/.../ReviewService.java:21` | Quitar el param `DateTimeFormatter`; quitar `import java.time.format.DateTimeFormatter` |
| `services/.../ReviewServiceImpl.java:69-82` | Quitar el param; mapear `r.getCreatedAt()` / `r.getReplyCreatedAt()` crudos; quitar import |
| `webapp/.../ProductController.java:40,80,120` | Borrar `REVIEW_DATE_FORMATTER`; sacar el arg de las 2 llamadas; quitar import si queda sin uso |
| `webapp/.../RentRequestController.java:33,80,82` | Borrar `REVIEW_DATE_FMT`; `toReviewView` pasa temporales crudos; quitar import si queda sin uso |
| `webapp/.../views/products/detail.jsp:398,411-412` | Formatear `createdAt` / `replyCreatedAt` en el JSP |
| `webapp/.../views/rent/manage.jsp:905-906,936-937` | Idem + declarar taglib `fmt` (hoy no está) |

> Verificado por grep que **no hay tests** (services/webapp) que referencien `ReviewView` ni
> `getReviewViewsByProduct`, así que no hay tests que migrar (el mapeo de `ReviewView` es passthrough
> sin lógica de negocio → no requiere test de service, per `docs/testing.md`).

---

## 4. Pasos

### Paso 1 — `ReviewView` (modelo)

Reemplazar los dos `String …Formatted` por `LocalDateTime`:

```java
package ar.edu.itba.paw.models;

import java.time.LocalDateTime;

public final class ReviewView {

    private final User reviewer;
    private final int rating;
    private final String comment;
    private final LocalDateTime createdAt;
    private final String reply;
    private final LocalDateTime replyCreatedAt;

    public ReviewView(final User reviewer, final int rating, final String comment,
                      final LocalDateTime createdAt,
                      final String reply, final LocalDateTime replyCreatedAt) {
        this.reviewer = reviewer;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
        this.reply = reply;
        this.replyCreatedAt = replyCreatedAt;
    }

    public User getReviewer()              { return reviewer; }
    public int getRating()                 { return rating; }
    public String getComment()             { return comment; }
    public LocalDateTime getCreatedAt()    { return createdAt; }
    public String getReply()               { return reply; }
    public LocalDateTime getReplyCreatedAt() { return replyCreatedAt; }
}
```

### Paso 2 — `ReviewService` (contrato)

```java
// antes
Page<ReviewView> getReviewViewsByProduct(Long productId, int pageNumber, DateTimeFormatter dateFormatter);
// después
Page<ReviewView> getReviewViewsByProduct(Long productId, int pageNumber);
```
Quitar `import java.time.format.DateTimeFormatter;`.

### Paso 3 — `ReviewServiceImpl`

```java
@Transactional(readOnly = true)
@Override
public Page<ReviewView> getReviewViewsByProduct(final Long productId, final int pageNumber) {
    final Page<Review> page = getReviewsByProduct(productId, pageNumber);
    final List<ReviewView> views = page.getContent().stream()
            .map(r -> new ReviewView(
                    r.getReviewer(),
                    r.getRating(),
                    r.getComment(),
                    r.getCreatedAt(),
                    r.getReply(),
                    r.getReplyCreatedAt()))
            .collect(Collectors.toList());
    return new Page<>(views, page.getPageNumber(), page.getPageSize(), page.getTotalCount());
}
```
Quitar `import java.time.format.DateTimeFormatter;` (ya no se usa en la clase — verificar).

### Paso 4 — `ProductController`

- Borrar la constante `private static final DateTimeFormatter REVIEW_DATE_FORMATTER = …;` (`:40`).
- `:80` → `reviewService.getReviewViewsByProduct(id, reviewPage)`
- `:120` → `reviewService.getReviewViewsByProduct(id, 1)`
- Quitar `import java.time.format.DateTimeFormatter;` si quedó sin uso (verificar; `java.time.LocalDate` se sigue usando en `quote`).

### Paso 5 — `RentRequestController`

- Borrar `private static final DateTimeFormatter REVIEW_DATE_FMT = …;` (`:33`).
- `toReviewView`:
```java
private static ReviewView toReviewView(final Review r) {
    return new ReviewView(
            r.getReviewer(),
            r.getRating(),
            r.getComment(),
            r.getCreatedAt(),
            r.getReply(),
            r.getReplyCreatedAt());
}
```
- Quitar `import java.time.format.DateTimeFormatter;` si quedó sin uso (verificar).

### Paso 6 — JSP: formatear en la vista

**Estrategia recomendada (sin infra nueva, idéntica a la que ya usan `rent-card.tag:34-37` y
`history/list.jsp:52-53`):** `<fmt:parseDate>` + `<fmt:formatDate>`. La EL coacciona el
`LocalDateTime` a `String` (su `toString()` ISO empieza con `yyyy-MM-dd`); parseando con patrón
**`yyyy-MM-dd` / `type="date"`** el parser ignora el sufijo horario, así que es robusto aunque
`toString()` omita los segundos.

> El display es solo fecha (`dd/MM/yyyy`), así que con `type="date"` alcanza y no hay que preocuparse
> por la hora.

#### `products/detail.jsp`

`fmt` ya está declarado (`:5`). Reemplazar `:398`:
```jsp
<fmt:parseDate value="${review.createdAt}" pattern="yyyy-MM-dd" type="date" var="reviewCreatedAt"/>
<fmt:formatDate value="${reviewCreatedAt}" pattern="dd/MM/yyyy" var="reviewCreatedAtText"/>
<span class="review-card__date"><c:out value="${reviewCreatedAtText}"/></span>
```
El bloque del reply (`:409` ya guardado por `<c:if test="${not empty review.reply}">`), reemplazar
`:411-412`:
```jsp
<fmt:parseDate value="${review.replyCreatedAt}" pattern="yyyy-MM-dd" type="date" var="reviewReplyCreatedAt"/>
<fmt:formatDate value="${reviewReplyCreatedAt}" pattern="dd/MM/yyyy" var="reviewReplyCreatedAtText"/>
<spring:message code="manage.review.reply.posted"
                arguments="${reviewReplyCreatedAtText}" var="replyPostedText"/>
```

#### `rent/manage.jsp`

1. **Agregar el taglib `fmt` al inicio** (hoy no está; sí está `fn`):
```jsp
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
```
2. Antes de `:905-906` (footer createdAt):
```jsp
<fmt:parseDate value="${reviewView.createdAt}" pattern="yyyy-MM-dd" type="date" var="reviewCreatedAt"/>
<fmt:formatDate value="${reviewCreatedAt}" pattern="dd/MM/yyyy" var="reviewCreatedAtText"/>
<spring:message code="manage.review.footer.posted"
                arguments="${reviewCreatedAtText}" var="postedText"/>
```
3. Dentro del `<c:when test="${not empty reviewView.reply}">` (`:935`), reemplazar `:936-937`:
```jsp
<fmt:parseDate value="${reviewView.replyCreatedAt}" pattern="yyyy-MM-dd" type="date" var="reviewReplyCreatedAt"/>
<fmt:formatDate value="${reviewReplyCreatedAt}" pattern="dd/MM/yyyy" var="reviewReplyCreatedAtText"/>
<spring:message code="manage.review.reply.posted"
                arguments="${reviewReplyCreatedAtText}" var="replyPostedText"/>
```

> **Nulos:** `createdAt` de una reseña real nunca es null; `replyCreatedAt` solo se renderiza dentro del
> guard `not empty …reply`. No hace falta defensa extra. (Antes el service mandaba `""` para null; ahora
> el guard del JSP cubre el caso.)

> **Alternativa (si se prefiere no depender del `toString()` ISO implícito):** `<spring:eval
> expression="T(java.time.format.DateTimeFormatter).ofPattern('dd/MM/yyyy').format(reviewView.createdAt)"
> var="reviewCreatedAtText"/>`. Es formateo puro (permitido en la vista) pero más verboso y se repite en
> 4 sitios. La opción `fmt` es preferible por consistencia con el resto del proyecto.

---

## 5. Verificación

1. `mvn clean package` compila (sin el import de `DateTimeFormatter` en los 4 archivos Java tocados).
2. `grep -rn "Formatted\|DateTimeFormatter\|REVIEW_DATE" services webapp --include=*.java --include=*.jsp`
   no devuelve nada relacionado con reviews.
3. Levantar (`cd webapp && mvn jetty:run`) y chequear visualmente:
   - `/products/{id}` con reseñas → fecha `dd/MM/yyyy` en cada review card; reply con su fecha.
   - `/rents/{rentId}` con reseña → footer "posted" con fecha; reply posted con fecha.
4. Confirmar que no quedó ningún test roto (`mvn test` — no hay tests que referencien `ReviewView`).

---

## 6. Notas / scope

- **No** toca `Review` (ya tiene los getters temporales correctos).
- **No** toca Jackson ni serialización JSON: `ReviewView` no se serializa a JSON, solo va al modelo MVC.
- Hermanos del patrón P-M1 (`BlockedDateRange` M-04, `SpecialPriceView` M-03) tienen sus propios
  findings/planes — **fuera de scope** de este plan, que es solo M-05.
- Si se quisiera una solución reusable para todo P-M1, evaluar una EL function
  `paw:formatTemporal(temporal, pattern)` en un TLD nuevo — decisión transversal, no para este fix puntual.
