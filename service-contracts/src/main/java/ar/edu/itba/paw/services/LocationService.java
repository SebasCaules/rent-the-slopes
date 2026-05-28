package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.LocationStatus;

import java.util.List;
import java.util.Optional;

public interface LocationService {

    /** Any authenticated user requests a new location. */
    Location requestLocation(String name, String countryRegion, Long requesterId);

    /** Admin creates a location directly — immediately ACTIVE, no approval step.
     *  Defense in depth: enforced as ADMIN via {@code @PreAuthorize} in the impl
     *  in addition to the {@code /admin/**} matcher in {@code WebAuthConfig}. */
    Location createByAdmin(String name, String countryRegion, String slug);

    /** Defense in depth: ADMIN-only enforced via {@code @PreAuthorize} in the impl. */
    Location approve(Long locationId, Long adminId, String slug);

    /** Defense in depth: ADMIN-only enforced via {@code @PreAuthorize} in the impl. */
    Location reject(Long locationId, Long adminId);

    List<Location> findAllActive();

    /** Returns only the curated featured locations shown on the landing page. */
    List<Location> findFeatured();

    List<Location> findByStatus(LocationStatus status);

    /** True iff there is at least one location in PENDING_LOCATION status — drives the admin navbar dot. */
    boolean hasPendingLocations();

    Optional<Location> findById(Long locationId);

    Optional<Location> findBySlug(String slug);
}
