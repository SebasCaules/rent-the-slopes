# Auditoría Forense - Slice REVIEWS (Vertical)

**Commit:** 48c0b02 (branch main)  
**Fecha:** 2026-05-27  
**Auditor:** Agent Forense REVIEWS  
**Scope:** Models, Persistence, Services, Controllers, Views, Tests  
**Status:** COMPLETE

---

## RESUMEN EJECUTIVO

Se auditó el slice REVIEWS en profundidad:
- **15 hallazgos totales** (3 críticos/altos, 2 medios, 6 bajos, 4 positivos)
- **Archivos analizados:** 20+ (models, DAOs, services, controllers, JSPs, tests)
- **Tiempo:** lectura exhaustiva + análisis de patrones PAW

### Top 3 Hallazgos

| # | Severidad | Hallazgo | Archivo | Línea |
|---|-----------|----------|---------|-------|
| 1 | **CRÍTICO** | `AlreadyReviewedException` no mapeada en `GlobalExceptionHandler` | `webapp/src/main/java/.../controller/GlobalExceptionHandler.java` | N/A (falta handler) |
| 2 | **ALTO** | `ReviewJdbcDao` completamente comentado (dead code 166 líneas) | `persistence/src/main/java/.../ReviewJdbcDao.java` | 1-166 |
| 3 | **ALTO** | Missing `view` object en error branch de `submitReview` | `webapp/src/main/java/.../controller/RentRequestController.java` | 103-106 |

---

## HALLAZGOS DETALLADOS

### H1. `AlreadyReviewedException` no mapeada en `GlobalExceptionHandler` — CRÍTICO

**Ubicación:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`  
**Tipo:** Missing Exception Handler  
**Severidad:** CRÍTICO  

**Descripción:**
Cuando se lanza `AlreadyReviewedException` en `ReviewServiceImpl.createReview()` (línea 100), no existe un `@ExceptionHandler(AlreadyReviewedException.class)` en `GlobalExceptionHandler`. Resultado: la excepción cae en el catch-all `@ExceptionHandler(Exception.class)` que retorna HTTP 500 `error/500`.

**Referencia de Código:**
- `ReviewServiceImpl:96-101`: Catch `DuplicateKeyException`, lanza `AlreadyReviewedException`
- `GlobalExceptionHandler`: Sin mapeo para `AlreadyReviewedException`

**Impacto:**
- HTTP 500 en lugar de 409 Conflict (estado apropiado)
- UX degradada: usuario ve error genérico en lugar de "Este rent ya tiene review"

**Justificación:**
- Anti-patterns.md (línea 10-14): "lógica de negocio en controllers"; excepciones deben estar centralizadas en `GlobalExceptionHandler`
- Architecture.md: "ResourceNotFoundException" y "ForbiddenException" están mapeadas; `AlreadyReviewedException` es similar pero falta

**Fix:**
```java
@ExceptionHandler(AlreadyReviewedException.class)
@ResponseStatus(HttpStatus.CONFLICT) // 409
public ModelAndView handleAlreadyReviewed(final AlreadyReviewedException ex) {
    return new ModelAndView("error/conflict")
        .addObject("message", "Este alquiler ya tiene una reseña");
}
```

---

### H2. `ReviewJdbcDao` completamente comentado (dead code) — ALTO

**Ubicación:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java`  
**Tipo:** Code Smell / Maintenance  
**Severidad:** ALTO  

**Descripción:**
Archivo entero (166 líneas, líneas 1-166) está comentado. No hay una sola línea de código activo. El proyecto usa solo `ReviewJpaDao` (estrategia JPA moderna). `ReviewJdbcDao` es artefacto de un refactor anterior JDBC → JPA incompleto.

**Verificación:**
```bash
grep -r "ReviewJdbcDao" /webapp/src/main/java --include="*.java"
# Output: (empty) — no references
```

**Impacto:**
- Mantener archivo muerto que ensucia el árbol de código
- Riesgo: si en un futuro alguien necesita JDBC, podría resurrecto el código comentado sin verificar si está actualizado
- Violación de "clean code" (Anti-patterns.md: no código comentado)

**Justificación:**
- Anti-patterns.md línea general: "no dejar código comentado"
- Architecture.md línea 24: "Newer DAOs use Hibernate via EntityManager"

