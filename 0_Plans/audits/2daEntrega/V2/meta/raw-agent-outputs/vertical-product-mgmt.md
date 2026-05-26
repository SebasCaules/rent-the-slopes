# Vertical Audit — PRODUCT MANAGEMENT (2daEntrega/V2)

Scope: publish/edit producto, gestión de imágenes, status, precios fluctuantes, pausas programadas.
Branch: `main` · commit `38f6d5f` · audit date: 2026-05-24.

Restrictions honored:
- CSRF disabled finding NOT reported.
- `application.properties` NOT read.

---

## Summary table

| # | Sev | Code | Title | File |
|---|---|---|---|---|
| 1 | ALTA | B | Sin validación de transición de estado en `updateStatus` (`DELETED → ACTIVE/PAUSED` permitido por POST manual) | `services/.../ProductServiceImpl.java:276-281` + `webapp/.../UpdateProductStatusForm.java` |
| 2 | ALTA | T | Cero tests para `ProductServiceImpl.createProduct/updateProduct/updateStatus/computeRentPrice` y `PriceServiceImpl` con lógica importante (sin cobertura business logic) | `services/src/test/.../ProductServiceImplTest.java` / `PriceServiceImplTest.java` (existen pero vacíos respecto a lógica de mutaciones) |
| 3 | ALTA | A | Doble llamada redundante a `getOwnedProduct` desde controller + service (`EditProductController.saveEdit` lo llama y `ProductServiceImpl.updateProduct` lo llama otra vez) | `webapp/.../EditProductController.java:57` + `services/.../ProductServiceImpl.java:219` |
| 4 | ALTA | C | `ProductService.createProduct` lanza `IllegalArgumentException` por imágenes vacías en la capa de servicio en vez de delegarlo al validator `RequiredNewImages` | `services/.../ProductServiceImpl.java:193-196` |
| 5 | ALTA | I | `images JpaDao` carece de test de persistencia (write methods sin assertion de `JdbcTestUtils.countRowsInTableWhere`) | `persistence/src/test/.../ImageJdbcDaoTest.java` (ausente) |
| 6 | ALTA | I | `ProductImagesJdbcDao` (escribe `product_images`) sin tests de persistencia | `persistence/src/test/.../ProductImagesJdbcDaoTest.java` (ausente) |
| 7 | MEDIA | V | Inline JS asigna `style.background/color/fontSize` con HEX literales hardcodeados (`'#fee2e2'`, `'#fef3c7'`, `'#dc2626'`, etc.) | `webapp/.../views/my-listings/products.jsp:120-156`, `webapp/.../views/products/detail.jsp:530-557` |
| 8 | MEDIA | M | DTOs JSON construidos con concatenación EL manual en JSP en vez de `ObjectMapper`; potencial inyección si los datos vinieran de un origen no controlado (hoy son BigDecimal/LocalDate seguros) | `webapp/.../views/products/detail.jsp:72` |
| 9 | MEDIA | A | `ExistingProductId` declarada pero NO usada en ninguna form-class (annotation muerta, fuera de scope estricto pero conviene auditar) | `webapp/.../validation/annotations/ExistingProductId.java` |
| 10 | MEDIA | L | `WebConfig` impone `maxUploadSizePerFile = 10MB` igual al límite del validator → directiva "dos capas" (Spring duro ~50MB + business validator) NO se cumple: Spring rechaza antes que el validator pueda producir mensaje i18n | `webapp/.../config/WebConfig.java:84` + docs/forms-and-validation.md "File upload — two layers of size limits" |
| 11 | MEDIA | C | Controlador `EditProductController.saveEdit` toma `status` de `product.getStatus()` y lo pasa al service, mientras que `updateStatus` es un endpoint separado — duplicación de paths para mutar status (incoherencia API) | `webapp/.../EditProductController.java:51-83` |
| 12 | MEDIA | B | `ProductServiceImpl.updateStatus` no rechaza transiciones inválidas (de DELETED no se valida, el toggle UI lo oculta pero el endpoint queda abierto) | `services/.../ProductServiceImpl.java:276-281` |
| 13 | BAJA | V | `${pageContext.request.contextPath}` en lugar de `<c:url>` en `edit-image-gallery` | `webapp/.../views/edit/editProduct.jsp:58` |
| 14 | BAJA | M | `ProductServiceImpl.updateProduct` hace branching complejo sobre tombstones y especiales sin tests cubriendo cada rama; "tombstone" no documentado como concepto del dominio | `services/.../ProductServiceImpl.java:212-272` |
| 15 | BAJA | M | `PriceServiceImpl.selectEffectivePrice` retorna el último de la lista cuando no hay candidate efectivo en lugar de `Optional.empty()` — fallback silencioso, error frágil | `services/.../PriceServiceImpl.java:86-95` |
| 16 | BAJA | S | `ImageController` privilegia 200 para imagen privada con `auth.isAuthenticated()` pero AnonymousAuthenticationToken cumple ese check; sin embargo `auth.getPrincipal() instanceof AuthUser` lo cubre — observación defensiva | `webapp/.../auth/ImageAccessHandler.java:34-39` |
| 17 | OBS ⚠️ | M | `existsById` queries `SELECT COUNT(p) FROM Product p WHERE p.id = :id` incluyendo productos `DELETED`, mientras que la mayoría de las queries excluyen DELETED — inconsistente | `persistence/.../ProductJpaDao.java:150-155` |
| 18 | OBS ⚠️ | T | `Product.equals/hashCode` por `id` solamente — soporta comparaciones en tests pero no compara estado; los tests deben tener cuidado (no es un bug per se) | `models/.../Product.java:146-156` |

