CREATE TABLE admin_actions (
    id BIGSERIAL PRIMARY KEY,
    admin_user_id BIGINT NOT NULL REFERENCES users(id),
    action_type VARCHAR(40) NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT NOT NULL,
    reason VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT chk_admin_actions_target_type CHECK (target_type IN ('USER', 'PRODUCT', 'REPORT')),
    CONSTRAINT chk_admin_actions_action_type CHECK (action_type IN (
        'USER_DEACTIVATED', 'USER_REACTIVATED', 'USER_PROMOTED', 'USER_DEMOTED',
        'PRODUCT_PAUSED', 'PRODUCT_RESUMED', 'PRODUCT_DELETED',
        'REPORT_RESOLVED', 'REPORT_REJECTED'
    ))
);

CREATE INDEX idx_admin_actions_target ON admin_actions (target_type, target_id);
CREATE INDEX idx_admin_actions_admin_user ON admin_actions (admin_user_id);
CREATE INDEX idx_admin_actions_created_at ON admin_actions (created_at DESC);
