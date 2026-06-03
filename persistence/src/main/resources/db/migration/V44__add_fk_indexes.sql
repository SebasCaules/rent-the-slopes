-- Performance: PostgreSQL does NOT auto-create an index on the *referencing* column of a foreign
-- key (only the referenced PK is indexed). V1__initial_schema.sql declares these FKs with REFERENCES
-- only, so every join / correlated subquery over them falls back to a sequential scan that grows with
-- the provider's data. The symptom was a freeze on product delete: the delete itself is one cheap
-- soft-delete UPDATE, but the redirect re-renders /my-listings, which materializes Product entities
-- carrying two correlated rating subqueries (reviews -> rents -> products). With rents.product_id,
-- reviews.rent_id and products.provider_id all unindexed, those subqueries seq-scan the whole tables.
--
-- These indexes are pure performance: they change no behavior, no data, no constraints. IF NOT EXISTS
-- mirrors the convention already used by V27/V18.
CREATE INDEX IF NOT EXISTS idx_rents_product_id     ON rents (product_id);
CREATE INDEX IF NOT EXISTS idx_reviews_rent_id      ON reviews (rent_id);
CREATE INDEX IF NOT EXISTS idx_products_provider_id ON products (provider_id);
CREATE INDEX IF NOT EXISTS idx_prices_product_id    ON prices (product_id);