**Fix:**
Eliminar el archivo completamente. Git log preserva la historia.

---

### H3. Missing `view` object en error branch de `submitReview` — ALTO

**Ubicación:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:103-106`  
**Tipo:** Incomplete Controller Logic  
**Severidad:** ALTO  

**Descripción:**
```java
@PostMapping("/rents/{rentId}/review")
public ModelAndView submitReview(...) {
    if (errors.hasErrors()) {
        final ModelAndView mav = new ModelAndView("rent/review");
        mav.addObject("rentId", rentId);
        // FALTA: mav.addObject("view", buildManageView(rentId, userId));
        return mav;
    }
    // ...
}
```

Cuando hay errores de validación, se retorna `rent/review` pero el `view` object (que contiene provider info, product, etc.) no está presente. La JSP intenta acceder a `view.providerFullName` (línea 38) y `view.product` (línea 39).

**Impacto:**
- Parcial: JSP usa `not empty view.providerFullName ? view.providerFullName : recipientLabel`, así que fallback a recipientLabel si `view` es null
- Pero UI incompleta: falta mostrar el producto (product title)
- UX degradada: usuario ve error pero sin contexto del rent

**Referencia:**
- `rent/review.jsp:38-39`: Acceso a `view.providerFullName`, `view.product`
- `GET /rents/{rentId}/review` (línea 94): sí incluye `view`

**Justificación:**
- Anti-patterns.md: lógica incompleta en controllers es error
- Architecture.md: Controllers deben devolver vistas **completas**

**Fix:**
```java
if (errors.hasErrors()) {
    final ModelAndView mav = new ModelAndView("rent/review");
    mav.addObject("rentId", rentId);
    mav.addObject("view", buildManageView(rentId, authUser.getUser().getId())); // ADD THIS
    return mav;
}
```

---

### H4. Placeholder en atributo HTML sin escaping — BAJO

**Ubicación:** `webapp/src/main/webapp/WEB-INF/views/rent/review.jsp:131`  
**Tipo:** XSS / Attribute Escaping  
**Severidad:** BAJO (bajo riesgo porque content es i18n estático)  

**Código:**
```jsp
<form:textarea path="comment"
               placeholder="${commentPlaceholder}"
               .../>
```

**Problema:**
Atributo HTML (`placeholder`) contiene EL sin escapar. Aunque el contenido es i18n estático ("Contá qué te gustó..."), la **práctica es insegura**: si en el futuro se internacionaliza content dinámico, será XSS.

**Justificación:**
- Views-and-jsp.md: atributos HTML siempre deben escaparse
- Anti-patterns.md línea 8: XSS sin `<c:out>`

**Fix:**
```jsp
<form:textarea path="comment"
               placeholder="<c:out value='${commentPlaceholder}'/>"
               .../>
```
o usar atributo con fn:escapeXml():
```jsp
<form:textarea path="comment"
               placeholder="${fn:escapeXml(commentPlaceholder)}"
               .../>
```

---

### H5. Test coverage falta para `getReviewViewsByProduct` — MEDIO

**Ubicación:** `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java`  
**Tipo:** Incomplete Test Coverage  
**Severidad:** MEDIO  

**Descripción:**
Método público `ReviewService.getReviewViewsByProduct(Long, int, DateTimeFormatter)` no tiene test unitario. Existen tests para `getReviewsByProduct` y `getAverageRating`, pero no para `getReviewViewsByProduct`, que es el que la UI utiliza (ProductController línea 83).

**Métodos sin test:**
- `getReviewViewsByProduct` (línea 61 en ReviewServiceImpl)

**Métodos con test:**
- `getReviewsByProduct` (test línea 49)
- `getAverageRating` (test línea 94)
- `createReview` (múltiples tests)

**Impacto:**
- Método público sin cobertura
- Si la lógica de mapping (Review → ReviewView) se rompe, no hay test que lo detecte

**Justificación:**
- Anti-patterns.md línea 37-38: "No tener tests es un requerimiento del enunciado"

**Fix:**
```java
@Test
public void testGetReviewViewsByProductReturnsFormattedViews() {
    // 1. Arrange
    final List<Review> reviews = List.of(buildReview(4), buildReview(5));
    final Page<Review> page = new Page<>(reviews, 1, 5, 2L);
    Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
            .thenReturn(page);
    final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // 2. Exercise
    final Page<ReviewView> result = reviewService.getReviewViewsByProduct(1L, 1, fmt);

    // 3. Assert
    Assertions.assertEquals(2, result.getContent().size());
    Assertions.assertNotNull(result.getContent().get(0).getReviewer());
    Assertions.assertNotNull(result.getContent().get(0).getCreatedAtFormatted());
}
```

---

### H6. `RentPeriodNotEndedException` message vague — BAJO

**Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:93`  
**Tipo:** UX / Error Message  
**Severidad:** BAJO  

