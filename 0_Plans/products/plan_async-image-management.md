# Plan — Manejo asíncrono de imágenes en el formulario de edición

## Contexto

El flujo actual de edición de imágenes es **batch**: todos los cambios (subir, borrar, reordenar) se acumulan en el formulario y se envían junto con el guardado del producto. El problema es que la UI tiene que mantener un estado local consistente con lo que se va a enviar (campo `unifiedOrder`, `productImages` multipart), lo que complica el JS y obliga al servidor a procesar todo junto en una operación atómica grande.

El objetivo es cambiar a un modelo **siempre sincronizado**: cada operación sobre imágenes hace su propio request al momento de ocurrir. Al guardar el producto, las imágenes ya están comprometidas en la DB. El formulario de guardado solo maneja los campos de texto/precio/categoría.

**Estado actual del código relevante:**
- `EditProductForm` tiene `unifiedOrder: List<String>`, `productImages`, `@RequiresAtLeastOneImage`, `getImageBytes()` — todo esto desaparece del form de edición.
- `ProductService.updateProduct` recibe `List<String> unifiedOrder, List<byte[]> newImageBytes` — también desaparece.
- `ProductImageService.syncImages` hace el procesamiento batch — también desaparece del flujo de edit.
- `edit-images.js` sincroniza contra campos del form via hidden inputs y DataTransfer — se reescribe para usar `fetch`.

El flujo de **publicación** (`PublishProductForm`) es distinto: no tiene ID de producto todavía, por lo que sigue siendo batch. Ese flujo no se toca en este plan.

## Decisiones tomadas

- **Solo edit, no publish.** Publish sigue con el modelo batch actual. No existe una URL de producto hasta que se crea.
- **Persistencia inmediata.** Agregar/borrar/reordenar imágenes se persiste en el momento. Si el usuario cancela el edit de datos, las imágenes igual quedan modificadas. Esto es comportamiento estándar y aceptable (misma UX que GitHub, WordPress, etc.).
- **Un archivo por request de upload.** `POST /products/{id}/images` acepta un único archivo (no multipart multi-file). Si el usuario selecciona N archivos, el JS hace N requests en paralelo. Esto simplifica el servidor y permite mostrar el progreso por imagen.
- **Respuesta JSON mínima.** Solo los endpoints de imágenes devuelven JSON (`@ResponseBody`). El resto del controlador sigue siendo MVC clásico.
- **CSRF token en AJAX.** Spring Security tiene CSRF activo. El JS lee el token del campo hidden `_csrf` del formulario existente y lo envía como header `X-CSRF-TOKEN` en cada request de imagen.
- **DELETE/PUT nativos.** No se necesita `_method` override porque `fetch()` puede usar los métodos HTTP directamente. `HiddenHttpMethodFilter` solo aplica a forms HTML.
- **Reorder debounced.** El `PUT /order` se dispara con 400 ms de debounce después del último drag-end. No se llama durante el arrastre.
- **UX optimista para borrar y reordenar; pesimista para subir.** Upload: el card de preview aparece en estado "subiendo" y pasa a confirmar cuando el server responde. Borrar: el card se elimina visualmente de inmediato y se restaura si el request falla. Reordenar: el cambio visual es inmediato; si falla el PUT, se muestra un error inline sin revertir (el estado real puede resincronizarse con un reload).
- **Validación "al menos 1 imagen" en edit.** Se elimina de la form (no hay campos de imagen en el form de edit). Se agrega una comprobación en `updateProduct` del servicio: antes de actualizar, si el producto queda sin imágenes se lanza `IllegalStateException`. El cliente también deshabilita el botón "Guardar" si el tray queda vacío.
- **`syncImages` desaparece.** Se reemplaza por tres métodos finos: `addImage`, `removeImage`, `reorderImages`. El método `syncImages` (y los parámetros de imágenes de `updateProduct`) se eliminan.

## Cambios por capa

### 1. Nuevo controlador: `ProductImageController`

**Archivo:** `webapp/.../controller/ProductImageController.java` (nuevo)

Tres endpoints, todos requieren que el usuario sea owner del producto (via `productService.getOwnedProduct`):

