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

`persistence/.../ProductPickupSpotJpaDao.java` — **JPQL contra la entidad `ProductPickupSpot`** (Opción B,
Etapa 02), no SQL nativo. (No agregar `em.flush()` en el DAO; el flush va en los tests antes del assert, según
la convención del proyecto — ver `docs/testing.md` y `fix-a03`.)
- `findActiveSpotsByProductId`: `SELECT pp.pickupSpot FROM ProductPickupSpot pp WHERE pp.product.id = :pid
  AND pp.active = true AND pp.pickupSpot.active = true ORDER BY pp.pickupSpot.id`. Devuelve `List<PickupSpot>`.
- `findActiveSpotIdsByProductId`: `SELECT pp.pickupSpot.id FROM ProductPickupSpot pp WHERE pp.product.id = :pid
  AND pp.active = true`.
- `findAllSpotIdsByProductId`: ídem sin el filtro `pp.active` (para distinguir "no existe la fila" de "existe
  inactiva" en el reconcile).
- `insert`: `em.persist(new ProductPickupSpot(em.getReference(Product.class, pid), em.getReference(PickupSpot.class, sid)))`.
- `setActive`: `em.find(ProductPickupSpot.class, new ProductPickupSpotId(pid, sid))` + `reactivate()/deactivate()`
  (o una JPQL `UPDATE ProductPickupSpot pp SET pp.active = :a WHERE pp.product.id = :pid AND pp.pickupSpot.id = :sid`).
- `deactivateAllForSpot`: `UPDATE ProductPickupSpot pp SET pp.active = false WHERE pp.pickupSpot.id = :spotId`
  (JPQL bulk update).
- `countProductsOfferingOnlySpot`: cuenta publicaciones que **ofrecen activo** `spotId` y cuyo total de spots
  ofrecidos activos es exactamente 1. JPQL con subconsulta:
  ```jpql
  SELECT COUNT(pp) FROM ProductPickupSpot pp
  WHERE pp.pickupSpot.id = :spotId AND pp.active = true AND pp.pickupSpot.active = true
    AND (SELECT COUNT(pp2) FROM ProductPickupSpot pp2
         WHERE pp2.product.id = pp.product.id AND pp2.active = true AND pp2.pickupSpot.active = true) = 1
  ```
  (El spot a borrar todavía está activo —en catálogo y en la puente— cuando se consulta, así que entra en
  ese conteo = 1.)

> **JPQL bulk update y el primer nivel de caché:** `deactivateAllForSpot`/`setActive` vía `UPDATE` JPQL no
> sincronizan los entities ya cargados en el persistence context. En esta capa no es problema (el servicio
> lee de nuevo tras escribir), pero tenerlo presente. La alternativa `em.find + reactivate()/deactivate()`
> sí actualiza el entity gestionado.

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

---

## Estado: IMPLEMENTADA ✅ — desviaciones vs. plan

> `mvn test -pl persistence` en verde (391 tests). Diferencias menores reales:

- **`findByIds` con lista vacía** devuelve `Collections.emptyList()` sin tocar la BD (un `... IN :ids` con
  lista vacía es JPQL inválido). Detalle de impl no previsto en el contrato.
- **Sin `em.flush()` dentro de los DAOs** (la convención del proyecto es flushear en el test antes del assert —
  ver `docs/testing.md`/`fix-a03`). Los tests hacen `em.flush()` antes de cada `JdbcTestUtils`.
- Nombres de tests ajustados a las convenciones AAA del proyecto, cubriendo los escenarios del plan
  (reads ± , writes con assert de columnas, cascade, `countProductsOfferingOnlySpot(1)=1`/`(2)=0`).

> **Siguiente:** [Etapa 04 — Servicios](04-services.md).
