# Plan — `Product` debe llevar `List<Long> imageIds`, no `List<Image>`

**Tipo:** Refactor
**Tópico:** `products/`
**Estado:** Implementado (2026-06-06, en 3 fases con `mvn clean package` verde en cada una)
**Origen:** Pedido directo (2026-06-06). Continuación natural de
[`persistence/plan_image-bytes-lazy.md`](../persistence/plan_image-bytes-lazy.md).

---

## Objetivo

`Product` expone hoy `List<Image> images` (`@Transient`). Las imágenes se sirven por
`/images/{id}` (`ImageController`), así que **el agregado nunca necesita los bytes**: todos los
consumidores leen únicamente `Image::getId` para armar la URL. De hecho, tras
`plan_image-bytes-lazy`, la lista que se hidrata son `Image` *id-only* (`new Image(id, null)`),
es decir, stubs sin bytes que existen sólo para cargar un `Long`.

El modelo correcto es que `Product` lleve **`List<Long> imageIds`** directamente. Esto:

- elimina el patrón confuso del `Image` *id-only* (un `Image` que no es una imagen, es un id envuelto);
- hace evidente en el tipo que el agregado no transporta BLOBs;
- borra el mapeo redundante `findByProductId` (variante `List<Image>` id-only) duplicado de
  `getImageIdsByProductId` (`List<Long>`) que ya existe.

> El modelo `Image` (con `bytes`) sigue intacto: lo usan `ImageController` (servir una imagen) y
> `RentServiceImpl` (comprobante). Lo que se va es el `Image` *stub* dentro de `Product`.

---

## Alcance verificado

Consumidores de `Product.getImages()` / `setImages()` (todos mapean a id):

| Lugar | Uso actual | Tras el cambio |
|---|---|---|
| `product-card.tag` | `forEach img` → `img.id` | `forEach id` → `id` |
| `image-carousel.tag` | `images[0].id`, `image.id` en JS | el elemento **es** el id |
| `image-gallery.tag` | `image.id` | el elemento **es** el id |
| `detail.jsp:112` | `<paw:image-carousel images="${publication.images}"/>` | `imageIds` |
| `admin/products.jsp:110` | `p.images[0].id` | `p.imageIds[0]` |
| `editProduct.jsp:54` / `replicateProduct.jsp:54` | `not empty publication.images` | `publication.imageIds` |
| `BaseProductFormController:43` | `getImages().stream().map(Image::getId)` | `getImageIds()` |
| `EditProductController:110` / `ReplicateProductController:87` | `buildImageIdsJson(getImages())` | `buildImageIdsJson(getImageIds())` |
| `ProductViewServiceImpl:116` | `setImages(List<Image>)` | `setImageIds(List<Long>)` |
| `ProductServiceImpl` (rebuild ×N) | pasa `List<Image>` | pasa `List<Long>` |

`image-carousel.tag` / `image-gallery.tag` **sólo** los usa `detail.jsp` para imágenes de producto
(no hay colisión con `Review.images`, que renderiza por su cuenta). Confirmado por grep.

---

## Cambios

### 1. `models/Product.java`

- Campo: `@Transient private List<Image> images;` → `@Transient private List<Long> imageIds = new ArrayList<>();`
- Constructor: parámetro `List<Image> images` → `List<Long> imageIds`.
- Getter: `getImages(): List<Image>` → `getImageIds(): List<Long>` (mismo patrón null-safe + `unmodifiableList`).
- Setter: `setImages(List<Image>)` → `setImageIds(List<Long>)` (mismo Javadoc, ajustado).
- Quitar `import ar.edu.itba.paw.models.Image;` si no queda otra referencia.

### 2. `persistence-contracts/ProductImageDao` + `persistence/ProductImagesJpaDao`

- **Borrar** `List<Image> findByProductId(Long)` — es la variante id-only redundante.
  Su reemplazo, `List<Long> getImageIdsByProductId(Long)`, ya existe y devuelve exactamente eso.
- `Map<Long, List<Image>> findByProductIds(Collection<Long>)` →
  `Map<Long, List<Long>> findByProductIds(Collection<Long>)`. La query nativa no cambia
  (`SELECT product_id, image_id ...`); sólo se acumula `image_id` (`Long`) en vez de `new Image(id, null)`.
- `addImages(Long, List<Image>)`, `removeFromProduct`, `setOrder`, `getImageIdsByProductId`,
  `findCoverImageIdsByProductIds`: **sin cambios** (son paths de escritura / ya devuelven ids).

### 3. `service-contracts/ProductImageService` + `services/ProductImageServiceImpl`

- **Borrar** `List<Image> findByProductId(Long)` (passthrough del DAO eliminado).
- `findByProductIds(...)` → `Map<Long, List<Long>>` (passthrough; cambia sólo el tipo).
- Mantener `getImageIdsByProductId`, `addImages`, `attachImageIds`, `syncImages`,
  `findCoverImageIdsByProductIds`.

### 4. `services/ProductServiceImpl`

- `rebuild(shell, List<Image> images, ...)` → `rebuild(shell, List<Long> imageIds, ...)` (ambas sobrecargas).
- `getProductById` / `findById` / `getProductDetail`: `productImageService.findByProductId(id)` →
  `productImageService.getImageIdsByProductId(id)` (ya devuelve `List<Long>`).