```java
@Controller
@RequestMapping("/products/{id}/images")
public class ProductImageController {

    // POST /products/{id}/images — sube una imagen
    // Consumes: multipart/form-data, campo "imageFile" (MultipartFile)
    // Produces: application/json
    // Respuesta 201: {"id": 123, "url": "/images/123", "position": 4}
    // Errores: 400 (archivo inválido), 403 (no es el dueño), 404 (producto)
    @RequestMapping(method = RequestMethod.POST, produces = "application/json")
    @ResponseBody
    public ResponseEntity<ProductImageDto> addImage(
            @PathVariable("id") Long productId,
            @RequestParam("imageFile") MultipartFile imageFile,
            @ModelAttribute("loggedUser") User loggedUser)

    // DELETE /products/{id}/images/{imageId}
    // Respuesta 204 No Content
    @RequestMapping(value = "/{imageId}", method = RequestMethod.DELETE)
    @ResponseBody
    public ResponseEntity<Void> removeImage(
            @PathVariable("id") Long productId,
            @PathVariable("imageId") Long imageId,
            @ModelAttribute("loggedUser") User loggedUser)

    // PUT /products/{id}/images/order
    // Body: application/json → [123, 456, 789]  (lista de IDs en orden final)
    // Respuesta 204 No Content
    @RequestMapping(value = "/order", method = RequestMethod.PUT,
                    consumes = "application/json")
    @ResponseBody
    public ResponseEntity<Void> reorderImages(
            @PathVariable("id") Long productId,
            @RequestBody List<Long> orderedIds,
            @ModelAttribute("loggedUser") User loggedUser)
}
```

Cada método:
1. Llama `productService.getOwnedProduct(productId, loggedUser.getId())` — si no es owner, lanza `ForbiddenException` (ya manejada por `GlobalExceptionHandler` → 403).
2. Llama al método correspondiente de `ProductImageService`.
3. Devuelve el `ResponseEntity` apropiado.

No hay try/catch: `ImageProcessingException` sube al `GlobalExceptionHandler` que ya maneja → 500. `ForbiddenException` → 403. `ResourceNotFoundException` → 404.

**DTO:** `webapp/.../controller/ProductImageDto.java` (nuevo, simple POJO)

```java
public class ProductImageDto {
    private Long id;
    private String url;
    private Integer position;
    // constructor + getters
}
```

### 2. Service — nuevos métodos finos + eliminar `syncImages`

**`ProductImageService.java`** (service-contracts):

Agregar:
```java
Image addImage(Long productId, byte[] bytes);
void removeImage(Long productId, Long imageId);
void reorderImages(Long productId, List<Long> orderedIds);
```

Eliminar: `syncImages`.

**`ProductImageServiceImpl.java`**:

```java
@Transactional
public Image addImage(Long productId, byte[] bytes) {
    final Image image = imageService.createImage(bytes);
    productImageDao.addImages(productId, List.of(image));
    return productImageDao.findByProductId(productId).stream()
            .filter(i -> i.getId().equals(image.getId()))
            .findFirst().orElseThrow();
    // el findByProductId ya devuelve la posición actualizada
}

@Transactional
public void removeImage(Long productId, Long imageId) {
    productImageDao.removeFromProduct(productId, List.of(imageId));
    if (!imageDao.isImageOfPublication(imageId)
            && !imageDao.isProfilePicture(imageId)
            && !imageDao.isPaymentImage(imageId)) {
        imageDao.deleteById(imageId);
    }
}

@Transactional
public void reorderImages(Long productId, List<Long> orderedIds) {
    productImageDao.setOrder(productId, orderedIds);
}
```

Eliminar `syncImages`. Mantener `addImages` (lo usa el flujo de publish via `createProduct`).

### 3. Service — simplificar `updateProduct`

**`ProductService.java`** (service-contracts):

```java
// Antes:
Product updateProduct(..., List<String> unifiedOrder, List<byte[]> newImageBytes, ...);

// Después:
Product updateProduct(..., BigDecimal price, Currency currency, ProductStatus status);
// (sin parámetros de imagen)
```

**`ProductServiceImpl.java`**:

- Eliminar los parámetros `unifiedOrder` y `newImageBytes`.
- Eliminar la llamada `productImageService.syncImages(...)`.
- Agregar comprobación: si `productImageService.findByProductId(productId).isEmpty()` → `throw new IllegalStateException("Product must have at least one image")`. (Se puede hacer más adelante con excepción propia.)

### 4. Forms — limpiar `EditProductForm`, mover lógica a `PublishProductForm`

**`EditProductForm.java`**:

- Eliminar: `productImages`, `unifiedOrder`, `imageBytes`, `getImageBytes()`, `extractImages()`.
- Eliminar imports de `MultipartFile`, `IOException`, `ImageProcessingException`, `ValidProductImages`, `RequiresAtLeastOneImage`.
- Eliminar la anotación `@RequiresAtLeastOneImage` de la clase.
- El form queda solo con los campos de datos del producto (title, description, price, currency, location, category, brand, size, gender, condition) y su validación.

