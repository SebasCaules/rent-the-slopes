package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface RentDao { // Jose
    Rent createRent(final Long productId, final Long blockId, final Long renterId,
                    final BigDecimal totalPrice, final Currency currency,
                    final PaymentPreference paymentPreference,
                    final Long pickupSpotId);
    boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate);

    /** True iff the provider has at least one not-yet-settled rent whose snapshot offers bank transfer
     *  ({@code BANK_TRANSFER}/{@code BOTH}) and whose status is still pre-payment-accepted
     *  ({@code PENDING}, {@code APPROVED}, {@code PAYMENT_PENDING}). Drives the "cannot remove CBU" invariant. */
    boolean providerHasUnsettledBankTransferRent(final Long providerId);
    Optional<Rent> findById(final Long id);
    void updateStatus(final Long rentId, final RentStatus status);

    /**
     * Applies {@code status} to the rent via a bulk JPQL UPDATE and returns the freshly loaded
     * entity. Unlike {@link #updateStatus} (fire-and-forget, return-free), this is for callers
     * that need the updated entity back. Hibernate evicts the entity from the L1 cache after
     * {@code executeUpdate}, so the subsequent {@code em.find} returns DB-fresh state.
     */
    Rent applyStatus(final Long rentId, final RentStatus status);

    /**
     * Single-round-trip update for {@code initiatePayment}: stores the proof image (null for
     * CASH), the payment method, and transitions the status together. Called exclusively by
     * {@code RentServiceImpl.initiatePayment}.
     */
    void updatePaymentAndStatus(Long rentId, Image image, PaymentMethod paymentMethod, RentStatus status);

    // Status-set primitives (general-purpose; used by tests and as a building block).
    Page<Rent> getRentsAsRenter(Long renterId, Set<RentStatus> statusFilter, int pageNumber, int pageSize);
    Page<Rent> getRentsAsProvider(Long providerId, Set<RentStatus> statusFilter, int pageNumber, int pageSize);
    Map<RentStatus, Long> countByStatusForRenter(final Long renterId);
    Map<RentStatus, Long> countByStatusForProvider(final Long providerId);

    /** Page of rents for the renter dashboard, filtered by category (date-aware buckets).
     *  {@code today} is the reference date used to split PAYMENT_ACCEPTED into ACTIVE (block_to >= today)
     *  vs FINISHED (block_to < today). */
    Page<Rent> findDashboardRentsAsRenter(Long renterId, RentDashboardCategory category, LocalDate today,
                                          int pageNumber, int pageSize);

    /** Page of rents for the provider dashboard. See {@link #findDashboardRentsAsRenter} for semantics. */
    Page<Rent> findDashboardRentsAsProvider(Long providerId, RentDashboardCategory category, LocalDate today,
                                            int pageNumber, int pageSize);

    /** Counts per dashboard category for the renter side, using {@code today} to split PAYMENT_ACCEPTED. */
    Map<RentDashboardCategory, Long> countDashboardCategoriesForRenter(Long renterId, LocalDate today);
    /** Counts per dashboard category for the provider side. */
    Map<RentDashboardCategory, Long> countDashboardCategoriesForProvider(Long providerId, LocalDate today);

    /** True iff the renter has at least one rent that needs a renter action now: APPROVED
     *  (must pay / upload the payment proof) or PAYMENT_ACCEPTED whose rental period has ended
     *  (must initiate the return — requires {@code today >= block_to}). PAYMENT_PENDING is NOT
     *  included: there the renter is waiting on the provider to accept the payment.
     *  Used by the navbar notification dots — must be a fast EXISTS-style query. */
    boolean existsRenterPendingAction(Long renterId, LocalDate today);

    /** True iff the provider has at least one rent that needs a provider action now: PENDING
     *  (approve/reject), PAYMENT_PENDING (accept the payment) or RETURN_PENDING (confirm the
     *  return). Used by the navbar notification dots — must be a fast EXISTS-style query. */
    boolean existsProviderPendingAction(Long providerId);

    List<Rent> findRentsByStatusAndBlockFrom(final RentStatus status, final LocalDate blockFrom, final boolean reminderSent);
    List<Rent> findRentsByStatusesAndBlockFrom(final List<RentStatus> statuses, final LocalDate blockFrom);
    void markReminderSent(final Long rentId);

    /** Returns rents whose status matches and whose block_to equals {@code blockTo}, filtered by the
     *  {@code returnReminderSent} flag. Used by the daily cron to find PAYMENT_ACCEPTED rents whose
     *  return is due tomorrow and have not yet been reminded. Idempotency-critical: callers MUST mark
     *  the flag in the same transaction as the send (see {@link #markReturnReminderSent(Long)}). */
    List<Rent> findRentsByStatusAndBlockTo(final RentStatus status, final LocalDate blockTo, final boolean returnReminderSent);

    /** Returns rents in the given status whose block_to is strictly before {@code date} (i.e. the
     *  return is already overdue). Used by the daily cron to mark RETURN_PENDING rents whose return
     *  date has passed as RETURN_LATE. Idempotent by construction: the transition out of the status
     *  removes the row from this filter on the next tick, so no extra flag is needed. */
    List<Rent> findRentsByStatusAndBlockToBefore(final RentStatus status, final LocalDate date);

    /** Sets {@code return_reminder_sent = TRUE} on the given rent. Mirrors {@link #markReminderSent(Long)}
     *  but for the return-reminder side: a rent that already received its pickup reminder still needs
     *  the return reminder, so the flags are independent. Must be called inside the same transaction
     *  as the email dispatch to keep the cron idempotent. */
    void markReturnReminderSent(final Long rentId);

    /** Returns all Rents for a product whose status is in the given set,
     *  ordered by block start date ascending. JOIN FETCHes block and renter to avoid N+1. */
    List<Rent> findByProduct(Long productId, Set<RentStatus> statuses);

    /** Blocks of this product that are tied to a rent in one of the given statuses.
     *  Lives here (not in BlockDao) so the rents table is read only by its owning DAO. */
    List<Block> findBlocksByProductAndStatuses(Long productId, Set<RentStatus> statuses);

    /** Distinct IDs of every block that appears in at least one rent of the product (any status),
     *  ordered ascending. Used by BlockService to build the "blocks with no rent" exclusion list. */
    List<Long> findRentedBlockIdsByProduct(Long productId);

    /** Counts per RentStatus for a product. Every RentStatus has an entry (0 when none). */
    Map<RentStatus, Long> countByStatusForProduct(Long productId);

    /** SUM(total_price) of FINISHED rents (PAYMENT_ACCEPTED + RETURNED) for a product. Returns ZERO when none. */
    BigDecimal sumRevenueByProduct(Long productId);

    /** Monthly SUM(total_price) for FINISHED rents where block_to >= since. */
    Map<YearMonth, BigDecimal> sumRevenueByProductPerMonth(Long productId, LocalDate since);

    /** Distinct YearMonth values of block_to for FINISHED rents (PAYMENT_ACCEPTED + RETURNED). */
    Set<YearMonth> findMonthsWithCompletedRents(Long productId);

    /** AVG(block_to - block_from + 1) in days for FINISHED rents (PAYMENT_ACCEPTED + RETURNED). */
    Optional<Double> avgRentDurationDaysByProduct(Long productId);

    /** Number of distinct renters with >= 2 FINISHED rents (PAYMENT_ACCEPTED + RETURNED) on this product. */
    long countRepeatRenters(Long productId);

    /**
     * Returns the subset of {@code productIds} that have at least one non-cancelled rent
     * whose {@code block.blockFrom} is on or after {@code since}. Used by the my-listings
     * "stale" alert (products without recent reservations).
     */
    Set<Long> findProductIdsWithRecentRents(Collection<Long> productIds, LocalDate since);

    /**
     * True iff {@code userId} participates (as renter OR provider) in any rent whose status is
     * in {@code liveStatuses}. EXISTS-style query — used to block self-deactivation while the
     * user still has obligations to a counterparty.
     */
    boolean hasRentsInStatuses(Long userId, Set<RentStatus> liveStatuses);
}
