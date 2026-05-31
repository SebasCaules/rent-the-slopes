# Plan — Migrar `detail.jsp` a `@Formula` rating (single source of truth)

**Tipo:** Refactor
**Tópico:** `reviews/`
**Estado:** Propuesto
**Motivación:** Punto 2 de "Decisiones abiertas" de `plan_product-card-rating.md`. Hoy `detail.jsp` consume `${averageRating}` inyectado por `ProductController` via `reviewService.getAverageRating(id)` — una query separada. `Product` ya trae `rating`/`ratingCount` vía `@Formula`; la llamada al servicio es redundante y viola el principio de "single source of truth".

---

## A. Contexto

### A.1 Estado actual

```
ProductController.productDetail(...)
  ↓ reviewService.getAverageRating(id)   ← query SQL extra: AVG+COUNT en ReviewDao
  ↓ mav.addObject("averageRating", ...)  ← modelo: Double nullable

detail.jsp
  ← ${averageRating != null}             ← rama con/sin reseñas
  ← ${averageRating}                     ← promedio
```

Lo mismo se repite en el helper privado `renderProductDetail(id)`.

`ProductStatisticsServiceImpl.getStatistics(...)` también llama `reviewService.getAverageRating(productId)`, pero ya tiene el `Product` cargado vía `productService.getProductById(productId)`.

### A.2 Estado objetivo

```
ProductController.productDetail(...)
  ← product.getRating()      @Formula, ya en el Product cargado
  ← product.getRatingCount() @Formula, ya en el Product cargado
  ← sin llamada extra a ReviewService

detail.jsp
  ← ${publication.ratingCount > 0}   (rama)
  ← ${publication.rating}            (promedio)
```

`reviewService.getAverageRating` queda sin callers → se elimina en cascada (servicio → DAO → tests).

### A.3 Por qué es seguro eliminar `getAverageRating`

| Caller | Reemplazo |
|---|---|
| `ProductController` (×2) | `publication.rating` / `publication.ratingCount` (ya en el model) |
| `ProductStatisticsServiceImpl` | `product.hasReviews() ? product.getRating() : null` — `product` ya está cargado en la misma transacción |
| Tests (`ReviewServiceImplTest`, `ProductStatisticsServiceImplTest`) | eliminados / actualizados |

`ReviewDao.findAverageRatingByProductId` solo lo invoca `ReviewServiceImpl.getAverageRating` → eliminar todo el stack.

### A.4 Invariante garantizada por `@Formula`

El promedio calculado por `@Formula` es idéntico al que devolvería `findAverageRatingByProductId` — ambos ejecutan `AVG(rv.rating * 1.0)` + `COALESCE` sobre el mismo JOIN. La diferencia es que el `@Formula` viaja dentro del `SELECT` del `Product` (cero queries extra); `getAverageRating` lanzaba una query separada.

---

## B. Fases

| # | Fase | Depende de |
|---|---|---|
| 1 | Controller: quitar `reviewService.getAverageRating` | — |
| 2 | JSP: reemplazar `${averageRating}` por `${publication.*}` | 1 |
| 3 | Statistics: usar `product.getRating()` en `ProductStatisticsServiceImpl` | — |
| 4 | Cleanup: eliminar `getAverageRating` del servicio, DAO e interfaz | 1, 3 |
| 5 | Tests: eliminar/actualizar tests afectados | 4 |
| 6 | Verificación end-to-end | todas |

---

### Fase 1 — Controller: quitar `reviewService.getAverageRating`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java`

**Cambio:** eliminar las dos líneas:
```java
// productDetail(...) ~línea 83
mav.addObject("averageRating", reviewService.getAverageRating(id).orElse(null));

// renderProductDetail(...) ~línea 130
mav.addObject("averageRating", reviewService.getAverageRating(id).orElse(null));
```

El `product` ya está en el model como `"publication"` con `rating` y `ratingCount` poblados por Hibernate.

**Verificación (DoD):** `mvn -pl webapp clean compile` verde. El atributo `averageRating` ya no existe en el modelo (la Fase 2 adapta el JSP para que no lo necesite).

---

### Fase 2 — JSP: reemplazar `${averageRating}`

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp`

**Cambio:**
```jsp
<%-- Antes --%>
<c:if test="${averageRating != null}">
    <div class="review-summary">
        <span class="review-summary__stars" aria-hidden="true">
            <c:forEach var="i" begin="1" end="5">
                <i class="bi ${i le averageRating ? 'bi-star-fill' : 'bi-star'} review-summary__star"></i>
            </c:forEach>
        </span>
        <span class="review-summary__score"><fmt:formatNumber value="${averageRating}" maxFractionDigits="1"/></span>

<%-- Después --%>
<c:if test="${publication.ratingCount > 0}">
    <div class="review-summary">
        <span class="review-summary__stars" aria-hidden="true">
            <c:forEach var="i" begin="1" end="5">
                <i class="bi ${i le publication.rating ? 'bi-star-fill' : 'bi-star'} review-summary__star"></i>
            </c:forEach>
        </span>
        <span class="review-summary__score"><fmt:formatNumber value="${publication.rating}" maxFractionDigits="1"/></span>
```

El bloque `<span class="review-summary__count">` usa `${reviews.totalCount}` (ya en el modelo vía `reviewService.getReviewViewsByProduct`) — se deja como está; `reviews.totalCount == publication.ratingCount` siempre.

**Verificación (DoD):** levantar la app (`mvn jetty:run`): productos con reseñas muestran el bloque rating en `detail.jsp`; productos sin reseñas no lo muestran.

---

### Fase 3 — Statistics: usar `product.getRating()`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java`

