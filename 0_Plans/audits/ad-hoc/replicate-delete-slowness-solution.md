# Solución — "Duplicar y eliminar andan lento y crashean IntelliJ"

> Diagnóstico forense + fix de la lentitud al **duplicar** (replicar) una publicación y la falsa
> percepción de que **eliminar** es lento. Origen: auditoría overseer del 2026-06-03.
> Planes formales: [`products/fix-replicate-image-blob-heap.md`](../../products/fix-replicate-image-blob-heap.md)
> y [`persistence/plan_image-bytes-lazy.md`](../../persistence/plan_image-bytes-lazy.md).

---

## TL;DR

- **Eliminar NO era el problema.** Borrar un producto (provider o admin) es **un solo
  `UPDATE products SET status='DELETED'`** atómico — milisegundos. Lo que se percibía como "delete lento"
  es el render del redirect a `/my-listings` (que pide cada imagen a `/images/{id}` por separado).
- **Duplicar SÍ era el culpable.** `replicateProduct` cargaba **los bytes binarios de cada imagen del
  producto fuente al heap de la JVM** sólo para reinsertarlos. Con el tope de validación (7 imágenes ×
  10 MB) una sola réplica generaba **~280 MB transitorios** → el Jetty embebido de IntelliJ (heap chico,
  en debug) hacía `OutOfMemoryError` y arrastraba al IDE.
- **Fix #1:** copiar las imágenes **dentro de la base de datos** (columna→columna); los bytes nunca entran
  a la JVM.
- **Fix #2:** que abrir/cargar cualquier producto deje de traer los blobs de sus imágenes al heap
  (sólo se necesitan los ids para armar las URLs `/images/{id}`).

---

## 1. El síntoma

> "Duplicar y eliminar andan tan lento y le crashean IntelliJ."

El crash de IntelliJ + la lentitud apuntaban a **memoria**, no a UI. La app corre sobre Jetty embebido; si
el WAR hace OOM, la sesión de debug muere violentamente y el IDE queda inconsistente (o, si Jetty corre
dentro de la JVM del IDE, lo tira directamente).

## 2. Qué se descartó

| Hipótesis | Veredicto |
|---|---|
| `FetchType.EAGER` en cascada (Product/Image/Block/Review) | ❌ Falso — todos los `@ManyToOne` son `LAZY` |
| `cascade=ALL` / `orphanRemoval` arrastrando reviews/rents/blocks al borrar | ❌ Falso — no hay cascadas; el delete es soft-delete por columna |
| Loops N+1 en el delete | ❌ Falso — el delete es un único `UPDATE` |
| Modelo insertar-siempre de delivery spots | ❌ Ruido frente a blobs de 10 MB |
| **Imágenes binarias cargadas al heap al duplicar** | ✅ **Confirmado** |

## 3. Causa raíz — el loop de blobs en `replicateProduct`

`Image.bytes` es un `byte[]` mapeado **eager** (sin `@Lob`/lazy), y `getBytes()` hace `clone()`. El loop:

```java
for (final Long imageId : sourceImageIds) {
    imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes()));
}
```

Por cada imagen del fuente (hasta 7 × 10 MB):

1. `imageService.findById` → `em.find(Image.class, id)` → materializa el `byte[]` entero **en el heap** y
   lo retiene en el persistence context.
2. `img.getBytes()` → `clone()` → **otra** copia del array entero.
3. Esos bytes se pasan a `createProduct` → `createImages` → `new Image(null, bytes)` (otra copia) +
   `em.persist` (Hibernate retiene la entidad nueva con sus bytes).

**Pico simultáneo de memoria para una réplica de 7×10 MB:**

| Concepto | ~Tamaño |
|---|---|
| Persistence context — entidades `Image` fuente | 70 MB |
| `keptBytes` (List<byte[]>) | 70 MB |
| Persistence context — entidades `Image` nuevas (post-persist) | 70 MB |
| Buffers del driver JDBC | 70 MB |
| **Total transitorio** | **~280 MB** |

Sumado al heap normal + runtime de IntelliJ ⇒ OOM.

---

## 4. Fix #1 — Copiar imágenes en la BD, sin tocar el heap

### 4.1 Nuevo `ImageDao.copyImage` (in-DB, portable HSQLDB + PostgreSQL)

Se inserta un placeholder vacío para obtener el id por la vía JPA estándar (IDENTITY ⇒ INSERT inmediato)
y se copia el BLOB **columna→columna** con una `UPDATE … SET bytes = (SELECT …)`. Sin `RETURNING`, sin
`UPDATE…FROM`, sin recuperar generated-keys de un `INSERT…SELECT` — todo portable.

