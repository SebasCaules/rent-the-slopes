# Etapa 03 — Persistencia (`persistence` + `persistence-contracts`)

> **Etapa 3 de 6.** Dos DAOs (una tabla = un DAO) + tests.
> **Pre-requisito:** Etapa 02 completa.
> **Output:** `mvn test -pl persistence` verde con los DAOs nuevos cubiertos.

---

## Regla clave: una tabla → un DAO

| Tabla | DAO | Responsabilidad |
|---|---|---|
| `user_delivery_spots` | **`PickupSpotDao`** (renombre de `ProductDeliverySpotDao`) | Catálogo del usuario: find por user, create, update, soft-delete. |
| `delivery_spots_per_product` | **`ProductPickupSpotDao`** (nuevo) | Links: linkear/deslinkear, y leer los spots que ofrece un producto (JOIN puente→catálogo). |

No mezclar writes de las dos tablas en un solo DAO (cátedra-graded).

---

## 1. `PickupSpotDao` (catálogo)

`persistence-contracts/.../PickupSpotDao.java` (renombre). Contrato sugerido:

```java
public interface PickupSpotDao {
    List<PickupSpot> findActiveByUserId(Long userId);          // catálogo activo del usuario
    Optional<PickupSpot> findById(Long spotId);
    List<PickupSpot> findByIds(List<Long> spotIds);            // para validar selección en publish
    PickupSpot create(Long userId, String description, LocalTime from, LocalTime to);
    void update(Long spotId, String description, LocalTime from, LocalTime to);  // editar catálogo
    void deactivate(Long spotId);                              // soft delete
}
```

`persistence/.../PickupSpotJpaDao.java` (renombre de `ProductDeliverySpotJpaDao`):
- `findActiveByUserId`: JPQL `WHERE s.user.id = :userId AND s.active = true ORDER BY s.id`.
- `findByIds`: JPQL `WHERE s.id IN :ids AND s.active = true` (evita linkear spots ajenos/inactivos; la
  pertenencia al usuario se chequea en el servicio).
- `create`: `em.getReference(User.class, userId)` → `new PickupSpot(...)` → `em.persist`.
- `update`: `em.find` + método de dominio `updateDetails(...)` (editar el catálogo muta la fila in place).
- `deactivate`: `em.find` + `spot.deactivate()`.

---

## 2. `ProductPickupSpotDao` (links) — nuevo

`persistence-contracts/.../ProductPickupSpotDao.java`:

La puente lleva `active` (soft delete). Como la PK es `(product_id, delivery_spot_id)`, **una sola fila por
par**: agregar = insert (o reactivar si ya existía), quitar = `active=false`. **Nunca** `DELETE`.

```java
public interface ProductPickupSpotDao {
    List<PickupSpot> findActiveSpotsByProductId(Long productId);   // JOIN: pp.active=true AND s.active=true
    List<Long> findActiveSpotIdsByProductId(Long productId);       // ids ofrecidos hoy (pp.active=true)
    List<Long> findAllSpotIdsByProductId(Long productId);          // ids con fila (activa o inactiva) — para el reconcile
    void insert(Long productId, Long spotId);                      // nueva fila active=true
    void setActive(Long productId, Long spotId, boolean active);   // reactivar (true) / desactivar (false) una fila existente
    void deactivateAllForSpot(Long spotId);                        // cascade al borrar un spot del catálogo
    long countProductsOfferingOnlySpot(Long spotId);               // guard de removeSpot (Etapa 4)
}
```

`persistence/.../ProductPickupSpotJpaDao.java` (SQL nativo, patrón join-table de imágenes; cada write +`em.flush()`):
- `findActiveSpotsByProductId`: SELECT de `user_delivery_spots s` join `delivery_spots_per_product pp`
  `WHERE pp.product_id = :pid AND pp.active = true AND s.active = true ORDER BY s.id`. Mapear a `PickupSpot`.
- `findActiveSpotIdsByProductId`: `SELECT delivery_spot_id ... WHERE product_id = :pid AND active = true`.
- `findAllSpotIdsByProductId`: ídem sin el filtro `active` (para distinguir "no existe la fila" de "existe inactiva").
- `insert`: `INSERT INTO delivery_spots_per_product (product_id, delivery_spot_id, active) VALUES (?,?,TRUE)`.
- `setActive`: `UPDATE delivery_spots_per_product SET active = ? WHERE product_id = ? AND delivery_spot_id = ?`.
- `deactivateAllForSpot`: `UPDATE delivery_spots_per_product SET active = false WHERE delivery_spot_id = ?`.
- `countProductsOfferingOnlySpot`: cuenta publicaciones que **ofrecen activo** `spotId` y cuyo total de spots
  ofrecidos activos es exactamente 1. SQL nativo:
  ```sql
  SELECT COUNT(*) FROM delivery_spots_per_product pp
  WHERE pp.delivery_spot_id = :spotId AND pp.active = true
    AND (SELECT COUNT(*)
         FROM delivery_spots_per_product pp2
         JOIN user_delivery_spots s2 ON s2.id = pp2.delivery_spot_id
         WHERE pp2.product_id = pp.product_id AND pp2.active = true AND s2.active = true) = 1
  ```
  (El spot a borrar todavía está activo —en catálogo y en la puente— cuando se consulta, así que entra en
  ese conteo = 1.)

