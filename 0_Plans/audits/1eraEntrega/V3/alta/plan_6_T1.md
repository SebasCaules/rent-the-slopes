# [T1] Mockito.verify (15 ocurrencias) en ProductImageServiceImplTest — ALTA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **ALTA**. Tiempo estimado: 1.5 h.
> Dependencias: ninguna. Resuelve también **T2** (tests sin asserts) — ambos hallazgos comparten origen.

---

## 1. ANÁLISIS DE FALLA

`ProductImageServiceImplTest.java` contiene **15 llamadas a `Mockito.verify()`** distribuidas en 4 tests (`testSyncImagesWhenOnlyReorder`, `testSyncImagesWhenSomeDeleted`, `testSyncImagesWhenNewAdded`, `testSyncImagesWhenAllDeletedAndNewAdded`). Adicionalmente, **ninguno de los 4 tests tiene un `Assertions.*`** — el "Assert" es exclusivamente verify.

PAW_Directives §8 (Sprint 2 en adelante):
> *"PROHIBIDO `Mockito.verify()` y `Mockito.spy()` — validan implementación, no comportamiento."*

CLAUDE.md §Service Tests:
> *"No `Mockito.verify` — behavior is validated exclusively through `Assertions.*`."*

`directives_1era-entrega.md` §6.5:
> *"No dejar tests sin `assert`. Un test sin asserts pasa siempre — es ruido + falsa confianza."*

**El corrector descuenta directo** por cada `verify()` y por tests sin asserts. Es uno de los hallazgos más visibles de la entrega.

**Causa raíz**: `ProductImageServiceImpl.syncImages(...)` retorna `void`. Con un void method no hay manera de "assertear" sin verify(), salvo refactor.

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### Test problemático completo (4 tests, líneas 31-99)

```java
@Test
public void testSyncImagesWhenOnlyReorder() {
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L, 30L));

    productImageService.syncImages(1L, Arrays.asList(30L, 10L, 20L), Collections.emptyList());

    Mockito.verify(productImageDao, Mockito.never()).removeFromProduct(Mockito.any(), Mockito.any());
    Mockito.verify(productImageDao).setOrder(1L, Arrays.asList(30L, 10L, 20L));
    Mockito.verify(imageService, Mockito.never()).deleteById(Mockito.any());
}
// ... 3 tests más con la misma estructura
```

### Service que se testea (firma actual)

```java
// services/.../ProductImageServiceImpl.java
@Override
@Transactional
public void syncImages(final Long productId, final List<Long> existingOrder, final List<byte[]> newImages) {
    // 1. computar diff entre el orden actual en DB y existingOrder
    // 2. removeFromProduct para los que se sacaron
    // 3. addImages para los nuevos
    // 4. setOrder con el orden final
    // 5. imageService.deleteById para los huérfanos
}
```

### Caller del service

```java
// webapp/.../EditProductController.java
productImageService.syncImages(productId, form.getExistingImageIdsInOrder(), form.getNewImageBytes());
```

El caller solo necesita saber que la operación tuvo éxito; no usa el retorno (hoy es `void`).

---

## 3. OBJETIVOS DE INTERVENCIÓN

1. Cambiar la firma de `syncImages()` para retornar un objeto `ProductImageSyncResult` que describe qué se hizo (orden final, ids eliminados, ids agregados).
2. Reescribir los 4 tests para assertar sobre el resultado, sin `Mockito.verify`.
3. El caller del service ignora el retorno (no rompe nada).

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Crear `ProductImageSyncResult`

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/ProductImageSyncResult.java`

```java
package ar.edu.itba.paw.services.dto;

import java.util.Collections;
import java.util.List;

public final class ProductImageSyncResult {
    private final List<Long> finalOrder;
    private final List<Long> removedIds;
    private final List<Long> addedIds;

    public ProductImageSyncResult(final List<Long> finalOrder,
                                   final List<Long> removedIds,
                                   final List<Long> addedIds) {
        this.finalOrder = Collections.unmodifiableList(finalOrder);
        this.removedIds = Collections.unmodifiableList(removedIds);
        this.addedIds = Collections.unmodifiableList(addedIds);
    }

    public List<Long> getFinalOrder() { return finalOrder; }
    public List<Long> getRemovedIds() { return removedIds; }
    public List<Long> getAddedIds() { return addedIds; }
}
```

### Paso 4.2 — Cambiar firma del service

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java`

**ANTES:**

```java
void syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImages);
```

**DESPUÉS:**

