-- New product status PAUSED_NO_PICKUP_SPOT: a publication that offers zero active pickup spots cannot be
-- rented, so it is system-paused (hidden from the catalog) until the provider sets up a pickup spot, at
-- which point it auto-reactivates to ACTIVE. Distinct from PAUSED so a provider's manual pause is never
-- auto-reactivated.

-- 0) Widen the status columns: the new value 'PAUSED_NO_PICKUP_SPOT' is 21 chars, over the old VARCHAR(20).
ALTER TABLE products ALTER COLUMN status TYPE VARCHAR(24);
ALTER TABLE products ALTER COLUMN status_before_review TYPE VARCHAR(24);

-- 1) Allow the new status in the products status check (pattern from V31).
ALTER TABLE products DROP CONSTRAINT IF EXISTS chk_product_status;
ALTER TABLE products ADD CONSTRAINT chk_product_status
    CHECK (status IN ('ACTIVE', 'PAUSED', 'DELETED', 'PENDING_LOCATION', 'UNDER_REVIEW', 'PAUSED_NO_PICKUP_SPOT'));

-- 2) Allow it as an administrative-review snapshot too, so starting a review on such a product (which
--    snapshots its current status into status_before_review) can never violate the check.
ALTER TABLE products DROP CONSTRAINT IF EXISTS chk_status_before_review;
ALTER TABLE products ADD CONSTRAINT chk_status_before_review
    CHECK (status_before_review IS NULL OR status_before_review IN ('ACTIVE', 'PAUSED', 'PAUSED_NO_PICKUP_SPOT'));

-- 3) Pause every ACTIVE product that offers no active pickup spot (condition mirrors
--    ProductPickupSpotJpaDao.findActiveSpotsByProductId). Only ACTIVE rows are touched — PAUSED / DELETED
--    / UNDER_REVIEW / PENDING_LOCATION are left alone. New/edited products always have >=1 spot via
--    @AtLeastOnePickupSpot, so only legacy rows match.
UPDATE products p SET status = 'PAUSED_NO_PICKUP_SPOT'
WHERE p.status = 'ACTIVE'
  AND NOT EXISTS (
    SELECT 1 FROM delivery_spots_per_product dspp
    JOIN user_delivery_spots uds ON uds.id = dspp.delivery_spot_id
    WHERE dspp.product_id = p.id AND dspp.active = TRUE AND uds.active = TRUE
  );