`product` ya está disponible desde `productService.getProductById(productId)` (~línea 50). Reemplazar:

```java
// Antes
final Optional<Double> avgRating = reviewService.getAverageRating(productId);
final long reviewCount = reviewService.countByProductId(productId);
// ...en el constructor del DTO:
avgRating.orElse(null)

// Después
final double avgRating = product.getRating();
final long reviewCount = product.getRatingCount();
// ...en el constructor del DTO:
product.hasReviews() ? avgRating : null
```

`reviewCount` ya venía de `reviewService.countByProductId(productId)` — con `@Formula` el valor idéntico está en `product.getRatingCount()`. Reemplazar también esa llamada para eliminar toda dependencia de `ReviewService` en este contexto.

**Verificación (DoD):** `mvn -pl services clean compile` verde. La página de estadísticas sigue mostrando el rating correcto.

**Nota:** `ReviewService` sigue siendo inyectado en `ProductStatisticsServiceImpl` para otros métodos (si los hay). Si `reviewService` queda sin ningún uso en esa clase tras esta fase, quitarlo del constructor también.

---

### Fase 4 — Cleanup: eliminar `getAverageRating` del stack completo

Precondición: ningún caller queda tras las Fases 1 y 3.

**Archivos a modificar:**

| Archivo | Cambio |
|---|---|
| `service-contracts/.../ReviewService.java` | Eliminar `Optional<Double> getAverageRating(Long productId);` |
| `services/.../ReviewServiceImpl.java` | Eliminar el método `getAverageRating(...)` |
| `persistence-contracts/.../ReviewDao.java` | Eliminar `Optional<Double> findAverageRatingByProductId(Long productId);` |
| `persistence/.../ReviewJpaDao.java` | Eliminar la implementación `findAverageRatingByProductId(...)` |

**Verificación (DoD):** `mvn clean compile` (multi-módulo) verde. Confirmar con `grep -r "getAverageRating\|findAverageRatingByProductId" --include="*.java"` que no queda ninguna referencia en código fuente (solo en tests, que se eliminan en la Fase 5).

---

### Fase 5 — Tests: eliminar/actualizar

**Archivos:**

#### `services/src/test/.../ReviewServiceImplTest.java`
Eliminar los dos tests que ejercen `getAverageRating`:
- `testGetAverageRatingWhenReviewsExistReturnsAverage` (~ línea 88)
- `testGetAverageRatingWhenNoReviewsReturnsEmpty` (~ línea 101)

El método ya no existe en la interfaz → estos tests ni compilarían.

#### `services/src/test/.../ProductStatisticsServiceImplTest.java`
Reemplazar los stubs de `reviewService.getAverageRating(...)` por ninguno (el valor ahora viene del mock de `productService.getProductById()`). En cada test que tenía:
```java
Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.of(4.2));
// o
Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.empty());
```
El stub debe quitarse y el mock de `productService.getProductById(PRODUCT_ID)` debe devolver un `Product` con `setRatingSummary(4.2, N)` o `setRatingSummary(0.0, 0)` según el caso. Ver patrón de mock en los tests existentes de `ProductServiceImplTest`.

#### `persistence/src/test/.../ReviewJpaDaoTest.java`
Eliminar los dos tests que ejercen `findAverageRatingByProductId`:
- `testFindAverageRatingByProductIdWhenReviewsExistReturnsAverage` (~ línea 173)
- `testFindAverageRatingByProductIdWhenNoReviewsReturnsEmpty` (~ línea 185)

El método ya no existe en la interfaz → eliminar o comentar es obligatorio para que compile.

**Verificación (DoD):** `mvn clean test` (todos los módulos) verde. `grep -r "getAverageRating\|findAverageRatingByProductId"` no devuelve nada.

---

### Fase 6 — Verificación end-to-end

**Acciones:**
- `mvn clean package` verde.
- Levantar la app: navegar a `detail.jsp` de un producto con reseñas → el bloque rating muestra estrellas + promedio + conteo.
- Navegar a `detail.jsp` de un producto sin reseñas → el bloque rating no aparece.
- Verificar la página de estadísticas `/products/{id}/stats` → el rating promedio sigue mostrándose correctamente.

**Verificación (DoD):** build verde + comportamiento correcto en UI.

---

## C. Consideraciones

- **`ReviewService` en `ProductStatisticsServiceImpl`:** si tras la Fase 3 `reviewService` ya no se llama en esa clase, quitar la inyección del constructor (y el campo `private final ReviewService reviewService`). Si quedan otros métodos que lo usen (ej. `reviewService.countByProductId`), mantenerlo solo si ese método no tiene equivalente en `@Formula` — ver si `product.getRatingCount()` puede reemplazar `countByProductId` en ese contexto también.

- **`product.hasReviews()` vs `product.getRatingCount() > 0`:** ambas expresiones son equivalentes; la primera es más legible en código Java, la segunda en EL de JSP.

- **Consistencia de valores:** `reviews.totalCount` (del `Page<ReviewView>` paginado) y `publication.ratingCount` (del `@Formula`) deben ser iguales siempre. Si alguna vez divergieran (cache de sesión stale), el dato correcto es `publication.ratingCount` porque viene de la misma query que cargó el `Product`.

- **Sin migración, sin cambio de schema:** este refactor es puramente código; el `@Formula` ya está en producción desde `plan_product-card-rating.md`.
