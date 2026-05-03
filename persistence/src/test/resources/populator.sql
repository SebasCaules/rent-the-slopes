INSERT INTO images (id, bytes) VALUES (1, X'010203');

INSERT INTO users (
    id, name, surname, email, password, verified,
    verification_token, verification_token_expiration, verification_token_issued_at,
    reset_token, reset_token_expiration
) VALUES
    (1, '[PROVIDER_1]', '[SURNAME]', 'provider1@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL),
    (2, '[RENTER_A]', '[SURNAME]', 'renter-a@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL),
    (3, '[RENTER_B]', '[SURNAME]', 'renter-b@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL),
    (4, '[PROVIDER_2]', '[SURNAME]', 'provider2@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL),
    (5, '[PROVIDER_3]', '[SURNAME]', 'provider3@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL),
    (6, '[PROVIDER_4]', '[SURNAME]', 'provider4@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL),
    (7, '[UNVERIFIED]', '[SURNAME]', 'unverified@populator.test', '[PASSWORD]', FALSE, NULL, NULL, NULL, NULL, NULL),
    (8, '[UNVERIFIED_WITH_VERIFICATION_TOKEN]', '[SURNAME]', 'verification-token@populator.test', '[PASSWORD]', FALSE,
     'verification-token-populator', '2026-04-21 10:30:00', '2026-04-20 10:30:00', NULL, NULL),
    (9, '[UNVERIFIED_WITH_RESET_TOKEN]', '[SURNAME]', 'reset-token@populator.test', '[PASSWORD]', FALSE,
     NULL, NULL, NULL, 'reset-token-populator', '2026-04-21 10:30:00');

INSERT INTO products (id, provider_id, title, description, location, condition, size, brand, gender, category, status) VALUES
    (1, 1, 'Campera Rossignol Hero', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', 'Rossignol', 'MEN', 'JACKET', 'ACTIVE'),
    (2, 1, 'Campera Burton', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'S', 'Burton', 'WOMEN', 'JACKET', 'ACTIVE'),
    (3, 1, 'Campera Dakine', '[DESCRIPTION]', 'BARILOCHE', 'LIKE_NEW', 'L', 'Dakine', 'WOMEN', 'JACKET', 'ACTIVE'),
    (4, 1, 'Pantalon Burton Cargo', '[DESCRIPTION]', 'MENDOZA', 'GOOD', 'L', 'Burton', 'WOMEN', 'PANTS', 'ACTIVE'),
    (5, 1, 'Pantalon Salomon', '[DESCRIPTION]', 'MENDOZA', 'FAIR', 'XL', 'Salomon', 'MEN', 'PANTS', 'ACTIVE'),
    (6, 1, 'Casco Smith', '[DESCRIPTION]', 'USHUAIA', 'LIKE_NEW', NULL, 'Smith', 'UNISEX', 'HELMET', 'ACTIVE'),
    (7, 1, 'Casco POC', '[DESCRIPTION]', 'USHUAIA', 'GOOD', NULL, 'POC', 'UNISEX', 'HELMET', 'ACTIVE'),
    (8, 1, 'Anteojos Oakley', '[DESCRIPTION]', 'BARILOCHE', 'NEW', NULL, 'Oakley', 'UNISEX', 'GOGGLES', 'ACTIVE'),
    (9, 1, 'Botas Head', '[DESCRIPTION]', 'MENDOZA', 'GOOD', 'EU_40', 'Head', 'MEN', 'SKI_BOOTS', 'ACTIVE'),
    (10, 1, 'Campera Rip Curl', '[DESCRIPTION]', 'BARILOCHE', 'FAIR', 'XL', 'Rip Curl', 'WOMEN', 'JACKET', 'ACTIVE'),
    (11, 1, 'Guantes Spyder', '[DESCRIPTION]', 'MENDOZA', 'LIKE_NEW', NULL, 'Spyder', 'WOMEN', 'GLOVES', 'ACTIVE'),
    (12, 1, 'Capa Media Under Armor', '[DESCRIPTION]', 'USHUAIA', 'FAIR', 'M', 'Under Armor', 'MEN', 'MID_LAYER', 'ACTIVE'),
    (13, 1, 'Pantalon Quiksilver', '[DESCRIPTION]', 'BARILOCHE', 'GOOD', 'M', 'Quiksilver', 'MEN', 'PANTS', 'ACTIVE'),
    (14, 1, 'Campera Paused', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'PAUSED'),
    (15, 1, 'Campera Deleted', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (16, 1, 'Campera Sin Precio', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (17, 5, 'Botas Proveedor 3', '[DESCRIPTION]', 'MENDOZA', 'GOOD', 'EU_40', '[BRAND]', 'MEN', 'SKI_BOOTS', 'PAUSED'),
    (18, 4, 'Campera Proveedor 2', '[DESCRIPTION]', 'USHUAIA', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'PAUSED');

INSERT INTO prices (id, price_from, price_to, product_id, amount, currency, inserted_at, is_special) VALUES
    (1, '2020-01-01', '9999-12-31', 1, 100.00, 'ARS', '2025-01-01 00:00:00', FALSE),
    (2, '2020-01-01', '9999-12-31', 2, 50.00, 'USD', '2025-01-01 00:00:00', FALSE),
    (3, '2020-01-01', '9999-12-31', 3, 60.00, 'EUR', '2025-01-01 00:00:00', FALSE),
    (4, '2020-01-01', '9999-12-31', 4, 200.00, 'ARS', '2025-01-01 00:00:00', FALSE),
    (5, '2020-01-01', '9999-12-31', 5, 100.00, 'USD', '2025-01-01 00:00:00', FALSE),
    (6, '2020-01-01', '9999-12-31', 6, 75.00, 'ARS', '2025-01-01 00:00:00', FALSE),
    (7, '2020-01-01', '9999-12-31', 7, 25.00, 'USD', '2025-01-01 00:00:00', FALSE),
    (8, '2020-01-01', '9999-12-31', 8, 80.00, 'EUR', '2025-01-01 00:00:00', FALSE),
    (9, '2020-01-01', '9999-12-31', 9, 150.00, 'USD', '2025-01-01 00:00:00', FALSE),
    (10, '2020-01-01', '9999-12-31', 10, 90.00, 'ARS', '2025-01-01 00:00:00', FALSE),
    (11, '2020-01-01', '9999-12-31', 11, 30.00, 'EUR', '2025-01-01 00:00:00', FALSE),
    (12, '2020-01-01', '9999-12-31', 12, 120.00, 'ARS', '2025-01-01 00:00:00', FALSE),
    (13, '2020-01-01', '9999-12-31', 13, 70.00, 'USD', '2025-01-01 00:00:00', FALSE),
    (14, '2020-01-01', '9999-12-31', 14, 100.00, 'ARS', '2025-01-01 00:00:00', FALSE),
    (15, '2020-01-01', '9999-12-31', 15, 100.00, 'ARS', '2025-01-01 00:00:00', FALSE);

INSERT INTO blocks (id, block_from, block_to, product_id) VALUES
    (1, '2025-01-01', '2025-01-31', 1),
    (2, '2025-03-01', '2025-03-07', 17),
    (3, '2025-04-01', '2025-04-07', 18);

INSERT INTO rents (id, product_id, block_id, renter_id, status, total_price, currency) VALUES
    (1, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (2, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (3, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (4, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (5, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (6, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (7, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (8, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (9, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (10, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (11, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (12, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (13, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (14, 18, 3, 3, 'PENDING', 100.00, 'ARS'),
    (15, 18, 3, 3, 'PENDING', 100.00, 'ARS'),
    (16, 18, 3, 3, 'APPROVED', 100.00, 'ARS'),
    (17, 18, 3, 3, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (18, 17, 2, 3, 'PAYMENT_PENDING', 100.00, 'ARS'),
    (19, 17, 2, 3, 'PAYMENT_ACCEPTANCE_EXPIRED', 100.00, 'ARS');

INSERT INTO user_favorites (user_id, product_id) VALUES
    (2, 1), (2, 2), (2, 3), (2, 4), (2, 5), (2, 6), (2, 7),
    (2, 8), (2, 9), (2, 10), (2, 11), (2, 12), (2, 13);

-- para que los tests que insertan datos no choquen con los datos iniciales
ALTER TABLE images   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE users    ALTER COLUMN id RESTART WITH 100;
ALTER TABLE products ALTER COLUMN id RESTART WITH 100;
ALTER TABLE blocks   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE prices   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE rents    ALTER COLUMN id RESTART WITH 100;
