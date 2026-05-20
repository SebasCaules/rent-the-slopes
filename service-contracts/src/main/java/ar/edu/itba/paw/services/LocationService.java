package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.LocationStatus;

import java.util.List;
import java.util.Optional;

public interface LocationService {

    /** Any authenticated user requests a new location. Product publishing will set the product to PENDING_LOCATION. */
    Location requestLocation(String name, String countryRegion, Long requesterId);

    /** Admin creates a location directly — immediately ACTIVE, no approval step. */
    Location createByAdmin(String name, String countryRegion);

    /** Admin approves a pending location. Activates all PENDING_LOCATION products for it and emails the requester. */
    Location approve(Long locationId, Long adminId);

    /** Admin rejects a pending location. Products stay PENDING_LOCATION; emails the requester. */
    Location reject(Long locationId, Long adminId);

    List<Location> findAllActive();

    List<Location> findByStatus(LocationStatus status);

    Optional<Location> findById(Long locationId);
}
