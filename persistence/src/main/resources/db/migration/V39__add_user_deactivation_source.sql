-- Adds the deactivation_source column to users so the app can distinguish a self-service soft
-- delete (SELF, recoverable by the user) from an administrative ban (ADMIN, not recoverable).
-- NULL on active users.
ALTER TABLE users
    ADD COLUMN deactivation_source VARCHAR(20) NULL;

-- Backfill: any preexisting disabled user is the result of an administrative action — the
-- self-service flow did not exist before this migration.
UPDATE users SET deactivation_source = 'ADMIN'
    WHERE enabled = FALSE AND deactivation_source IS NULL;
