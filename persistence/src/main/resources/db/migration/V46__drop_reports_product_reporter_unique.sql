-- Product decision: a user may file multiple reports against the same product (no per-user limit).
-- This reverses M-02 / V37, which had added UNIQUE (product_id, reporter_user_id) to forbid duplicates.
-- Dropping the constraint re-allows repeat reports; the index backing it is removed with it.
ALTER TABLE reports
    DROP CONSTRAINT reports_product_reporter_unique;
