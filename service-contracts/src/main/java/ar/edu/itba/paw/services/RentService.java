package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;

import java.util.Optional;
import java.util.UUID;

public interface RentService {
    public Rent createRent(final UUID productId, final UUID blockId, final long renterId);

    Optional<Rent> findById(final UUID id);


}
