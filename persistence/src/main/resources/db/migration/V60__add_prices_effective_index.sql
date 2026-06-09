-- ProductJpaDao EFFECTIVE_PRICE_JOIN: correlated subquery selects the effective price per product.
-- This index lets PostgreSQL resolve each subquery evaluation with an index scan instead of a
-- seq scan, covering the product_id equality, the date-range filter, and the ORDER BY without
-- an extra sort step.
CREATE INDEX IF NOT EXISTS idx_prices_product_effective
    ON prices (product_id, price_from, price_to, inserted_at DESC, id DESC);
