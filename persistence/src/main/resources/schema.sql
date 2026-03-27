-- =========================================
-- TABLES
-- =========================================

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
    name TEXT NOT NULL,
    surname TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    password TEXT NOT NULL,
    profile_picture_id UUID
);

CREATE TABLE images (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
    bytes BYTEA NOT NULL
);

CREATE TABLE products (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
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

CREATE TABLE blocks (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
    block_from DATE NOT NULL,
    block_to DATE NOT NULL,
    product_id UUID NOT NULL,
    CONSTRAINT chk_blocks_dates CHECK (block_from <= block_to)
);

CREATE TABLE prices (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
    price_from DATE NOT NULL,
    price_to DATE NOT NULL,
    product_id UUID NOT NULL,
    amount NUMERIC(12,2) NOT NULL,
    CONSTRAINT chk_prices_dates CHECK (price_from <= price_to),
    CONSTRAINT chk_price_positive CHECK (amount >= 0)
);

CREATE TABLE product_images (
    product_id UUID NOT NULL,
    image_id UUID NOT NULL,
    PRIMARY KEY (product_id, image_id)
);

CREATE TABLE rents (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
    product_id UUID NOT NULL,
    block_id UUID NOT NULL,
    renter_id UUID NOT NULL
);

