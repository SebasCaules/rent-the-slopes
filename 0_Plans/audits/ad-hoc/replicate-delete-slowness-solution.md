# Solución — "Duplicar y eliminar andan lento y crashean IntelliJ"

> Diagnóstico forense + fix de la lentitud al **duplicar** (replicar) una publicación y la falsa
> percepción de que **eliminar** es lento. Origen: auditoría overseer del 2026-06-03.
> Planes formales: [`products/fix-replicate-image-blob-heap.md`](../../products/fix-replicate-image-blob-heap.md)
> y [`persistence/plan_image-bytes-lazy.md`](../../persistence/plan_image-bytes-lazy.md).
>
> **Este documento tiene el before/after de _cada_ archivo modificado en la solución** (§5).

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

`Image.bytes` es un `byte[]` mapeado **eager** (sin `@Lob`/lazy), y `getBytes()` hace `clone()`. El loop
original cargaba, por cada imagen del fuente (hasta 7 × 10 MB):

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

## 4. La estrategia

- **Fix #1 (duplicar):** copiar las imágenes retenidas con un `UPDATE images SET bytes = (SELECT …)`
  **columna→columna en la BD** — los bytes nunca salen del proceso de PostgreSQL/HSQLDB. Las imágenes
  recién subidas (del multipart) sí pasan por bytes (es inevitable; suele ser 0 al duplicar).
- **Fix #2 (ver/cargar):** `findByProductId` pasa a devolver imágenes **id-only** (igual que su hermano
  batch `findByProductIds`), así ningún agregado de `Product` vuelve a materializar blobs. Servir bytes
  queda sólo en `ImageController` vía `ImageDao.findById` (una imagen por request).

---

## 5. Cambios archivo por archivo (before / after)

### Fix #1 — Copiar imágenes en la BD

#### 5.1 `models/Image.java` — **sin cambios**

No se tocó. El placeholder de la copia reusa el constructor existente `new Image(null, bytes)`. Se evaluó
quitar el `clone()` defensivo de `getBytes()` y marcar `bytes` como `@Lob`/lazy, pero ambos se descartaron
(ver §7). El modelo queda intacto → blast radius mínimo.

#### 5.2 `persistence-contracts/ImageDao.java` — nuevo `copyImages`

**ANTES:**

```java
Image createImage(final byte[] bytes);
List<Image> createImages(final List<byte[]> bytes);
Image createProtectedImage(final byte[] bytes);
Optional<Image> findById(final Long id);
// grantAccess / hasAccess / deleteById / deleteByIds ...
```

**DESPUÉS** (se agrega el método; el resto igual):

```java
Image createImage(final byte[] bytes);
List<Image> createImages(final List<byte[]> bytes);
Image createProtectedImage(final byte[] bytes);

/**
 * Copia cada imagen a una fila nueva duplicando bytes + protected DENTRO de la BD — los BLOBs nunca
 * viajan al heap de la JVM. Devuelve los ids nuevos alineados posicionalmente con sourceImageIds.
 * Usado al replicar un producto. Input vacío/null ⇒ lista vacía.
 */
List<Long> copyImages(final List<Long> sourceImageIds);
```

#### 5.3 `persistence/ImageJpaDao.java` — impl `copyImages` + `private copyImage`

**ANTES** (no existía la copia; sólo `createImage`/`createImages`):

```java
@Primary
@Repository
public class ImageJpaDao implements ImageDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Image createImage(final byte[] bytes) {
        final Image image = new Image(null, bytes);
        em.persist(image);
        return image;
    }
    // ...
}
```

**DESPUÉS** (se agrega `EMPTY_BYTES`, `copyImages` y el helper `private copyImage`):

