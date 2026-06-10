# [S1] `POST /products/{id}/status` sin whitelist de destino — ALTA

> Auditor: General Audit V8. Severidad: **ALTA**. Tiempo estimado: ~45–60 min.
> Dependencias: ninguna. Es el **único ALTO** de la entrega y el de mayor riesgo de descuento.
> Conocido desde V6/V7 (`S1`); re-confirmado V8 por 2 agentes + re-lectura directa del código actual.

---

## 1. ANÁLISIS DE FALLA

`UpdateProductStatusForm` solo valida `@NotNull` sobre el enum `ProductStatus` **completo** (6 valores). El controller pasa `form.getStatus()` literal a `productService.updateStatus(id, status)`, y el service valida **solo el estado de origen** (rechaza si el actual es `UNDER_REVIEW`; rechaza `→ACTIVE` sin pickup spot) — **nunca el destino**. Un provider autenticado, sobre **su propio** producto (pasa `@PreAuthorize("@productAccessHandler.isOwner(...)")`), puede transicionar a estados administrativos/del sistema:

- `status=PENDING_LOCATION` → la publicación desaparece del catálogo; solo recuperable por el flujo admin de aprobación de location → **auto-DoS de la propia publicación**.
- `status=PAUSED_NO_PICKUP_SPOT` → estado reservado al sistema; el `switch` del controller cae en `default → editSuccess` (ni siquiera avisa).
- `status=UNDER_REVIEW` → el guard de origen (`ProductServiceImpl.java:533`) rechaza si el estado **actual** ya es `UNDER_REVIEW`, pero **no** rechaza transicionar **hacia** `UNDER_REVIEW`; deja el producto atrapado y puede corromper el flujo de moderación (`statusBeforeReview`).

La cátedra (`docs/domain-and-layering.md §Services`) exige que las transiciones de estado se validen en el service (origen **y** destino), no confiar en el cliente. Es un agujero de máquina de estados explotable hoy con un POST crafteado (curl), aunque acotado al propio recurso (sin escalada cross-user) → ALTA, no CRÍTICA.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`webapp/.../form/UpdateProductStatusForm.java:7-14`
```java
public class UpdateProductStatusForm {
    @NotNull
    private ProductStatus status;
    public ProductStatus getStatus() { return status; }
    public void setStatus(final ProductStatus status) { this.status = status; }
}
```

`webapp/.../controller/EditProductController.java:87-105`
```java
@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
@PostMapping("/products/{id}/status")
public ModelAndView updateStatus(@PathVariable("id") final Long id,
        @Valid @ModelAttribute("updateProductStatusForm") final UpdateProductStatusForm form,
        final BindingResult errors, final RedirectAttributes redirectAttrs) {
    if (errors.hasErrors()) { return new ModelAndView("redirect:/my-listings"); }
    final ProductStatus status = form.getStatus();
    productService.updateStatus(id, status);
    switch (status) {
        case ACTIVE:  ...; case PAUSED: ...; case DELETED: ...;
        default:      redirectAttrs.addFlashAttribute("editSuccess", true); break;
    }
    return new ModelAndView("redirect:/my-listings");
}
```

`services/.../ProductServiceImpl.java:523-556` — guards solo de origen + ACTIVE-no-spot; `productDao.updateStatus(productId, status)` con valor crudo.

## 3. OBJETIVOS DE INTERVENCIÓN

1. `services/.../ProductServiceImpl.java` — guard de **destino** en `updateStatus` (barrera autoritativa, defensa en profundidad). Es lo mínimo imprescindible.
2. (Recomendado) Nuevo validator `@ProviderSettableStatus` en `webapp/validation/` para rechazar en el boundary con error de form (UX) y status 400/redirect limpio.
3. Test de service que cubra el rechazo de cada destino administrativo.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Guard de destino en el service (autoritativo, NO opcional)

