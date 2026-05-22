CREATE TABLE IF NOT EXISTS locations (
    id             BIGSERIAL PRIMARY KEY,
    name           TEXT NOT NULL,
    country_region TEXT NOT NULL,
    status         TEXT NOT NULL DEFAULT 'ACTIVE'
                   CHECK (status IN ('ACTIVE', 'PENDING', 'REJECTED')),
    requester_id   BIGINT REFERENCES users(id) ON DELETE SET NULL,
    requested_at   TIMESTAMP NOT NULL DEFAULT NOW()
);

INSERT INTO locations (name, country_region, status) VALUES
    ('Bariloche',               'Río Negro, Argentina',        'ACTIVE'),
    ('San Martín de los Andes', 'Neuquén, Argentina',          'ACTIVE'),
    ('Mendoza',                 'Mendoza, Argentina',          'ACTIVE'),
    ('Ushuaia',                 'Tierra del Fuego, Argentina', 'ACTIVE');

ALTER TABLE products ADD COLUMN location_id BIGINT REFERENCES locations(id);

UPDATE products SET location_id = (
    SELECT l.id FROM locations l WHERE
        (products.location = 'BARILOCHE'  AND l.name = 'Bariloche')               OR
        (products.location = 'SAN_MARTIN' AND l.name = 'San Martín de los Andes') OR
        (products.location = 'MENDOZA'    AND l.name = 'Mendoza')                 OR
        (products.location = 'USHUAIA'    AND l.name = 'Ushuaia')
);

ALTER TABLE products ALTER COLUMN location_id SET NOT NULL;
ALTER TABLE products DROP COLUMN location;

ALTER TABLE products DROP CONSTRAINT IF EXISTS chk_product_status;
ALTER TABLE products ADD CONSTRAINT chk_product_status
    CHECK (status IN ('ACTIVE', 'PAUSED', 'DELETED', 'PENDING_LOCATION'));
