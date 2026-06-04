ALTER TABLE locations ADD COLUMN featured BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE locations SET featured = TRUE WHERE id IN (1, 2, 3, 4);
