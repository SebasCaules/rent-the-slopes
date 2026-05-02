# Plan: edición de imágenes de producto

## Objetivo
Permitir al usuario reordenar, eliminar y agregar imágenes al editar un producto, de forma atómica y consistente.

## Alcance

Cuatro capas: persistencia → servicio → form/controller → UI. Más la corrección de normas de layering y validación.

---

## Capa 1: Persistencia

### `ProductImageDao` (persistence-contracts)
Métodos nuevos:
- `void removeFromProduct(Long productId, Collection<Long> imageIds)` — `DELETE FROM product_images WHERE product_id = ? AND image_id IN (...)`. Si `imageIds` vacío, no hace nada.
- `void setOrder(Long productId, List<Long> orderedImageIds)` — `UPDATE product_images SET position = ?` por índice. Si vacío, no hace nada.
- `List<Long> getImageIdsByProductId(Long productId)` — devuelve IDs actuales ordenados por posición.

### `ImageDao` (persistence-contracts)
Método nuevo:
- `void deleteById(Long imageId)` — `DELETE FROM images WHERE id = ?`.

### Implementaciones JDBC
- `ProductImagesJdbcDao`: implementa los tres métodos nuevos.
- `ImageJdbcDao`: implementa `deleteById`.

### Tests (`@Transactional @Rollback`, patrón AAA)
**`ProductImagesJdbcDaoTest`:**
- `testRemoveFromProductWhenSomeImagesExist`
- `testRemoveFromProductWhenEmptyListDoesNothing`
- `testSetOrderWhenImagesExist`

**`ImageJdbcDaoTest`:**
- `testDeleteByIdWhenImageExists`

---

## Capa 2: Servicio

### `ImageService` (service-contracts)
Método nuevo:
- `void deleteById(Long id)` — delega a `imageDao.deleteById`.

### `ImageServiceImpl`
Implementa `deleteById` con `@Transactional`.

### `ProductImageService` (service-contracts)
Método nuevo:
- `void syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImageBytes)`

### `ProductImageServiceImpl`
Implementación (`@Transactional`):
1. Obtener IDs actuales vía `productImageDao.getImageIdsByProductId`.
2. Calcular `toDelete = current − existingOrder`.
3. `productImageDao.removeFromProduct` si `toDelete` no vacío.
4. `productImageDao.setOrder` si `existingOrder` no vacío.
5. Crear imágenes nuevas vía `imageService.createImage` + `productImageDao.addImages`.
6. `imageService.deleteById` por cada ID en `toDelete` (al final, para no romper FK).

Nota: `ProductImageServiceImpl` NO inyecta `ImageDao` directamente — usa `imageService.deleteById`.

### `ProductService` / `ProductServiceImpl`
Firma de `updateProduct` extendida con `List<Long> existingImageOrder, List<byte[]> newImageBytes`.
Reemplaza el bloque de `addImages` por `productImageService.syncImages(...)`.

### Tests (Mockito, patrón AAA)
**`ProductImageServiceImplTest`:**
- `testSyncImagesWhenOnlyReorder`
- `testSyncImagesWhenSomeDeleted`
- `testSyncImagesWhenNewAdded`
- `testSyncImagesWhenAllDeletedAndNewAdded`

---

## Capa 3: Form y Controller

### `EditProductForm`
Extiende `PublishProductForm`. Agrega:
- `List<Long> existingImageOrder` — IDs a conservar en orden final.
- Anotación `@AtLeastOneImage(groups = EditGroup.class)` a nivel de clase.

### `PublishProductForm`
- Agrega `getImageBytes()` con extracción lazy de `productImages` → `byte[]`, lanzando `ImageProcessingException` ante fallo de IO.
- Anotación `@RequiredNewImages(groups = PublishGroup.class)` a nivel de clase.

### Validator groups (`webapp/validation/groups/`)
- `PublishGroup extends Default`
- `EditGroup extends Default`

Al extender `Default`, `@Validated(PublishGroup.class)` activa todas las constraints estándar más las del grupo `PublishGroup`.

### Validators (`webapp/validation/`)
- `@RequiredNewImages` / `RequiredNewImagesValidator`: falla si `productImages` no tiene ningún archivo no vacío. Error bindeado a `productImages`.
- `@AtLeastOneImage` / `AtLeastOneImageValidator`: falla si `existingImageOrder` vacío Y `productImages` sin archivos. Error bindeado a `productImages`.

### `EditProductController`
- GET: `buildFormFromProduct` popula `existingImageOrder` desde `product.getImages()`.
- POST: usa `@Validated(EditGroup.class)`; delega sin chequeos manuales de imágenes.

### `PublishProductController`
- POST: usa `@Validated(PublishGroup.class)`; delega sin chequeos manuales de imágenes.

### i18n
Claves ya presentes en los tres archivos de mensajes:
- `validation.publishProductForm.productImages.required`
- `validation.editProductForm.productImages.required`

---

## Capa 4: UI

### `editProduct.jsp`
Galería interactiva con drag-and-drop:
- Cards con `data-image-id` por cada imagen actual.
- Botón de eliminar por card.
- `<div id="existing-image-inputs">` donde JS inyecta los hidden inputs.
- Input `type="file"` para nuevas imágenes.
- `enctype="multipart/form-data"` en el form.

### `edit-images.js`
1. Inicialización: lee `data-image-id` → construye array `order`.
2. `syncHiddenInputs()`: reconstruye los `<input type="hidden" name="existingImageOrder">` en orden.
3. Drag-and-drop: `dragstart` / `dragover` / `drop` → reorganiza `order` y DOM, llama `syncHiddenInputs()`.
4. Eliminar: click en `.image-remove-btn` → saca ID de `order` y card del DOM, llama `syncHiddenInputs()`.