```java
@Primary
@Repository
public class ImageJpaDao implements ImageDao {

    // Placeholder payload inserted to obtain a generated id before the in-DB copy overwrites the bytes.
    private static final byte[] EMPTY_BYTES = new byte[0];

    @PersistenceContext
    private EntityManager em;

    @Override
    public Image createImage(final byte[] bytes) {
        final Image image = new Image(null, bytes);
        em.persist(image);
        return image;
    }

    @Override
    public List<Long> copyImages(final List<Long> sourceImageIds) {
        if (sourceImageIds == null || sourceImageIds.isEmpty()) {
            return Collections.emptyList();
        }
        final List<Long> newIds = new ArrayList<>(sourceImageIds.size());
        for (final Long sourceImageId : sourceImageIds) {
            newIds.add(copyImage(sourceImageId));      // loop en el DAO, no en el service
        }
        return newIds;
    }

    private Long copyImage(final Long sourceImageId) {
        // 1) Placeholder vacío ⇒ id generado por la vía JPA estándar (IDENTITY ⇒ INSERT inmediato).
        final Image placeholder = new Image(null, EMPTY_BYTES);
        em.persist(placeholder);
        final Long newId = placeholder.getId();
        // 2) Copia del BLOB columna→columna DENTRO de la BD. Portable HSQLDB + PostgreSQL: subconsultas
        //    escalares, sin RETURNING, sin UPDATE...FROM, sin recuperar generated-keys.
        em.createNativeQuery(
                "UPDATE images SET " +
                "bytes = (SELECT src.bytes FROM images src WHERE src.id = :sourceId), " +
                "protected = (SELECT src.protected FROM images src WHERE src.id = :sourceId) " +
                "WHERE id = :newId")
                .setParameter("sourceId", sourceImageId)
                .setParameter("newId", newId)
                .executeUpdate();
        // 3) Detach: el placeholder managed todavía tiene los bytes vacíos; sin detach el dirty-check
        //    podría pisar los bytes que acabamos de copiar a nivel BD.
        em.detach(placeholder);
        return newId;
    }
    // ...
}
```

#### 5.4 `service-contracts/ImageService.java` — nuevo `copyImages`

**ANTES:**

```java
Image createImage(byte[] bytes);
List<Image> createImages(List<byte[]> bytes);
Image createRestrictedImage(byte[] bytes, Long... grantedUserIds);
```

**DESPUÉS:**

```java
Image createImage(byte[] bytes);
List<Image> createImages(List<byte[]> bytes);

/**
 * Duplica cada imagen a una fila nueva copiando sus bytes dentro de la BD (los BLOBs nunca entran al
 * heap) y devuelve los ids nuevos en el mismo orden que sourceImageIds. Input vacío/null ⇒ lista vacía.
 */
List<Long> copyImages(List<Long> sourceImageIds);

Image createRestrictedImage(byte[] bytes, Long... grantedUserIds);
```

#### 5.5 `services/ImageServiceImpl.java` — delegate `copyImages`

**ANTES:** no existía. **DESPUÉS** (entre `createImages` y `createRestrictedImage`):

```java
@Override
@Transactional
public List<Long> copyImages(final List<Long> sourceImageIds) {
    if (sourceImageIds == null || sourceImageIds.isEmpty()) {
        return Collections.emptyList();
    }
    final List<Long> newIds = imageDao.copyImages(sourceImageIds);
    LOGGER.info("Images copied count={} sourceImageIds={} newImageIds={}",
            newIds.size(), sourceImageIds, newIds);
    return newIds;
}
```

#### 5.6 `service-contracts/ProductImageService.java` — nuevo `attachImageIds` (+ Javadoc en `findByProductId`, ver §5.12)

**ANTES:**

```java
List<Long> addImages(Long productId, List<byte[]> imageBytes);

List<Long> syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImageBytes);
```

**DESPUÉS:**

```java
List<Long> addImages(Long productId, List<byte[]> imageBytes);

/**
 * Linkea imágenes YA existentes (por id) a un producto, anexándolas al final y preservando el orden.
 * A diferencia de addImages NO crea filas ni toca los bytes — usado al replicar, donde las imágenes
 * fuente se copian a nivel BD (ImageService.copyImages) y acá sólo hace falta linkearlas.
 */
List<Long> attachImageIds(Long productId, List<Long> imageIds);

List<Long> syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImageBytes);
```

