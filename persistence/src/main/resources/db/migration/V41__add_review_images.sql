CREATE TABLE review_images (
    review_id BIGINT  NOT NULL REFERENCES reviews(id) ON DELETE CASCADE,
    image_id  BIGINT  NOT NULL REFERENCES images(id)  ON DELETE CASCADE,
    position  INTEGER NOT NULL CHECK (position > 0),
    PRIMARY KEY (review_id, image_id)
);
