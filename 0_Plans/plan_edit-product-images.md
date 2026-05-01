# Plan — Edit de imágenes en publicaciones + cleanup de form helpers

## Context

Se hizo un refactor de los formularios de publicación: `PublishProductForm` ahora extiende `EditProductForm`. La idea es que `EditProductForm` sea la base con todos los campos comunes y las capacidades de procesamiento de imágenes, y `PublishProductForm` quede como una especialización mínima que solo agrega la regla "se requiere al menos una imagen al crear".

Hoy hay tres problemas:

1. **El procesamiento de imágenes está en el lugar equivocado.** Los campos `productImages` / `imageBytes` y el método `extractImages` viven en `PublishProductForm` (hijo). Eso impide que el flujo de edición use el mismo plumbing.
2. **El edit no soporta gestionar imágenes.** [editProduct.jsp:45-60](webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp#L45-L60) muestra las imágenes existentes como thumbnails estáticos. No hay forma de borrar, reordenar ni agregar nuevas. [ProductServiceImpl.updateProduct:110-112](services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java#L110-L112) solo agrega imágenes si vienen nuevas: nunca borra ni reordena.
3. **`PublicationFormInputHelper` quedó casi vacío** después de mover `extractImages` al form: solo le queda `normalizeOptionalText`. No justifica seguir existiendo como bean. Además el código actual del controller compilaría roto: [EditProductController:58](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java#L58) llama a `formInputHelper.extractImages(...)` que ya no existe en [PublicationFormInputHelper.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormInputHelper.java).

El resultado buscado: mover image processing al form padre, soportar delete/reorder/add en edit, eliminar `PublicationFormInputHelper`.

## Decisiones tomadas

- **Modelo de orden:** "existentes ordenadas + nuevas al final". El form expone `existingImageOrder: List<Long>` (IDs de las imágenes a conservar, en su orden final) y `productImages: List<MultipartFile>` (nuevas, anexadas al final). Cualquier ID actual del producto que no esté en `existingImageOrder` se borra. Sin interleaving entre nuevas y existentes.
- **Las imágenes que se conservan NO vuelven a subirse al server.** Solo viajan sus IDs en el campo `existingImageOrder` (un input hidden por imagen). Los `MultipartFile` solo se usan para imágenes nuevas. Esto evita re-subir blobs grandes y es lo que habilita el modelo de IDs.
- **Reorder con drag-and-drop**, replicando la UX del publish. El publish ya tiene drag-and-drop nativo con HTML5 (`dragstart`/`dragover`/`drop` sobre `.image-preview-card`) en [publish-form.js:35-160](webapp/src/main/webapp/assets/js/publish-form.js#L35-L160). El edit reusa la misma técnica: cards `draggable=true`, `moveTo(from, to)` que rebarja el array, y `removeAt(index)` para el botón eliminar. Sin librería externa.
- **Cero try/catch en controllers.** El `extractImages()` del form solo convierte multipart a bytes; si el `getBytes()` falla con `IOException`, lanza `ImageProcessingException` (RuntimeException, ya existe en [webapp/exception/ImageProcessingException.java](webapp/src/main/java/ar/edu/itba/paw/webapp/exception/ImageProcessingException.java)). El manejo se hace en [GlobalExceptionHandler.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java) — agregar un `@ExceptionHandler(ImageProcessingException.class)` que renderice una página de error genérica (`error/500` o una vista nueva `error/upload`). La validación de "al menos una imagen" sale completamente del `extractImages` y queda como `@RequiresAtLeastOneImage` (annotation), única responsable de reportar al BindingResult.
- **Borrado físico:** cuando se desvincula una imagen del producto, también se elimina de la tabla `images` si queda huérfana (no referenciada por otro producto, ni profile picture, ni payment proof). Reusa `ImageDao.isImageOfPublication` y `ImageDao.isProfilePicture` que ya existen.
- **`PublicationFormOptionsHelper`:** **fuera de alcance** de esta iteración. Se documenta como deuda al final del plan.

## Cambios por capa

### 1. Forms — mover image processing a `EditProductForm`

[webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java](webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java)

Agregar:

```java
@ValidProductImages
private List<MultipartFile> productImages = new ArrayList<>();

private List<Long> existingImageOrder = new ArrayList<>();

private List<byte[]> imageBytes;  // lazy, poblado por getImageBytes()
```

Métodos públicos: getters/setters de los dos campos nuevos, más:

- `List<byte[]> getImageBytes()` — lazy: si `imageBytes == null`, llama a `extractImages()` y cachea. Devuelve `imageBytes`.
- `private List<byte[]> extractImages()` — **única responsabilidad**: convertir cada `MultipartFile` no vacío a `byte[]`. No toca `BindingResult`, no valida mínimos, no devuelve listas vacías como sentinela. Si `MultipartFile.getBytes()` lanza `IOException`, hace `throw new ImageProcessingException("...", ex)`. Punto.

[webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java](webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java)

Queda mínimo:

```java
@ProductSizeForCategory
@RequiresAtLeastOneImage  // ver punto 2
public class PublishProductForm extends EditProductForm {
}
```

El campo `productImages` y todo lo demás queda heredado de `EditProductForm`.

### 2. Validación — separar "al menos 1 imagen" de la conversión a bytes

Crear annotation `@RequiresAtLeastOneImage` (class-level) en [webapp/validation/annotations/](webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/) y su validator en [webapp/validation/validators/](webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/).

La annotation se aplica a **ambos** forms:
- En `PublishProductForm`: el validator chequea `productImages.size() >= 1` (no hay imágenes existentes en publish).
- En `EditProductForm`: el validator chequea `existingImageOrder.size() + productImages.size() >= 1`. Cubre el caso "borraste todas las existentes y no subiste ninguna".

El validator detecta a cuál form se aplica y elige la regla. Implementación simple: `if (form instanceof EditProductForm edit) { count = edit.getExistingImageOrder().size() + edit.getProductImages().size(); }` y comparar contra 1. Como `PublishProductForm extends EditProductForm` y `existingImageOrder` está vacío en publish, la fórmula del Edit funciona también para Publish — el validator puede ser único y agnóstico al subtipo.

El error se ata al campo `productImages` con `addPropertyNode("productImages")` para que aparezca debajo del input correcto, siguiendo el patrón documentado en [CLAUDE.md](CLAUDE.md) (sección "Cross-field validation").

`ValidProductImages` (campo) sigue cubriendo formato/tamaño/cantidad máxima. `@RequiresAtLeastOneImage` (clase) cubre el mínimo y aplica a ambos forms.

### 2b. Manejo de `ImageProcessingException` (sin try/catch en controllers)

Agregar a [GlobalExceptionHandler.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java):

```java
@ExceptionHandler(ImageProcessingException.class)
@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public ModelAndView handleImageProcessing(final ImageProcessingException ex) {
    LOGGER.error("Failed to process uploaded image", ex);
    return new ModelAndView("error/500");
}
```

Reusa la vista `error/500` ya existente. No se requiere vista nueva. Si más adelante se quiere mensaje específico ("Hubo un problema al procesar tu imagen, intenta de nuevo"), se cambia el view name a `error/upload` y se crea esa JSP — fuera de alcance.

**Importante:** los controllers no hacen `try { form.getImageBytes(); } catch (...)`. Llaman a `form.getImageBytes()` directo y dejan que la excepción suba al advice.

### 3. Servicio — operación atómica de sincronización de imágenes

[service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java](service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java)

Agregar:

```java
void syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImageBytes);
```

Contrato: deja al producto con exactamente las imágenes de `existingOrder` (en ese orden) seguidas de `newImageBytes` (en ese orden). Atómico (`@Transactional`).

[services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java](services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java)

Implementación:

1. Leer IDs actuales del producto vía `productImageDao.findByProductId`.
2. Calcular `toDelete = currentIds - existingOrder` (anything actual que no aparezca en el orden).
3. `productImageDao.removeFromProduct(productId, toDelete)` — DELETE en `product_images`.
4. Para cada `imageId` en `toDelete`: si `!isImageOfPublication(imageId) && !isProfilePicture(imageId) && !isPaymentImage(imageId)` → `imageDao.deleteById(imageId)`. (Ver punto 5 para el chequeo de payment.)
5. `productImageDao.setOrder(productId, existingOrder)` — UPDATE positions.
6. Si `newImageBytes` no está vacío: crear `Image`s vía `imageService.createImage` y appendear con `productImageDao.addImages` (ya existe; auto-incrementa la posición).

[ProductServiceImpl.updateProduct](services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java#L93-L115) cambia su firma: en lugar de `List<byte[]> imageBytes`, recibe `List<Long> existingImageOrder, List<byte[]> newImageBytes`. Reemplaza el bloque de `addImages` por `productImageService.syncImages(productId, existingImageOrder, newImageBytes)`. **Esto rompe la firma del método** — actualizar los call sites (solo `EditProductController`).

### 4. Persistencia

[persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java](persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java)

Agregar:

- `void removeFromProduct(Long productId, Collection<Long> imageIds)` — DELETE FROM product_images WHERE product_id = ? AND image_id IN (...).
- `void setOrder(Long productId, List<Long> orderedImageIds)` — UPDATE position; recorre y emite UPDATE para cada imagen con su nuevo índice 0..n-1. Validación: todos los IDs deben pertenecer al producto (si no, lanzar excepción — es bug del caller).

[persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java](persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java)

Agregar:

- `void deleteById(Long imageId)` — DELETE FROM images WHERE id = ?.
- `boolean isPaymentImage(Long imageId)` — COUNT en `rents.payment_image_id` (la lógica equivalente ya está spread en `findRentParticipantsByPaymentImageId`; se puede extraer a este boolean simple).

Implementaciones JDBC en [persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java](persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java) y [persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java](persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java).

### 5. Controllers — eliminar `PublicationFormInputHelper`

[EditProductController.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java):

- Quitar el campo `formInputHelper` y su parámetro de constructor.
- En `editForm` (GET): después de `buildFormFromProduct`, popular `form.setExistingImageOrder(product.getImages().stream().map(Image::getId).toList())` para que el form arranque con el orden actual.
- En `saveEdit` (POST): reemplazar [línea 58](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java#L58) por `form.getImageBytes()`. Pasar `form.getExistingImageOrder()` y `form.getImageBytes()` al nuevo `updateProduct`.
- `formInputHelper.normalizeOptionalText(form.getBrand())` → reemplazar por `form.getBrand().trim()`. Para evitar NPE, mover el normalize adentro del getter del form: `EditProductForm.getBrand()` retorna `brand == null ? "" : brand.trim()`. Después los call sites quedan `form.getBrand()` directo.

[PublishProductController.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java):

- Mismo tratamiento: quitar `formInputHelper`, usar `form.getBrand()` ya normalizado.

[PublicationFormInputHelper.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormInputHelper.java) → **borrar el archivo**.

### 6. UI — `editProduct.jsp` con drag-and-drop

Reemplazar [el bloque de currentPhotos](webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp#L45-L60) por una grilla interactiva con la misma UX que el publish.

**Markup:** cada thumb es un `.image-preview-card draggable="true" data-image-id="${img.id}"` con un botón "X" para eliminar. Las clases CSS `image-preview-card--dragging` y `image-preview-card--dragover` ya existen en el CSS (las usa el publish), así que la apariencia visual del drag se reusa gratis.

**Hidden inputs:** un `<input type="hidden" name="existingImageOrder" />` por imagen conservada. El JS los regenera (en orden) cada vez que cambia el orden o se elimina una card. Spring bindea `name="existingImageOrder"` repetido a `List<Long>` en el form.

**JS nuevo:** [webapp/src/main/webapp/assets/js/edit-images.js](webapp/src/main/webapp/assets/js/edit-images.js).
- Replica `dragSrc`, `moveTo(from, to)`, `removeAt(index)` de [publish-form.js:35-160](webapp/src/main/webapp/assets/js/publish-form.js#L35-L160), pero opera sobre un array de **IDs** (`Number[]`), no de `File`s.
- Listeners `dragstart`/`dragend`/`dragover`/`dragleave`/`drop` con la misma lógica.
- Función `syncHiddenInputs()` que vacía el container y emite un `<input type="hidden" name="existingImageOrder" value="${id}">` por ID en el orden actual. Se llama después de cada `moveTo` y `removeAt`.
- Iniciar el array de IDs leyendo los `data-image-id` del DOM en `DOMContentLoaded`.

**Bloque "Add Photos":** sigue usando el tag existente `paw:product-images-section` (delega a `publish-form.js`). Las nuevas imágenes se anexan al final en el server, post-existing.

### 7. i18n

[webapp/src/main/resources/i18n/messages*.properties](webapp/src/main/resources/i18n/) — agregar claves:

- `validation.publishProductForm.productImages.required` (ya existe, reusarla para el nuevo `@RequiresAtLeastOneImage`).
- `edit.image.delete` para el botón "X" de eliminar de cada card.

## Eliminación de `PublicationFormInputHelper`

Una vez que `getBrand()` normaliza adentro y los controllers usan `form.getImageBytes()`, no quedan call sites. Borrar el archivo y quitar el parámetro de los constructors de los dos controllers.

## Archivos críticos

Modificar:
- [webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java](webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java)
- [webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java](webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java)
- [webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java)
- [webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java)
- [webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java](webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java) (agregar handler para `ImageProcessingException`)
- [services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java](services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java)
- [service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java](service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java)
- [service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java](service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java)
- [services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java](services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java)
- [persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java](persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java)
- [persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java](persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java)
- [persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java](persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java)
- [persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java](persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java)
- [webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp](webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp)
- [webapp/src/main/resources/i18n/messages_es.properties](webapp/src/main/resources/i18n/messages_es.properties) y `messages_en.properties`

Crear:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/RequiresAtLeastOneImage.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/RequiresAtLeastOneImageValidator.java`
- `webapp/src/main/webapp/assets/js/edit-images.js`

Borrar:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormInputHelper.java`

## Verificación

1. **Compila:** `mvn clean package` desde root. Sirve para detectar call sites rotos del cambio de firma de `updateProduct`.
2. **Tests de persistencia:** agregar a [persistence/src/test/](persistence/src/test/) tests para `ProductImagesJdbcDao.removeFromProduct` y `setOrder`, y para `ImageJdbcDao.deleteById` e `isPaymentImage`. Seguir el patrón AAA con `JdbcTestUtils.countRowsInTable` documentado en [CLAUDE.md](CLAUDE.md#persistence-tests).
3. **Tests de service:** agregar en [services/src/test/](services/src/test/) tests para `ProductImageServiceImpl.syncImages` con Mockito, cubriendo: solo borra, solo reordena, solo agrega, combinación de los tres. Verificar que `imageDao.deleteById` se llama solo cuando la imagen queda huérfana (mockear `isImageOfPublication`/`isProfilePicture`/`isPaymentImage`).
4. **Manual end-to-end:** `cd webapp && mvn jetty:run`, login, ir a `/my-listings`, click "Editar" en una publicación. Probar:
   - Reordenar imágenes con drag-and-drop → guardar → recargar la edición → orden persiste.
   - Verificar en DevTools → Network que el POST de edit **no contiene** los blobs de las imágenes existentes, solo sus IDs en `existingImageOrder`. Solo viajan bytes para imágenes nuevas.
   - Eliminar una imagen (botón X) → guardar → la imagen desaparece de `/products/{id}` y la fila en `images` ya no existe en DB (si solo era de ese producto).
   - Eliminar todas las existentes y subir 2 nuevas → guardar → el producto queda solo con las nuevas, en el orden subido.
   - Eliminar todas y no subir nuevas → el form rechaza con `@RequiresAtLeastOneImage` mostrando error debajo del campo `productImages`.
   - Sin tocar imágenes (solo cambio de título): guardar → no se crea ni borra ninguna imagen.
5. **Excepción de upload:** simular `IOException` en `extractImages` (mock o test unitario del form) → confirmar que sube como `ImageProcessingException` y el `GlobalExceptionHandler` la captura, devolviendo `error/500`. Confirmar que ningún controller hace try/catch.

## Deuda diferida

- **`PublicationFormOptionsHelper`:** definir nuevo home (probable: `webapp/src/main/java/ar/edu/itba/paw/webapp/view/PublicationFormOptionsBuilder.java` como `@Component`, o consolidar en un `@ControllerAdvice` que inyecte las opciones automáticamente). Decisión a tomar en una iteración aparte.
- **Vista específica de error de upload:** hoy `ImageProcessingException` cae en `error/500`. Si el feedback de usuario es importante, crear `error/upload.jsp` con copy específico ("Hubo un problema al procesar tu imagen, intenta de nuevo") y apuntar el handler ahí.
- **Cleanup de huérfanos histórico:** este plan solo borra al editar; las imágenes ya huérfanas en la DB siguen ahí. Un job de cleanup queda fuera de alcance.
- **Refactor del JS de imágenes:** `publish-form.js` y `edit-images.js` van a compartir la lógica de drag-and-drop. Si el código se duplica significativamente, extraer a un módulo común `image-reorder.js` que ambos usen. Hacer post-implementación cuando se vea el grado real de duplicación.
