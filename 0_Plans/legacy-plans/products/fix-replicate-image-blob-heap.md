# Fix — Replicar producto carga todos los BLOBs de imágenes al heap (OOM / crash IntelliJ)

**Tipo:** Bug Fix
**Tópico:** `products/`
**Estado:** Implementado
**Origen:** Auditoría overseer ("duplicar/eliminar lentos + crashean IntelliJ"), 2026-06-03.

---

## Síntoma

Duplicar (replicar) una publicación es lento y le hace crashear IntelliJ al usuario.
Eliminar **no** es la causa (es un único `UPDATE products SET status='DELETED'` atómico; lo que se
percibe como "delete lento" es el render del redirect a `/my-listings`).

## Causa raíz

`ProductServiceImpl.replicateProduct` (loop ~847-852, versión previa) cargaba los **bytes binarios de
cada imagen del producto fuente al heap** sólo para reinsertarlos como filas nuevas:

```java
for (final Long imageId : sourceImageIds) {
    imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes()));
}
```

Amplificadores:
- `Image.bytes` no es `@Lob`/lazy → `em.find` materializa el BLOB entero; `getBytes()` hace `clone()`.
- `createImages(List<byte[]>)` vuelve a clonar (`new Image(null, bytes)`) y Hibernate retiene las
  entidades nuevas en el persistence context.
- `submitReplicate` (POST) cargaba el `source` con **todos** sus BLOBs (`getProductDetail`) aunque en el
  happy path se descarta (sólo se usa para re-render de errores).

Con el techo de validación (7 imágenes × 10 MB) una sola réplica generaba ~280 MB de heap transitorio →
el Jetty embebido de IntelliJ (heap chico, en debug) OOM-ea y arrastra al IDE.

## Fix

Copiar las imágenes retenidas **en la base de datos** (columna→columna), sin que los bytes entren nunca
a la JVM. Las imágenes recién subidas (del multipart) sí pasan por bytes — es inevitable y suele ser 0
al duplicar.

### Cambios

1. **`ImageDao.copyImages(List<Long> sourceImageIds) : List<Long>`** + `ImageJpaDao`:
   - loop interno en el DAO (una sola llamada service→DAO) sobre un `private Long copyImage(Long)`:
     `em.persist(new Image(null, EMPTY_BYTES))` para obtener un id generado por la vía JPA estándar
     (IDENTITY ⇒ INSERT inmediato), luego `UPDATE images SET bytes = (SELECT ...), protected = (SELECT ...)
     WHERE id = :newId` copiando del fuente. SQL portable (HSQLDB + PostgreSQL): subconsultas escalares,
     sin `RETURNING` ni `UPDATE...FROM` ni recuperación de generated-keys. `em.detach` del placeholder
     para que el dirty-check no pise los bytes copiados. Devuelve los ids nuevos en el mismo orden.
2. **`ImageService.copyImages`** + `ImageServiceImpl` (delegate `@Transactional`).
3. **`ProductImageService.attachImageIds(Long productId, List<Long> imageIds)`** + impl: arma `Image`
   id-only y reusa `productImageDao.addImages` (que sólo lee `getId()`), preservando orden/posición.
4. **`ProductServiceImpl`**:
   - Extraer `createProductShell(...)` (shell + availability + delivery spots + precios, sin imágenes),
     reusado por `createProduct` y `replicateProduct` (sin duplicar lógica).
   - `replicateProduct`: copiar imágenes fuente in-DB → ids; `attachImageIds` (primero, mantiene orden);
     luego `addImages(newImageBytes)`. Guard de "al menos una imagen" (kept+new > 0).
5. **`ReplicateProductController.submitReplicate`**: cargar el `source` **sólo** en la rama de error y vía
   `getProductForForm` (imágenes id-only), nunca en el happy path.

### Tests

- `ImageJpaDaoTest.testCopyImages` — write test (batch de 2) que asienta estado de BD con `JdbcTestUtils`
  (ids nuevos ≠ fuentes, bytes/protected = fuente alineados por posición, fuentes intactos).
- `ProductServiceImplTest` — 2 tests Mockito nuevos para `replicateProduct`: happy path (kept images →
  devuelve el producto nuevo) y unhappy (sin imágenes → `MissingRequiredFieldException`). Sin `verify`.

## Descartado

- **Compartir filas de imágenes** entre productos (cero copia): inseguro porque `syncImages` borra la fila
  de `images` globalmente (`imageService.deleteByIds`) al quitar una imagen — rompería el otro producto.
- **`@Lob`/lazy en `Image.bytes`**: correcto pero toca un modelo central y todos sus consumidores
  (`ImageController`, etc.). Mayor blast radius → plan aparte (`persistence/plan_image-bytes-lazy.md`),
  no incluido en este fix.
- **`INSERT ... RETURNING id`**: no portable a HSQLDB (tests).
