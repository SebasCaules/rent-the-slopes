package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.LocationStatus;

import java.util.List;
import java.util.Optional;

public interface LocationDao {

    Location create(Location location);

    Optional<Location> findById(Long id);

    List<Location> findAll();

    List<Location> findByStatus(LocationStatus status);

    void updateStatus(Long locationId, LocationStatus newStatus);
}
