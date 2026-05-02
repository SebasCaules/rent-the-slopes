INSERT INTO images (id, bytes) VALUES (1, X'010203');

INSERT INTO users (id, name, surname, email, password, verified) VALUES
    (1, '[PROVIDER]', '[SURNAME]', 'provider@populator.test', '[PASSWORD]', TRUE),
    (2, '[RENTER]',   '[SURNAME]', 'renter@populator.test',   '[PASSWORD]', TRUE);

INSERT INTO products (id, provider_id, title, description, location, condition, size, brand, gender, category, status)
VALUES (1, 1, '[TITLE]', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'ACTIVE');

INSERT INTO blocks (id, block_from, block_to, product_id)
VALUES (1, '2025-01-01', '2025-01-31', 1);

INSERT INTO prices (id, price_from, price_to, product_id, amount, currency, inserted_at, is_special)
VALUES (1, '2020-01-01', '9999-12-31', 1, 100.00, 'ARS', NOW(), FALSE);

ALTER TABLE images   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE users    ALTER COLUMN id RESTART WITH 100;
ALTER TABLE products ALTER COLUMN id RESTART WITH 100;
ALTER TABLE blocks   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE prices   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE rents    ALTER COLUMN id RESTART WITH 100;