```java
ProductImageSyncResult syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImages);
```

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java`

Modificar la implementación para devolver el resultado:

```java
@Override
@Transactional
public ProductImageSyncResult syncImages(final Long productId,
                                          final List<Long> existingOrder,
                                          final List<byte[]> newImages) {
    final List<Long> currentIds = productImageDao.getImageIdsByProductId(productId);
    final List<Long> removedIds = currentIds.stream()
            .filter(id -> !existingOrder.contains(id))
            .collect(Collectors.toList());
    final List<Long> addedIds = new ArrayList<>();

    if (!removedIds.isEmpty()) {
        productImageDao.removeFromProduct(productId, removedIds);
    }

    for (final byte[] bytes : newImages) {
        final Image newImage = imageService.createImage(bytes);
        addedIds.add(newImage.getId());
    }

    final List<Long> finalOrder = new ArrayList<>(existingOrder);
    finalOrder.addAll(addedIds);

    if (!finalOrder.isEmpty()) {
        productImageDao.setOrder(productId, finalOrder);
    }
    if (!addedIds.isEmpty()) {
        productImageDao.addImages(productId, addedIds.stream().map(Image::new).collect(Collectors.toList()));
        // (ajustar al contrato real de addImages)
    }
    for (final Long removedId : removedIds) {
        imageService.deleteById(removedId);
    }

    return new ProductImageSyncResult(finalOrder, removedIds, addedIds);
}
```

(El cuerpo de `syncImages` puede necesitar ajuste; lo importante es que retorne el `ProductImageSyncResult`.)

### Paso 4.3 — Reescribir los 4 tests sin verify()

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java`

**ANTES (test 1):**

```java
@Test
public void testSyncImagesWhenOnlyReorder() {
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L, 30L));

    productImageService.syncImages(1L, Arrays.asList(30L, 10L, 20L), Collections.emptyList());

    Mockito.verify(productImageDao, Mockito.never()).removeFromProduct(Mockito.any(), Mockito.any());
    Mockito.verify(productImageDao).setOrder(1L, Arrays.asList(30L, 10L, 20L));
    Mockito.verify(imageService, Mockito.never()).deleteById(Mockito.any());
}
```

**DESPUÉS:**

```java
@Test
public void testSyncImagesWhenOnlyReorder() {
    // 1. Arrange
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L, 30L));

    // 2. Exercise
    final ProductImageSyncResult result = productImageService.syncImages(
            1L, Arrays.asList(30L, 10L, 20L), Collections.emptyList());

    // 3. Assert
    Assertions.assertEquals(Arrays.asList(30L, 10L, 20L), result.getFinalOrder());
    Assertions.assertTrue(result.getRemovedIds().isEmpty());
    Assertions.assertTrue(result.getAddedIds().isEmpty());
}
```

**ANTES (test 2):**

```java
@Test
public void testSyncImagesWhenSomeDeleted() {
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L, 30L));

    productImageService.syncImages(1L, Arrays.asList(10L, 30L), Collections.emptyList());

    Mockito.verify(productImageDao).removeFromProduct(1L, Collections.singletonList(20L));
    Mockito.verify(productImageDao).setOrder(1L, Arrays.asList(10L, 30L));
    Mockito.verify(imageService).deleteById(20L);
}
```

**DESPUÉS:**

```java
@Test
public void testSyncImagesWhenSomeDeleted() {
    // 1. Arrange
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L, 30L));

    // 2. Exercise
    final ProductImageSyncResult result = productImageService.syncImages(
            1L, Arrays.asList(10L, 30L), Collections.emptyList());

    // 3. Assert
    Assertions.assertEquals(Arrays.asList(10L, 30L), result.getFinalOrder());
    Assertions.assertEquals(Collections.singletonList(20L), result.getRemovedIds());
    Assertions.assertTrue(result.getAddedIds().isEmpty());
}
```

**ANTES (test 3):**

```java
@Test
public void testSyncImagesWhenNewAdded() {
    final byte[] newBytes = new byte[]{9};
    final Image newImage = image(99L);
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L));
    Mockito.when(imageService.createImage(newBytes)).thenReturn(newImage);

    productImageService.syncImages(1L, Arrays.asList(10L, 20L), Collections.singletonList(newBytes));

    Mockito.verify(productImageDao, Mockito.never()).removeFromProduct(Mockito.any(), Mockito.any());
    Mockito.verify(productImageDao).setOrder(1L, Arrays.asList(10L, 20L));
    Mockito.verify(productImageDao).addImages(1L, Collections.singletonList(newImage));
    Mockito.verify(imageService, Mockito.never()).deleteById(Mockito.any());
}
```

**DESPUÉS:**

```java
@Test
public void testSyncImagesWhenNewAdded() {
    // 1. Arrange
    final byte[] newBytes = new byte[]{9};
    final Image newImage = image(99L);
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L));
    Mockito.when(imageService.createImage(newBytes)).thenReturn(newImage);

    // 2. Exercise
    final ProductImageSyncResult result = productImageService.syncImages(
            1L, Arrays.asList(10L, 20L), Collections.singletonList(newBytes));

    // 3. Assert
    Assertions.assertEquals(Arrays.asList(10L, 20L, 99L), result.getFinalOrder());
    Assertions.assertTrue(result.getRemovedIds().isEmpty());
    Assertions.assertEquals(Collections.singletonList(99L), result.getAddedIds());
}
```

