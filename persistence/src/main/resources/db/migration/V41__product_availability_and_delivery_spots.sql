-- Disponibilidad horaria opcional por producto (null = heredar del perfil del provider)
ALTER TABLE products ADD COLUMN availability_from TIME;
ALTER TABLE products ADD COLUMN availability_to   TIME;

-- Puntos de entrega libres por producto
CREATE TABLE product_delivery_spots (
    id          BIGSERIAL    PRIMARY KEY,
    product_id  BIGINT       NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    description VARCHAR(200) NOT NULL
);