```java
// NUEVO — persistence/ImageJpaDao.java
private static final byte[] EMPTY_BYTES = new byte[0];

@Override
public Long copyImage(final Long sourceImageId) {
    final Image placeholder = new Image(null, EMPTY_BYTES);
    em.persist(placeholder);                       // id generado, sin bytes pesados
    final Long newId = placeholder.getId();
    em.createNativeQuery(
            "UPDATE images SET " +
            "bytes = (SELECT src.bytes FROM images src WHERE src.id = :sourceId), " +
            "protected = (SELECT src.protected FROM images src WHERE src.id = :sourceId) " +
            "WHERE id = :newId")                    // los bytes nunca salen de la BD
            .setParameter("sourceId", sourceImageId)
            .setParameter("newId", newId)
            .executeUpdate();
    em.detach(placeholder);                         // que el dirty-check no pise los bytes copiados
    return newId;
}
```

### 4.2 `replicateProduct` — antes vs. después

**ANTES** (`services/ProductServiceImpl.java`):

```java
final List<byte[]> keptBytes = new ArrayList<>();
if (sourceImageIds != null) {
    for (final Long imageId : sourceImageIds) {
        imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes())); // ← BLOBs al heap
    }
}
final List<byte[]> allImageBytes = new ArrayList<>(keptBytes);
if (newImageBytes != null) {
    allImageBytes.addAll(newImageBytes);
}
final Product newProduct = createProduct(
        providerId, title, description, locationId, condition,
        size, brand, gender, category, allImageBytes, price, currency, specialPrices,
        availabilityFrom, availabilityTo,
        deliverySpots != null ? deliverySpots : Collections.emptyList());
LOGGER.info("Product replicated sourceId={} newId={} providerId={}",
        sourceProductId, newProduct.getId(), providerId);
return newProduct;
```

**DESPUÉS:**

```java
final int keptCount = sourceImageIds != null ? sourceImageIds.size() : 0;
final int newCount  = newImageBytes  != null ? newImageBytes.size()  : 0;
if (keptCount + newCount == 0) {
    LOGGER.warn("Product replication rejected sourceId={} providerId={}: no images",
            sourceProductId, providerId);
    throw new MissingRequiredFieldException("images");
}

final Product shell = createProductShell(providerId, title, description, locationId, condition,
        size, brand, gender, category, price, currency, specialPrices, availabilityFrom,
        availabilityTo, deliverySpots != null ? deliverySpots : Collections.emptyList());

// Copia in-DB de las imágenes retenidas: los BLOBs nunca entran al heap.
if (keptCount > 0) {
    final List<Long> copiedImageIds = new ArrayList<>(keptCount);
    for (final Long sourceImageId : sourceImageIds) {
        copiedImageIds.add(imageService.copyImage(sourceImageId));   // ← UPDATE en la BD
    }
    productImageService.attachImageIds(shell.getId(), copiedImageIds);
}
// Sólo las imágenes recién subidas pasan por bytes (suele ser 0 al duplicar).
if (newCount > 0) {
    productImageService.addImages(shell.getId(), newImageBytes);
}

LOGGER.info("Product replicated sourceId={} newId={} providerId={} copiedImages={} newImages={}",
        sourceProductId, shell.getId(), providerId, keptCount, newCount);
return shell;
```

> Se extrajo `createProductShell(...)` (shell + availability + delivery spots + precios, sin imágenes),
> compartido por `createProduct` y `replicateProduct`, para no duplicar la orquestación.

### 4.3 `attachImageIds` (linkea por id, sin bytes)

```java
// NUEVO — services/ProductImageServiceImpl.java
@Override
@Transactional
public List<Long> attachImageIds(final Long productId, final List<Long> imageIds) {
    if (imageIds == null || imageIds.isEmpty()) return Collections.emptyList();
    final List<Image> idOnly = imageIds.stream()
            .map(id -> new Image(id, null))          // addImages sólo lee getId()
            .collect(Collectors.toList());
    productImageDao.addImages(productId, idOnly);
    return new ArrayList<>(imageIds);
}
```

### 4.4 Controller — no cargar el fuente en el happy path

**ANTES** (`webapp/ReplicateProductController.java`):

```java
final Product source = productService.getProductDetail(id);   // ← carga TODOS los blobs siempre
if (errors.hasErrors()) {
    return replicateView(source, id, form);
}
final Product newProduct = productService.replicateProduct( ... );
```

**DESPUÉS:**

```java
if (errors.hasErrors()) {
    // Sólo el path de error necesita el fuente, y id-only (la vista usa /images/{id}).
    final Product source = productService.getProductForForm(id);
    return replicateView(source, id, form);
}
final Product newProduct = productService.replicateProduct( ... );   // happy path: NO carga el fuente
```

---

## 5. Fix #2 — Que cargar un producto no traiga los blobs de sus imágenes

