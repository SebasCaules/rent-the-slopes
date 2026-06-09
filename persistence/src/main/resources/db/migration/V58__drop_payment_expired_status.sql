-- H-76: PAYMENT_EXPIRED was an orphan rent status — no transition ever wrote it
-- (the expirePayment/expireRent flows were removed long ago). Collapse any legacy rows
-- into EXPIRED (same dashboard category) and drop the value from the CHECK constraint.
-- Forward-only: the already-applied V2/V9/V28 migrations are left untouched.
UPDATE rents SET status = 'EXPIRED' WHERE status = 'PAYMENT_EXPIRED';

ALTER TABLE rents DROP CONSTRAINT IF EXISTS chk_rent_status;
ALTER TABLE rents ADD CONSTRAINT chk_rent_status CHECK (status IN (
    'PENDING','APPROVED','REJECTED','CANCELLED',
    'PAYMENT_PENDING','PAYMENT_ACCEPTED','PAYMENT_CANCELLED',
    'EXPIRED','PAYMENT_ACCEPTANCE_EXPIRED',
    'RETURN_PENDING','RETURNED','RETURN_LATE'
));