**`PublishProductForm.java`**:

Deja de ser vacío y adquiere los campos de imagen + validaciones:

```java
@ProductSizeForCategory
@RequiresAtLeastOneImage
public class PublishProductForm extends EditProductForm {

    @ValidProductImages
    private List<MultipartFile> productImages = new ArrayList<>();

    private List<byte[]> imageBytes;  // lazy

    public List<byte[]> getImageBytes() { /* extractImages() */ }
    private List<byte[]> extractImages() { /* igual que antes */ }

    // getters/setters para productImages
}
```

**`RequiresAtLeastOneImageValidator.java`**:

Ahora solo se aplica sobre `PublishProductForm` (o `EditProductForm`, pero como `EditProductForm` ya no tiene la anotación, en la práctica solo aplica a `PublishProductForm`). Simplificar la lógica:

```java
// Validar solo productImages (no hay unifiedOrder en el flujo de publish)
long newCount = form.getProductImages().stream()
        .filter(f -> f != null && !f.isEmpty())
        .count();
return newCount >= 1;
```

### 5. Controller — simplificar `EditProductController`

**`EditProductController.java`**:

- `saveEdit`: quitar `form.getUnifiedOrder()` y `form.getImageBytes()` de la llamada a `updateProduct`.
- `buildFormFromProduct`: quitar `form.setUnifiedOrder(...)`.
- El form no tiene campos de imagen: no hace falta poblar nada.
- El `@Valid` en el POST sigue validando los campos de datos (title, description, etc.) pero ya no valida imágenes.

```java
productService.updateProduct(
    id, loggedUser.getId(),
    form.getTitle().trim(), form.getDescription().trim(),
    form.getLocation(), form.getCondition(), form.getSize(),
    form.getBrand(), form.getGender(), form.getCategory(),
    form.getPrice(), form.getCurrency(), product.getStatus()
);
```

### 6. Controller — `GlobalExceptionHandler`

Para los endpoints JSON del `ProductImageController`, los handlers existentes que devuelven `ModelAndView` también se ejecutarán. Esto es correcto para 403 y 404. Para que devuelvan JSON en lugar de un `ModelAndView`, hay dos opciones:

**Opción A (recomendada, mínimo cambio):** Agregar un check `Accept: application/json` en los handlers existentes:

```java
@ExceptionHandler(ResourceNotFoundException.class)
public Object handle404(final ResourceNotFoundException ex,
                        final HttpServletRequest request) {
    if ("application/json".equals(request.getHeader("Accept"))) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "not found"));
    }
    return new ModelAndView("error/404");
}
```

**Opción B:** Anotar `ProductImageController` con `@RestController` y usar `produces = "application/json"` en todos sus mappings. Spring elegirá el handler de `@ExceptionHandler` adecuado si el `GlobalExceptionHandler` también tiene `produces = "application/json"` en los handlers relevantes.

El plan recomienda la **Opción A** como la más explícita y compatible con el resto del código.

Para `ImageProcessingException` (ya existe el handler → 500): se puede extender para devolver JSON también.

### 7. UI — `editProduct.jsp`

- Eliminar el `<input type="hidden" id="unified-submit-files" name="productImages">` y el `<input type="file" id="unified-file-picker">` del markup.
- Eliminar el botón "Agregar fotos" hard-codeado en el JSP — pasa a ser generado por el JS (o puede quedar en JSP, ver punto siguiente).
- El `<form:form>` queda solo con los campos de datos; el `enctype="multipart/form-data"` se puede quitar (ya no hay file inputs).
- El `<div id="unified-images-grid">` sigue igual: render inicial server-side de las imágenes existentes. El JS lo lee y toma el control.
- El `<div id="unified-images-hidden">` ya no es necesario (hidden inputs de unifiedOrder se van).
- Agregar en el JSP un div con los datos que el JS necesita:

```jsp
<div id="image-manager-config"
     data-product-id="${productId}"
     data-images-base="${imagesBaseUrl}"
     data-delete-label="${editImageDelete}"
     data-drag-label="${editPhotoAlt}"
     data-add-label="${editPhotosAdd}"
     data-max="7"
     hidden>
</div>
```

- Reemplazar la sección de fotos por:

