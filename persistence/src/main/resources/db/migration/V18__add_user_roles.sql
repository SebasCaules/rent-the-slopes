CREATE TABLE IF NOT EXISTS user_roles (
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role    VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, role),
    CONSTRAINT chk_user_roles_role CHECK (role IN ('ROLE_USER', 'ROLE_ADMIN'))
);

CREATE INDEX IF NOT EXISTS idx_user_roles_user ON user_roles(user_id);

-- Backfill: every existing user gets ROLE_USER (otherwise they cannot log in).
INSERT INTO user_roles (user_id, role)
SELECT id, 'ROLE_USER' FROM users
ON CONFLICT (user_id, role) DO NOTHING;
