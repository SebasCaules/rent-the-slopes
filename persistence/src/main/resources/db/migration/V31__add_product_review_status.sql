-- Mejora 1 — Pausa interim (UNDER_REVIEW)
-- Extends ProductStatus with UNDER_REVIEW and adds a snapshot column to restore the
-- previous status when the administrative review ends without a terminal resolution.

ALTER TABLE products
    ADD COLUMN status_before_review VARCHAR(20) NULL;

ALTER TABLE products
    ADD CONSTRAINT chk_status_before_review
    CHECK (status_before_review IS NULL OR status_before_review IN ('ACTIVE', 'PAUSED'));

-- Extend the existing chk_product_status (added by V29) to allow UNDER_REVIEW.
ALTER TABLE products DROP CONSTRAINT IF EXISTS chk_product_status;
ALTER TABLE products ADD CONSTRAINT chk_product_status
    CHECK (status IN ('ACTIVE', 'PAUSED', 'DELETED', 'PENDING_LOCATION', 'UNDER_REVIEW'));

-- Extend the AdminActionType check to allow PRODUCT_REVIEW_STARTED / _ENDED.
ALTER TABLE admin_actions
    DROP CONSTRAINT IF EXISTS chk_admin_actions_action_type;
ALTER TABLE admin_actions
    ADD CONSTRAINT chk_admin_actions_action_type CHECK (action_type IN (
        'USER_DEACTIVATED', 'USER_REACTIVATED', 'USER_PROMOTED', 'USER_DEMOTED',
        'PRODUCT_PAUSED', 'PRODUCT_RESUMED', 'PRODUCT_DELETED',
        'PRODUCT_REVIEW_STARTED', 'PRODUCT_REVIEW_ENDED',
        'REPORT_RESOLVED', 'REPORT_REJECTED'
    ));
