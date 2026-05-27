# [T1] Eliminar `AtomicReference`/`AtomicInteger` × 19 en tests (reimplementa `Mockito.verify`) — CRÍTICA

> Auditor: General Audit V4. Severidad: **CRÍTICA**. Tiempo estimado: 4-6 h.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

19 tests entre `ProductServiceImplTest` (13) y `ReportServiceImplTest` (6) usan el patrón:

```java
final AtomicReference<T> captured = new AtomicReference<>();
Mockito.doAnswer(invocation -> {
    captured.set(invocation.getArgument(N));
    return null;
}).when(mock).method(...);
// ... exercise ...
Assertions.assertEquals(expected, captured.get());
```

Esto es **funcionalmente equivalente** a `Mockito.verify(mock).method(argThat(...))` o `ArgumentCaptor`. La cátedra lo cataloga como **error conceptual GRAVE** porque testea **implementación** (un método se invocó con esos argumentos) en lugar de **comportamiento observable** (el valor de retorno del service o el estado de la BD).

**La devolución TP1** explícitamente identificó este patrón en 4 tests de `ProductServiceImplTest` ("re-implementar `Mockito.verify`"). Hoy hay **19** instancias — 4 originales + 15 que aparecieron entre commits.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### Localizaciones exactas

**`ProductServiceImplTest.java`** (13 ocurrencias):
- Línea 342 (`persistedImages`) — `testCreateProductWhenHasImagesAddsImagesPersisted`
- Líneas 523-524 (`syncedOrder`, `syncedImages`) — `testUpdateProductWhenImagesProvidedSyncsOrderAndImages`
- Línea 714 (`forwarded`) — `testSearchCatalogWhen...`
- Línea 737 (`forwarded`) — `testSearchCatalogWhen...`
- Líneas 1112-1114 (`capturedNewStatus`, `capturedSnapshot`, `capturedExpected`) — `testUpdateStatusWhen...`
- Líneas 1188-1190 (3 más) — `testUpdateStatusWhen...`
- Línea 1217 (`capturedNewStatus`) — `testUpdateStatusWhen...`
- Línea 1236 (`capturedNewStatus`) — `testUpdateStatusWhen...`

**`ReportServiceImplTest.java`** (6 ocurrencias):
- Líneas 188-189 (`endReviewCalls`) — `testRejectReportWhenProductUnderReviewEndsReview`
- Líneas 215-218 (`forcePauseCalls`, `endReviewCalls`) — `testResolveReportWithPauseDoesNotCallEndReviewWhenProductActive`
- Líneas 443-444 (`pauseCalls`) — `testBulkResolve...`
- Líneas 479-480 (`pauseCalls`) — `testBulkResolve...`

### Ejemplo representativo

