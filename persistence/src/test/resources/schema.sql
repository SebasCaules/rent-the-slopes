CREATE TABLE IF NOT EXISTS images (
    id BINARY(16) PRIMARY KEY DEFAULT uuid(),
    bytes BYTEA NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    id BINARY(16) PRIMARY KEY DEFAULT uuid(),
    name TEXT NOT NULL,
    surname TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    password TEXT NOT NULL,
    profile_picture_id BINARY(16) REFERENCES images(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS products (
    id BINARY(16) PRIMARY KEY DEFAULT uuid(),
    provider_id BINARY(16) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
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
    id BINARY(16) PRIMARY KEY DEFAULT uuid(),
    block_from DATE NOT NULL,
    block_to DATE NOT NULL,
    product_id BINARY(16) NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    CONSTRAINT chk_blocks_dates CHECK (block_from <= block_to)
);

CREATE TABLE IF NOT EXISTS prices (
    id BINARY(16) PRIMARY KEY DEFAULT uuid(),
    price_from DATE NOT NULL,
    price_to DATE NOT NULL,
    product_id BINARY(16) NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    amount NUMERIC(12,2) NOT NULL,
    CONSTRAINT chk_prices_dates CHECK (price_from <= price_to),
    CONSTRAINT chk_price_positive CHECK (amount >= 0)
);

CREATE TABLE IF NOT EXISTS product_images (
    product_id BINARY(16) NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    image_id BINARY(16) NOT NULL REFERENCES images(id) ON DELETE CASCADE,
    PRIMARY KEY (product_id, image_id)
);

CREATE TABLE IF NOT EXISTS rents (
    id BINARY(16) PRIMARY KEY DEFAULT uuid(),
    product_id BINARY(16) NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    block_id BINARY(16) NOT NULL REFERENCES blocks(id) ON DELETE CASCADE,
    renter_id BINARY(16) NOT NULL REFERENCES users(id) ON DELETE CASCADE
);