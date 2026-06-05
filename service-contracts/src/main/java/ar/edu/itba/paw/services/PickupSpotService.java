package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.PickupSpot;

import java.time.LocalTime;
import java.util.List;

/**
 * Business logic for a user's pickup-spot catalog ({@code user_delivery_spots}).
 */
public interface PickupSpotService {

    /** Active spots of a user's catalog, ordered by id. */
    List<PickupSpot> findActiveByUserId(Long userId);

    /** Adds a new active spot to the user's catalog. Returns the created spot (with its generated id). */
    PickupSpot addSpot(Long userId, String description, LocalTime availabilityFrom, LocalTime availabilityTo);

    /** Edits an existing catalog spot. Verifies the spot belongs to the user (defence in depth). */
    void updateSpot(Long userId, Long spotId, String description, LocalTime availabilityFrom, LocalTime availabilityTo);

    /**
     * Soft-deletes a catalog spot and cascades the soft delete to its product offerings. Rejects the
     * removal (PickupSpotInUseException) if the spot is the ONLY active spot of some product.
     */
    void removeSpot(Long userId, Long spotId);

    /** Whether the user has at least one active spot (publish gate + onboarding wall). */
    boolean userHasAnySpot(Long userId);
}
