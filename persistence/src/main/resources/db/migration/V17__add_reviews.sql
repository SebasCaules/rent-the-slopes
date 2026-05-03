CREATE TABLE reviews (
    id          SERIAL   PRIMARY KEY,
    product_id  INTEGER  NOT NULL REFERENCES products(id)  ON DELETE CASCADE,
    reviewer_id INTEGER  NOT NULL REFERENCES users(id)     ON DELETE CASCADE,
    rent_id     INTEGER  NOT NULL UNIQUE REFERENCES rents(id) ON DELETE CASCADE,
    rating      SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment     TEXT,
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
