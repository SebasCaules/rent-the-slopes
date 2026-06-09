-- RentJpaDao.getRentsAsRenter: WHERE renter_id = ? AND status IN (...) ORDER BY id DESC
CREATE INDEX IF NOT EXISTS idx_rents_renter_status_id_desc
    ON rents (renter_id, status, id DESC);

-- RentJpaDao.getRentsAsProvider: join via products.provider_id + WHERE rents.status IN (...) ORDER BY r.id DESC
CREATE INDEX IF NOT EXISTS idx_rents_product_status_id_desc
    ON rents (product_id, status, id DESC);

-- RentJpaDao.hasConflictingRent / catalog availability: WHERE product_id = ? AND block_from <= ? AND block_to >= ?
CREATE INDEX IF NOT EXISTS idx_blocks_product_range
    ON blocks (product_id, block_from, block_to);

-- ProductJpaDao.findByProvider: WHERE provider_id = ? AND status = ? ORDER BY id ASC
CREATE INDEX IF NOT EXISTS idx_products_provider_status_id
    ON products (provider_id, status, id);
