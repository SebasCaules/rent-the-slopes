# Plan 03 — Servicio

> **Feature:** Provider reply to review
> **Fase:** 3 de 4 — implementación de `replyToReview` en el service + tests Mockito.
> **Pre-requisito:** Plan 01 compilando (`ReviewAlreadyRepliedException`, `ReviewService.replyToReview` definidos).
> **Output:** `mvn test -pl services -am` en verde.

---

## Archivos a modificar

| Archivo | Acción |
|---------|--------|
| `services/.../ReviewServiceImpl.java` | Agregar método `replyToReview` |
| `services/.../ReviewServiceImplTest.java` | Agregar 3 tests |

---

## 1. `ReviewServiceImpl.java` — implementar `replyToReview`

Ruta: `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java`

### Imports a agregar

```java
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.exceptions.ReviewAlreadyRepliedException;
import java.time.LocalDateTime;
```

### Método a agregar

Pegar al final de la clase, antes del `}`:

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

**Puntos clave:**
- `@Transactional` (write) — la regla de `docs/architecture.md`.
- El service **no** re-chequea ownership — llega garantizado por `@PreAuthorize` del controller.
- `LOGGER.warn` en rechazo de regla de negocio, `LOGGER.info` en mutación exitosa. Sin PII (solo ids).
- No hay try-catch de `DataIntegrityViolationException` acá (a diferencia de `createReview`) porque la unicidad de la reply no está dada por un UNIQUE de BD sino por el guard explícito `hasReply()`. Si en el futuro se agrega un UNIQUE, se puede sumar ese catch como segunda línea de defensa.

---

## 2. `ReviewServiceImplTest.java` — 3 tests

Ruta: `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java`

### Setup existente (no tocar)

La clase ya tiene:
```java
@ExtendWith(MockitoExtension.class)
public class ReviewServiceImplTest {
    @Mock private ReviewDao reviewDao;
    @Mock private RentService rentService;
    @InjectMocks private ReviewServiceImpl reviewService;
    ...
}
```

### Constantes a agregar (al inicio de la clase)

```java
private static final long   RENT_ID  = 1L;
private static final long   REVIEW_ID = 10L;
private static final String REPLY    = "[REPLY]";
```

> Si `RENT_ID` ya existe con otro valor en la clase, usar el existente o un nombre distinto.

---

### Test 1 — `testReplyToReviewWhenValidReturnsUpdatedReview`

```java
@Test
public void testReplyToReviewWhenValidReturnsUpdatedReview() {
    // 1. Arrange
    final Review review = Mockito.mock(Review.class);
    Mockito.when(review.getId()).thenReturn(REVIEW_ID);
    Mockito.when(review.hasReply()).thenReturn(false);

    final Review updatedReview = Mockito.mock(Review.class);
    Mockito.when(updatedReview.getReply()).thenReturn(REPLY);

    Mockito.when(reviewDao.findByRentId(RENT_ID)).thenReturn(Optional.of(review));
    Mockito.when(reviewDao.addReply(Mockito.eq(REVIEW_ID), Mockito.eq(REPLY), Mockito.any()))
           .thenReturn(updatedReview);

    // 2. Exercise
    final Review result = reviewService.replyToReview(RENT_ID, REPLY);

    // 3. Assert
    Assertions.assertEquals(REPLY, result.getReply());
}
```

---

### Test 2 — `testReplyToReviewWhenNoReviewThrowsResourceNotFoundException`

```java
@Test
public void testReplyToReviewWhenNoReviewThrowsResourceNotFoundException() {
    // 1. Arrange
    Mockito.when(reviewDao.findByRentId(RENT_ID)).thenReturn(Optional.empty());

    // 2. Exercise + 3. Assert
    Assertions.assertThrows(ResourceNotFoundException.class,
            () -> reviewService.replyToReview(RENT_ID, REPLY));
}
```

---

### Test 3 — `testReplyToReviewWhenAlreadyRepliedThrowsReviewAlreadyRepliedException`

```java
@Test
public void testReplyToReviewWhenAlreadyRepliedThrowsReviewAlreadyRepliedException() {
    // 1. Arrange
    final Review review = Mockito.mock(Review.class);
    Mockito.when(review.hasReply()).thenReturn(true);
    Mockito.when(reviewDao.findByRentId(RENT_ID)).thenReturn(Optional.of(review));

    // 2. Exercise + 3. Assert
    Assertions.assertThrows(ReviewAlreadyRepliedException.class,
            () -> reviewService.replyToReview(RENT_ID, REPLY));
}
```

---

## Notas sobre los mocks

- Se mockea `Review` con `Mockito.mock(Review.class)` porque la entidad no tiene un constructor sin-args público ni setters de reply — es más limpio que usar reflection o el constructor de prod.
- Cero `Mockito.verify` / `Mockito.spy` — `docs/testing.md` prohíbe ambos. Se assertan los valores de retorno.
- `Mockito.any()` para el `LocalDateTime.now()` que genera el service internamente (valor impredecible en test).
- Los stubs de `review.getId()` y `review.hasReply()` son usados en el camino feliz → `STRICT_STUBS` no se queja. En el test de "ya respondida", solo se usa `hasReply()` → `getId()` no se stubea (ya no se llega a llamarlo).

---

## Verificación

```bash
mvn test -pl services -am -q
```

Todos los tests (existentes + 3 nuevos) en verde.

> **Siguiente paso:** Plan 04 (controller + form + vista). Requiere que este plan compile.