```java
// ProductServiceImplTest.java:342-360
@Test
public void testCreateProductWhenHasImagesAddsImagesPersisted() {
    // 1. Arrange
    final AtomicReference<List<byte[]>> persistedImages = new AtomicReference<>();
    Mockito.doAnswer(invocation -> {
        persistedImages.set(invocation.getArgument(1));
        return null;
    }).when(productImageService).addImages(PRODUCT_ID, imageBytes);
    Mockito.when(productDao.create(...)).thenReturn(product);

    // 2. Exercise
    final Product result = productService.createProduct(...);

    // 3. Assert
    Assertions.assertEquals(imageBytes, persistedImages.get());   // ← REIMPLEMENTA verify
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

Cada test debe transformarse en:
1. **Eliminar `AtomicReference`/`AtomicInteger` + `doAnswer`**.
2. **Assertar sobre el valor de retorno del método público** del service.
3. **Si el método es `void` o no tiene observable**: refactorizar el service para que retorne `boolean` / int / objeto creado.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Test que sí tiene retorno observable (caso fácil)

ANTES (ProductServiceImplTest.java:342):
```java
final AtomicReference<List<byte[]>> persistedImages = new AtomicReference<>();
Mockito.doAnswer(invocation -> {
    persistedImages.set(invocation.getArgument(1));
    return null;
}).when(productImageService).addImages(PRODUCT_ID, imageBytes);
// ... exercise ...
Assertions.assertEquals(imageBytes, persistedImages.get());
```

DESPUÉS:
```java
// El service ya tiene como contrato: "createProduct retorna el Product con los images"
final Product result = productService.createProduct(..., imageBytes);
Assertions.assertNotNull(result);
Assertions.assertEquals(imageBytes.size(), result.getImageCount());   // o similar
```

Si `Product` ya expone `getImages()` o `getImageCount()`, el test usa eso. Si no, ese es **un bug del modelo** (el contrato del service es opaco).

### Paso 4.2 — Test sobre métodos `void` (caso difícil)

Para tests como `testRejectReportWhenProductUnderReviewEndsReview` (que verifica que `productService.adminEndReview()` se invocó):

**Opción A — refactorizar `rejectReport` para retornar más info:**

ANTES:
```java
public void rejectReport(final Long reportId, final Long adminId) { ... }
```

DESPUÉS:
```java
public ReportRejectionResult rejectReport(final Long reportId, final Long adminId) {
    // ...
    return new ReportRejectionResult(reportId, endedReview, reactivatedProduct);
}
```

Test:
```java
final ReportRejectionResult r = reportService.rejectReport(reportId, adminId);
Assertions.assertTrue(r.didEndReview());   // observable de comportamiento
```

**Opción B — assertar contra el estado del producto** (si está reflejado en otro método del service):

```java
// La consecuencia de "endReview" es que el producto sale de UNDER_REVIEW.
// Lo verificamos consultando el producto:
final Product updated = productService.findById(productId).orElseThrow();
Assertions.assertEquals(ProductStatus.ACTIVE, updated.getStatus());
```

### Paso 4.3 — Test sobre forwarding de criteria (`testSearchCatalogWhen...`)

ANTES (líneas 714, 737):
```java
final AtomicReference<CatalogCriteria> forwarded = new AtomicReference<>();
Mockito.when(productDao.findByCriteria(Mockito.any())).thenAnswer(inv -> {
    forwarded.set(inv.getArgument(0));
    return Page.empty();
});
productService.searchCatalog(rawCriteria);
Assertions.assertEquals(rawCriteria.getQuery().trim(), forwarded.get().getQuery());
```

DESPUÉS — testear que el **comportamiento normalizado** es correcto:
```java
// Crear DAO mock que ya devuelve resultados normalizados; el test verifica que el service produce
// el output esperado cuando el input tiene espacios/orden inválidos.
Mockito.when(productDao.findByCriteria(Mockito.any())).thenReturn(expectedPage);
final Page<Product> result = productService.searchCatalog(rawCriteria);
Assertions.assertEquals(expectedPage.getContent(), result.getContent());
// + un test separado para `searchCatalog(criteriaConTrim)` con un mock que coincide
```

**Alternativa elegante:** mover la normalización a un método `static` (`CatalogCriteria.normalize(...)`) y testearlo aparte (test unitario puro, sin Mockito).

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 0 ocurrencias de AtomicReference/AtomicInteger en tests de service
grep -rn "AtomicReference\|AtomicInteger\|AtomicBoolean" services/src/test/java
# (esperado: vacío)

# 0 ocurrencias de doAnswer en tests de service
grep -rn "Mockito.doAnswer\|\.doAnswer(" services/src/test/java
# (esperado: vacío, salvo casos justificados)

mvn test -pl services
```

### 5.2 Pruebas manuales

No aplica (cambio interno a tests).

### 5.3 Tests a verificar

Cada uno de los 19 tests refactorizados debe seguir testeando algo significativo. Si un test queda sin asserts no triviales (e.g. `assertNotNull(result)`), ese test **no estaba testeando comportamiento — estaba testeando una llamada**, y se puede borrar.

## 6. RIESGOS Y EDGE CASES

- **Algunos tests pueden quedar sin assert significativo** después de la refactorización. Ese es un *smell* válido: el test no estaba testeando comportamiento, estaba duplicando lógica del service. **Conviene borrarlos** y, si hay business logic relevante sin cobertura, **agregar tests sobre el método real del service**.
- **Si el service no tiene observable**: ese es un *bug del API del service* — el contrato debería exponer información de qué hizo. La refactorización a `boolean` / DTO de resultado es una mejora del diseño.
- **`testSearchCatalogWhen...`** puede convertirse en un test del normalizador. Recomendable extraer `CatalogCriteria.normalize` como utility.

## 7. DEFINICIÓN DE HECHO

- [ ] 0 ocurrencias de `AtomicReference`/`AtomicInteger`/`AtomicBoolean` en `services/src/test/java/`.
- [ ] 0 ocurrencias de `Mockito.doAnswer` (excepto en casos justificados documentados).
- [ ] Cada uno de los 19 tests tiene un `Assertions.*` sobre **valor de retorno** o **estado consultado del service**.
- [ ] `mvn test -pl services` pasa.
- [ ] CHANGELOG documenta qué tests se borraron por no aportar value, y qué métodos del service se refactorizaron (firma) para retornar observable.
