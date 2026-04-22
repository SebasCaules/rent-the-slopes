-- Verified flag (backfills existing users as verified; new users insert FALSE explicitly)
ALTER TABLE users ADD COLUMN IF NOT EXISTS verified BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ALTER COLUMN verified SET DEFAULT FALSE;

-- Inline verification token
ALTER TABLE users ADD COLUMN IF NOT EXISTS verification_token VARCHAR(64);
ALTER TABLE users ADD COLUMN IF NOT EXISTS verification_token_expiration TIMESTAMP;
ALTER TABLE users ADD COLUMN IF NOT EXISTS verification_token_issued_at TIMESTAMP;

-- Inline reset token
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_token VARCHAR(64);
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_token_expiration TIMESTAMP;
ALTER TABLE users ADD COLUMN IF NOT EXISTS cbu VARCHAR(64);

-- Preferred language (BCP-47 tag, e.g. "es", "en")
ALTER TABLE users ADD COLUMN IF NOT EXISTS preferred_language VARCHAR(10);

-- Indexes for token lookups
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_verification_token ON users(verification_token) WHERE verification_token IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_reset_token        ON users(reset_token)        WHERE reset_token        IS NOT NULL;