---

## Detalle de hallazgos

### 1. ALTA — Sin validación de transición de estado en `updateStatus`
`ProductServiceImpl.updateStatus` (lines 276-281) actualiza el status sin chequear que la transición sea válida. Un usuario malicioso puede POST `/products/{id}/status` con `status=ACTIVE` para revivir un producto previamente marcado `DELETED`. El form `UpdateProductStatusForm` (lines 7-13) solo valida `@NotNull`. La JSP UI oculta el toggle cuando `status == DELETED` (`product-card.tag:163`) pero el endpoint queda abierto. **Justificación**: docs/domain-and-layering.md exige enforce de invariantes en el service. La devolución TP1 marca "transiciones de estado sin validación" como error grave.

**Fix**: agregar guards `if (current.getStatus() == DELETED && status != DELETED) throw new ForbiddenException(...)` o usar una máquina de transiciones explícita.

### 2. ALTA — Cero tests de business logic en service de producto/precio
`ProductServiceImpl` tiene lógica compleja en `createProduct`, `updateProduct` (manejo de tombstones, branching de precios), `validateSizeForCategory`, `computeRentPrice`. `PriceServiceImpl.getPriceBundle` deduplica por `priceFrom|priceTo`. **Justificación**: docs/testing.md "Si el service tiene lógica de negocio (validación, branching, mapeo, orquestación) hay que testearlo". Cátedra TP1 lo marca como error grave ("No tener tests").

**Fix**: agregar tests Mockito-only cubriendo happy paths + unhappy paths (size validation por category, ownership violation, transición de status, etc.).

### 3. ALTA — Doble check de ownership redundante
`EditProductController.saveEdit` llama `productService.getOwnedProduct(id, loggedUser.getId())` en la línea 57 antes de validar errores, y luego `ProductServiceImpl.updateProduct` (línea 219) lo invoca otra vez. El controller no necesita el resultado más que para re-render del view en caso de errores. Es una doble query a la DB innecesaria. **Justificación**: docs/anti-patterns.md "N+1 queries" / docs/guidelines.md "Data Access & Performance".

