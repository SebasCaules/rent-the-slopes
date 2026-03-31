CREATE TABLE IF NOT EXISTS users (
    id VARCHAR(36) PRIMARY KEY,
    name TEXT NOT NULL,
    surname TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    password TEXT NOT NULL,
    profile_picture_id VARCHAR(36)
);

CREATE TABLE IF NOT EXISTS images (
    id VARCHAR(36) PRIMARY KEY,
    bytes VARBINARY(10485760) NOT NULL
);

CREATE TABLE IF NOT EXISTS products (
    id VARCHAR(36) PRIMARY KEY,
    provider_id VARCHAR(36) NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    location TEXT NOT NULL,
    condition TEXT,
    size TEXT NOT NULL,
    brand TEXT,
    gender TEXT NOT NULL,
    category TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS blocks (
    id VARCHAR(36) PRIMARY KEY,
    block_from DATE NOT NULL,
    block_to DATE NOT NULL,
    product_id VARCHAR(36) NOT NULL
);

CREATE TABLE IF NOT EXISTS prices (
    id VARCHAR(36) PRIMARY KEY,
    price_from DATE NOT NULL,
    price_to DATE NOT NULL,
    product_id VARCHAR(36) NOT NULL,
    amount NUMERIC(12,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS product_images (
    product_id VARCHAR(36) NOT NULL,
    image_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (product_id, image_id)
);

CREATE TABLE IF NOT EXISTS rents (
    id VARCHAR(36) PRIMARY KEY,
    product_id VARCHAR(36) NOT NULL,
    block_id VARCHAR(36) NOT NULL,
    renter_id VARCHAR(36) NOT NULL
);