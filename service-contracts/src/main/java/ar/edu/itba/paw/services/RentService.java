package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;

import java.util.Optional;

public interface RentService {
    public Rent createRent(final Long productId, final Long blockId, final Long renterId);

    Optional<Rent> findById(final Long id);


}
