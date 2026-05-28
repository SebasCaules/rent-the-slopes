# [A2] `catch (DuplicateKeyException)` muerto en JPA + `AlreadyReviewedException` sin handler → 500 — ALTA

> Auditor: General Audit V4. Severidad: **ALTA**. Tiempo estimado: 1 h.
> Trampa nueva TP2 (migración JDBC→JPA). Ya reportado en V3 sin fix.

---

## 1. ANÁLISIS DE FALLA

`ReviewServiceImpl.createReview` atrapa `org.springframework.dao.DuplicateKeyException` para convertirla en `AlreadyReviewedException`. Pero `ReviewJpaDao.save` usa `em.persist + em.flush` (JPA). Cuando se viola el UNIQUE de `reviews.rent_id`, Hibernate lanza `ConstraintViolationException` que el `HibernateJpaDialect` traduce a `org.springframework.dao.DataIntegrityViolationException` — **no** `DuplicateKeyException` (esa la produce `JdbcTemplate` vía `SQLErrorCodeSQLExceptionTranslator`, que este DAO ya no usa).

Consecuencia: el `catch` nunca matchea, `AlreadyReviewedException` es código muerto, y la `DataIntegrityViolationException` real se propaga. Como `AlreadyReviewedException` solo está manejada en `ProductControllerAdvice` (scope `ProductController`) pero quien invoca `createReview` es `RentRequestController`, no hay handler aplicable → catch-all `RuntimeException` → **HTTP 500** en una race condition de doble-submit de reseña.

El test `testCreateReviewWhenAlreadyReviewed` enmascara el bug porque mockea `thenThrow(new DuplicateKeyException(...))` artificialmente — en producción esa rama nunca dispara.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:97-103`:
```java
try {
    final Review review = reviewDao.save(rentId, rating, comment);
    LOGGER.info("Review created rentId={} productId={} rating={}", rentId, rent.getProduct().getId(), rating);
    return review;
} catch (DuplicateKeyException e) {
    throw new AlreadyReviewedException();
}
```

`GlobalExceptionHandler.java` no tiene `@ExceptionHandler(AlreadyReviewedException.class)`; `ProductControllerAdvice` sí, pero scoped a `ProductController`.

## 3. OBJETIVOS DE INTERVENCIÓN

1. `ReviewServiceImpl` — atrapar la excepción correcta (`DataIntegrityViolationException`).
2. `GlobalExceptionHandler` — manejar `AlreadyReviewedException` globalmente con `409 CONFLICT`.
3. `ProductControllerAdvice` — quitar el handler de `AlreadyReviewedException` (queda huérfano/redundante).
4. Ajustar el test del service para reflejar la excepción real.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — excepción correcta en el service
`ReviewServiceImpl.java`:
ANTES: `} catch (DuplicateKeyException e) {`
DESPUÉS: `} catch (org.springframework.dao.DataIntegrityViolationException e) {`
(y actualizar el import de la línea 29).

### Paso 4.2 — handler global
`GlobalExceptionHandler.java` — agregar:
```java
@ResponseStatus(HttpStatus.CONFLICT)
@ExceptionHandler(AlreadyReviewedException.class)
public ModelAndView handleAlreadyReviewed(final AlreadyReviewedException ex) {
    return new ModelAndView("error/409");   // o la vista de conflicto que use el proyecto
}
```
Verificar que exista `error/409.jsp`; si no, usar la vista de conflicto existente o crearla.

### Paso 4.3 — quitar el handler scoped redundante
`ProductControllerAdvice.java` — quitar el `@ExceptionHandler(AlreadyReviewedException.class)` (ahora lo cubre el global).

### Paso 4.4 — test del service
`ReviewServiceImplTest.testCreateReviewWhenAlreadyReviewed` — cambiar el mock a `thenThrow(new DataIntegrityViolationException("..."))` y assertar que se lanza `AlreadyReviewedException`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos
```bash
grep -n "DataIntegrityViolationException\|DuplicateKeyException" services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java
grep -n "AlreadyReviewedException" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java
mvn test -pl services -Dtest=ReviewServiceImplTest
```

### 5.2 Prueba manual
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Enviar reseña dos veces (doble click) para la misma rent | 2ª request → 500 | 2ª request → 409 con mensaje claro |

## 6. RIESGOS Y EDGE CASES
- `DataIntegrityViolationException` es más amplia que solo el UNIQUE de review; si `reviewDao.save` pudiera violar otra constraint, el catch las agruparía. En este caso `reviews` solo tiene el UNIQUE sobre `rent_id` + FKs (que ya están validadas antes), así que es seguro.
- Confirmar que `em.flush()` esté dentro del `try` (en `save`) para que la excepción se lance dentro del scope del catch del service y no en el commit posterior.

## 7. DEFINICIÓN DE HECHO
- [ ] `createReview` atrapa `DataIntegrityViolationException`.
- [ ] `AlreadyReviewedException` mapeada a 409 en `GlobalExceptionHandler`.
- [ ] Doble-submit de reseña devuelve 409, no 500.
- [ ] `mvn test` pasa con el test actualizado.
