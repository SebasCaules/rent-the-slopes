-- Replace the V18 many-to-many user_roles table with a single role column on users.

ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(32) NOT NULL DEFAULT 'ROLE_USER';

ALTER TABLE users DROP CONSTRAINT IF EXISTS chk_users_role;
ALTER TABLE users ADD CONSTRAINT chk_users_role CHECK (role IN ('ROLE_USER', 'ROLE_ADMIN'));

-- Backfill: any user that was admin in user_roles becomes admin in users.role.
UPDATE users SET role = 'ROLE_ADMIN'
WHERE id IN (SELECT user_id FROM user_roles WHERE role = 'ROLE_ADMIN');

DROP INDEX IF EXISTS idx_user_roles_user;
DROP TABLE IF EXISTS user_roles;
