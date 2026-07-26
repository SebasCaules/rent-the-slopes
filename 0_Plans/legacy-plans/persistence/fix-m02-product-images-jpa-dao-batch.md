# fix-m02-product-images-jpa-dao-batch

**Audit ref:** M-02 (ALTO) — `horizontal-H2-PERSISTENCE.md`
**File:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java`
**Severidad:** Alta (N+1 INSERT/UPDATE — mismo patrón que M-01 reincidente A-17)

---

## Problema

Dos métodos ejecutan una query nativa por elemento en un loop:

### `addImages` (línea 35–42)
```java
for (final Image image : images) {
    em.createNativeQuery("INSERT INTO product_images ... VALUES (:productId, :imageId, :pos)")
        .setParameter(...)
        .executeUpdate();  // N round-trips
}
```

### `setOrder` (línea 109–116)
```java
for (final Long imageId : orderedImageIds) {
    em.createNativeQuery("UPDATE product_images SET position = :pos WHERE ...")
        .setParameter(...)
        .executeUpdate();  // N round-trips
}
```

Si un producto tiene 8 imágenes, `addImages` dispara 8 INSERTs y `setOrder` dispara 8 UPDATEs — 16 round-trips para lo que deberían ser 2 queries.

---

## Fix

### `addImages` — un solo INSERT multi-valores

Construir la lista de pares `(product_id, image_id, position)` y emitir un único INSERT:

```sql
INSERT INTO product_images (product_id, image_id, position)
VALUES (?, ?, ?), (?, ?, ?), ...
```

Implementación:

```java
@Override
public void addImages(final Long productId, final List<Image> images) {
    if (images == null || images.isEmpty()) return;
    final Number maxPos = (Number) em.createNativeQuery(
            "SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = :productId")
            .setParameter("productId", productId)
            .getSingleResult();
    int startPos = maxPos.intValue() + 1;

    // Build "(?), (?), ..." — three positional params per row
    final StringBuilder sb = new StringBuilder(
            "INSERT INTO product_images (product_id, image_id, position) VALUES ");
    for (int i = 0; i < images.size(); i++) {
        if (i > 0) sb.append(',');
        sb.append("(?,?,?)");
    }

    final Query q = em.createNativeQuery(sb.toString());
    int paramIdx = 1;
    for (int i = 0; i < images.size(); i++) {
        q.setParameter(paramIdx++, productId);
        q.setParameter(paramIdx++, images.get(i).getId());
        q.setParameter(paramIdx++, startPos + i);
    }
    q.executeUpdate();
}
```

### `setOrder` — UPDATE…FROM con tabla de valores en línea

PostgreSQL soporta actualización masiva con una sub-tabla de pares `(image_id, new_position)`:

```sql
UPDATE product_images AS pi
SET position = v.pos
FROM (VALUES (?, ?::int), (?, ?::int), ...) AS v(img, pos)
WHERE pi.product_id = ? AND pi.image_id = v.img
```

Implementación:

```java
@Override
public void setOrder(final Long productId, final List<Long> orderedImageIds) {
    if (orderedImageIds == null || orderedImageIds.isEmpty()) return;

    // Build VALUES (?,?::int),(?,?::int),...
    final StringBuilder sb = new StringBuilder(
            "UPDATE product_images AS pi SET position = v.pos " +
            "FROM (VALUES ");
    for (int i = 0; i < orderedImageIds.size(); i++) {
        if (i > 0) sb.append(',');
        sb.append("(?::bigint,?::int)");
    }
    sb.append(") AS v(img, pos) WHERE pi.product_id = ? AND pi.image_id = v.img");

    final Query q = em.createNativeQuery(sb.toString());
    int paramIdx = 1;
    for (int i = 0; i < orderedImageIds.size(); i++) {
        q.setParameter(paramIdx++, orderedImageIds.get(i));
        q.setParameter(paramIdx++, i + 1);
    }
    q.setParameter(paramIdx, productId);
    q.executeUpdate();
}
```

> **HSQLDB + tests:** HSQLDB 2.3 no soporta `UPDATE…FROM (VALUES …)`. El test de `setOrder` debe crear las precondiciones con `JdbcTemplate` directo y verificar el resultado con `JdbcTestUtils.countRowsInTableWhere`. Si el test falló antes por esta sintaxis, asegurar que `TestConfiguration` tiene `sql.syntax_pgs=true` — con esa flag HSQLDB acepta la sintaxis PostgreSQL del `VALUES` inline. Si aun así no pasa en HSQLDB, la alternativa segura es una CTE (ver nota abajo).

**Alternativa compatible HSQLDB para `setOrder` (si `VALUES` inline no funciona en tests):**

```sql
-- Un solo UPDATE por posición usando CASE WHEN
UPDATE product_images
SET position = CASE image_id
    WHEN ?::bigint THEN 1
    WHEN ?::bigint THEN 2
    ...
