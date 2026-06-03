-- PAW20-218 fix: a brand-new publication was being flagged as "no reservations in 30+ days"
-- the instant it was created, because the stale rule only looked at the absence of recent rents
-- and never at how long the product had been published. A product can only be "stale by 30 days
-- of inactivity" once it has been published for more than 30 days.
--
-- First-class publication timestamp on products. The stale guard (RentServiceImpl.findStaleProductIds)
-- intersects "published more than 30 days ago" with "no recent non-cancelled rent". The 30 and the
-- date math live in the service; the temporal filter (created_at < cutoff) lives in ProductDao SQL.
--
-- DEFAULT NOW() covers rows inserted after this migration. The column is set by the DB, so the
-- entity maps it insertable=false/updatable=false (same pattern as prices.inserted_at).
ALTER TABLE products
    ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT NOW();

-- Backfill existing rows with a realistic historical publish date: the instant the product's first
-- price row was inserted. prices.inserted_at is set by the DB and price rows are never deleted
-- (insert-always pattern), so MIN(inserted_at) per product is the moment the product was published.
-- Products without any price row (impossible by domain invariant, but kept safe) keep the DEFAULT NOW().
UPDATE products p
   SET created_at = sub.first_inserted_at
  FROM (
        SELECT product_id, MIN(inserted_at) AS first_inserted_at
          FROM prices
         GROUP BY product_id
       ) sub
 WHERE p.id = sub.product_id;
