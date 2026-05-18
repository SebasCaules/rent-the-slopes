ALTER TABLE users
    ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN deactivated_at TIMESTAMP NULL,
    ADD COLUMN deactivated_by_user_id BIGINT NULL REFERENCES users(id),
    ADD COLUMN deactivation_reason VARCHAR(500) NULL;
