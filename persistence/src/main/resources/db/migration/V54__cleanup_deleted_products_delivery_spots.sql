-- F-75: V49's backfill JOIN-ed every product into delivery_spots_per_product, including
-- soft-deleted ones (status = 'DELETED'), whereas the Java assignment path skips them.
-- Forward-only cleanup (V49 is already applied — never edit it): drop the stale rows seeded
-- for soft-deleted products. Data-only change, so the test schema.sql needs no structural update.
DELETE FROM delivery_spots_per_product
WHERE product_id IN (
    SELECT id FROM products WHERE status = 'DELETED'
);