```jsp
<paw:form-section title="${editSectionPhotos}" description="${editPhotosDesc}">
    <div id="unified-images-grid" class="image-preview-grid" style="display: grid;">
        <c:forEach var="img" items="${publication.images}">
            <div class="image-preview-card" draggable="true" data-image-id="${img.id}">
                <div class="image-preview-card__thumb-wrap">
                    <c:url var="thumbUrl" value="/images/${img.id}"/>
                    <img class="image-preview-card__thumb" src="${thumbUrl}" alt="${editPhotoAlt}" />
                </div>
            </div>
        </c:forEach>
    </div>
    <div id="image-error-msg" class="publish-field__error" style="display:none"></div>
    <%-- El botón "Agregar" y el file input son inyectados por edit-images.js --%>
</paw:form-section>
```

- Para la validación "al menos 1 imagen" en el cliente: el JS deshabilita el `[type=submit]` cuando el tray está vacío, y lo re-habilita cuando hay al menos una imagen.

### 8. JS — reescritura de `edit-images.js`

El JS pasa de gestionar `hidden inputs` + `DataTransfer` a hacer `fetch` calls.

**Estado del módulo:**

```javascript
var items = []; // {type:'existing'|'uploading'|'error', id:Long|null, objectUrl:String|null}
// - 'existing': imagen confirmada en servidor, id = su Long id
// - 'uploading': upload en curso, id = null, objectUrl = preview local
// - 'error': upload falló, se puede reintentar o descartar
```

**Operaciones y sus requests:**

```javascript
// Agregar imagen
function addImage(file) {
    const item = {type: 'uploading', id: null, objectUrl: URL.createObjectURL(file), file};
    items.push(item);
    render();
    uploadFile(file, item);  // async fetch
}

function uploadFile(file, item) {
    const fd = new FormData();
    fd.append('imageFile', file);
    fetch('/products/' + productId + '/images', {
        method: 'POST',
        headers: { 'X-CSRF-TOKEN': csrfToken },
        body: fd
    })
    .then(r => r.ok ? r.json() : Promise.reject(r))
    .then(data => {
        item.type = 'existing';
        item.id = data.id;
        URL.revokeObjectURL(item.objectUrl);
        item.objectUrl = null;
        render();
        syncSaveButton();
    })
    .catch(() => {
        item.type = 'error';
        render();
    });
}

// Borrar imagen (optimista)
function removeImage(index) {
    const item = items.splice(index, 1)[0];
    render();
    syncSaveButton();
    if (item.type !== 'existing') return; // si estaba subiendo, solo descartamos localmente
    fetch('/products/' + productId + '/images/' + item.id, {
        method: 'DELETE',
        headers: { 'X-CSRF-TOKEN': csrfToken }
    })
    .catch(() => {
        items.splice(index, 0, item);  // restaurar
        render();
        syncSaveButton();
        showError('No se pudo eliminar la imagen. Intentá de nuevo.');
    });
}

// Reordenar (debounced)
var reorderTimer = null;
function onReorder() {
    clearTimeout(reorderTimer);
    reorderTimer = setTimeout(pushOrder, 400);
}

function pushOrder() {
    const ids = items.filter(i => i.id).map(i => i.id);
    fetch('/products/' + productId + '/images/order', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrfToken },
        body: JSON.stringify(ids)
    })
    .catch(() => showError('No se pudo guardar el orden. Intentá de nuevo.'));
}
```

**Leer CSRF token:**
```javascript
var csrfToken = (document.querySelector('input[name="_csrf"]') || {}).value || '';
```

El form de edit tiene `<form:form>` que incluye `_csrf` automáticamente.

**`syncSaveButton`:** deshabilita el `[type=submit]` si todos los `items` de tipo `existing` son 0, o si hay alguno en `uploading` (evita guardar mientras hay uploads pendientes).

**`showError(msg)`:** escribe `msg` en `#image-error-msg` y lo muestra. El área de error se limpia cuando hay una nueva operación exitosa.

**File picker:** el JS inyecta en el DOM (después del grid) un `<input type="file" multiple accept="image/*">` oculto y un `<button type="button">Agregar fotos</button>` que hace click en el input. Esto mantiene el JSP más limpio.

### 9. Tests de servicio a agregar

En `services/src/test/.../ProductImageServiceImplTest.java` (nuevo):

- `testAddImageWhenProductExists` — verifica que crea la imagen y llama `addImages` en el DAO.
- `testRemoveImageWhenOrphanThenDeletesFromImages` — mock de `isImageOfPublication=false`, `isProfilePicture=false`, `isPaymentImage=false` → `deleteById` se llama.
- `testRemoveImageWhenNotOrphanThenKeepsImage` — alguno de los checks es true → `deleteById` no se llama.
- `testReorderImages` — verifica que delega en `productImageDao.setOrder`.

