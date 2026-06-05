package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.PickupSpot;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * DAO for the per-user pickup-spot catalog ({@code user_delivery_spots}). Single writer of that table.
 */
public interface PickupSpotDao {

    /** Active spots of a user's catalog, ordered by id. */
    List<PickupSpot> findActiveByUserId(Long userId);

    Optional<PickupSpot> findById(Long spotId);

    /** Active spots whose id is in the given list (ignores inactive ones), ordered by id. */
    List<PickupSpot> findByIds(List<Long> spotIds);

    /** Inserts a new active spot in the user's catalog. */
    PickupSpot create(Long userId, String description, LocalTime availabilityFrom, LocalTime availabilityTo);

    /** Edits an existing catalog spot in place. */
    void update(Long spotId, String description, LocalTime availabilityFrom, LocalTime availabilityTo);

    /** Soft-deletes a catalog spot (active = false). */
    void deactivate(Long spotId);
}
