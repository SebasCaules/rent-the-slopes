CREATE TABLE IF NOT EXISTS images (
    id UUID PRIMARY KEY,
    bytes BYTEA NOT NULL
);

CREATE TABLE IF NOT EXISTS users(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    surname TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    password TEXT NOT NULL,
    profile_picture_id UUID
);

CREATE TABLE IF NOT EXISTS images (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bytes BYTEA NOT NULL
);

CREATE TABLE IF NOT EXISTS products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_id UUID NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    location TEXT NOT NULL,
    condition TEXT CHECK (condition IN ('new', 'used')),
    size TEXT NOT NULL CHECK (size IN ('XXS', 'XS', 'S', 'M', 'L', 'XL', 'XXL')),
    brand TEXT,
    gender TEXT NOT NULL CHECK (gender IN ('men', 'women', 'unisex')),
    category TEXT NOT NULL CHECK (category IN ('jacket', 'pants', 'gloves', 'helmet', 'goggles', 'boots'))
);

CREATE TABLE IF NOT EXISTS blocks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    block_from DATE NOT NULL,
    block_to DATE NOT NULL,
    product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    CONSTRAINT chk_blocks_dates CHECK (block_from <= block_to)
);

CREATE TABLE IF NOT EXISTS prices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    price_from DATE NOT NULL,
    price_to DATE NOT NULL,
    product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    amount NUMERIC(12,2) NOT NULL,
    CONSTRAINT chk_prices_dates CHECK (price_from <= price_to),
    CONSTRAINT chk_price_positive CHECK (amount >= 0)
);

CREATE TABLE IF NOT EXISTS product_images (
    product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    image_id UUID NOT NULL REFERENCES images(id) ON DELETE CASCADE,
    PRIMARY KEY (product_id, image_id)
);

CREATE TABLE IF NOT EXISTS rents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id UUID NOT NULL,
    block_id UUID NOT NULL,
    renter_id UUID NOT NULL
);

-- =========================================
-- FOREIGN KEYS
-- =========================================

-- users -> images
ALTER TABLE users
    ADD CONSTRAINT fk_users_profile_picture
    FOREIGN KEY (profile_picture_id)
    REFERENCES images(id)
    ON DELETE SET NULL;

-- products -> users
ALTER TABLE products
    ADD CONSTRAINT fk_products_provider
    FOREIGN KEY (provider_id)
    REFERENCES users(id)
    ON DELETE CASCADE;

-- blocks -> products
ALTER TABLE blocks
    ADD CONSTRAINT fk_blocks_product
    FOREIGN KEY (product_id)
    REFERENCES products(id)
    ON DELETE CASCADE;

-- prices -> products
ALTER TABLE prices
    ADD CONSTRAINT fk_prices_product
    FOREIGN KEY (product_id)
    REFERENCES products(id)
    ON DELETE CASCADE;

-- product_images -> products
ALTER TABLE product_images
    ADD CONSTRAINT fk_product_images_product
    FOREIGN KEY (product_id)
    REFERENCES products(id)
    ON DELETE CASCADE;

-- product_images -> images
ALTER TABLE product_images
    ADD CONSTRAINT fk_product_images_image
    FOREIGN KEY (image_id)
    REFERENCES images(id)
    ON DELETE CASCADE;

-- rents -> products
ALTER TABLE rents
    ADD CONSTRAINT fk_rents_product
    FOREIGN KEY (product_id)
    REFERENCES products(id)
    ON DELETE CASCADE;

-- rents -> blocks
ALTER TABLE rents
    ADD CONSTRAINT fk_rents_block
    FOREIGN KEY (block_id)
    REFERENCES blocks(id)
    ON DELETE CASCADE;

-- rents -> users
ALTER TABLE rents
    ADD CONSTRAINT fk_rents_renter
    FOREIGN KEY (renter_id)
    REFERENCES users(id)
    ON DELETE CASCADE;