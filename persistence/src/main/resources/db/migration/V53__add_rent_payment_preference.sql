-- Snapshot of the payment methods the provider offered for the product AT THE TIME the rent was created.
-- The provider can edit the product's methods later, but a rent keeps what was offered when it was booked.
ALTER TABLE rents ADD COLUMN payment_preference VARCHAR(16) NOT NULL DEFAULT 'BANK_TRANSFER';
ALTER TABLE rents ADD CONSTRAINT chk_rent_payment_preference
    CHECK (payment_preference IN ('CASH', 'BANK_TRANSFER', 'BOTH'));

-- Backfill the snapshot for existing rents from their product's current value (the closest we can
-- reconstruct historically).
UPDATE rents r SET payment_preference =
    (SELECT p.payment_preference FROM products p WHERE p.id = r.product_id);
