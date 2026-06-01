-- M-01: product_views had no UNIQUE (user_id, product_id), so the per-user view
-- upsert was racy and allowed duplicate rows for the same (user, product) pair.
-- Anonymous views (user_id IS NULL) are unaffected: NULL is not considered equal
-- to NULL under a UNIQUE constraint, so multiple anonymous rows per product remain allowed.
ALTER TABLE product_views
    ADD CONSTRAINT product_views_user_product_unique UNIQUE (user_id, product_id);
