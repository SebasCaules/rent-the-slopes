-- Corrects the blanket BANK_TRANSFER backfill from V52/V53: a provider without a CBU cannot receive
-- bank transfers, so their publications (and the rent snapshots that copied them) must offer cash only.
--
-- Added as a NEW migration (not an edit of V52/V53) because those are already applied — Flyway would
-- fail the checksum on an in-place edit. Idempotent: on a DB already corrected by hand this updates 0 rows;
-- on a fresh DB it runs right after V52/V53 and fixes the providers that have no CBU.

-- Publications of CBU-less providers → cash only.
UPDATE products p SET payment_preference = 'CASH'
WHERE p.payment_preference IN ('BANK_TRANSFER', 'BOTH')
  AND NOT EXISTS (SELECT 1 FROM users u
                  WHERE u.id = p.provider_id AND u.cbu IS NOT NULL AND TRIM(u.cbu) <> '');

-- Rent snapshots whose product's provider has no CBU → cash only (keeps the snapshot consistent and
-- prevents a pending rent from offering a transfer to a provider that can't receive it).
UPDATE rents r SET payment_preference = 'CASH'
WHERE r.payment_preference IN ('BANK_TRANSFER', 'BOTH')
  AND NOT EXISTS (SELECT 1 FROM products p JOIN users u ON u.id = p.provider_id
                  WHERE p.id = r.product_id AND u.cbu IS NOT NULL AND TRIM(u.cbu) <> '');