Seguir el patrón AAA con Mockito, sin `verify`, assertions sobre retornos o efectos.

En `ProductServiceImplTest.java`: actualizar los dos `updateProduct` calls para quitar `Collections.emptyList(), Collections.emptyList()` (los dos parámetros de imagen).

## Archivos críticos

Crear:
- `webapp/.../controller/ProductImageController.java`
- `webapp/.../controller/ProductImageDto.java`
- `services/src/test/.../ProductImageServiceImplTest.java`

Modificar:
- `webapp/.../form/EditProductForm.java` — quitar campos de imagen
- `webapp/.../form/PublishProductForm.java` — mover campos de imagen aquí
- `webapp/.../validation/validators/RequiresAtLeastOneImageValidator.java` — simplificar a solo `productImages`
- `service-contracts/.../ProductImageService.java` — reemplazar `syncImages` por 3 métodos finos
- `services/.../ProductImageServiceImpl.java` — implementar 3 métodos
- `service-contracts/.../ProductService.java` — quitar params de imagen de `updateProduct`
- `services/.../ProductServiceImpl.java` — simplificar `updateProduct`
- `webapp/.../controller/EditProductController.java` — simplificar llamada a `updateProduct`
- `webapp/.../controller/GlobalExceptionHandler.java` — manejar JSON para endpoints de imagen (Opción A)
- `webapp/.../WEB-INF/views/edit/editProduct.jsp` — limpiar campos de imagen del form
- `webapp/assets/js/edit-images.js` — reescritura completa con `fetch`
- `services/src/test/.../ProductServiceImplTest.java` — actualizar calls a `updateProduct`

## Verificación

1. **Compila:** `mvn clean package` — detecta call sites rotos del cambio de firma de `updateProduct`.
2. **Tests:** `mvn test` — `ProductServiceImplTest`, nuevo `ProductImageServiceImplTest`.
3. **Manual end-to-end con Jetty:**
   - Abrir DevTools → Network.
   - **Upload:** seleccionar imagen → ver `POST /products/{id}/images` → 201, card aparece confirmada.
   - **Upload múltiple:** seleccionar 3 archivos → ver 3 requests en paralelo.
   - **Delete:** click X → ver `DELETE /products/{id}/images/{imageId}` → 204, card desaparece.
   - **Reorder:** drag → ver `PUT /products/{id}/images/order` → 204 (con debounce ~400 ms).
   - **Guardar campos:** cambiar título → POST del form → redirect → nuevo GET muestra título cambiado, imágenes en el orden confirmado por los PUTs anteriores.
   - **Cancelar:** hacer cambios de imagen, click "Descartar" → ir a /my-listings → volver al edit → imágenes reflejan los cambios (ya estaban persistidos).
   - **Botón deshabilitado:** borrar todas las imágenes → botón "Guardar" se deshabilita.
   - **Error de red simulado:** usar DevTools → Network → block request → intentar subir → card muestra estado error.
   - **Validación server:** enviar POST a `updateProduct` sin imágenes (via curl/Postman) → 409 o 400 según la excepción elegida.
4. **Verificar que Publish no se rompió:** ir a `/publish`, subir imágenes, publicar → flujo sigue funcionando sin cambios.

## Deuda diferida

- **Retry en card de error:** el card de upload fallido hoy queda como "error" sin botón de reintento. Se puede agregar un botón "Reintentar" que vuelva a llamar `uploadFile`.
- **Progress bar por imagen:** `fetch` no expone fácilmente el progreso de upload. Si se quiere barra de progreso, habría que cambiar a `XMLHttpRequest` que tiene `upload.onprogress`.
- **Revertir reorder en error:** hoy el PUT de orden que falla solo muestra un mensaje. Se puede guardar el último orden conocido y restaurarlo visualmente.
- **Excepción semántica para "0 imágenes":** hoy se usa `IllegalStateException`. Conviene crear `ProductRequiresImageException extends RuntimeException` y manejarla en `GlobalExceptionHandler` → 422 Unprocessable Entity con mensaje i18n.
- **Interleaving de uploads:** si el usuario sube 3 imágenes y una falla, las otras dos quedan en la DB. No hay rollback de las exitosas. Para la mayoría de casos esto es aceptable, pero si se quiere atomicidad habría que guardar todo y confirmar al final — que es el modelo batch que estamos abandonando.
- **Test de `ProductImageController`:** falta un test de integración del controller que verifique el flujo HTTP completo (Spring MVC Test).
