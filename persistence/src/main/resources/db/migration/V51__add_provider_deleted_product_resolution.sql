-- Allow the new auto-applied resolution PROVIDER_DELETED_PRODUCT.
-- When a product's own provider deletes it, every pending report on that product is concluded
-- (status RESOLVED) with this resolution. Distinct from PRODUCT_DELETED (admin-driven removal).
ALTER TABLE reports DROP CONSTRAINT IF EXISTS chk_reports_resolution;
ALTER TABLE reports ADD CONSTRAINT chk_reports_resolution CHECK (resolution IS NULL OR resolution IN (
    'NO_ACTION', 'PRODUCT_PAUSED', 'PRODUCT_DELETED', 'USER_DEACTIVATED', 'PROVIDER_DELETED_PRODUCT'
));
