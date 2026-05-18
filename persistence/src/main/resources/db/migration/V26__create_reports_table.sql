CREATE TABLE reports (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    reporter_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason VARCHAR(40) NOT NULL,
    comments VARCHAR(1000),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    resolution VARCHAR(40),
    created_at TIMESTAMP NOT NULL,
    resolved_at TIMESTAMP,
    resolved_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT chk_reports_reason CHECK (reason IN (
        'INAPPROPRIATE_CONTENT', 'FRAUDULENT_LISTING', 'MISLEADING_INFO',
        'PROHIBITED_ITEM', 'SPAM_DUPLICATE', 'OTHER'
    )),
    CONSTRAINT chk_reports_status CHECK (status IN ('PENDING', 'RESOLVED', 'REJECTED')),
    CONSTRAINT chk_reports_resolution CHECK (resolution IS NULL OR resolution IN (
        'NO_ACTION', 'PRODUCT_PAUSED', 'PRODUCT_DELETED', 'USER_DEACTIVATED'
    ))
);

CREATE INDEX idx_reports_status ON reports (status);
CREATE INDEX idx_reports_product ON reports (product_id);
CREATE INDEX idx_reports_reporter ON reports (reporter_user_id);
CREATE INDEX idx_reports_created_at ON reports (created_at DESC);
