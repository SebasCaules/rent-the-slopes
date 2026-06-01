-- M-02: reports had no UNIQUE (product_id, reporter_user_id), so the same user
-- could file multiple reports against the same product (duplicate reports).

-- The table may already hold duplicates from before this constraint existed, so the bare
-- ALTER TABLE would fail with "could not create unique index ... is duplicated". Collapse each
-- (product_id, reporter_user_id) group to a single surviving row first. Survivor preference:
--   1. a report that was already resolved   (resolved_at IS NOT NULL) -> keeps moderation history
--   2. otherwise the most recently created  (created_at, then id)
-- and delete the rest.
DELETE FROM reports
WHERE id IN (
    SELECT id FROM (
        SELECT id,
               ROW_NUMBER() OVER (
                   PARTITION BY product_id, reporter_user_id
                   ORDER BY (resolved_at IS NOT NULL) DESC, created_at DESC, id DESC
               ) AS rn
        FROM reports
    ) ranked
    WHERE rn > 1
);

ALTER TABLE reports
    ADD CONSTRAINT reports_product_reporter_unique UNIQUE (product_id, reporter_user_id);
