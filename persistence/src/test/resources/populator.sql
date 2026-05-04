INSERT INTO images (id, bytes, protected) VALUES
    (1, X'010203', FALSE),
    (2, X'0A141E', FALSE),
    (3, X'010203', FALSE),
    (4, X'040506', FALSE);

INSERT INTO users (
    id, name, surname, email, password, verified,
    verification_token, verification_token_expiration, verification_token_issued_at,
    reset_token, reset_token_expiration, role
) VALUES
    (1, '[PROVIDER_1]', '[SURNAME]', 'provider1@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_ADMIN'),
    (2, '[RENTER_A]', '[SURNAME]', 'renter-a@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER'),
    (3, '[RENTER_B]', '[SURNAME]', 'renter-b@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER'),
    (4, '[PROVIDER_2]', '[SURNAME]', 'provider2@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER'),
    (5, '[PROVIDER_3]', '[SURNAME]', 'provider3@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER'),
    (6, '[PROVIDER_4]', '[SURNAME]', 'provider4@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER'),
    (7, '[UNVERIFIED]', '[SURNAME]', 'unverified@populator.test', '[PASSWORD]', FALSE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER'),
    (8, '[UNVERIFIED_WITH_VERIFICATION_TOKEN]', '[SURNAME]', 'verification-token@populator.test', '[PASSWORD]', FALSE,
     'verification-token-populator', '2026-04-21 10:30:00', '2026-04-20 10:30:00', NULL, NULL, 'ROLE_USER'),
    (9, '[UNVERIFIED_WITH_RESET_TOKEN]', '[SURNAME]', 'reset-token@populator.test', '[PASSWORD]', FALSE,
     NULL, NULL, NULL, 'reset-token-populator', '2026-04-21 10:30:00', 'ROLE_USER'),
    (10, '[RENTER_TWO_FAVORITES]', '[SURNAME]', 'two-favorites@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER'),
    (11, '[PROVIDER_TWO_RENTS]', '[SURNAME]', 'provider-two-rents@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER');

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
    (16, 1, 'Fixture Deleted Default Price', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (17, 5, 'Botas Proveedor 3', '[DESCRIPTION]', 'MENDOZA', 'GOOD', 'EU_40', '[BRAND]', 'MEN', 'SKI_BOOTS', 'PAUSED'),
    (18, 4, 'Campera Proveedor 2', '[DESCRIPTION]', 'USHUAIA', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'PAUSED'),
    (19, 1, 'Fixture Price Mixed Rows', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (20, 1, 'Fixture Price Latest Default', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (21, 1, 'Fixture Price With Special', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (22, 1, 'Fixture Price With Expired Special', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (23, 1, 'Fixture Price Duplicate Specials', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (24, 1, 'Fixture Price Multiple Specials', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (25, 1, 'Fixture Price Overlapping Rows', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (26, 1, 'Fixture Price Special Current Wins', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (27, 5, 'Fixture Block Without Rent', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (28, 5, 'Fixture Block Payment Pending', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (29, 5, 'Fixture Block Payment Accepted', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (30, 5, 'Fixture Block Cancelled', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (31, 5, 'Fixture Block Payment Cancelled', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (32, 11, 'Fixture Provider Two Rents', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (33, 5, 'Fixture Block Rejected', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (34, 5, 'Fixture Block Payment Rejected', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (35, 5, 'Fixture Block Payment Expired', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (36, 5, 'Fixture Block Expired', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (37, 5, 'Fixture Block Payment Acceptance Expired', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED'),
    (38, 5, 'Fixture Block Approved', '[DESCRIPTION]', 'BARILOCHE', 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED');

INSERT INTO prices (id, price_from, price_to, product_id, amount, currency, inserted_at) VALUES
    (1, '2020-01-01', NULL, 1, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (2, '2020-01-01', NULL, 2, 50.00, 'USD', '2025-01-01 00:00:00'),
    (3, '2020-01-01', NULL, 3, 60.00, 'EUR', '2025-01-01 00:00:00'),
    (4, '2020-01-01', NULL, 4, 200.00, 'ARS', '2025-01-01 00:00:00'),
    (5, '2020-01-01', NULL, 5, 100.00, 'USD', '2025-01-01 00:00:00'),
    (6, '2020-01-01', NULL, 6, 75.00, 'ARS', '2025-01-01 00:00:00'),
    (7, '2020-01-01', NULL, 7, 25.00, 'USD', '2025-01-01 00:00:00'),
    (8, '2020-01-01', NULL, 8, 80.00, 'EUR', '2025-01-01 00:00:00'),
    (9, '2020-01-01', NULL, 9, 150.00, 'USD', '2025-01-01 00:00:00'),
    (10, '2020-01-01', NULL, 10, 90.00, 'ARS', '2025-01-01 00:00:00'),
    (11, '2020-01-01', NULL, 11, 30.00, 'EUR', '2025-01-01 00:00:00'),
    (12, '2020-01-01', NULL, 12, 120.00, 'ARS', '2025-01-01 00:00:00'),
    (13, '2020-01-01', NULL, 13, 70.00, 'USD', '2025-01-01 00:00:00'),
    (14, '2020-01-01', NULL, 14, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (15, '2020-01-01', NULL, 15, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (16, '1990-01-01', '2000-01-01', 19, 50.00, 'ARS', '2025-01-01 00:00:00'),
    (17, '2020-01-01', NULL, 19, 50.00, 'ARS', '2025-01-02 00:00:00'),
    (18, '2030-01-10', '2030-01-20', 19, 80.00, 'ARS', '2025-01-03 00:00:00'),
    (19, '2020-01-01', NULL, 20, 50.00, 'ARS', '2025-01-01 00:00:00'),
    (20, '2020-01-01', NULL, 20, 100.00, 'ARS', '2025-06-01 00:00:00'),
    (21, '2030-01-10', '2030-01-20', 21, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (22, '1990-01-01', '2000-01-01', 22, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (23, '2030-01-10', '2030-01-20', 23, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (24, '2030-01-10', '2030-01-20', 23, 120.00, 'ARS', '2025-06-01 00:00:00'),
    (25, '2030-01-10', '2030-01-20', 24, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (26, '2030-02-01', '2030-02-10', 24, 120.00, 'ARS', '2025-01-01 00:00:00'),
    (27, '2020-01-01', NULL, 25, 50.00, 'ARS', '2025-01-01 00:00:00'),
    (28, '2026-05-15', '2026-05-20', 25, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (29, '2020-01-01', NULL, 26, 50.00, 'ARS', '2025-01-01 00:00:00'),
    (30, '2026-01-01', '2099-12-31', 26, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (31, '2020-01-01', NULL, 32, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (32, '2020-01-01', NULL, 33, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (33, '2020-01-01', NULL, 34, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (34, '2020-01-01', NULL, 35, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (35, '2020-01-01', NULL, 36, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (36, '2020-01-01', NULL, 37, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (37, '2020-01-01', NULL, 38, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (38, '2020-01-01', NULL, 16, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (39, '2020-01-01', NULL, 17, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (40, '2020-01-01', NULL, 18, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (41, '2020-01-01', NULL, 21, 50.00, 'ARS', '2024-01-01 00:00:00'),
    (42, '2020-01-01', NULL, 22, 50.00, 'ARS', '2024-01-01 00:00:00'),
    (43, '2020-01-01', NULL, 23, 50.00, 'ARS', '2024-01-01 00:00:00'),
    (44, '2020-01-01', NULL, 24, 50.00, 'ARS', '2024-01-01 00:00:00'),
    (45, '2020-01-01', NULL, 27, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (46, '2020-01-01', NULL, 28, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (47, '2020-01-01', NULL, 29, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (48, '2020-01-01', NULL, 30, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (49, '2020-01-01', NULL, 31, 100.00, 'ARS', '2025-01-01 00:00:00');

INSERT INTO blocks (id, block_from, block_to, product_id) VALUES
    (1, '2025-01-01', '2025-01-31', 1),
    (2, '2025-03-01', '2025-03-07', 17),
    (3, '2025-04-01', '2025-04-07', 18),
    (4, '2026-06-01', '2026-06-07', 27),
    (5, '2026-06-01', '2026-06-07', 28),
    (6, '2026-06-01', '2026-06-07', 29),
    (7, '2026-06-01', '2026-06-07', 30),
    (8, '2026-06-01', '2026-06-07', 31),
    (9, '2026-07-01', '2026-07-07', 32),
    (10, '2026-06-01', '2026-06-07', 33),
    (11, '2026-06-01', '2026-06-07', 34),
    (12, '2026-06-01', '2026-06-07', 35),
    (13, '2026-06-01', '2026-06-07', 36),
    (14, '2026-06-01', '2026-06-07', 37),
    (15, '2026-06-01', '2026-06-07', 38);

INSERT INTO rents (id, product_id, block_id, renter_id, status, total_price, currency) VALUES
    (1, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (2, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (3, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (4, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (5, 18, 3, 3, 'PENDING', 100.00, 'ARS'),
    (6, 18, 3, 3, 'PENDING', 100.00, 'ARS'),
    (7, 18, 3, 3, 'APPROVED', 100.00, 'ARS'),
    (8, 18, 3, 3, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (9, 17, 2, 3, 'PAYMENT_PENDING', 100.00, 'ARS'),
    (10, 17, 2, 3, 'PAYMENT_ACCEPTANCE_EXPIRED', 100.00, 'ARS'),
    (11, 17, 2, 3, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (12, 28, 5, 4, 'PAYMENT_PENDING', 100.00, 'ARS'),
    (13, 29, 6, 4, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (14, 30, 7, 4, 'CANCELLED', 100.00, 'ARS'),
    (15, 31, 8, 4, 'PAYMENT_CANCELLED', 100.00, 'ARS'),
    (16, 32, 9, 6, 'PENDING', 100.00, 'ARS'),
    (17, 32, 9, 6, 'APPROVED', 100.00, 'ARS'),
    (18, 33, 10, 4, 'REJECTED', 100.00, 'ARS'),
    (19, 34, 11, 4, 'PAYMENT_CANCELLED', 100.00, 'ARS'),
    (20, 35, 12, 4, 'PAYMENT_EXPIRED', 100.00, 'ARS'),
    (21, 36, 13, 4, 'EXPIRED', 100.00, 'ARS'),
    (22, 37, 14, 4, 'PAYMENT_ACCEPTANCE_EXPIRED', 100.00, 'ARS'),
    (23, 38, 15, 4, 'APPROVED', 100.00, 'ARS');

UPDATE rents SET reminder_sent = TRUE WHERE id = 12;

INSERT INTO product_images (product_id, image_id, position) VALUES
    (1, 1, 1),
    (1, 2, 2),
    (1, 3, 3);

INSERT INTO image_access (image_id, user_id) VALUES
    (2, 1);

INSERT INTO reviews (id, product_id, reviewer_id, rent_id, rating, comment, created_at) VALUES
    (1, 1, 2, 1, 3, '[COMMENT_1]', '2024-01-01 10:00:00'),
    (2, 1, 2, 2, 5, '[COMMENT_2]', '2024-06-01 10:00:00'),
    (3, 1, 2, 3, 4, '[COMMENT_3]', '2024-05-01 10:00:00'),
    (4, 17, 3, 11, 4, '[COMMENT_7]', '2024-07-01 10:00:00');

INSERT INTO user_favorites (user_id, product_id) VALUES
    (2, 1), (2, 2), (2, 3),
    (10, 1), (10, 2);

-- para que los tests que insertan datos no choquen con los datos iniciales
ALTER TABLE images   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE users    ALTER COLUMN id RESTART WITH 100;
ALTER TABLE products ALTER COLUMN id RESTART WITH 100;
ALTER TABLE blocks   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE prices   ALTER COLUMN id RESTART WITH 100;
ALTER TABLE rents    ALTER COLUMN id RESTART WITH 100;
ALTER TABLE reviews  ALTER COLUMN id RESTART WITH 100;