END
WHERE product_id = ? AND image_id IN (?, ?, ...)
```

Implementación del CASE WHEN:

```java
final StringBuilder sb = new StringBuilder("UPDATE product_images SET position = CASE image_id ");
for (int i = 0; i < orderedImageIds.size(); i++) {
    sb.append("WHEN ? THEN ").append(i + 1).append(' ');
}
sb.append("END WHERE product_id = ? AND image_id IN (");
sb.append(placeholders(orderedImageIds.size()));
sb.append(')');

final Query q = em.createNativeQuery(sb.toString());
int paramIdx = 1;
for (final Long id : orderedImageIds) q.setParameter(paramIdx++, id);
q.setParameter(paramIdx++, productId);
for (final Long id : orderedImageIds) q.setParameter(paramIdx++, id);
q.executeUpdate();
```

Esta variante es una sola query, sin sintaxis PostgreSQL-exclusiva, y funciona en HSQLDB con `sql.syntax_pgs=true`.

---

## Pasos de implementación

1. **Abrir** `ProductImagesJpaDao.java`.
2. **Reemplazar `addImages`** con la versión batch multi-valores (ver arriba). La query de MAX(position) preliminar permanece igual.
3. **Reemplazar `setOrder`** con la versión `CASE WHEN` (o `UPDATE…FROM VALUES` si se confirma compatibilidad con HSQLDB bajo `sql.syntax_pgs=true`).
4. **Ejecutar tests existentes** de `ProductImagesJpaDaoTest` (si existen) o agregar:
   - `testAddImagesWhenMultipleImagesInsertsAllInOrder` — verifica que N imágenes generan exactamente N filas en `product_images` con posiciones 1..N.
   - `testSetOrderWhenReorderedUpdatesPositions` — verifica que tras `setOrder([imgB, imgA])` la posición de `imgB` sea 1 y la de `imgA` sea 2.
5. **Compilar**: `mvn clean package -pl persistence`.
6. **Correr tests**: `mvn test -pl persistence`.

---

## Tests esperados (si no existen)

```java
// testAddImagesWhenMultipleImagesInsertsBatch
// 1. Arrange
final long productId = EXISTING_PRODUCT_ID;   // definido como constante de clase
final List<Image> images = List.of(
    new Image(EXISTING_IMAGE_ID_1, null),
    new Image(EXISTING_IMAGE_ID_2, null)
);
// 2. Exercise
productImageDao.addImages(productId, images);
em.flush();
// 3. Assert
Assertions.assertEquals(2, JdbcTestUtils.countRowsInTableWhere(
    jdbcTemplate, "product_images",
    "product_id = " + productId + " AND image_id IN (" + EXISTING_IMAGE_ID_1 + "," + EXISTING_IMAGE_ID_2 + ")"));

// testSetOrderWhenReorderedUpdatesPositions
// 1. Arrange — precondition via JdbcTemplate (not via DAO under test)
jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?,?,?)", productId, EXISTING_IMAGE_ID_1, 1);
jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?,?,?)", productId, EXISTING_IMAGE_ID_2, 2);
// 2. Exercise — swap order
productImageDao.setOrder(productId, List.of(EXISTING_IMAGE_ID_2, EXISTING_IMAGE_ID_1));
em.flush();
// 3. Assert
Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(
    jdbcTemplate, "product_images",
    "product_id = " + productId + " AND image_id = " + EXISTING_IMAGE_ID_2 + " AND position = 1"));
Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(
    jdbcTemplate, "product_images",
    "product_id = " + productId + " AND image_id = " + EXISTING_IMAGE_ID_1 + " AND position = 2"));
```

---

## No requiere cambios en

- `persistence-contracts/ProductImageDao.java` — las firmas no cambian.
- Migraciones Flyway — no hay cambio de schema.
- `schema.sql` — ídem.
- `populator.sql` — solo si los tests nuevos necesitan fixtures que no existan.

---

## Criterio de done

- `ProductImagesJpaDao.addImages` emite exactamente 2 queries (1 SELECT MAX + 1 INSERT) para cualquier N ≥ 1.
- `ProductImagesJpaDao.setOrder` emite exactamente 1 query para cualquier N ≥ 1.
- `mvn test -pl persistence` pasa sin regresiones.
