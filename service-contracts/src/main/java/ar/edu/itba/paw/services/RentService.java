package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import java.util.List;
import java.util.Optional;

public interface RentService {
    Rent createRent(final Long productId, final Long blockId, final Long renterId);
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

    // System actions (no auth)
    void expirePayment(final Long rentId);
    void expireRent(final Long rentId);
    void updateStatus(final Long rentId, final RentStatus status);

    List<Rent> getRentsAsProvider(final Long providerId);
    List<Rent> getRentsAsRenter(final Long renterId);
}