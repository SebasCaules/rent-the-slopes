INSERT INTO images (id, bytes, protected) VALUES
    (1, X'010203', FALSE),
    (2, X'0A141E', FALSE),
    (3, X'010203', FALSE),
    (4, X'040506', FALSE),
    (5, X'070809', FALSE),
    (6, X'0A0B0C', FALSE),
    (7, X'0D0E0F', TRUE);   -- protected fixture (no product_images/review_images ref): isProtected DAO test

INSERT INTO users (
    id, name, surname, email, password, verified,
    verification_token, verification_token_expiration, verification_token_issued_at,
    reset_token, reset_token_expiration, role, enabled
) VALUES
    (1, '[PROVIDER_1]', '[SURNAME]', 'provider1@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_ADMIN', TRUE),
    (2, '[RENTER_A]', '[SURNAME]', 'renter-a@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (3, '[RENTER_B]', '[SURNAME]', 'renter-b@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (4, '[PROVIDER_2]', '[SURNAME]', 'provider2@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (5, '[PROVIDER_3]', '[SURNAME]', 'provider3@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (6, '[PROVIDER_4]', '[SURNAME]', 'provider4@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (7, '[UNVERIFIED]', '[SURNAME]', 'unverified@populator.test', '[PASSWORD]', FALSE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (8, '[UNVERIFIED_WITH_VERIFICATION_TOKEN]', '[SURNAME]', 'verification-token@populator.test', '[PASSWORD]', FALSE,
     'verification-token-populator', '2026-04-21 10:30:00', '2026-04-20 10:30:00', NULL, NULL, 'ROLE_USER', TRUE),
    (9, '[UNVERIFIED_WITH_RESET_TOKEN]', '[SURNAME]', 'reset-token@populator.test', '[PASSWORD]', FALSE,
     NULL, NULL, NULL, 'reset-token-populator', '2026-04-21 10:30:00', 'ROLE_USER', TRUE),
    (10, '[RENTER_TWO_FAVORITES]', '[SURNAME]', 'two-favorites@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (11, '[PROVIDER_TWO_RENTS]', '[SURNAME]', 'provider-two-rents@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (12, '[PROVIDER_DISABLED]', '[SURNAME]', 'provider-disabled@populator.test', '[PASSWORD]', TRUE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', FALSE),
    (13, '[INVITED_ADMIN_VALID_TOKEN]', '[SURNAME]', 'admin-invite-valid@populator.test', NULL, FALSE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE),
    (14, '[INVITED_ADMIN_EXPIRED_TOKEN]', '[SURNAME]', 'admin-invite-expired@populator.test', NULL, FALSE, NULL, NULL, NULL, NULL, NULL, 'ROLE_USER', TRUE);

-- Admin-invite stubs: token + expiration drive findByAdminInviteToken (expires_at > now).
UPDATE users SET invited_as_admin = TRUE, admin_invite_token = 'admin-invite-valid-populator',   admin_invite_expires_at = '2099-12-31 10:30:00' WHERE id = 13;
UPDATE users SET invited_as_admin = TRUE, admin_invite_token = 'admin-invite-expired-populator', admin_invite_expires_at = '2000-01-01 10:30:00' WHERE id = 14;
-- Deactivation source: the only preexisting disabled user (12) was banned by an admin.
UPDATE users SET deactivation_source = 'ADMIN', deactivated_at = '2025-01-01 12:00:00' WHERE id = 12;
-- Profile pictures: only a subset of users own one, to drive findProfilePictureIdsByUserIds
-- (users without a picture must be absent from the returned map).
UPDATE users SET profile_picture_id = 4 WHERE id = 5;
UPDATE users SET profile_picture_id = 5 WHERE id = 6;

INSERT INTO locations (id, name, country_region, status, requester_id, requested_at, slug, featured) VALUES
    (1, 'Bariloche',               'Río Negro, Argentina',        'ACTIVE',   NULL, '2025-01-01 10:00:00', 'bariloche',      TRUE),
    (2, 'San Martín de los Andes', 'Neuquén, Argentina',          'ACTIVE',   NULL, '2025-01-01 10:00:00', 'san-martin',     TRUE),
    (3, 'Mendoza',                 'Mendoza, Argentina',          'ACTIVE',   NULL, '2025-01-01 10:00:00', 'mendoza',        TRUE),
    (4, 'Ushuaia',                 'Tierra del Fuego, Argentina', 'ACTIVE',   NULL, '2025-01-01 10:00:00', 'ushuaia',        TRUE),
    (5, 'Cerro Catedral',          'Río Negro, Argentina',        'PENDING',  2,    '2025-02-01 10:00:00', 'cerro-catedral', FALSE),
    (6, 'Las Leñas',               'Mendoza, Argentina',          'REJECTED', 3,    '2025-03-01 10:00:00', 'las-lenas',      FALSE);

-- created_at: publication timestamp (PAW20-218 stale-publication guard). All fixtures are published
-- "long ago" ('2020-01-01') so they are eligible to be flagged stale, EXCEPT product 35 which is a
-- recently-published fixture ('2099-01-01', clearly after any test cutoff) used to verify the
-- ProductDao.findProductIdsCreatedBefore guard excludes new publications. Explicit values keep the
-- old/new distinction deterministic (not pinned to NOW()).
INSERT INTO products (id, provider_id, title, description, location_id, condition, size, brand, gender, category, status, created_at) VALUES
    (1,  1,  'Campera Rossignol Hero',                    '[DESCRIPTION]', 1, 'NEW',      'M',     'Rossignol',   'MEN',   'JACKET',    'ACTIVE',  '2020-01-01 00:00:00'),
    (2,  1,  'Campera Burton',                            '[DESCRIPTION]', 1, 'NEW',      'S',     'Burton',      'WOMEN', 'JACKET',    'ACTIVE',  '2020-01-01 00:00:00'),
    (3,  1,  'Campera Dakine',                            '[DESCRIPTION]', 1, 'LIKE_NEW', 'L',     'Dakine',      'WOMEN', 'JACKET',    'ACTIVE',  '2020-01-01 00:00:00'),
    (4,  1,  'Pantalon Burton Cargo',                     '[DESCRIPTION]', 3, 'GOOD',     'L',     'Burton',      'WOMEN', 'PANTS',     'ACTIVE',  '2020-01-01 00:00:00'),
    (5,  1,  'Pantalon Salomon',                          '[DESCRIPTION]', 3, 'FAIR',     'XL',    'Salomon',     'MEN',   'PANTS',     'ACTIVE',  '2020-01-01 00:00:00'),
    (6,  1,  'Casco Smith',                               '[DESCRIPTION]', 4, 'LIKE_NEW', NULL,    'Smith',       'UNISEX','HELMET',    'ACTIVE',  '2020-01-01 00:00:00'),
    (7,  1,  'Casco POC',                                 '[DESCRIPTION]', 4, 'GOOD',     NULL,    'POC',         'UNISEX','HELMET',    'ACTIVE',  '2020-01-01 00:00:00'),
    (8,  1,  'Anteojos Oakley',                           '[DESCRIPTION]', 1, 'NEW',      NULL,    'Oakley',      'UNISEX','GOGGLES',   'ACTIVE',  '2020-01-01 00:00:00'),
    (9,  1,  'Botas Head',                                '[DESCRIPTION]', 3, 'GOOD',     'EU_40', 'Head',        'MEN',   'SKI_BOOTS', 'ACTIVE',  '2020-01-01 00:00:00'),
    (10, 1,  'Campera Rip Curl',                          '[DESCRIPTION]', 1, 'FAIR',     'XL',    'Rip Curl',    'WOMEN', 'JACKET',    'ACTIVE',  '2020-01-01 00:00:00'),
    (11, 1,  'Guantes Spyder',                            '[DESCRIPTION]', 3, 'LIKE_NEW', NULL,    'Spyder',      'WOMEN', 'GLOVES',    'ACTIVE',  '2020-01-01 00:00:00'),
    (12, 1,  'Capa Media Under Armor',                    '[DESCRIPTION]', 4, 'FAIR',     'M',     'Under Armor', 'MEN',   'MID_LAYER', 'ACTIVE',  '2020-01-01 00:00:00'),
    (13, 1,  'Pantalon Quiksilver',                       '[DESCRIPTION]', 1, 'GOOD',     'M',     'Quiksilver',  'MEN',   'PANTS',     'ACTIVE',  '2020-01-01 00:00:00'),
    (14, 1,  'Campera Paused',                            '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'PAUSED',  '2020-01-01 00:00:00'),
    (15, 5,  'Botas Proveedor 3',                         '[DESCRIPTION]', 3, 'GOOD',     'EU_40', '[BRAND]',     'MEN',   'SKI_BOOTS', 'PAUSED',  '2020-01-01 00:00:00'),
    (16, 4,  'Campera Proveedor 2',                       '[DESCRIPTION]', 4, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'PAUSED',  '2020-01-01 00:00:00'),
    (17, 1,  'Fixture Price Mixed Rows',                  '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (18, 1,  'Fixture Price Latest Default',              '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (19, 1,  'Fixture Price With Expired Special',        '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (20, 1,  'Fixture Price Duplicate Specials',          '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (21, 1,  'Fixture Price Multiple Specials',           '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (22, 1,  'Fixture Price Special Current Wins',        '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (23, 5,  'Fixture Block Without Rent',                '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (24, 5,  'Fixture Block Payment Pending',             '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (25, 5,  'Fixture Block Payment Accepted',            '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (26, 5,  'Fixture Block Cancelled',                   '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (27, 5,  'Fixture Block Payment Cancelled',           '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (28, 11, 'Fixture Provider Two Rents',                '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (29, 5,  'Fixture Block Rejected',                    '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (30, 5,  'Fixture Block Payment Rejected',            '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (31, 5,  'Fixture Block Payment Expired',             '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (32, 5,  'Fixture Block Expired',                     '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (33, 5,  'Fixture Block Payment Acceptance Expired',  '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (34, 5,  'Fixture Block Approved',                    '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    -- C-01: ACTIVE product whose provider (user 12) is disabled — must be hidden from catalog and detail.
    -- Also doubles as the "recently published" fixture for the stale-publication guard (created_at far in the future).
    (35, 12, 'Fixture Provider Disabled Active',          '[DESCRIPTION]', 1, 'NEW',      NULL,    '[BRAND]',     'UNISEX','SKIS',      'ACTIVE',  '2099-01-01 00:00:00'),
    -- hasConflictingRent per-status fixtures: each product carries exactly one rent in the named
    -- status overlapping the conflict window, so the DAO test can assert true/false per status.
    -- DELETED keeps them out of catalog/count tests (status is irrelevant to hasConflictingRent).
    (36, 5,  'Fixture Block Pending',                     '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (37, 5,  'Fixture Block Return Pending',              '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (38, 5,  'Fixture Block Returned',                    '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    (39, 5,  'Fixture Block Return Late',                 '[DESCRIPTION]', 1, 'NEW',      'M',     '[BRAND]',     'MEN',   'JACKET',    'DELETED', '2020-01-01 00:00:00'),
    -- clearStatusBeforeReview fixture: an admin opened a review on this ACTIVE publication, so it is now
    -- UNDER_REVIEW and carries its pre-review status as a snapshot. clearStatusBeforeReview must null that
    -- column. Owned by provider 5 (not used by findByProvider tests); SKIS so no category filter test
    -- counts it. It IS non-deleted, so the admin-panel count/order tests account for it (id 40).
    (40, 5,  'Fixture Under Review With Snapshot',         '[DESCRIPTION]', 1, 'NEW',      NULL,    '[BRAND]',     'UNISEX','SKIS',      'UNDER_REVIEW', '2020-01-01 00:00:00');

-- Product 40 went UNDER_REVIEW from ACTIVE, so its pre-review status was snapshotted. Set via UPDATE to
-- keep the products INSERT column list unchanged (every other row defaults status_before_review = NULL).
UPDATE products SET status_before_review = 'ACTIVE' WHERE id = 40;

-- Dashboard pending-action isolation fixtures (RentJpaDaoTest exists*PendingAction). DELETED + JACKET/size M
-- mirrors fixtures 23-39 (keeps them out of catalog/count tests; status is irrelevant to the exists* queries).
-- Owned by EXISTING no-rent users (7/8/9) so the user count stays 14 (UserJpaDaoTest search/role tests unaffected).
--   product 43 (provider 7): hosts the passive provider fixture (PAYMENT_ACCEPTED + APPROVED rents).
--   product 44 (provider 8): hosts a PAYMENT_PENDING rent → provider 8 has a pending action.
--   product 45 (provider 9): hosts a RETURN_PENDING rent → provider 9 has a pending action.
INSERT INTO products (id, provider_id, title, description, location_id, condition, size, brand, gender, category, status, created_at) VALUES
    (43, 7, 'Fixture Provider Passive',        '[DESCRIPTION]', 1, 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED', '2020-01-01 00:00:00'),
    (44, 8, 'Fixture Provider PaymentPending', '[DESCRIPTION]', 1, 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED', '2020-01-01 00:00:00'),
    (45, 9, 'Fixture Provider ReturnPending',  '[DESCRIPTION]', 1, 'NEW', 'M', '[BRAND]', 'MEN', 'JACKET', 'DELETED', '2020-01-01 00:00:00');

-- Pickup spots: catálogo por usuario (provider 1) con horario propio cada uno.
--   - spots 1, 2, 4 activos; spot 3 soft-deleteado del catálogo (active = FALSE).
INSERT INTO user_delivery_spots (id, user_id, description, availability_from, availability_to, active) VALUES
    (1, 1, 'Centro de la ciudad', '10:00:00', '18:00:00', TRUE),
    (2, 1, 'Aeropuerto',          '09:00:00', '20:00:00', TRUE),
    (3, 1, 'Spot borrado',        '10:00:00', '12:00:00', FALSE),
    (4, 1, 'Terminal de buses',   '08:00:00', '22:00:00', TRUE),
    (5, 5, 'Spot de provider borrado', '09:00:00', '17:00:00', TRUE);

-- Qué spots ofrece cada producto (productos 1 y 2 pertenecen al provider 1).
--   - product 1 ofrece spots 1 y 2 (activos) y dejó inactivo el 4 (lo deseleccionó).
--   - product 2 ofrece solo el spot 1 → es su ÚNICO spot (guard de removeSpot).
--   - product 23 (DELETED, provider 5) ofrece solo el spot 5 → el guard debe IGNORARLO (F-54).
INSERT INTO delivery_spots_per_product (product_id, delivery_spot_id, active) VALUES
    (1, 1, TRUE),
    (1, 2, TRUE),
    (2, 1, TRUE),
    (1, 4, FALSE),
    (23, 5, TRUE);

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
    (16, '2020-01-01', NULL, 16, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (17, '1990-01-01', '2000-01-01', 17, 50.00, 'ARS', '2025-01-01 00:00:00'),
    (18, '2020-01-01', NULL, 17, 50.00, 'ARS', '2025-01-02 00:00:00'),
    (19, '2030-01-10', '2030-01-20', 17, 80.00, 'ARS', '2025-01-03 00:00:00'),
    (20, '2020-01-01', NULL, 18, 50.00, 'ARS', '2025-01-01 00:00:00'),
    (21, '2020-01-01', NULL, 18, 100.00, 'ARS', '2025-06-01 00:00:00'),
    (22, '1990-01-01', '2000-01-01', 19, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (23, '2020-01-01', NULL, 19, 50.00, 'ARS', '2024-01-01 00:00:00'),
    (24, '2020-01-01', NULL, 20, 50.00, 'ARS', '2024-01-01 00:00:00'),
    (25, '2030-01-10', '2030-01-20', 20, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (26, '2030-01-10', '2030-01-20', 20, 120.00, 'ARS', '2025-06-01 00:00:00'),
    (27, '2020-01-01', NULL, 21, 50.00, 'ARS', '2024-01-01 00:00:00'),
    (28, '2030-01-10', '2030-01-20', 21, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (29, '2030-02-01', '2030-02-10', 21, 120.00, 'ARS', '2025-01-01 00:00:00'),
    (30, '2020-01-01', NULL, 22, 50.00, 'ARS', '2025-01-01 00:00:00'),
    (31, '2026-01-01', '2099-12-31', 22, 80.00, 'ARS', '2025-01-01 00:00:00'),
    (32, '2020-01-01', NULL, 23, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (33, '2020-01-01', NULL, 24, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (34, '2020-01-01', NULL, 25, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (35, '2020-01-01', NULL, 26, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (36, '2020-01-01', NULL, 27, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (37, '2020-01-01', NULL, 28, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (38, '2020-01-01', NULL, 29, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (39, '2020-01-01', NULL, 30, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (40, '2020-01-01', NULL, 31, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (41, '2020-01-01', NULL, 32, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (42, '2020-01-01', NULL, 33, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (43, '2020-01-01', NULL, 34, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (44, '2020-01-01', NULL, 35, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (45, '2020-01-01', NULL, 36, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (46, '2020-01-01', NULL, 37, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (47, '2020-01-01', NULL, 38, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (48, '2020-01-01', NULL, 39, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (49, '2020-01-01', NULL, 40, 100.00, 'ARS', '2025-01-01 00:00:00');

-- Default prices for the dashboard pending-action isolation fixtures (products 43-45).
INSERT INTO prices (id, price_from, price_to, product_id, amount, currency, inserted_at) VALUES
    (52, '2020-01-01', NULL, 43, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (53, '2020-01-01', NULL, 44, 100.00, 'ARS', '2025-01-01 00:00:00'),
    (54, '2020-01-01', NULL, 45, 100.00, 'ARS', '2025-01-01 00:00:00');

INSERT INTO blocks (id, block_from, block_to, product_id) VALUES
    (1, '2025-01-01', '2025-01-31', 1),
    (2, '2025-03-01', '2025-03-07', 15),
    (3, '2025-04-01', '2025-04-07', 16),
    (4, '2026-06-01', '2026-06-07', 23),
    (5, '2026-06-01', '2026-06-07', 24),
    (6, '2026-06-01', '2026-06-07', 25),
    (7, '2026-06-01', '2026-06-07', 26),
    (8, '2026-06-01', '2026-06-07', 27),
    (9, '2026-07-01', '2026-07-07', 28),
    (10, '2026-06-01', '2026-06-07', 29),
    (11, '2026-06-01', '2026-06-07', 30),
    (12, '2026-06-01', '2026-06-07', 31),
    (13, '2026-06-01', '2026-06-07', 32),
    (14, '2026-06-01', '2026-06-07', 33),
    (15, '2026-06-01', '2026-06-07', 34),
    (16, '2024-01-01', '2024-01-31', 1),
    (17, '2024-04-01', '2024-04-30', 1),
    (18, '2024-07-01', '2024-07-31', 1),
    (19, '2026-06-01', '2026-06-07', 36),
    (20, '2026-06-01', '2026-06-07', 37),
    (21, '2026-06-01', '2026-06-07', 38),
    (22, '2026-06-01', '2026-06-07', 39);

-- Blocks for the dashboard pending-action isolation fixtures. block_to = 2026-05-10 is the date pivot for
-- existsRenterPendingAction (PAYMENT_ACCEPTED whose rental period has ended). After the 2026-01-01 cutoff used
-- by the *BlockToBefore cron tests, so those tests are unaffected.
INSERT INTO blocks (id, block_from, block_to, product_id) VALUES
    (23, '2026-05-01', '2026-05-10', 43),
    (24, '2026-05-01', '2026-05-10', 44),
    (25, '2026-05-01', '2026-05-10', 45);

INSERT INTO rents (id, product_id, block_id, renter_id, status, total_price, currency) VALUES
    (1, 1, 1, 2, 'PENDING', 100.00, 'ARS'),
    (2, 1, 16, 2, 'CANCELLED', 100.00, 'ARS'),
    (3, 1, 17, 2, 'CANCELLED', 100.00, 'ARS'),
    (4, 1, 18, 2, 'CANCELLED', 100.00, 'ARS'),
    (5, 16, 3, 3, 'PENDING', 100.00, 'ARS'),
    (6, 16, 3, 3, 'PENDING', 100.00, 'ARS'),
    (7, 16, 3, 3, 'APPROVED', 100.00, 'ARS'),
    (8, 16, 3, 3, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (9, 15, 2, 3, 'PAYMENT_PENDING', 100.00, 'ARS'),
    (10, 15, 2, 3, 'PAYMENT_ACCEPTANCE_EXPIRED', 100.00, 'ARS'),
    (11, 15, 2, 3, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (12, 24, 5, 4, 'PAYMENT_PENDING', 100.00, 'ARS'),
    (13, 25, 6, 4, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (14, 26, 7, 4, 'CANCELLED', 100.00, 'ARS'),
    (15, 27, 8, 4, 'PAYMENT_CANCELLED', 100.00, 'ARS'),
    (16, 28, 9, 6, 'PENDING', 100.00, 'ARS'),
    (17, 28, 9, 6, 'APPROVED', 100.00, 'ARS'),
    (18, 29, 10, 4, 'REJECTED', 100.00, 'ARS'),
    (19, 30, 11, 4, 'PAYMENT_CANCELLED', 100.00, 'ARS'),
    (20, 31, 12, 4, 'EXPIRED', 100.00, 'ARS'),
    (21, 32, 13, 4, 'EXPIRED', 100.00, 'ARS'),
    (22, 33, 14, 4, 'PAYMENT_ACCEPTANCE_EXPIRED', 100.00, 'ARS'),
    (23, 34, 15, 4, 'APPROVED', 100.00, 'ARS'),
    (24, 16, 3, 3, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (25, 16, 3, 3, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (26, 16, 3, 3, 'RETURNED', 100.00, 'ARS'),
    (27, 16, 3, 3, 'RETURNED', 100.00, 'ARS'),
    (28, 36, 19, 4, 'PENDING', 100.00, 'ARS'),
    (29, 37, 20, 4, 'RETURN_PENDING', 100.00, 'ARS'),
    (30, 38, 21, 4, 'RETURNED', 100.00, 'ARS'),
    (31, 39, 22, 4, 'RETURN_LATE', 100.00, 'ARS');

UPDATE rents SET reminder_sent = TRUE WHERE id = 12;

-- Fixture for return-reminder DAO tests:
--   - rent #11: PAYMENT_ACCEPTED, block 2 (2025-03-01 → 2025-03-07), return_reminder_sent=TRUE → ya-enviado case.
--   - rent #13: PAYMENT_ACCEPTED, block 6 (2026-06-01 → 2026-06-07), return_reminder_sent=FALSE → match case.
UPDATE rents SET return_reminder_sent = TRUE WHERE id = 11;

-- Dashboard pending-action isolation rents (RentJpaDaoTest exists*PendingAction). All counterparties are
-- EXISTING no-rent users, so no UserJpaDaoTest count/role assertion changes.
--   32: renter 13 PAYMENT_ACCEPTED, block_to 2026-05-10, NO APPROVED for renter 13 → isolates the renter
--       date branch (existsRenterPendingAction(13) true iff today >= 2026-05-10). Also passive for provider 7.
--   33: renter 9 APPROVED on the same product 43 → completes provider 7's passive set (APPROVED does not
--       trigger a PROVIDER action). Renter 9's renter-side state is not asserted by any test.
--   34: renter 14 PAYMENT_PENDING → renter 14 has NO renter pending action; provider 8 DOES (PAYMENT_PENDING).
--   35: renter 14 RETURN_PENDING → still no renter pending action; provider 9 DOES (RETURN_PENDING).
INSERT INTO rents (id, product_id, block_id, renter_id, status, total_price, currency) VALUES
    (32, 43, 23, 13, 'PAYMENT_ACCEPTED', 100.00, 'ARS'),
    (33, 43, 23,  9, 'APPROVED',         100.00, 'ARS'),
    (34, 44, 24, 14, 'PAYMENT_PENDING',  100.00, 'ARS'),
    (35, 45, 25, 14, 'RETURN_PENDING',   100.00, 'ARS');

INSERT INTO product_images (product_id, image_id, position) VALUES
    (1, 1, 1),
    (1, 2, 2),
    (1, 3, 3);

INSERT INTO image_access (image_id, user_id) VALUES
    (2, 1);

INSERT INTO reviews (id, rent_id, rating, comment, created_at, reply, reply_created_at) VALUES
    (1,  1, 3, '[COMMENT_1]', '2024-01-01 10:00:00', NULL,        NULL),
    (2,  2, 5, '[COMMENT_2]', '2024-06-01 10:00:00', NULL,        NULL),
    (3,  3, 4, '[COMMENT_3]', '2024-05-01 10:00:00', NULL,        NULL),
    (4, 11, 4, '[COMMENT_4]', '2024-07-01 10:00:00', NULL,        NULL),
    (5, 27, 4, '[COMMENT_5]', '2025-01-01 10:00:00', '[REPLY_5]', '2025-01-02 09:00:00');

-- Review 1 has two photos (ordered by position); the rest have none (empty case).
INSERT INTO review_images (review_id, image_id, position) VALUES
    (1, 5, 1),
    (1, 6, 2);

INSERT INTO user_favorites (user_id, product_id) VALUES
    (2, 1), (2, 2), (2, 3),
    (2, 17),  -- product 17 is DELETED: must be excluded from the paginated favourites (H-19)
    (10, 1), (10, 2);

INSERT INTO product_views (id, product_id, user_id, last_viewed_at, view_count) VALUES
    (1, 1, 2, '2024-01-01 10:00:00', 1),
    (2, 2, 2, '2024-06-01 10:00:00', 3),
    (3, 3, 2, '2024-05-01 10:00:00', 2),
    (4, 4, NULL, '2024-04-01 10:00:00', 1),
    (5, 5, 3, '2024-07-01 10:00:00', 1),
    (6, 6, 3, '2024-08-01 10:00:00', 1);

INSERT INTO reports (id, product_id, reporter_user_id, reason, comments, status, resolution,
                     created_at, resolved_at, resolved_by_user_id,
                     admin_question, admin_question_at, admin_question_by_user_id,
                     provider_response, provider_response_at) VALUES
    (1, 1, 2, 'INAPPROPRIATE_CONTENT', '[REPORT_COMMENT_1]', 'PENDING',  NULL,
        '2025-01-01 10:00:00', NULL, NULL,
        NULL, NULL, NULL,
        NULL, NULL),
    (2, 1, 3, 'FRAUDULENT_LISTING',    '[REPORT_COMMENT_2]', 'PENDING',  NULL,
        '2025-02-01 10:00:00', NULL, NULL,
        NULL, NULL, NULL,
        NULL, NULL),
    (3, 2, 2, 'MISLEADING_INFO',       '[REPORT_COMMENT_3]', 'RESOLVED', 'NO_ACTION',
        '2025-03-01 10:00:00', '2025-03-02 10:00:00', 1,
        NULL, NULL, NULL,
        NULL, NULL),
    -- REJECTED report that once had an admin question (provider never responded, admin then rejected).
    -- Terminal status → must NOT count as "awaiting provider response" despite admin_question being set.
    (4, 2, 3, 'PROHIBITED_ITEM',       '[REPORT_COMMENT_4]', 'REJECTED', 'NO_ACTION',
        '2025-04-01 10:00:00', '2025-04-02 10:00:00', 1,
        '[ADMIN_QUESTION]', '2025-04-02 09:00:00', 1,
        NULL, NULL),
    (5, 5, 2, 'SPAM_DUPLICATE',        '[REPORT_COMMENT_5]', 'PENDING',  NULL,
        '2025-05-01 10:00:00', NULL, NULL,
        '[ADMIN_QUESTION]', '2025-05-02 10:00:00', 1,
        NULL, NULL);

INSERT INTO admin_actions (id, admin_user_id, action_type, target_type, target_id, reason, created_at) VALUES
    (1, 1, 'PRODUCT_PAUSED',     'PRODUCT', 14, NULL,               '2025-01-15 10:00:00'),
    (2, 1, 'REPORT_RESOLVED',    'REPORT',   3, '[ADMIN_REASON_1]', '2025-03-02 10:00:00'),
    (3, 1, 'USER_DEMOTED',       'USER',     4, NULL,               '2025-06-01 10:00:00'),
    (4, 1, 'PRODUCT_RESUMED',    'PRODUCT', 14, NULL,               '2025-02-10 10:00:00'),
    (5, 4, 'PRODUCT_DELETED',    'PRODUCT', 16, NULL,               '2025-04-20 10:00:00'),
    (6, 4, 'USER_REACTIVATED',   'USER',     5, NULL,               '2025-05-15 10:00:00');

-- para que los tests que insertan datos no choquen con los datos iniciales
ALTER TABLE images         ALTER COLUMN id RESTART WITH 100;
ALTER TABLE users          ALTER COLUMN id RESTART WITH 100;
ALTER TABLE products       ALTER COLUMN id RESTART WITH 100;
ALTER TABLE blocks         ALTER COLUMN id RESTART WITH 200;
ALTER TABLE prices         ALTER COLUMN id RESTART WITH 100;
ALTER TABLE rents          ALTER COLUMN id RESTART WITH 100;
ALTER TABLE reviews        ALTER COLUMN id RESTART WITH 100;
ALTER TABLE product_views  ALTER COLUMN id RESTART WITH 100;
ALTER TABLE user_delivery_spots ALTER COLUMN id RESTART WITH 100;
ALTER TABLE locations      ALTER COLUMN id RESTART WITH 100;
ALTER TABLE reports        ALTER COLUMN id RESTART WITH 100;
ALTER TABLE admin_actions  ALTER COLUMN id RESTART WITH 100;