#### 5.7 `services/ProductImageServiceImpl.java` — impl `attachImageIds`

**ANTES:** no existía. **DESPUÉS** (después de `addImages`):

```java
@Override
@Transactional
public List<Long> attachImageIds(final Long productId, final List<Long> imageIds) {
    if (imageIds == null || imageIds.isEmpty()) return Collections.emptyList();
    // addImages sólo lee Image::getId, así que Images id-only (sin bytes) alcanzan para escribir las
    // filas de product_images en orden, sin cargar ningún BLOB.
    final List<Image> idOnly = imageIds.stream()
            .map(id -> new Image(id, null))
            .collect(Collectors.toList());
    productImageDao.addImages(productId, idOnly);
    return new ArrayList<>(imageIds);
}
```

#### 5.8 `services/ProductServiceImpl.java` — `createProduct` + nuevo `createProductShell`

Se extrajo la creación de las partes no-imagen a un helper compartido (sin duplicar la orquestación
entre `createProduct` y `replicateProduct`).

**ANTES** (`createProduct` con la creación del shell inline):

```java
final Product shell = productDao.createProduct(userId, title, description, locationId, condition,
        size, brand, gender, category, ProductStatus.ACTIVE);
shell.setAvailabilityOverride(availabilityFrom, availabilityTo);
deliverySpotService.syncDeliverySpots(shell.getId(),
        deliverySpots != null ? deliverySpots : Collections.emptyList());
priceService.createPrice(shell.getId(), price, currency, LocalDate.now(), null);
if (specialPrices != null) {
    for (final SpecialPriceDto sp : specialPrices) {
        priceService.createPrice(shell.getId(), sp.getAmount(), currency, sp.getPriceFrom(), sp.getPriceTo());
    }
}
productImageService.addImages(shell.getId(), imageBytes);
```

**DESPUÉS** (`createProduct` delega en `createProductShell`):

```java
final Product shell = createProductShell(userId, title, description, locationId, condition, size,
        brand, gender, category, price, currency, specialPrices, availabilityFrom, availabilityTo,
        deliverySpots);
productImageService.addImages(shell.getId(), imageBytes);
```

```java
// NUEVO helper privado, reusado por createProduct y replicateProduct
private Product createProductShell(final Long userId, final String title, final String description,
                                   final Long locationId, final Condition condition, final Size size,
                                   final String brand, final Gender gender, final Category category,
                                   final BigDecimal price, final Currency currency,
                                   final List<SpecialPriceDto> specialPrices,
                                   final LocalTime availabilityFrom, final LocalTime availabilityTo,
                                   final List<String> deliverySpots) {
    final Product shell = productDao.createProduct(userId, title, description, locationId, condition,
            size, brand, gender, category, ProductStatus.ACTIVE);
    shell.setAvailabilityOverride(availabilityFrom, availabilityTo);
    deliverySpotService.syncDeliverySpots(shell.getId(),
            deliverySpots != null ? deliverySpots : Collections.emptyList());
    priceService.createPrice(shell.getId(), price, currency, LocalDate.now(), null);
    if (specialPrices != null) {
        for (final SpecialPriceDto sp : specialPrices) {
            priceService.createPrice(shell.getId(), sp.getAmount(), currency, sp.getPriceFrom(), sp.getPriceTo());
        }
    }
    return shell;
}
```

#### 5.9 `services/ProductServiceImpl.java` — `replicateProduct` (el corazón del fix)

**ANTES** (loop que carga los BLOBs al heap):

```java
final Long providerId = productDao.findById(sourceProductId)
        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + sourceProductId))
        .getProviderId();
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

**DESPUÉS** (copia in-DB, sin bytes al heap; una sola llamada `copyImages`):

```java
final Long providerId = productDao.findById(sourceProductId)
        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + sourceProductId))
        .getProviderId();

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