- `getProductForForm`: hoy hace `getImageIdsByProductId(...).stream().map(id -> new Image(id, null))`.
  Queda directo: pasa la `List<Long>` a `rebuild`. Se elimina el mapeo a `Image` stub.
- Métodos batch (`findByIds`, `getAllProductsPaginated`, `getProductsByProvider`, y los demás que
  usan `findByProductIds`): el `Map` ahora es `Map<Long, List<Long>>`; `getOrDefault(id, emptyList())`
  se pasa tal cual a `rebuild`.
- Actualizar comentarios stale que dicen "id-only Image".

### 5. `services/ProductViewServiceImpl` y `services/RentServiceImpl`

- `findByProductIds(...)` ahora devuelve `Map<Long, List<Long>>`.
- `ProductViewServiceImpl:116`: `product.setImages(...)` → `product.setImageIds(...)`.
- `RentServiceImpl`: ajustar el tipo local del map y la hidratación (si arma `Product`/`setImages`);
  actualizar los comentarios `Product.images is @Transient...` → `Product.imageIds`.

### 6. `webapp` — controllers y helper

- `PublicationFormOptionsHelper.buildImageIdsJson(List<Image>)` → `buildImageIdsJson(List<Long>)`
  (elimina el loop `image.getId()`, ya recibe ids). Quitar `import Image` si queda huérfano.
- `EditProductController:110` / `ReplicateProductController:87`: `buildImageIdsJson(x.getImageIds())`.
- `BaseProductFormController:43`: `product.getImageIds()` (sin `.map(Image::getId)`).

### 7. `webapp` — vistas y tags

- `image-carousel.tag`: el atributo `images` pasa a contener `Long`. Reemplazar `images[0].id` →
  `images[0]`, `image.id` → `image` (loop JS `carouselImages`), y en `image-gallery` el `showImage(${image.id})`
  → `showImage(${image})`. Los `<c:url value="/images/${...}">` usan el id directo.
- `image-gallery.tag`: `image.id` → `image` (el elemento es el id). `onclick="showImage(${image})"`.
- `detail.jsp:112`: `images="${publication.imageIds}"`.
- `product-card.tag`: `resolvedImages = publication.imageIds`; en el `forEach`, `img.id` → `img`;
  `<c:url value="/images/${img}"/>`.
- `admin/products.jsp:110`: `${not empty p.imageIds ? p.imageIds[0] : null}`.
- `editProduct.jsp:54` / `replicateProduct.jsp:54`: `not empty publication.imageIds`.

> Nota XSS: los ids son enteros controlados por la app → siguen siendo seguros sin `<c:out>`
> (regla vigente en `docs/views-and-jsp.md`). No se introduce input de usuario nuevo.

### 8. Tests

- `ProductServiceImplTest`, `RentServiceImplTest`, `ReportServiceImplTest`: `new Product(... images ...)`
  ahora recibe `List<Long>`. Asserts `getImages()` → `getImageIds()`:
  - `result.getImages()` que comparaban `List.of(image)` → `List.of(image.getId())` (o el id literal).
  - El assert `allMatch(img -> img.getBytes() == null)` (línea ~280) **se borra**: ya no hay `Image`
    que pueda tener bytes; el contrato "id-only" lo garantiza el tipo `List<Long>`. Reemplazar por la
    comparación exacta de ids.
  - Mocks de `productImageService.findByProductId(...)` → `getImageIdsByProductId(...)` con `List<Long>`;
    `findByProductIds(...)` devuelve `Map<Long, List<Long>>`.
- `ProductImagesJpaDaoTest`: borrar/migrar `testFindByProductId*` (método eliminado) — su cobertura ya
  vive en `testGetImageIdsByProductId*`. Ajustar `testFindByProductIds*` para esperar `Map<Long,List<Long>>`
  (ya asientan ids, no bytes, así que el cambio es de tipo del assert).
- `ReviewServiceImplTest` / `ReviewJpaDaoTest`: **NO se tocan** — son imágenes de `Review`, ajenas a esto.

---

## Orden de ejecución sugerido

1. `models` (Product) → compila models.
2. `persistence-contracts` + `persistence` (DAO) → compila persistence.
3. `service-contracts` + `services` (ProductImageService, ProductServiceImpl, ProductViewServiceImpl, RentServiceImpl).
4. `webapp` (helper, controllers, tags, jsps).
5. Tests de los 4 módulos. `mvn clean package` para verificar (incluye limpiar stale en `target/`).

## Descartado

- **Mantener `List<Image>` id-only**: es el problema que se está corrigiendo.
- **Migrar a `@OneToMany` real / EAGER**: dispararía la cascada EAGER que la cátedra castiga
  (`docs/anti-patterns.md`), traería los BLOBs, y rompería el patrón de servir por `/images/{id}`.
- **Tocar `Review.images`**: fuera de scope; Review sí necesita el `Image` (renderiza por su cuenta).

## Riesgos

- Olvidar algún `.id` en los tags JSP → URL `/images/[Image{...}]` rota. Mitigado por el inventario
  de la tabla de alcance (todos los puntos están listados).
- `RentServiceImpl` arma imágenes de producto en más de un método (614, 766, 789-801): revisar los tres
  y sus comentarios.
