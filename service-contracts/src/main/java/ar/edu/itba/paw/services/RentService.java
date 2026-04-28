package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.services.dto.RentEmailPayload;
import ar.edu.itba.paw.services.dto.RentManageView;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface RentService {
    Rent createRent(final LocalDate startDate, final LocalDate endDate, final Long productId, final Long renterId);
    boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate);
    /** Returns the rent by ID; empty if not found. Access control is handled by the security layer. */
    Optional<Rent> findById(final Long id);

    /**
     * Returns the rent if the given user is the provider of its product. Empty otherwise
     * (rent does not exist OR user is not the provider). Indistinguishability is intentional:
     * the controller emits the same 403 for both cases — no info leak.
     */
    Optional<Rent> findOwnedByProvider(final Long rentId, final Long providerId);

    /** Same as findOwnedByProvider but checks renter ownership. */
    Optional<Rent> findOwnedByRenter(final Long rentId, final Long renterId);

    /** Same but accepts both participants (renter OR provider). */
    Optional<Rent> findOwnedByParticipant(final Long rentId, final Long userId);

    // Provider actions
    Rent approveRent(final Long rentId);
    Rent rejectRent(final Long rentId);
    Rent acceptPayment(final Long rentId);

    // Renter actions
    Rent initiatePayment(final Long rentId, final byte[] paymentProofBytes);

    // Either participant
    Rent cancelRent(final Long rentId);
    Rent cancelPayment(final Long rentId);

    // System (no auth required)
    Rent expirePayment(final Long rentId);
    Rent expireRent(final Long rentId);

    /** Sends a 24-hour reminder email to renter and provider for every PAYMENT_ACCEPTED rent
     *  whose block_from is tomorrow and that hasn't been reminded yet. Idempotent. */
    void sendUpcomingRentReminders();


    List<Rent> getRentsAsProvider(final Long providerId);
    List<Rent> getRentsAsRenter(final Long renterId);

    // View / orchestration helpers — keep view rendering and email-context build out of controllers
    RentManageView buildManageView(final Long rentId, final Long viewerUserId);
    RentEmailPayload buildEmailPayload(final Long rentId);

    // Dashboard listings — return RentData with the counterparty user's name already resolved.
    // Avoids N+1 by batching the user lookup in a single query.
    List<RentData> getRentsAsRenterWithCounterparty(final Long renterId);
    List<RentData> getRentsAsProviderWithCounterparty(final Long providerId);

    // Dashboard sidebar
    Map<RentStatus, Long> getStatusCountsAsRenter(final Long renterId);
    Map<RentStatus, Long> getStatusCountsAsProvider(final Long providerId);
    /** filter empty/null → no filter (all statuses). */
    List<RentData> getRenterRents(final Long renterId, final Set<RentStatus> filter);
    List<RentData> getProviderRents(final Long providerId, final Set<RentStatus> filter);
}
