package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Rent;

import java.util.Optional;
import java.util.UUID;

public interface RentDao {
    Rent createRent(final UUID productId, final UUID blockId, final UUID renterId);
    Optional<Rent> findById(final UUID id);
}
