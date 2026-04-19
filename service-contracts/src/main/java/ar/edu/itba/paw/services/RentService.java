package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.util.Optional;

public interface RentService {
    Rent createRent(final Long productId, final Long blockId, final Long renterId);
    Optional<Rent> findById(final Long id);
    Rent findOwnedByProvider(final Long rentId, final Long providerId);
    void updateStatus(final Long rentId, final RentStatus status);
}