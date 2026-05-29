# [A8] `product_views` sin `UNIQUE(product_id, user_id)` — ALTA

> Severidad: **ALTA**. Tiempo: 30 min.

## Problema

`V27__add_product_views.sql` crea la tabla `product_views` pero **sin** `UNIQUE(product_id, user_id)`. El plan de la feature describe "upsert por (user, product)" — `ProductViewServiceImpl.recordView` hace findByUserAndProduct → touch or save. Si dos `recordView` concurrentes llegan a la vez para el mismo (user, product), ambos chequean `findByUserAndProduct` (vacío) y ambos insertan → 2 rows.

## Fix

Migration nueva:

`persistence/src/main/resources/db/migration/V31__product_views_unique.sql`:
```sql
-- Limpia duplicados que ya existan (conserva el más reciente)
DELETE FROM product_views pv1
WHERE EXISTS (
    SELECT 1 FROM product_views pv2
    WHERE pv2.product_id = pv1.product_id
      AND pv2.user_id = pv1.user_id
      AND pv2.id > pv1.id
);

ALTER TABLE product_views
    ADD CONSTRAINT uk_product_views_user_product UNIQUE (product_id, user_id);
```

(Si el campo `user_id` puede ser NULL para vistas anónimas — verificar en V27 — la unique puede necesitar partial: `WHERE user_id IS NOT NULL`. PostgreSQL soporta partial unique; HSQLDB no, así que para test schema usar la versión sin partial y restringir el populator.)

Actualizar `persistence/src/test/resources/schema.sql` con la constraint.

`ProductViewServiceImpl.recordView` puede ahora atrapar `DataIntegrityViolationException` y caer al path "touch" si el insert detectó la unique violación.

## Verificación

- Test concurrente: dos threads llaman recordView simultáneamente; aserción: count = 1.
- `mvn test`.

## Justificación

- `wiki/concepts/persistence-spring-jdbc.md` §"race conditions"
- `docs/setup.md` §"schema parity"
- Plan original `products/plan_product-views.md` — promesa funcional "upsert"
