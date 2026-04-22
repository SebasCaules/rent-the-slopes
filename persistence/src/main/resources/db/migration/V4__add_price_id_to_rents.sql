ALTER TABLE rents ADD COLUMN price_id INTEGER REFERENCES prices(id) ON DELETE SET NULL;

UPDATE rents r
SET price_id = (
    SELECT p.id
    FROM prices p
    JOIN blocks b ON b.id = r.block_id
    WHERE p.product_id = r.product_id
      AND b.block_from >= p.price_from
      AND b.block_from <= p.price_to
    ORDER BY p.price_from DESC
    LIMIT 1
)
WHERE r.price_id IS NULL;