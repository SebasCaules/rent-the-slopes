-- Payment methods a product offers: CASH, BANK_TRANSFER or BOTH. Chosen per publication at publish/edit
-- time (no longer a per-user property). A product always offers at least one method, so the column is
-- NOT NULL with no NONE state.
ALTER TABLE products ADD COLUMN payment_preference VARCHAR(16) NOT NULL DEFAULT 'BANK_TRANSFER';
ALTER TABLE products ADD CONSTRAINT chk_product_payment_preference
    CHECK (payment_preference IN ('CASH', 'BANK_TRANSFER', 'BOTH'));

-- Backfill: under the previous model a CBU was required to publish, so every existing product's provider
-- could receive bank transfers — BANK_TRANSFER is the faithful historical value.
UPDATE products SET payment_preference = 'BANK_TRANSFER';
