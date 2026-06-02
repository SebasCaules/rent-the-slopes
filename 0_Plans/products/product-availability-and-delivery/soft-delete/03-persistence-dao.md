# 03 — Persistencia: DAO dedicado

> **Pre-requisito:** sub-plan 02 (modelo con `active`).
> **Acoplado con 02 + 04.**
> Contexto: [`00-index.md`](00-index.md).

**Sin migración nueva y sin constraint `UNIQUE`** (ver decisión en el índice: estrategia *insertar-siempre* ⇒ filas `(product_id, description)` repetidas ⇒ ninguna `UNIQUE` posible; la unicidad de activas vive en el form, sub-plan 05). La columna `active` ya la agregó el sub-plan 01 (V42).

## 1. Fixtures `persistence/src/test/resources/populator.sql`

Agregar un spot **inactivo** preexistente (para testear que `findActiveByProductId` lo excluye), con ids explícitos:

```sql
INSERT INTO product_delivery_spots (id, product_id, description, active) VALUES
    (1, 1, 'Centro de la ciudad', TRUE),
    (2, 1, 'Aeropuerto', TRUE),
    (3, 1, 'Galpón viejo', FALSE);
```

(El `ALTER TABLE product_delivery_spots ALTER COLUMN id RESTART WITH 100;` ya existente sigue válido: los tests que crean filas obtienen ids ≥ 100.)

## 2. Contrato `persistence-contracts/.../ProductDeliverySpotDao.java`

```java
public interface ProductDeliverySpotDao {
    List<ProductDeliverySpot> findActiveByProductId(Long productId);
    ProductDeliverySpot create(Long productId, String description); // active=true
    void deactivate(Long spotId);                                   // soft delete (active=false)
}
```

> No hace falta `findByProductId` (activos + inactivos): con *insertar-siempre* el reconcile solo necesita las **activas** del producto (sub-plan 04). Tampoco `reactivate`: una location que vuelve es una fila nueva. `create` recibe `productId` (no `Product`) para que el servicio no inyecte `ProductDao`; el DAO resuelve `em.getReference(Product.class, productId)` internamente ("DAO implementations may turn ids into persistence references internally", `docs/guidelines.md`).

## 3. `persistence/.../ProductDeliverySpotJpaDao.java`

- `@Repository`, `@PersistenceContext private EntityManager em;`.
- `findActiveByProductId`: `SELECT s FROM ProductDeliverySpot s WHERE s.product.id = :pid AND s.active = true ORDER BY s.id`.
- `create`: `em.persist(new ProductDeliverySpot(em.getReference(Product.class, productId), description));` y devolver la entidad.
- `deactivate`: cargar por id y mutar el flag (dirty checking) para no desincronizar el contexto:
  ```java
  final ProductDeliverySpot spot = em.find(ProductDeliverySpot.class, spotId);
  if (spot != null) { spot.deactivate(); }
  ```
- **Único writer** de la tabla. No reintroducir cascade en `Product`.

## 4. Tests `persistence/src/test/.../ProductDeliverySpotJpaDaoTest.java`

AAA, constantes de tabla, `em.flush()` antes de assertar writes (`docs/testing.md`). `private static final String SPOTS_TABLE = "product_delivery_spots";`. Helper `sqlString(...)` para literales.

Reads (solo datos de `populator.sql`, sin inserts en Arrange):
- `testFindActiveByProductIdWhenExistsReturnsOnlyActive` — solo `active=true`, IDs ordenados exactos (`[1, 2]`, sin el `3` inactivo).
- `testFindActiveByProductIdWhenNoneExistReturnsEmpty` — productId inexistente declarado en Arrange.

Writes (preconditions con `JdbcTemplate` directo, nunca vía el DAO bajo test; `em.flush()` antes del assert):
- `testCreatePersistsActiveRow` → `countRowsInTableWhere(SPOTS_TABLE, "product_id=2 AND description=" + sqlString(desc) + " AND active=TRUE") == 1`.
- `testDeactivateSoftDeletesRow` → la fila **persiste** con `active=FALSE` (assert: count==1 con `active=FALSE` para ese id; **no** desapareció).
- `testCreateAllowsDuplicateDescriptionForSameProduct` → insertar una `(product_id, description)` que ya existe **NO** lanza excepción (no hay `UNIQUE`); quedan 2 filas (`countRowsInTableWhere(... description=...) == 2`). Documenta explícitamente que la unicidad **no** la hace la BD — es responsabilidad del validador del form.

## Verificación

```bash
mvn test -pl persistence
```
