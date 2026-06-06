package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.PickupSpot;

import java.util.List;

/**
 * DAO for the product↔pickup-spot bridge ({@code delivery_spots_per_product}). Single writer of that table.
 * Soft delete via {@code active}: one row per (product, spot) pair, toggled — never physically deleted.
 */
public interface ProductPickupSpotDao {

    /** Spots a product currently offers (bridge active AND catalog spot active), ordered by spot id. */
    List<PickupSpot> findActiveSpotsByProductId(Long productId);

    /** Ids of the spots a product currently offers (bridge active), ordered by spot id. */
    List<Long> findActiveSpotIdsByProductId(Long productId);

    /** Ids of every spot a product has a bridge row for (active or inactive) — used by the reconcile. */
    List<Long> findAllSpotIdsByProductId(Long productId);

    /** Inserts a new active bridge row for the (product, spot) pair. */
    void insert(Long productId, Long spotId);

    /** Reactivates (true) or deactivates (false) an existing bridge row. */
    void setActive(Long productId, Long spotId, boolean active);

    /** Cascade when a catalog spot is removed: deactivates all its bridge rows. */
    void deactivateAllForSpot(Long spotId);

    /** How many active products offer this spot as their ONLY active spot (guard for catalog removal). */
    long countProductsOfferingOnlySpot(Long spotId);
}
