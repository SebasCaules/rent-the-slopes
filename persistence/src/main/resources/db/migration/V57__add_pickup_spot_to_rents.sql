-- Add pickup_spot_id to rents: snapshot of which spot the renter chose at booking time.
-- Nullable: existing rents pre-date this column and carry no choice.
-- No CASCADE DELETE: user_delivery_spots only soft-deletes (never physically removes rows).
ALTER TABLE rents
    ADD COLUMN pickup_spot_id BIGINT REFERENCES user_delivery_spots(id);
