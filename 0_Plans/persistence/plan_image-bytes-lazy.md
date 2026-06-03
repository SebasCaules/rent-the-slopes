# Plan — No materializar BLOBs de imágenes en los agregados de Product

**Tipo:** Refactor
**Tópico:** `persistence/`
**Estado:** Implementado
**Origen:** Segundo plan recomendado por la auditoría overseer (continuación de
`products/fix-replicate-image-blob-heap.md`), 2026-06-03.

---

## Objetivo

Evitar que cargar un `Product` traiga a memoria los bytes de **todas** sus imágenes cuando nadie los
necesita. Tras el fix de replicar, los listados/catálogo ya hidrataban imágenes id-only
(`findByProductIds`), pero el **detalle** y las cargas por id seguían trayendo los BLOBs.

## Causa

`ProductImagesJpaDao.findByProductId` hacía `SELECT i.id, i.bytes, i.protected ... Image.class`, es decir
materializaba los bytes de cada imagen. Sus únicos consumidores son
`ProductServiceImpl.getProductDetail / getProductById / findById`, que hidratan la lista de imágenes del
agregado **sólo para que la vista arme URLs `/images/{id}`** — nunca leen los bytes. Resultado: abrir el
detalle de un producto con N imágenes de varios MB cargaba N×MB al heap por nada.

Verificación de consumidores reales de `Image.getBytes()` (no multipart): sólo
- `ImageController` (sirve **una** imagen, cargada por `imageDao.findById` / `em.find`), y
- `RentServiceImpl` (comprobante de pago, **una** imagen vía `rent.getPaymentImage()`).

Ninguno lee bytes desde la lista de imágenes de un `Product`.

## Fix

Hacer `findByProductId` **id-only**, igual que su hermano batch `findByProductIds` (que ya devuelve
`new Image(id, null)`): seleccionar sólo `image_id` (scalar) y construir `Image` id-only. Los 3
consumidores dejan de cargar BLOBs automáticamente. Servir bytes sigue siendo trabajo de
`ImageController` vía `imageDao.findById` (una imagen, eager por diseño).

### Cambios

1. **`ProductImagesJpaDao.findByProductId`**: query escalar `SELECT image_id FROM product_images
   WHERE product_id = :id ORDER BY position, image_id` → `new Image(id, null)`. Sin mapear a `Image.class`
   ni traer `bytes` (mismo patrón que `getImageIdsByProductId` / `findByProductIds`).
2. **Javadoc** en `ProductImageDao.findByProductId` y `ProductImageService.findByProductId`: documenta que
   devuelve imágenes **id-only** (uso de display); servir bytes es de `ImageController` vía `findById`.
3. **Comentario stale** en `ProductServiceImpl.getProductForForm` actualizado (ya no es cierto que
   `findByProductId` "loads every image BLOB").

### Tests

- Sin cambios: `ProductImagesJpaDaoTest.testFindByProductId*` ya asienta sólo los **ids** (no bytes), así
  que el cambio a id-only los deja verdes. Los tests de `ProductServiceImplTest` mockean la interfaz, así
  que no dependen de la implementación.

## Descartado

- **`@Basic(fetch = LAZY)` en `Image.bytes`**: Hibernate sólo lo honra con *bytecode enhancement*
  (plugin de build que instrumenta **todas** las entidades — riesgo de efectos colaterales) y **aún así**
  habría que cambiar la native query para no seleccionar `bytes`. Más trabajo y más riesgo para el mismo
  resultado, con peligro de `LazyInitializationException` al acceder bytes fuera de sesión.
- **Dividir `images` en `ImageMetadata` + `ImageBlob` (`@OneToOne` LAZY)**: requiere migración de una tabla
  central referenciada por `product_images`, `review_images`, `image_access`, `rents.payment_image_id`.
  Blast radius enorme para el beneficio.
- **Quitar el `clone()` defensivo de `Image.getBytes()`**: micro-opt sobre el path de servir **una**
  imagen (`ImageController`); cambia el contrato de inmutabilidad del modelo. Fuera de scope.
