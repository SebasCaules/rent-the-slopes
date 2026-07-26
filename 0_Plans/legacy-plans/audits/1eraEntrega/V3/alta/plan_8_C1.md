# [C1] ProductController.submitReview captura excepciones de negocio — ALTA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **ALTA**. Tiempo estimado: 30 min.
> Dependencias: **plan_3_A2.md** (debe estar cerrado primero — A2 agrega los handlers en `GlobalExceptionHandler` para `AlreadyReviewedException`).

---

## 1. ANÁLISIS DE FALLA

`ProductController.submitReview` (líneas 98-116) captura tres excepciones de negocio (`ForbiddenException`, `InvalidRentStateException`, `AlreadyReviewedException`) y las traduce a un único flag `reviewError=true` en el modelo. El usuario ve un error genérico, sin distinguir entre "no rentaste eso", "no terminó el alquiler", "ya escribiste tu review".

Viola **CLAUDE.md §Error Handling**: *"Controllers must not use try-catch for business errors. All exceptions must be handled via @ControllerAdvice."*

**Pre-requisito**: A2 debe estar cerrado primero, así las 3 excepciones tienen handler en `GlobalExceptionHandler`. Si no, propagarlas dispara `error/500.jsp` (peor UX que el actual).

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java` (líneas 98-116)

```java
@PostMapping("/products/{id}/reviews")
public ModelAndView submitReview(@PathVariable("id") final Long id,
                                 @Valid @ModelAttribute("reviewForm") final ReviewForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser) {
    if (errors.hasErrors()) {
        final ModelAndView mav = renderProductDetailWithErrors(id, false);
        mav.addObject("eligibleRentId", form.getRentId());
        return mav;
    }
    try {
        reviewService.createReview(loggedUser.getId(), form.getRentId(), form.getRating(), form.getComment());
    } catch (ForbiddenException | InvalidRentStateException | AlreadyReviewedException e) {
        final ModelAndView mav = renderProductDetailWithErrors(id, false);
        mav.addObject("reviewError", true);
        return mav;
    }
    return new ModelAndView("redirect:/products/" + id + "?reviewSent=true");
}
```

---

## 3. OBJETIVOS DE INTERVENCIÓN

1. Eliminar el try/catch del controller.
2. Confiar en el `GlobalExceptionHandler` (extendido en A2) para mapear cada excepción al HTTP status correcto y a su `error/*.jsp`.

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Eliminar try/catch

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java`

**ANTES (líneas 98-116):**

```java
@PostMapping("/products/{id}/reviews")
public ModelAndView submitReview(@PathVariable("id") final Long id,
                                 @Valid @ModelAttribute("reviewForm") final ReviewForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser) {
    if (errors.hasErrors()) {
        final ModelAndView mav = renderProductDetailWithErrors(id, false);
        mav.addObject("eligibleRentId", form.getRentId());
        return mav;
    }
    try {
        reviewService.createReview(loggedUser.getId(), form.getRentId(), form.getRating(), form.getComment());
    } catch (ForbiddenException | InvalidRentStateException | AlreadyReviewedException e) {
        final ModelAndView mav = renderProductDetailWithErrors(id, false);
        mav.addObject("reviewError", true);
        return mav;
    }
    return new ModelAndView("redirect:/products/" + id + "?reviewSent=true");
}
```

**DESPUÉS:**

```java
@PostMapping("/products/{id}/reviews")
public ModelAndView submitReview(@PathVariable("id") final Long id,
                                 @Valid @ModelAttribute("reviewForm") final ReviewForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser) {
    if (errors.hasErrors()) {
        final ModelAndView mav = renderProductDetailWithErrors(id, false);
        mav.addObject("eligibleRentId", form.getRentId());
        return mav;
    }
    reviewService.createReview(loggedUser.getId(), form.getRentId(), form.getRating(), form.getComment());
    return new ModelAndView("redirect:/products/" + id + "?reviewSent=true");
}
```

### Paso 4.2 — Cleanup imports

Si las clases `ForbiddenException`, `InvalidRentStateException`, `AlreadyReviewedException` ya no se mencionan en el archivo, remover los imports correspondientes.

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# Sin try/catch en submitReview
grep -A2 'submitReview' webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java | grep -c 'try {'
# 0

mvn clean compile
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Submit review con rentId que NO me pertenece (Forbidden) | reviewError genérico | error/403 con mensaje claro |
| 2 | Submit review con rentId en estado APPROVED (InvalidRentState) | reviewError genérico | error/400 (o 409 según mapping en A2) |
| 3 | Submit review con rentId que ya fue reviewado | reviewError genérico | error/409 (Conflict) |
| 4 | Submit review válido | redirect /products/X?reviewSent=true | redirect /products/X?reviewSent=true (sin cambios) |

### 5.3 Tests

(Opcional — los tests de controller no están en el scope del proyecto. Si se quiere agregar `MockMvc`, hacerlo en una task separada.)

---

## 6. RIESGOS Y EDGE CASES

- **A2 no cerrado**: las excepciones cae al catchall `Exception.class` → `error/500.jsp`. UX **peor** que antes. **Por eso A2 es prerequisito**.
- **`reviewError=true`** flag en el modelo: si algún JSP lo usa para mostrar un cartel inline (en lugar de redirigir a página de error), perderemos esa UX. Verificar que `detail.jsp` no tenga `<c:if test="${reviewError}">`. Si lo tiene, considerar mantener una validación previa con custom validator (`@OwnsRent`, `@NotAlreadyReviewed`) en lugar de capturar la excepción.

---

## 7. DEFINICIÓN DE HECHO

- [ ] A2 cerrado (handlers para las 3 excepciones existen).
- [ ] `submitReview` sin try/catch.
- [ ] Pruebas manuales 1-4 muestran HTTP status correcto.
- [ ] `mvn clean compile && mvn test` verde.
