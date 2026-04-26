-- ============================================================================
-- V6: Migrate products.size from getDisplayName() to enum.name()
-- ============================================================================
-- Sprint 1 stored Size as displayName ("36", "36.5", "S"). PAW conventions
-- require .name() ("EU_36", "EU_36_5", "S"). CLOTHING values coincide;
-- FOOTWEAR diverges. This migration updates rows and tightens the CHECK.

ALTER TABLE products DROP CONSTRAINT IF EXISTS products_size_check;

UPDATE products SET size = 'EU_36'   WHERE size = '36';
UPDATE products SET size = 'EU_36_5' WHERE size = '36.5';
UPDATE products SET size = 'EU_37'   WHERE size = '37';
UPDATE products SET size = 'EU_37_5' WHERE size = '37.5';
UPDATE products SET size = 'EU_38'   WHERE size = '38';
UPDATE products SET size = 'EU_38_5' WHERE size = '38.5';
UPDATE products SET size = 'EU_39'   WHERE size = '39';
UPDATE products SET size = 'EU_39_5' WHERE size = '39.5';
UPDATE products SET size = 'EU_40'   WHERE size = '40';
UPDATE products SET size = 'EU_40_5' WHERE size = '40.5';
UPDATE products SET size = 'EU_41'   WHERE size = '41';
UPDATE products SET size = 'EU_41_5' WHERE size = '41.5';
UPDATE products SET size = 'EU_42'   WHERE size = '42';
UPDATE products SET size = 'EU_42_5' WHERE size = '42.5';
UPDATE products SET size = 'EU_43'   WHERE size = '43';
UPDATE products SET size = 'EU_43_5' WHERE size = '43.5';
UPDATE products SET size = 'EU_44'   WHERE size = '44';
UPDATE products SET size = 'EU_44_5' WHERE size = '44.5';
UPDATE products SET size = 'EU_45'   WHERE size = '45';
UPDATE products SET size = 'EU_45_5' WHERE size = '45.5';
UPDATE products SET size = 'EU_46'   WHERE size = '46';
UPDATE products SET size = 'EU_46_5' WHERE size = '46.5';
UPDATE products SET size = 'EU_47'   WHERE size = '47';
UPDATE products SET size = 'EU_47_5' WHERE size = '47.5';
UPDATE products SET size = 'EU_48'   WHERE size = '48';

ALTER TABLE products
    ADD CONSTRAINT products_size_check
    CHECK (size IS NULL OR size IN (
        'XXS', 'XS', 'S', 'M', 'L', 'XL', 'XXL',
        'EU_36', 'EU_36_5', 'EU_37', 'EU_37_5', 'EU_38', 'EU_38_5',
        'EU_39', 'EU_39_5', 'EU_40', 'EU_40_5', 'EU_41', 'EU_41_5',
        'EU_42', 'EU_42_5', 'EU_43', 'EU_43_5', 'EU_44', 'EU_44_5',
        'EU_45', 'EU_45_5', 'EU_46', 'EU_46_5', 'EU_47', 'EU_47_5',
        'EU_48'
    ));
