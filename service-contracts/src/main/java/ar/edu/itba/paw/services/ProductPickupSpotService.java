package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.PickupSpot;

import java.util.List;

/**
 * Business logic for which pickup spots a product offers ({@code delivery_spots_per_product}).
 */
public interface ProductPickupSpotService {

    /** Spots a product currently offers (active offerings whose catalog spot is active). */
    List<PickupSpot> findOfferedByProductId(Long productId);

    /**
     * Reconciles a product's offered spots against the desired selection (spot ids of the owner's
     * catalog), using soft delete: deactivate removed ones, reactivate previously-removed ones,
     * insert new ones. Returns the resulting offered spots.
     */
    List<PickupSpot> syncOfferedSpots(Long productId, Long ownerUserId, List<Long> desiredSpotIds);

    /** How many active products offer this spot as their ONLY active spot (guard for catalog removal). */
    long countProductsOfferingOnlySpot(Long spotId);

    /** Cascade when a catalog spot is removed: deactivates all its bridge rows. */
    void deactivateOfferingsForSpot(Long spotId);
}