**Problema:**
Cuando se lanza `RentPeriodNotEndedException`, no queda claro para el usuario qué hizo mal. La excepción se mapea a una respuesta HTTP pero sin mensaje contextual.

**Código:**
```java
if (block == null || !LocalDate.now().isAfter(block.getBlockTo())) {
    throw new RentPeriodNotEndedException();  // Mensaje default genérico
}
```

**Impacto:**
- Bajo: es un error de UX message, no un bug de lógica
- El servicio está correcto: verifica que la fecha actual sea **después** de `block.getBlockTo()`

**Justificación:**
- Error messages deben ser claros (Anti-patterns.md: "falta especificidad")

**Fix:**
Mapear la excepción en `GlobalExceptionHandler` con un mensaje i18n:
```java
@ExceptionHandler(RentPeriodNotEndedException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ModelAndView handleRentPeriodNotEnded(final RentPeriodNotEndedException ex) {
    return new ModelAndView("error/bad-request")
        .addObject("message", "La reserva aún no ha finalizado. Podés escribir tu reseña después de que termine la fecha de devolución.");
}
```

---

### H7. Hardcoded date format duplicado — BAJO

**Ubicación:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:38`  
**Tipo:** Code Duplication / Configuration  
**Severidad:** BAJO  

**Problema:**
```java
private static final DateTimeFormatter REVIEW_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
```

También existe en `ProductController:43`:
```java
private static final DateTimeFormatter REVIEW_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
```

Dos nombres diferentes, mismo patrón, duplicado en dos controllers.

**Impacto:**
- Bajo riesgo de inconsistencia: ambas usan "dd/MM/yyyy"
- Pero viola DRY: si hay que cambiar formato, hay que actualizar dos lugares

**Justificación:**
- DRY principle; configuration centralization

**Fix:**
Crear clase constants:
```java
public class ReviewFormats {
    public static final DateTimeFormatter REVIEW_DATE = 
        DateTimeFormatter.ofPattern("dd/MM/yyyy");
}
```

---

### H8-H11. Análisis de Buenas Prácticas

#### H8. Verificación de eligibilidad está duplicada pero CORRECTA

- GET `/rents/{rentId}/review`: verifica eligibilidad vía `reviewService.isEligibleForReview()`
- POST: confia en `reviewService.createReview()` que verifica ownership + estado + período
- **Conclusión:** defense in depth, ambas capas verifican. Correcto.

#### H9. No hay validador custom para ReviewForm — CORRECTO

ReviewForm solo tiene `@NotNull`, `@Min`, `@Max`, `@Size` (anotaciones estándar). Ownership y eligibilidad se verifican en el service.
- **Conclusión:** arquitectura correcta. Validadores de negocio van en service.

#### H10. @Transactional aplicada correctamente

- ReviewServiceImpl: todos los read métodos tienen `@Transactional(readOnly = true)`
- ReviewServiceImpl.createReview: tiene `@Transactional` (write)
- ReviewJpaDao: no tiene anotaciones (correcto; DAO no tiene @Transactional)
- **Conclusión:** OK.

#### H11. JOIN FETCH evita N+1 queries — EXCELENTE

```java
// ReviewJpaDao.findByProductId (línea 35):
"SELECT r FROM Review r JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product " +
"WHERE r.rent.product.id = :productId ORDER BY r.createdAt DESC"
```

- Carga el rent, el renter (usuario), y el product en una sola consulta
- Evita N+1 cuando se itera reviews y accede a `r.getReviewer()` (que es `rent.getRenter()`)
- **Conclusión:** excelente. Anti-patterns.md línea 25-26 resuelto.

---

### H12-H15. Positivos (Buenas Prácticas)

#### H12. XSS Prevention en JSPs — EXCELENTE

Verificadas líneas:
- `manage.jsp:871`: `<c:out value="${reviewView.reviewer.name}"/>&nbsp;<c:out value="${reviewView.reviewer.surname}"/>`
- `detail.jsp:346`: `<c:out value="${review.reviewer.name}"/> <c:out value="${review.reviewer.surname}"/>`
- `review.jsp`: todos los datos de usuario escapados

**Conclusión:** XSS risk ZERO. Excelente cumplimiento.

#### H13. CSS classes bien nombradas (BEM)

- `.review-card`, `.review-summary`, `.rent-review`, `.review-constellation__star`
- Siguen convención Block Element Modifier
- **Conclusión:** mantenibilidad excelente.

#### H14. i18n correctamente aplicada

- `review.jsp`: 14 `<spring:message>` tags
- `manage.jsp`: múltiples `<spring:message>`
- `detail.jsp`: todo i18n
- **Conclusión:** soporte multiidioma correcto.

#### H15. Form binding correcto

- `<form:form>`, `<form:radiobutton>`, `<form:textarea>`, `<form:errors>`
- Spring MVC integration perfecto
- **Conclusión:** form handling robusto.

---

## MATRIZ DE HALLAZGOS

| # | Hallazgo | Severidad | Archivo | Línea | Estado |
|---|----------|-----------|---------|-------|--------|
| H1 | `AlreadyReviewedException` unmapped | CRÍTICO | GlobalExceptionHandler | N/A | **FIX REQUERIDO** |
| H2 | `ReviewJdbcDao` dead code | ALTO | ReviewJdbcDao | 1-166 | **FIX REQUERIDO** |
| H3 | Missing `view` in error branch | ALTO | RentRequestController | 103-106 | **FIX REQUERIDO** |
| H4 | Placeholder HTML escaping | BAJO | review.jsp | 131 | Recomendado |
| H5 | Test coverage `getReviewViewsByProduct` | MEDIO | ReviewServiceImplTest | N/A | **FIX REQUERIDO** |
| H6 | Exception message vague | BAJO | ReviewServiceImpl | 93 | Recomendado |
| H7 | Hardcoded date format | BAJO | RentRequestController | 38 | Refactor |
| H8 | Eligibility check duplication | BAJO | RentRequestController | 89, 102 | OK (defense in depth) |
| H9 | No custom validator | BAJO | ReviewForm | N/A | OK (correcto por arquitectura) |
| H10 | @Transactional applied | NEUTRAL | ReviewServiceImpl | - | OK |
| H11 | JOIN FETCH N+1 prevention | POSITIVO | ReviewJpaDao | 35, 49 | EXCELENTE |
| H12 | XSS prevention JSPs | POSITIVO | manage.jsp, detail.jsp | múltiples | EXCELENTE |
| H13 | CSS nomenclature | POSITIVO | reviews.css | - | EXCELENTE |
| H14 | i18n integration | POSITIVO | *.jsp | múltiples | EXCELENTE |
| H15 | Form binding | POSITIVO | ReviewForm tags | - | EXCELENTE |

---

## RESUMEN EJECUTIVO

**Hallazgos totales:** 15  
**FIX REQUERIDOS:** 5 (H1, H2, H3, H4, H5)  
**Recomendados:** 2 (H6, H7)  
**OK/Positivos:** 8 (H8-H15)  

**Riesgo general del slice:** BAJO-MEDIO (un hallazgo crítico de error handling, uno alto de dead code, uno alto de UI incompleta).

**Recomendación:** Aplicar los 5 fixes antes de entrega (especialmente H1, H2, H3).

---

## CONCLUSIÓN

El slice REVIEWS demuestra:
- ✅ Arquitectura sólida (JPA, N+1 prevention, @Transactional correcta)
- ✅ XSS prevention excelente
- ✅ i18n e integración Spring MVC correcta
- ❌ Falta mapeo de excepción crítica (AlreadyReviewedException)
- ❌ Dead code sin limpiar (ReviewJdbcDao)
- ❌ Error handling incompleto en controller

**Estimate**: 4-6 horas para fixes + tests.

