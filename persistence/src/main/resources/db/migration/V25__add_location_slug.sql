ALTER TABLE locations ADD COLUMN slug VARCHAR(50);

UPDATE locations SET slug = 'bariloche'   WHERE id = 1;
UPDATE locations SET slug = 'san-martin'  WHERE id = 2;
UPDATE locations SET slug = 'mendoza'     WHERE id = 3;
UPDATE locations SET slug = 'ushuaia'     WHERE id = 4;

ALTER TABLE locations ADD CONSTRAINT uq_location_slug UNIQUE (slug);
