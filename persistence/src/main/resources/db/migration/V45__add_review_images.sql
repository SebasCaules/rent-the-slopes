-- V41 quedó aplicada sin los ALTER TABLE de products (migración editada post-apply).
ALTER TABLE products ADD COLUMN IF NOT EXISTS availability_from TIME;
ALTER TABLE products ADD COLUMN IF NOT EXISTS availability_to   TIME;

CREATE TABLE IF NOT EXISTS review_images (
    review_id BIGINT  NOT NULL REFERENCES reviews(id) ON DELETE CASCADE,
    image_id  BIGINT  NOT NULL REFERENCES images(id)  ON DELETE CASCADE,
    position  INTEGER NOT NULL CHECK (position > 0),
    PRIMARY KEY (review_id, image_id)
);
