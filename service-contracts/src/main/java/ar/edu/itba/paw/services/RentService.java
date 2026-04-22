package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RentService {
    Rent createRent(final LocalDate startDate, final LocalDate endDate, final Long productId, final Long renterId);
    boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate);
    /** Returns the rent by ID; empty if not found. Access control is handled by the security layer. */
    Optional<Rent> findById(final Long id);

    // Provider actions
    void approveRent(final Long rentId);
    void rejectRent(final Long rentId);
    void acceptPayment(final Long rentId);

    // Renter actions
    void initiatePayment(final Long rentId, final byte[] paymentProofBytes);

    // Either participant
    void cancelRent(final Long rentId);
    void cancelPayment(final Long rentId);

    // System (no auth required)
    void expirePayment(final Long rentId);
    void expireRent(final Long rentId);


    List<Rent> getRentsAsProvider(final Long providerId);
    List<Rent> getRentsAsRenter(final Long renterId);
}