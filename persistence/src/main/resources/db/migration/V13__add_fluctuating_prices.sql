-- 1. inserted_at on prices for tie-breaking overlapping rows
ALTER TABLE prices
    ADD COLUMN inserted_at TIMESTAMPTZ NOT NULL DEFAULT NOW();

-- 2. total_price + currency on rents (added nullable, then backfilled, then made NOT NULL)
ALTER TABLE rents
    ADD COLUMN total_price NUMERIC(12,2),
    ADD COLUMN currency    VARCHAR(3);

-- 3. Backfill from the existing rents.price_id and the rent's block range
UPDATE rents r
SET total_price = sub.total,
    currency    = sub.currency
FROM (
    SELECT r2.id AS rent_id,
           p.amount * (b.block_to - b.block_from + 1) AS total,
           p.currency
    FROM rents r2
    JOIN blocks b ON b.id = r2.block_id
    JOIN prices p ON p.id = r2.price_id
) sub
WHERE r.id = sub.rent_id;

-- 4. Lock down the constraints once data is consistent
ALTER TABLE rents
    ALTER COLUMN total_price SET NOT NULL,
    ALTER COLUMN currency    SET NOT NULL;
