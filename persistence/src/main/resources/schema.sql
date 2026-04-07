CREATE TABLE IF NOT EXISTS images (
    id SERIAL PRIMARY KEY,
    bytes BYTEA NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    id SERIAL PRIMARY KEY,
    name TEXT NOT NULL,
    surname TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    password TEXT,
    profile_picture_id INTEGER REFERENCES images(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS products (
    id SERIAL PRIMARY KEY,
    provider_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    description TEXT,
    location TEXT NOT NULL CHECK (location IN ('BARILOCHE','SAN_MARTIN', 'MENDOZA', 'USHUAIA')),
    condition TEXT CHECK (condition IN ('NEW', 'LIKE_NEW', 'GOOD', 'FAIR', 'POOR')),
    size TEXT CHECK (size IS NULL OR size IN (
        'XXS', 'XS', 'S', 'M', 'L', 'XL', 'XXL', -- para CLOTHING
        '36', '36.5', '37', '37.5', '38', '38.5', '39', '39.5',
        '40', '40.5', '41', '41.5', '42', '42.5', '43', '43.5',
        '44', '44.5', '45', '45.5', '46', '46.5', '47', '47.5', '48' -- para FOOTWEAR
    )),
    brand TEXT,
    gender TEXT NOT NULL CHECK (gender IN ('MEN', 'WOMEN', 'UNISEX')),
    category TEXT NOT NULL CHECK (category IN ('JACKET', 'PANTS', 'BASE_LAYER', 'MID_LAYER', 'SNOWSUIT', 'VEST', 'SKIS', 'SKI_POLES', 'SNOWBOARD', 'SKI_BOOTS', 'SNOWBOARD_BOOTS', 'GLOVES', 'HELMET', 'GOGGLES'))
);

CREATE TABLE IF NOT EXISTS blocks (
    id SERIAL PRIMARY KEY,
    block_from DATE NOT NULL,
    block_to DATE NOT NULL,
    product_id INTEGER NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    CONSTRAINT chk_blocks_dates CHECK (block_from <= block_to)
);

CREATE TABLE IF NOT EXISTS prices (
    id SERIAL PRIMARY KEY,
    price_from DATE NOT NULL,
    price_to DATE NOT NULL,
    product_id INTEGER NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    amount NUMERIC(12,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    CONSTRAINT chk_prices_dates CHECK (price_from <= price_to),
    CONSTRAINT chk_price_positive CHECK (amount >= 0),
    CONSTRAINT chk_currency CHECK (currency IN ('USD', 'ARS', 'EUR'))
);

CREATE TABLE IF NOT EXISTS product_images (
    product_id INTEGER NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    image_id INTEGER NOT NULL REFERENCES images(id) ON DELETE CASCADE,
    position INTEGER NOT NULL CHECK (position > 0),
    PRIMARY KEY (product_id, image_id),
    CONSTRAINT uq_product_image_position UNIQUE (product_id, position) /* para el carrusel hacemos ORDER BY position*/
);

CREATE TABLE IF NOT EXISTS rents (
    id SERIAL PRIMARY KEY,
    product_id INTEGER NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    block_id INTEGER NOT NULL REFERENCES blocks(id) ON DELETE CASCADE,
    renter_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'))
);