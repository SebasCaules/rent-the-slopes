ALTER TABLE users ADD COLUMN IF NOT EXISTS availability_from TIME;
ALTER TABLE users ADD COLUMN IF NOT EXISTS availability_to TIME;

UPDATE users SET availability_from = availability_time WHERE availability_time IS NOT NULL;

ALTER TABLE users DROP COLUMN IF EXISTS availability_time;