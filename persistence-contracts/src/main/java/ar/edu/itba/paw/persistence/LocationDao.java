package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.LocationStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LocationDao {

    Location create(Location location);

    Optional<Location> findById(Long id);

    Optional<Location> findBySlug(String slug);

    List<Location> findAll();

    List<Location> findByStatus(LocationStatus status);

    /** Returns the ACTIVE locations whose id is in the given set, ordered by name ASC.
     *  Used for the landing-page featured locations; the filtering happens in SQL so the DB
     *  returns only the featured rows instead of loading all of them. */
    List<Location> findFeatured(Collection<Long> featuredIds);

    /** True iff there is at least one location in the given status. Fast EXISTS-style query for
     *  the admin navbar notification dot. */
    boolean existsByStatus(LocationStatus status);

    void updateStatus(Long locationId, LocationStatus newStatus);

    void updateSlug(Long locationId, String slug);
}
