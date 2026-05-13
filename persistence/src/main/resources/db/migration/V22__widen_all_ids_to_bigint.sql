-- Widening comprehensive de PKs y FKs a BIGINT.
-- Orden: FKs hijas primero (defensivo, mismo patron que V20), PKs parent despues.
-- Postgres admite el cross-type FK INTEGER<->BIGINT via implicit cast durante la transicion.

-- FKs hijas -> BIGINT
ALTER TABLE users          ALTER COLUMN profile_picture_id TYPE BIGINT;
ALTER TABLE image_access   ALTER COLUMN image_id           TYPE BIGINT;
ALTER TABLE image_access   ALTER COLUMN user_id            TYPE BIGINT;
ALTER TABLE product_images ALTER COLUMN image_id           TYPE BIGINT;
ALTER TABLE product_images ALTER COLUMN product_id         TYPE BIGINT;
ALTER TABLE products       ALTER COLUMN provider_id        TYPE BIGINT;
ALTER TABLE blocks         ALTER COLUMN product_id         TYPE BIGINT;
ALTER TABLE prices         ALTER COLUMN product_id         TYPE BIGINT;
ALTER TABLE rents          ALTER COLUMN product_id         TYPE BIGINT;
ALTER TABLE rents          ALTER COLUMN block_id           TYPE BIGINT;
ALTER TABLE rents          ALTER COLUMN renter_id          TYPE BIGINT;
ALTER TABLE rents          ALTER COLUMN payment_image_id   TYPE BIGINT;
ALTER TABLE rents          ALTER COLUMN price_id           TYPE BIGINT;
ALTER TABLE user_favorites ALTER COLUMN user_id            TYPE BIGINT;
ALTER TABLE user_favorites ALTER COLUMN product_id         TYPE BIGINT;
ALTER TABLE reviews        ALTER COLUMN product_id         TYPE BIGINT;
ALTER TABLE reviews        ALTER COLUMN reviewer_id        TYPE BIGINT;
ALTER TABLE reviews        ALTER COLUMN rent_id            TYPE BIGINT;

-- PKs parent -> BIGINT
ALTER TABLE images   ALTER COLUMN id TYPE BIGINT;
ALTER TABLE users    ALTER COLUMN id TYPE BIGINT;
ALTER TABLE products ALTER COLUMN id TYPE BIGINT;
ALTER TABLE blocks   ALTER COLUMN id TYPE BIGINT;
ALTER TABLE prices   ALTER COLUMN id TYPE BIGINT;
ALTER TABLE rents    ALTER COLUMN id TYPE BIGINT;
ALTER TABLE reviews  ALTER COLUMN id TYPE BIGINT;

-- Sequences detras de las columnas SERIAL tambien deben ser BIGINT, sino nextval()
-- falla al cruzar 2^31 incluso con la columna ya widened. Esto matchea la semantica
-- completa de BIGSERIAL en Postgres >= 10. Nombres de sequence siguen el default
-- de SERIAL: <tabla>_<columna>_seq.
ALTER SEQUENCE images_id_seq   AS BIGINT;
ALTER SEQUENCE users_id_seq    AS BIGINT;
ALTER SEQUENCE products_id_seq AS BIGINT;
ALTER SEQUENCE blocks_id_seq   AS BIGINT;
ALTER SEQUENCE prices_id_seq   AS BIGINT;
ALTER SEQUENCE rents_id_seq    AS BIGINT;
ALTER SEQUENCE reviews_id_seq  AS BIGINT;
