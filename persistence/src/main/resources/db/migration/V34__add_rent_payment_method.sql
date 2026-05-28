-- Issue #10 — CBU / payment proof deadlock.
-- Adds payment_method to differentiate the canonical flow (UPLOAD: renter uploads a proof image)
-- from the escape hatch when the provider has no CBU configured (CASH: renter and provider
-- coordinated the payment outside the platform; no proof image stored).
--
-- DEFAULT 'UPLOAD' is intentional so historical rows keep their original semantics.

ALTER TABLE rents
    ADD COLUMN payment_method VARCHAR(16) NOT NULL DEFAULT 'UPLOAD';

ALTER TABLE rents
    ADD CONSTRAINT chk_rent_payment_method
        CHECK (payment_method IN ('UPLOAD', 'CASH'));