**Fix**: ejecutar `getOwnedProduct` solo en service (la línea 57 del controller debería usar `productService.getProductById` o cargar solo si `errors.hasErrors()`).

### 4. ALTA — Validación de imágenes vacía duplicada en service
`ProductServiceImpl.createProduct` (líneas 193-196) lanza `IllegalArgumentException` si `imageBytes` está vacío. Pero el validator `@RequiredNewImages(groups = PublishGroup.class)` en `PublishProductForm` (línea 36) ya cubre esto en la capa de form. La validación duplicada es síntoma de no confiar en el validator. **Justificación**: docs/forms-and-validation.md "Services may assume that input coming from forms is already validated".

**Fix**: borrar el check del service (líneas 193-196). Si se quiere defensiva, lanzar `IllegalStateException` con mensaje claro.

### 5. ALTA — Ausencia de test para `ImageJdbcDao`
Maneja write methods `createImage`, `createImages`, `createProtectedImage`, `grantAccess`, `deleteById`. Sin tests, `JdbcTestUtils.countRowsInTableWhere` no se ejerce. **Justificación**: docs/testing.md "todo test que escribe DEBE validar que la BD efectivamente cambió" — error grave.

### 6. ALTA — Ausencia de test para `ProductImagesJdbcDao`
Maneja write methods `addImages`, `removeFromProduct`, `setOrder`. Sin tests de persistencia. Misma justificación que #5.

### 7. MEDIA — Hardcoded HEX en JS dentro de JSP
`my-listings/products.jsp` líneas 120-156 y `products/detail.jsp` líneas 530-557 contienen `iconBg.style.background = '#fee2e2'`, `iconEl.style.color = '#dc2626'`, etc. **Justificación**: docs/guidelines.md "CSS Guidelines / Do NOT write CSS inside JSP files" — colores y fontSize hardcoded en JS escrito dentro de JSP equivalen a CSS-en-JSP. Adicionalmente colores HEX literales en lugar de tokens.

**Fix**: extraer a CSS classes (`.modal-icon--warning`, `.modal-icon--danger`) y solo togglar la clase desde JS.

### 8. MEDIA — JSON construido por concatenación EL en JSP
`detail.jsp:72` construye `specialPricesJson` con `<c:forEach>` + EL crudo (`{"from":"${sp.priceFrom}","to":"${sp.priceTo}","amount":"${sp.amount}"}`). Los valores son LocalDate/BigDecimal controlados por la app, por lo que hoy no hay XSS, pero si en el futuro alguien agrega un campo string (`label`, `note`) se introduce vector de inyección JSON sin escape. **Justificación**: docs/anti-patterns.md "DTOs sin builder ni `.fromModel()` / `.toDTO()`".

**Fix**: serializar en el controller con `ObjectMapper` y exponer `specialPricesJson` como modelo (ya se hace para `pausesJson` y `blockedDatesJson`).

### 9. MEDIA — `@ExistingProductId` declarado pero no usado
La annotation y su validator existen pero ninguna form-class la consume. Código muerto. **Justificación**: docs/anti-patterns.md "código no usado".

### 10. MEDIA — Limites de upload no implementan "dos capas"
`WebConfig.multipartResolver` setea `maxUploadSizePerFile = 10MB` y `maxUploadSize = 30MB`. El validator `@ValidProductImages` también marca `maxSizeMb = 10`. Esto hace que Spring rechace ANTES del validator (mismo límite). **Justificación**: docs/forms-and-validation.md sección "File upload — two layers of size limits" pide que Spring sea hard limit superior (≈50MB) y el validator el business limit (10MB) — distintos para que el validator pueda producir mensaje user-friendly antes de que Spring lance `MaxUploadSizeExceededException`.

**Fix**: subir Spring a 50MB y dejar el validator en 10MB.