Aún tras el Fix #1, abrir el **detalle** de cualquier producto (`getProductDetail`/`getProductById`/
`findById`) cargaba los bytes de **todas** sus imágenes al heap — sólo para que la vista armara URLs
`/images/{id}`. El único consumidor real de los bytes es `ImageController` sirviendo **una** imagen.

La solución: que `findByProductId` devuelva imágenes **id-only**, igual que su hermano batch
`findByProductIds` (que ya lo hacía).

**ANTES** (`persistence/ProductImagesJpaDao.java`):

```java
public List<Image> findByProductId(final Long productId) {
    return em.createNativeQuery(
            "SELECT i.id, i.bytes, i.protected " +     // ← trae los BLOBs
            "FROM images i " +
            "JOIN product_images pi ON i.id = pi.image_id " +
            "WHERE pi.product_id = :productId " +
            "ORDER BY pi.position, pi.image_id", Image.class)
            .setParameter("productId", productId)
            .getResultList();
}
```

**DESPUÉS:**

```java
public List<Image> findByProductId(final Long productId) {
    // Id-only: la lista de imágenes del agregado se usa sólo para armar URLs /images/{id}.
    final List<Number> raw = em.createNativeQuery(
            "SELECT image_id FROM product_images WHERE product_id = :productId ORDER BY position, image_id")
            .setParameter("productId", productId)
            .getResultList();
    return raw.stream()
            .map(imageId -> new Image(imageId.longValue(), null))   // bytes = null
            .collect(Collectors.toList());
}
```

> Servir los bytes sigue siendo trabajo de `ImageController` → `ImageService.findViewableById` →
> `ImageDao.findById` (`em.find`, una imagen por request). Eso es correcto y necesario.

### Por qué NO `@Basic(fetch = LAZY)` sobre `Image.bytes`

Hibernate sólo honra el lazy de un `@Basic` con **bytecode enhancement** (plugin de build que instrumenta
todas las entidades → riesgo) y **aun así** habría que cambiar la misma query para no seleccionar `bytes`.
Más trabajo y más riesgo para el mismo resultado, con peligro de `LazyInitializationException` al acceder
los bytes fuera de sesión. Dividir la tabla `images` en metadata + blob exige migrar una tabla central
referenciada por `product_images`, `review_images`, `image_access`, `rents.payment_image_id` → blast
radius enorme. La solución a nivel query logra el objetivo sin schema change ni enhancement.

---

## 6. Impacto

| Operación | Antes | Después |
|---|---|---|
| Duplicar producto (7 img reutilizadas) | ~280 MB transitorios → **OOM/crash** | ~0 MB por imagen copiada (UPDATE en BD) |
| Abrir detalle de producto (N img) | N × tamaño-img al heap | sólo los ids |
| `getProductById` / `findById` | N × tamaño-img al heap | sólo los ids |
| Catálogo / listados | id-only (ya estaba bien) | sin cambios |
| Servir una imagen (`/images/{id}`) | 1 img al heap (correcto) | 1 img al heap (correcto) |
| Eliminar producto | `UPDATE status` atómico (nunca fue el problema) | sin cambios |

Resultado: ni duplicar ni ver/cargar productos vuelven a meter imágenes binarias en el heap, salvo al
servir una sola imagen.

## 7. Tests

- **`ImageJpaDaoTest.testCopyImage`** (nuevo) — write test que asienta estado de BD con `JdbcTestUtils`:
  id nuevo ≠ fuente, `bytes`/`protected` = fuente, fuente intacto. Valida la copia in-DB contra HSQLDB.
- **`ProductImagesJpaDaoTest.testFindByProductId*`** — sin cambios: ya asertaban sólo los **ids**, así que
  el cambio a id-only los deja verdes.
- Suite completa: **374 tests de persistencia + 368 de servicios en verde**, `BUILD SUCCESS`.

## 8. Archivos tocados

**Fix #1 (replicar):**
- `models/Image.java` — *(sin cambios; el placeholder usa el constructor existente)*
- `persistence-contracts/ImageDao.java` — `copyImage`
- `persistence/ImageJpaDao.java` — impl `copyImage`
- `service-contracts/ImageService.java` — `copyImage`
- `services/ImageServiceImpl.java` — delegate
- `service-contracts/ProductImageService.java` — `attachImageIds`
- `services/ProductImageServiceImpl.java` — impl `attachImageIds`
- `services/ProductServiceImpl.java` — `createProductShell` + `replicateProduct`
- `webapp/.../ReplicateProductController.java` — carga del fuente sólo en error
- `persistence/src/test/.../ImageJpaDaoTest.java` — `testCopyImage`

**Fix #2 (no cargar blobs en agregados):**
- `persistence/ProductImagesJpaDao.java` — `findByProductId` id-only
- `persistence-contracts/ProductImageDao.java` — Javadoc id-only
- `service-contracts/ProductImageService.java` — Javadoc id-only
- `services/ProductServiceImpl.java` — comentario stale corregido
