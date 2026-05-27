-- Mejora 3 — Dashboard agregado por producto + bulk uniforme.
-- Adds the BULK_REPORTS_RESOLVED admin action type for audit-log entries that represent a
-- single bulk operation over N pending reports of the same product.

ALTER TABLE admin_actions
    DROP CONSTRAINT IF EXISTS chk_admin_actions_action_type;
ALTER TABLE admin_actions
    ADD CONSTRAINT chk_admin_actions_action_type CHECK (action_type IN (
        'USER_DEACTIVATED', 'USER_REACTIVATED', 'USER_PROMOTED', 'USER_DEMOTED',
        'PRODUCT_PAUSED', 'PRODUCT_RESUMED', 'PRODUCT_DELETED',
        'PRODUCT_REVIEW_STARTED', 'PRODUCT_REVIEW_ENDED',
        'REPORT_RESOLVED', 'REPORT_REJECTED',
        'BULK_REPORTS_RESOLVED'
    ));
