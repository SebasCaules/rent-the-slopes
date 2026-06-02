package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.ProductDeliverySpot;

import java.util.List;

public interface ProductDeliverySpotDao {

    /** Active delivery spots of a product, ordered by id. */
    List<ProductDeliverySpot> findActiveByProductId(Long productId);

    /** Inserts a new active delivery spot. */
    ProductDeliverySpot create(Long productId, String description);

    /** Soft-deletes a delivery spot (active = false). */
    void deactivate(Long spotId);
}