**ANTES (test 4):**

```java
@Test
public void testSyncImagesWhenAllDeletedAndNewAdded() {
    final byte[] newBytes = new byte[]{7};
    final Image newImage = image(77L);
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L));
    Mockito.when(imageService.createImage(newBytes)).thenReturn(newImage);

    productImageService.syncImages(1L, Collections.emptyList(), Collections.singletonList(newBytes));

    Mockito.verify(productImageDao).removeFromProduct(1L, Arrays.asList(10L, 20L));
    Mockito.verify(productImageDao, Mockito.never()).setOrder(Mockito.any(), Mockito.any());
    Mockito.verify(productImageDao).addImages(1L, Collections.singletonList(newImage));
    Mockito.verify(imageService).deleteById(10L);
    Mockito.verify(imageService).deleteById(20L);
}
```

**DESPUÉS:**

```java
@Test
public void testSyncImagesWhenAllDeletedAndNewAdded() {
    // 1. Arrange
    final byte[] newBytes = new byte[]{7};
    final Image newImage = image(77L);
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L));
    Mockito.when(imageService.createImage(newBytes)).thenReturn(newImage);

    // 2. Exercise
    final ProductImageSyncResult result = productImageService.syncImages(
            1L, Collections.emptyList(), Collections.singletonList(newBytes));

    // 3. Assert
    Assertions.assertEquals(Collections.singletonList(77L), result.getFinalOrder());
    Assertions.assertEquals(Arrays.asList(10L, 20L), result.getRemovedIds());
    Assertions.assertEquals(Collections.singletonList(77L), result.getAddedIds());
}
```

### Paso 4.4 — Cleanup imports

Remover de `ProductImageServiceImplTest.java`:

```java
// estos quedan o se usan en when(...).thenReturn(...) — verificar:
import org.mockito.Mockito;
```

`Mockito` sigue usándose para `Mockito.when(...)` en `// 1. Arrange`. Solo no debe haber más `Mockito.verify`.

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# CERO occurrences de Mockito.verify
grep -n 'Mockito\.verify\|verify(\|Mockito\.spy\|spy(' services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java
# 0 matches

# Cada test tiene al menos 1 Assertions
grep -c 'Assertions\.' services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java
# >= 12 (3 asserts × 4 tests)

# Build verde
mvn clean compile && mvn test -pl services
```

### 5.2 Pruebas manuales

No aplica directamente — el comportamiento del editProduct flow no cambia. Smoke test:
1. Editar un producto, reordenar imágenes, agregar una nueva, eliminar otra → verificar que el orden persiste y las eliminadas desaparecen.

### 5.3 Tests adicionales (opcional)

Si se quiere cubrir más casos:

```java
@Test
public void testSyncImagesWhenEmptyProductAndNoNewReturnsEmpty() {
    Mockito.when(productImageDao.getImageIdsByProductId(1L)).thenReturn(Collections.emptyList());
    final ProductImageSyncResult result = productImageService.syncImages(
            1L, Collections.emptyList(), Collections.emptyList());
    Assertions.assertTrue(result.getFinalOrder().isEmpty());
    Assertions.assertTrue(result.getRemovedIds().isEmpty());
    Assertions.assertTrue(result.getAddedIds().isEmpty());
}
```

---

## 6. RIESGOS Y EDGE CASES

- **Caller en `EditProductController`** ignora el retorno hoy (es void). Después del fix puede ignorarlo igual o usarlo (e.g. log info "X images added, Y removed"). No rompe nada.
- **Otros tests del proyecto** que usen verify(): solo este archivo. (Verificado en grep `grep -rn 'Mockito\.verify\|verify(' services/src/test/java/`.)
- **Refactor del Impl**: el refactor del cuerpo de `syncImages` puede tener bugs sutiles (orden de operaciones, cuándo `addImages` antes/después de `setOrder`). Validar con un test manual edit-images.

---

## 7. DEFINICIÓN DE HECHO

- [ ] `ProductImageSyncResult` creado.
- [ ] `ProductImageService.syncImages` retorna `ProductImageSyncResult`.
- [ ] `ProductImageServiceImpl.syncImages` actualizado.
- [ ] 4 tests reescritos sin `Mockito.verify`, cada uno con `Assertions.*` reales.
- [ ] `grep 'Mockito.verify' services/src/test/` retorna 0 matches.
- [ ] `mvn clean compile && mvn test` verde.
- [ ] Smoke test manual de edit images pasa.
