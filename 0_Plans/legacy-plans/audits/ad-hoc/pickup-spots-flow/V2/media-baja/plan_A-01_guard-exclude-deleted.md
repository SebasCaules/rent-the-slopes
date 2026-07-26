# A-01 — `countProductsOfferingOnlySpot` debe excluir productos DELETED

**Severidad:** MEDIA · **Área:** correctitud de query (guard del último spot) · **Confirmado por 2 agentes**

## 1. Análisis de la falla
Al borrar (soft-delete) un producto, el flujo **no** sincroniza la tabla puente — las filas `delivery_spots_per_product (X, S, active=true)` sobreviven aunque X esté `DELETED`. El guard `countProductsOfferingOnlySpot(spotId)` **no filtra `pp.product.status`**, así que cuenta esos links muertos → cree que el spot S es "el único" de un producto que ya no existe → `removeSpot` lanza `PickupSpotInUseException` → **el usuario no puede borrar un spot legítimamente liberado**. Rompe la convención transversal del DAO (`existsByProviderNotDeleted`, `findByIds`, catálogo: todos `status != DELETED`).

## 2. Código actual
`persistence/.../ProductPickupSpotJpaDao.java:77-86`:
```sql
SELECT COUNT(pp) FROM ProductPickupSpot pp
WHERE pp.pickupSpot.id = :spotId AND pp.active = true AND pp.pickupSpot.active = true
AND (SELECT COUNT(pp2) FROM ProductPickupSpot pp2
     WHERE pp2.product.id = pp.product.id AND pp2.active = true AND pp2.pickupSpot.active = true) = 1
```

## 3. Objetivo
Que el guard solo considere publicaciones **no-DELETED**, coherente con el resto de la capa.

## 4. Pasos
**ANTES / DESPUÉS** — agregar el filtro de status en **ambos** niveles:
```sql
SELECT COUNT(pp) FROM ProductPickupSpot pp
WHERE pp.pickupSpot.id = :spotId AND pp.active = true AND pp.pickupSpot.active = true
  AND pp.product.status <> :deleted
  AND (SELECT COUNT(pp2) FROM ProductPickupSpot pp2
       WHERE pp2.product.id = pp.product.id AND pp2.active = true
         AND pp2.pickupSpot.active = true AND pp2.product.status <> :deleted) = 1
```
- Bindear `setParameter("deleted", ProductStatus.DELETED)` (el **enum**, no `.name()` — alinea con C-02 y con las líneas 101/163/274 de `ProductJpaDao`).
- (Mejor aún, opcional) desactivar las filas de la puente al borrar el producto, para no dejar links muertos.

## 5. Verificación (T-01)
- Fixture en `populator.sql`: un producto **DELETED** que ofrece un spot como su único oferente.
- Test DAO `testCountProductsOfferingOnlySpotExcludesDeletedProducts` → `count == 0`.
- Test de service `testRemoveSpotWhenSoleOfferingIsDeletedProductSucceeds`.
- `em.flush()` antes del assert. `mvn clean test` verde.

## 6. Riesgos / edge cases
- No cambia el caso correcto (spot sole de un producto ACTIVE/PAUSED/UNDER_REVIEW → sigue rechazando).
- Forward-only: es cambio de query en el DAO, no de migración aplicada.

## 7. Definición de hecho
Borrar un spot cuyo único oferente es un producto DELETED **funciona**; el guard sigue rechazando para productos vivos; test nuevo verde.