`services/.../ProductServiceImpl.java` — al inicio de `updateStatus`, antes de los guards existentes:
```java
private static final Set<ProductStatus> PROVIDER_SETTABLE_STATUSES =
        Collections.unmodifiableSet(EnumSet.of(
                ProductStatus.ACTIVE, ProductStatus.PAUSED, ProductStatus.DELETED));

@Override
@Transactional
public Product updateStatus(final Long productId, final ProductStatus status) {
    if (!PROVIDER_SETTABLE_STATUSES.contains(status)) {
        LOGGER.warn("Provider status update rejected productId={} status={} reason=non-provider-settable",
                productId, status);
        throw new ConflictException("Product status " + status + " is not settable by the provider");
    }
    // ... guards existentes (UNDER_REVIEW de origen, ACTIVE-sin-spot) sin cambios ...
}
```
> Mantiene los guards actuales. `ConflictException` ya mapea a 409 vía `GlobalExceptionHandler.handleConflict` → `error/409` (coherente; ojo M-W1).

### Paso 4.2 — Validator de boundary (recomendado, UX limpia)

`webapp/.../validation/annotations/ProviderSettableStatus.java`
```java
@Constraint(validatedBy = ProviderSettableStatusValidator.class)
@Target({ ElementType.FIELD }) @Retention(RetentionPolicy.RUNTIME)
public @interface ProviderSettableStatus {
    String message() default "{validation.product.status.notSettable}";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```
`webapp/.../validation/validators/ProviderSettableStatusValidator.java`
```java
public class ProviderSettableStatusValidator
        implements ConstraintValidator<ProviderSettableStatus, ProductStatus> {
    private static final Set<ProductStatus> ALLOWED =
            EnumSet.of(ProductStatus.ACTIVE, ProductStatus.PAUSED, ProductStatus.DELETED);
    @Override public boolean isValid(final ProductStatus s, final ConstraintValidatorContext ctx) {
        return s == null || ALLOWED.contains(s);   // @NotNull cubre la presencia
    }
}
```
`UpdateProductStatusForm.java` → anotar `@NotNull @ProviderSettableStatus private ProductStatus status;`
Agregar `validation.product.status.notSettable` a `messages`/`messages_en`/`messages_fr` (es hereda del default).

### Paso 4.3 — Tests de service

`services/.../ProductServiceImplTest.java`:
```java
@Test public void testUpdateStatusWhenDestinationIsUnderReviewThrowsConflict() {
    // 1. Arrange — product activo del provider; status destino = UNDER_REVIEW
    // 2. Exercise + 3. Assert
    Assertions.assertThrows(ConflictException.class,
            () -> productService.updateStatus(PRODUCT_ID, ProductStatus.UNDER_REVIEW));
}
// idem PENDING_LOCATION y PAUSED_NO_PICKUP_SPOT; + happy-path ACTIVE/PAUSED/DELETED no lanza.
```

## 5. VERIFICACIÓN POST-FIX

### 5.1 Automático
```bash
grep -n "PROVIDER_SETTABLE_STATUSES" services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java
mvn -q -pl services -am test
```
### 5.2 Manual
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `POST /products/{miProducto}/status` con `status=PENDING_LOCATION` (curl, sesión provider) | 302 → publicación oculta | 409 `error/409` |
| 2 | `status=PAUSED` | 302 OK | 302 OK (sin cambios) |
| 3 | `status=UNDER_REVIEW` | 302 → producto atrapado | 409 |

## 6. RIESGOS Y EDGE CASES

- El guard de service es la barrera autoritativa: aunque el validator de form se omitiera, el service rechaza. Defensa en profundidad como pide la cátedra.
- No tocar `adminForceDelete`/flujo de moderación (esos sí setean estados administrativos legítimamente, vía `/admin/**`).
- Coordinar con **M-W1**: `ConflictException` → `error/409` ya es coherente; no introduce el bug de status/vista.

## 7. DEFINICIÓN DE HECHO

- [ ] `PROVIDER_SETTABLE_STATUSES` rechaza destinos administrativos en `updateStatus`.
- [ ] (Opcional) `@ProviderSettableStatus` en el form + key i18n es/en/fr.
- [ ] Tests de service: 3 unhappy (UNDER_REVIEW/PENDING_LOCATION/PAUSED_NO_PICKUP_SPOT) + happy ACTIVE/PAUSED/DELETED.
- [ ] `mvn clean compile` pasa · `mvn test` pasa.
