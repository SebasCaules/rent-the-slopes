-- Issue #20: Admin invite hijack. Stub created via inviteAdmin no longer gets role=ADMIN
-- directly; a unique invite token is required to complete registration and be promoted.
ALTER TABLE users
    ADD COLUMN invited_as_admin BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE users
    ADD COLUMN admin_invite_token VARCHAR(128);

ALTER TABLE users
    ADD COLUMN admin_invite_expires_at TIMESTAMP;

CREATE UNIQUE INDEX uk_users_admin_invite_token ON users (admin_invite_token);
