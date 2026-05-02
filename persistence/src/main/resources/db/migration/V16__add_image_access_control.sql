ALTER TABLE images ADD COLUMN protected BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS image_access (
    image_id INTEGER NOT NULL REFERENCES images(id) ON DELETE CASCADE,
    user_id  INTEGER NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    PRIMARY KEY (image_id, user_id)
);

UPDATE images
SET protected = TRUE
WHERE id IN (SELECT payment_image_id FROM rents WHERE payment_image_id IS NOT NULL);

INSERT INTO image_access (image_id, user_id)
SELECT r.payment_image_id, r.renter_id
FROM rents r
WHERE r.payment_image_id IS NOT NULL;

INSERT INTO image_access (image_id, user_id)
SELECT r.payment_image_id, p.provider_id
FROM rents r
JOIN products p ON p.id = r.product_id
WHERE r.payment_image_id IS NOT NULL;