### 11. MEDIA — Dos caminos para mutar status del producto
`EditProductController.saveEdit` pasa `product.getStatus()` (preservando el actual) al `updateProduct`. `EditProductController.updateStatus` (línea 85-103) es un endpoint dedicado. Tener dos rutas dificulta razonar la API. **Justificación**: docs/guidelines.md "Single Source of Truth".

**Fix**: que `updateProduct` no acepte status, y dejar `updateStatus` como único path.

### 12. MEDIA — `ProductServiceImpl.updateStatus` sin validación de transiciones
Ver #1. Lo separo como hallazgo MEDIA para diferenciar — el #1 es severo (revivir DELETED). Otras transiciones (ej. de ACTIVE→DELETED→ACTIVE en un mismo flujo) tampoco están validadas.

### 13. BAJA — `${pageContext.request.contextPath}` en lugar de `<c:url>`
`editProduct.jsp:58` usa `data-context-path="${pageContext.request.contextPath}"`. Según docs/views-and-jsp.md, `<c:url>` es el canónico; `${pageContext.request.contextPath}` es "menos malo pero válido". Observación de estilo.

### 14. BAJA — Lógica de "tombstones" compleja sin tests ni documentación
`ProductServiceImpl.updateProduct` (líneas 230-264) maneja "tombstones" (specials inserted to neutralise a deleted special, amount == old default). El comentario inline lo explica pero el concepto no aparece en `docs/` ni en `wiki/`. Es lógica frágil que necesita tests dedicados.

### 15. BAJA — Fallback silencioso en `selectEffectivePrice`
`PriceServiceImpl.selectEffectivePrice` (línea 93) retorna `prices.get(prices.size() - 1)` si el filtro encuentra cero candidatos. Esto es un fallback silencioso que enmascara invariantes — si un producto no tiene ningún precio que cubra la fecha pedida, debería devolver `Optional.empty()` para que el caller lo maneje. **Justificación**: docs/anti-patterns.md "Uso inconsistente de no existe".

### 16. BAJA — `ImageAccessHandler` defensivo OK
`resolveUserId` usa `auth.getPrincipal() instanceof AuthUser` (línea 35) lo cual ya excluye anónimos. La condición `auth == null || !auth.isAuthenticated()` es defensiva pero no estrictamente necesaria. No es un bug.

### 17. OBS ⚠️ — `existsById` incluye DELETED
`ProductJpaDao.existsById` (línea 150) cuenta TODOS los products. La mayoría de queries excluye `DELETED` (`findByIds`, `findByProvider`). Si `@ExistingProductId` se reactiva como validator de un `RentForm`, podría aceptar IDs de productos eliminados.

### 18. OBS ⚠️ — `Product.equals/hashCode` por ID
Comparación de identidad sólo. Aceptable para colecciones JPA pero los tests no pueden usar `assertEquals(expectedProduct, actualProduct)` para validar estado — deben comparar field-by-field. No es un bug.

---

## NO hallazgos

- CSRF disabled — explicitly excluded from scope.
- `application.properties` — excluded from scope.
- Scriptlets / `<%= %>` en JSPs del scope — no se encontraron.
- `SecurityContextHolder` en controllers/services del scope — no se encontraron.
- DAOs inyectados en validators — `ExistingProductIdValidator` y `ProductSizeForCategoryValidator` inyectan `ProductService` correctamente.
- `@Transactional` en DAOs — no se encontraron.
- `@PreAuthorize` mixto con `requestMatchers` — no se encontraron en los controllers del scope.
- Hardcoded URLs / credentials — no se encontraron en los archivos del scope.
- Manual ownership checks en controllers — no se encontraron (delegan al service).
- `c:if` con magic role string — no se encontraron en el scope.
- Inline `<style>` blocks en JSPs del scope — no se encontraron.
- `<%@ ...` scriptlets — no se encontraron.

---

## Resumen por severidad
- ALTA: 6
- MEDIA: 6
- BAJA: 4
- OBSERVACIÓN: 2

Total: 18 hallazgos.