> **`setActive` vs upsert:** se elige update/insert explícito (con el `findAllSpotIdsByProductId` previo en el
> servicio que decide cuál) en vez de un `INSERT ... ON CONFLICT` de Postgres, porque ese upsert no es
> portable a HSQLDB (test). Mantener las dos operaciones separadas evita divergencia de sintaxis.

> **Listados (catálogo/“mis productos”):** si una vista necesita los spots de **muchos** productos a la vez,
> agregar un `findActiveSpotsByProductIds(List<Long>)` que devuelva un `Map<Long,List<PickupSpot>>` (una
> query con `product_id IN (...)`), para no caer en N+1. Sumarlo solo si la Etapa 6 lo requiere; el detalle
> de un producto único no lo necesita.

---

## 3. Tests de persistencia

Renombrar `ProductDeliverySpotJpaDaoTest` → **`PickupSpotJpaDaoTest`** y crear **`ProductPickupSpotJpaDaoTest`**.
Seguir `docs/testing.md` al pie:

**`PickupSpotJpaDaoTest`** (tabla `user_delivery_spots`):
- Constantes: `private static final String PICKUP_SPOTS_TABLE = "user_delivery_spots";`, ids del populator.
- `findActiveByUserId` (read): usa solo populator; assert exacto de la lista (ids + descripciones + horarios),
  excluyendo el spot inactivo (id=3).
- `findByIds` (read): WhenExists / WhenNotExists (id inexistente declarado en Arrange).
- `findById`: WhenExists primero, WhenNotExists inmediatamente debajo.
- `create` (write): precondición con `JdbcTemplate` si hace falta un user que no esté en populator (no vía el
  DAO). `em.flush()` antes del assert. `countRowsInTableWhere` con **todas** las columnas persistidas
  (`user_id`, `description`, `availability_from`, `availability_to`, `active`).
- `update` (write): `countRowsInTableWhere` comparando los valores nuevos exactos.
- `deactivate` (write): `em.flush()` + `countRowsInTableWhere(..., "id = X AND active = FALSE")`. **No** llamar
  `findById` para verificar (unidad).

**`ProductPickupSpotJpaDaoTest`** (tabla `delivery_spots_per_product`):
- Constante `PRODUCT_PICKUP_SPOTS_TABLE = "delivery_spots_per_product"`.
- `findActiveSpotsByProductId` (read): para product 1, assert exacto = [spot 1, spot 2] — **excluye** la fila
  inactiva (1,4) aunque el spot 4 esté activo en el catálogo, y excluye el spot 3 (borrado del catálogo).
- `findActiveSpotIdsByProductId` / `findAllSpotIdsByProductId` (read): para product 1, el primero da [1,2] y
  el segundo [1,2,4] (incluye la fila inactiva). Confirma que el reconcile puede distinguir "no existe" de
  "existe inactiva".
- `insert` (write): par nuevo (p.ej. product 2 + spot 2) → `em.flush()` +
  `countRowsInTableWhere(..., "product_id=2 AND delivery_spot_id=2 AND active = TRUE")` == 1.
- `setActive` (write): reactivar la fila inactiva (1,4) → `countRowsInTableWhere(..., "product_id=1 AND
  delivery_spot_id=4 AND active = TRUE")` == 1. Y desactivar una activa (1,1) → `... AND active = FALSE` == 1.
- `deactivateAllForSpot` (write): desactivar el spot 1 → todas sus filas quedan inactivas:
  `countRowsInTableWhere(..., "delivery_spot_id=1 AND active = TRUE")` == 0 y `... AND active = FALSE` == 2
  (las de product 1 y product 2). **No** se borra ninguna fila: `countRowsInTableWhere(..., "delivery_spot_id=1")` == 2.
- `countProductsOfferingOnlySpot` (read): assert exacto `countProductsOfferingOnlySpot(1) == 1` (product 2 lo
  ofrece como único activo) y `countProductsOfferingOnlySpot(2) == 0`. Dos `@Test` separados.

> `em.flush()` antes de cada assert de write (trampa TP2 — sin flush el assert lee la BD vacía).
> Helper `sqlString(...)` para literales en condiciones. Page sizes no aplican (sin paginación acá).

---

## 4. Borrar lo viejo

- Eliminar `ProductDeliverySpotDao` / `ProductDeliverySpotJpaDao` (quedaron renombrados).
- El `ProductDeliverySpotJpaDaoTest` viejo queda como `PickupSpotJpaDaoTest` (no dejar el archivo viejo).

---

## Verificación

```bash
mvn test -pl persistence -q
```

Verde con los dos DAOs nuevos cubiertos (reads + writes con assert de BD).

> **Siguiente:** [Etapa 04 — Servicios](04-services.md).