// Copia in-DB de las imágenes retenidas: los BLOBs nunca entran al heap. Las copias primero (preservan
// el orden del fuente), después las recién subidas.
if (keptCount > 0) {
    final List<Long> copiedImageIds = imageService.copyImages(sourceImageIds);   // ← UPDATEs en la BD
    productImageService.attachImageIds(shell.getId(), copiedImageIds);
}
if (newCount > 0) {
    productImageService.addImages(shell.getId(), newImageBytes);
}

LOGGER.info("Product replicated sourceId={} newId={} providerId={} copiedImages={} newImages={}",
        sourceProductId, shell.getId(), providerId, keptCount, newCount);
return shell;
```

#### 5.10 `webapp/.../ReplicateProductController.java` — no cargar el fuente en el happy path

**ANTES:**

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

#### 5.11 `persistence/src/test/.../ImageJpaDaoTest.java` — `testCopyImages`

**ANTES:** no había test para la copia. **DESPUÉS** (constantes + write test batch de 2):

```java
private static final Long POPULATOR_IMAGE_ID = 2L;
private static final Long POPULATOR_IMAGE_ID_2 = 4L;
private static final String POPULATOR_IMAGE_BYTES_HEX  = "X'0A141E'";   // image id=2 (literal HSQLDB)
private static final String POPULATOR_IMAGE_2_BYTES_HEX = "X'040506'";  // image id=4

@Test
public void testCopyImages() {
    // 1. Arrange
    final List<Long> sourceImageIds = List.of(POPULATOR_IMAGE_ID, POPULATOR_IMAGE_ID_2);

    // 2. Exercise
    final List<Long> newImageIds = imageDao.copyImages(sourceImageIds);

    // 3. Assert
    Assertions.assertEquals(2, newImageIds.size());
    Assertions.assertFalse(newImageIds.contains(POPULATOR_IMAGE_ID));
    Assertions.assertFalse(newImageIds.contains(POPULATOR_IMAGE_ID_2));
    // cada fila nueva copia bytes + protected de su fuente, alineadas por posición
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
            "id = " + newImageIds.get(0) + " AND bytes = " + POPULATOR_IMAGE_BYTES_HEX + " AND protected = FALSE"));
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
            "id = " + newImageIds.get(1) + " AND bytes = " + POPULATOR_IMAGE_2_BYTES_HEX + " AND protected = FALSE"));
    // las filas fuente quedan intactas
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
            "id = " + POPULATOR_IMAGE_ID + " AND bytes = " + POPULATOR_IMAGE_BYTES_HEX + " AND protected = FALSE"));
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
            "id = " + POPULATOR_IMAGE_ID_2 + " AND bytes = " + POPULATOR_IMAGE_2_BYTES_HEX + " AND protected = FALSE"));
}
```

#### 5.12 `services/src/test/.../ProductServiceImplTest.java` — `@Mock ImageService` + 2 tests de `replicateProduct`

**ANTES:** no había `@Mock ImageService` (quedaba null en el `@InjectMocks`) ni tests de replicate.
**DESPUÉS:**

```java
@Mock private ImageService imageService;   // nuevo mock (lo inyecta @InjectMocks por tipo)
// import nuevo: ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException

@Test
public void testReplicateProductWhenSourceImagesPresentReturnsNewProduct() {
    // 1. Arrange
    final Long sourceProductId = PRODUCT_ID;
    final Long newProductId = 2L;
    final List<Long> sourceImageIds = List.of(100L, 101L);
    final List<Long> copiedImageIds = List.of(200L, 201L);
    final Product sourceShell = buildShell(sourceProductId, PROVIDER_ID);
    final Product newShell = buildShell(newProductId, PROVIDER_ID);
    Mockito.when(productDao.findById(sourceProductId)).thenReturn(Optional.of(sourceShell));
    Mockito.when(productDao.createProduct(Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
            Mockito.anyLong(), Mockito.any(), Mockito.any(), Mockito.anyString(), Mockito.any(), Mockito.any(),
            Mockito.any())).thenReturn(newShell);
    Mockito.when(priceService.createPrice(newProductId, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
            LocalDate.now(), null)).thenReturn(Mockito.mock(Price.class));
    Mockito.when(imageService.copyImages(sourceImageIds)).thenReturn(copiedImageIds);
    mockDeliverySpots();

    // 2. Exercise
    final Product result = productService.replicateProduct(sourceProductId, "[TITLE]", "[DESC]",
            TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
            sourceImageIds, Collections.emptyList(), DEFAULT_AMOUNT, DEFAULT_CURRENCY,
            Collections.emptyList(), null, null, Collections.emptyList());

    // 3. Assert
    Assertions.assertEquals(newProductId, result.getId());
}

