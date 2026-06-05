package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.LocationStatus;

import java.util.List;
import java.util.Optional;

public interface LocationDao {

    /** Admin path: persists an ACTIVE location with a slug and no requester. */
    Location createActive(String name, String countryRegion, String slug);

    /** User-request path: persists a PENDING location owned by the requester, no slug yet. */
    Location createPending(String name, String countryRegion, Long requesterId);

    Optional<Location> findById(Long id);

    Optional<Location> findByIdWithRequester(Long id);

    Optional<Location> findBySlug(String slug);

    List<Location> findAll();

    List<Location> findByStatus(LocationStatus status);

    /** Returns all ACTIVE locations flagged as featured, ordered by name ASC. */
    List<Location> findFeatured();

    /** True iff there is at least one location in the given status. Fast EXISTS-style query for
     *  the admin navbar notification dot. */
    boolean existsByStatus(LocationStatus status);

    void updateStatus(Long locationId, LocationStatus newStatus);

    void updateSlug(Long locationId, String slug);
}
