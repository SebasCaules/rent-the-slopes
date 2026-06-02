package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.ProductDeliverySpot;

import java.util.List;

public interface ProductDeliverySpotService {

    /**
     * Reconciles a product's delivery spots against the desired list using the "insert-always"
     * strategy: spots no longer desired are soft-deleted (active = false), newly desired ones are
     * inserted as active rows. A description that comes back is a brand-new row (never reactivated).
     * Returns the resulting active spots.
     */
    List<ProductDeliverySpot> syncDeliverySpots(Long productId, List<String> desiredDescriptions);

    List<ProductDeliverySpot> findActiveByProductId(Long productId);
}