@Test
public void testReplicateProductWhenNoImagesThrowsMissingRequiredFieldException() {
    // 1. Arrange
    final Long sourceProductId = PRODUCT_ID;
    final Product sourceShell = buildShell(sourceProductId, PROVIDER_ID);
    Mockito.when(productDao.findById(sourceProductId)).thenReturn(Optional.of(sourceShell));

    // 2. Exercise
    final Executable exercise = () -> productService.replicateProduct(sourceProductId, "[TITLE]", "[DESC]",
            TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
            Collections.emptyList(), Collections.emptyList(), DEFAULT_AMOUNT, DEFAULT_CURRENCY,
            Collections.emptyList(), null, null, Collections.emptyList());

    // 3. Assert
    Assertions.assertThrows(MissingRequiredFieldException.class, exercise);
}
```

> Sin `Mockito.verify` ni `AtomicReference` — el contrato se asserta por el **valor de retorno** del
> service (el producto nuevo) y por la **excepción** del unhappy path.

---

### Fix #2 — No materializar BLOBs al hidratar un `Product`

#### 5.13 `persistence/ProductImagesJpaDao.java` — `findByProductId` id-only

**ANTES** (traía los BLOBs):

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

**DESPUÉS** (id-only, mismo patrón que `findByProductIds`):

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

#### 5.14 `persistence-contracts/ProductImageDao.java` — Javadoc id-only en `findByProductId`

**ANTES:**

```java
void addImages(Long productId, List<Image> images);

List<Image> findByProductId(Long productId);
```

**DESPUÉS:**

```java
void addImages(Long productId, List<Image> images);

/**
 * Devuelve las imágenes del producto en orden como Image ID-ONLY (id seteado, bytes == null) — el
 * agregado las usa sólo para armar URLs /images/{id}, así que nunca se materializan los BLOBs. Para
 * servir los bytes de una imagen, usar ImageDao.findById(Long).
 */
List<Image> findByProductId(Long productId);
```

#### 5.15 `service-contracts/ProductImageService.java` — Javadoc id-only en `findByProductId`

(Mismo archivo que §5.6, segundo cambio.)

**ANTES:** `List<Image> findByProductId(Long productId);` (sin Javadoc).
**DESPUÉS:**

```java
/**
 * Devuelve las imágenes del producto en orden como Image ID-ONLY (id seteado, bytes == null). El
 * detalle/agregado las usa sólo para renderizar URLs /images/{id}, así que no carga ningún BLOB.
 * Servir los bytes es de ImageController vía ImageService.findViewableById (una imagen por request).
 */
