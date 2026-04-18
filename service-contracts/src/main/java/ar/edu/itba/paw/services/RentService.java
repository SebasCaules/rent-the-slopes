package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;

public interface RentService {
    Rent createRent(final Long productId, final Long blockId, final Long renterId);
    /** Returns the rent if the user is the renter OR the provider. */
    Rent findById(final Long id, final Long userId);

    // Provider actions
    void approveRent(final Long rentId, final Long providerId);
    void rejectRent(final Long rentId, final Long providerId);
    void acceptPayment(final Long rentId, final Long providerId);

    // Renter actions
    void initiatePayment(final Long rentId, final Long renterId);

    // Either participant
    void cancelRent(final Long rentId, final Long userId);
    void cancelPayment(final Long rentId, final Long userId);

    // System (no auth required)
    void expirePayment(final Long rentId);
    void expireRent(final Long rentId);
}