List<Image> findByProductId(Long productId);
```

#### 5.16 `services/ProductServiceImpl.java` — comentario stale en `getProductForForm`

(Tercer cambio en este archivo; sólo el comentario, la lógica ya era id-only.)

**ANTES:**

```java
// Same hydration as getProductDetail (prices, delivery spots, availability override, rating),
// EXCEPT images: the edit/replicate form only reads Image::getId, so we hydrate the images
// id-only (id set, bytes null) via the metadata-only getImageIdsByProductId read instead of
// findByProductId (which loads every image BLOB). No image bytes are fetched here.
```

**DESPUÉS:**

```java
// Same hydration as getProductDetail (prices, delivery spots, availability override, rating).
// Images are hydrated id-only (id set, bytes null) via getImageIdsByProductId — the form only
// reads Image::getId. (getProductDetail also hydrates images id-only now via findByProductId, so
// neither path loads the image BLOBs; this method just builds the id-only list directly.)
```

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

## 7. Descartado (y por qué)

- **Compartir filas de `images` entre productos** (cero copia): inseguro — `syncImages` borra la fila de
  `images` global (`imageService.deleteByIds`) al quitar una imagen, rompería el otro producto.
- **`@Basic(fetch = LAZY)` sobre `Image.bytes`**: Hibernate sólo lo honra con *bytecode enhancement*
  (plugin que instrumenta todas las entidades → riesgo) y **aun así** habría que cambiar la query para no
  traer `bytes`. Más trabajo y más riesgo para el mismo resultado, con peligro de
  `LazyInitializationException`.
- **Dividir `images` en metadata + blob (`@OneToOne` LAZY)**: migración de una tabla central referenciada
  por `product_images`, `review_images`, `image_access`, `rents.payment_image_id` → blast radius enorme.
- **Quitar el `clone()` de `Image.getBytes()`**: micro-opt sobre el path de servir una imagen; cambia el
  contrato de inmutabilidad del modelo. Fuera de scope.
- **`INSERT … RETURNING id`** para la copia: no portable a HSQLDB (tests).

## 8. Tests

- **`ImageJpaDaoTest.testCopyImages`** (nuevo) — write test (batch de 2) que asienta estado de BD con
  `JdbcTestUtils`: ids nuevos ≠ fuentes, `bytes`/`protected` = fuente alineados por posición, fuentes
  intactos. Valida la copia in-DB contra HSQLDB.
- **`ProductServiceImplTest`** (2 nuevos, Mockito sin `verify`) — `replicateProduct` happy path
  (kept images → devuelve el producto nuevo) y unhappy (sin imágenes → `MissingRequiredFieldException`).
- **`ProductImagesJpaDaoTest.testFindByProductId*`** — sin cambios: ya asertaban sólo los **ids**, así que
  el cambio a id-only los deja verdes.
- Suite completa: **374 tests de persistencia + 370 de servicios en verde**, `BUILD SUCCESS`.

## 9. Archivos modificados

**Fix #1 (replicar) — código:**
- `persistence-contracts/ImageDao.java` — `copyImages` (§5.2)
- `persistence/ImageJpaDao.java` — impl `copyImages` + `private copyImage` + `EMPTY_BYTES` (§5.3)
- `service-contracts/ImageService.java` — `copyImages` (§5.4)
- `services/ImageServiceImpl.java` — delegate `copyImages` (§5.5)
- `service-contracts/ProductImageService.java` — `attachImageIds` (§5.6)
- `services/ProductImageServiceImpl.java` — impl `attachImageIds` (§5.7)
- `services/ProductServiceImpl.java` — `createProductShell` + `createProduct` + `replicateProduct` (§5.8, §5.9)
- `webapp/.../ReplicateProductController.java` — carga del fuente sólo en error (§5.10)

**Fix #1 — tests:**
- `persistence/src/test/.../ImageJpaDaoTest.java` — `testCopyImages` (§5.11)
- `services/src/test/.../ProductServiceImplTest.java` — `@Mock ImageService` + 2 tests (§5.12)

**Fix #2 (no cargar blobs en agregados):**
- `persistence/ProductImagesJpaDao.java` — `findByProductId` id-only (§5.13)
- `persistence-contracts/ProductImageDao.java` — Javadoc id-only (§5.14)
- `service-contracts/ProductImageService.java` — Javadoc id-only en `findByProductId` (§5.15)
- `services/ProductServiceImpl.java` — comentario stale corregido (§5.16)

**Sin cambios (pero evaluado):**
- `models/Image.java` (§5.1)

**Documentación (este chat):**
- `0_Plans/products/fix-replicate-image-blob-heap.md` — plan formal del Fix #1
- `0_Plans/persistence/plan_image-bytes-lazy.md` — plan formal del Fix #2
- `0_Plans/CATALOG.md` — registradas las 3 entradas (2 planes + este doc)
- `0_Plans/audits/ad-hoc/replicate-delete-slowness-solution.md` — **este documento**
