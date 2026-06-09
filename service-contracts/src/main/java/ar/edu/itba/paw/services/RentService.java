package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.dto.RentDashboardView;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.services.dto.RentManageView;
import ar.edu.itba.paw.services.dto.RentReminderSummary;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface RentService {
    Rent createRent(final LocalDate startDate, final LocalDate endDate,
                    final Long productId, final Long renterId, final Long pickupSpotId);
    boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate);
    /** Returns the rent by ID; empty if not found. Access control is handled by the security layer. */
    Optional<Rent> findById(final Long id);

    /** Authorization predicate: true iff {@code userId} is the provider of the rent's product. */
    boolean isProvider(Long rentId, Long userId);

    /** Authorization predicate: true iff {@code userId} is the renter of the rent. */
    boolean isRenter(Long rentId, Long userId);

    /** Authorization predicate: true iff {@code userId} is the renter or the provider of the rent. */
    boolean isParticipant(Long rentId, Long userId);

    // Provider actions
    Rent confirmReturn(final Long rentId);
    Rent approveRent(final Long rentId);
    Rent rejectRent(final Long rentId);
    Rent respondToRent(final Long rentId, final boolean accepted);
    Rent acceptPayment(final Long rentId);

    // Renter actions
    Rent initiateReturn(final Long rentId);

    /**
     * Renter declares the payment. Two flows:
     * <ul>
     *   <li>{@link PaymentMethod#UPLOAD}: {@code paymentProofBytes} must be non-null. A
     *       restricted image is created and attached to the rent before transitioning
     *       to {@code PAYMENT_PENDING}.</li>
     *   <li>{@link PaymentMethod#CASH}: {@code paymentProofBytes} is ignored. No image
     *       is stored — the rent transitions directly to {@code PAYMENT_PENDING} with
     *       {@code payment_method='CASH'}. This is the escape hatch used when the
     *       provider has not configured a CBU.</li>
     * </ul>
     */
    Rent initiatePayment(final Long rentId, final PaymentMethod paymentMethod, final byte[] paymentProofBytes);

    // Either participant
    Rent cancelRent(final Long rentId, final Long userId);
    Rent cancelPayment(final Long rentId);

    /** Auto-expires non-firm rents whose block_from is tomorrow and sends 24h reminders for
     *  firm (PAYMENT_ACCEPTED) ones. Idempotent. Returns a summary so callers/tests can assert
     *  how many rents were affected. */
    RentReminderSummary sendUpcomingRentReminders();

    // Dashboard sidebar — counts per dashboard category (date-aware buckets).
    Map<RentDashboardCategory, Long> getDashboardCountsAsRenter(final Long renterId);
    Map<RentDashboardCategory, Long> getDashboardCountsAsProvider(final Long providerId);

    /** True iff the renter has at least one rent that needs a renter action now: APPROVED
     *  (pay / upload the payment proof) or a PAYMENT_ACCEPTED rent whose period has ended
     *  (initiate return). NOT PAYMENT_PENDING — there the renter is waiting on the provider.
     *  Lightweight EXISTS-style check that backs the navbar notification dot. */
    boolean hasRenterPendingAction(final Long renterId);

    /** True iff the provider has at least one rent that needs a provider action now: PENDING
     *  (approve/reject), PAYMENT_PENDING (accept the payment) or RETURN_PENDING (confirm the
     *  return). Lightweight EXISTS-style check used by the navbar notification dots. */
    boolean hasProviderPendingAction(final Long providerId);

    /** Page of rents for the renter dashboard, filtered by category (date-aware). */
    Page<Rent> getRenterDashboardRents(final Long renterId, final RentDashboardCategory category, final int pageNumber);
    /** Page of rents for the provider dashboard, filtered by category (date-aware). */
    Page<Rent> getProviderDashboardRents(final Long providerId, final RentDashboardCategory category, final int pageNumber);

    /**
     * One-stop call for the renter dashboard view: page + assembled counterparty data + per-category
     * counts + grouped rows (when the category is ACTIVE/FINISHED) + reviewable rent IDs. The
     * controller just feeds the URL slug and stuffs the result into the model.
     */
    RentDashboardView buildRenterDashboardView(Long renterId, RentDashboardCategory category, int pageNumber);

    /** Same as {@link #buildRenterDashboardView} but from the provider side (no reviewable IDs). */
    RentDashboardView buildProviderDashboardView(Long providerId, RentDashboardCategory category, int pageNumber);

    /**
     * One-stop assembly for the rent manage screen: hydrates rent + counterparty + product +
     * current effective price + per-day price + progress bar labels + ownership flag. The
     * controller just renders it. Throws {@link ar.edu.itba.paw.services.exceptions.RentNotFoundException}
     * when the rent does not exist.
     */
    RentManageView buildRentManageView(Long rentId, Long viewerUserId);

    /** Assembles RentData by joining each rent with the counterparty user (provider for renter view). */
    List<RentData> assembleAsRenter(final List<Rent> rents);
    /** Assembles RentData by joining each rent with the counterparty user (renter for provider view). */
    List<RentData> assembleAsProvider(final List<Rent> rents);

    /** Returns the per-day price for this rent, or null if the rent has no total price or zero days. */
    String computePricePerDay(Rent rent);

    /**
     * Groups rents for the "Activas" dashboard tab by RentStatus, preserving the
     * canonical row order (PENDING → APPROVED → PAYMENT_PENDING). Empty rows are kept.
     */
    Map<String, List<RentData>> groupForActiveTab(final List<RentData> rents);

    /**
     * Groups rents for the "Finalizadas" dashboard tab: "confirmed" (block_to >= today)
     * vs "completed" (block_to < today). Empty rows are kept.
     */
    Map<String, List<RentData>> groupForFinishedTab(final List<RentData> rents);

    /** Non-terminal rents for a product (PENDING, APPROVED, PAYMENT_PENDING,
     *  PAYMENT_ACCEPTED, RETURN_PENDING, RETURNED, RETURN_LATE), ordered by start date. */
    List<Rent> findActiveByProduct(Long productId);

    /** Non-terminal rents for a product projected as [from, to] date ranges. Used by the
     *  pauses-management calendar to overlay already-booked spans. */
    List<ar.edu.itba.paw.models.BlockedDateRange> findActiveRentedRangesByProduct(Long productId);

    /** Blocks of this product tied to a rent in one of the given statuses. Exposed so BlockService
     *  can answer "which blocks are rented" without its DAO reading the rents table. */
    List<Block> findBlocksByProductAndStatuses(Long productId, Set<RentStatus> statuses);

    /** Distinct IDs of every block with at least one rent for the product (any status). Used by
     *  BlockService to build the "blocks with no rent" exclusion list. */
    List<Long> findRentedBlockIdsByProduct(Long productId);

    /**
     * Returns the subset of {@code productIds} that have NOT had any non-cancelled rent activity
     * within the last 30 days (i.e. "stale"). "Recent activity" is measured against
     * {@code block.blockFrom}. Used by the my-listings provider panel to surface a "no recent
     * reservations" alert per product.
     */
    Set<Long> findStaleProductIds(Collection<Long> productIds);

    /**
     * Provider-panel entry point: given the publications shown on the page, returns the ids of those
     * that are "stale". The domain rule that only {@code ACTIVE} publications are candidates lives
     * here (not in the controller) — paused/deleted products are never flagged. Delegates to
     * {@link #findStaleProductIds(Collection)} with the filtered ids.
     */
    Set<Long> findStaleProductIds(List<Product> products);

    /**
     * True iff {@code userId} still has rents in flight (as renter OR provider) — i.e. any rent
     * whose status is not terminal (REJECTED/CANCELLED/EXPIRED/RETURNED variants). Used by the
     * self-deactivation flow to block the soft delete while the user has obligations to a
     * counterparty (PAW20-219 rule C1).
     */
    boolean hasActiveRents(Long userId);

    /** True iff the provider has at least one not-yet-settled rent whose snapshot offers bank transfer.
     *  Used to gate CBU removal in the profile (a pending bank-transfer rent still needs the CBU). */
    boolean providerHasUnsettledBankTransferRent(Long providerId);

    // Statistics — per-product aggregations used by ProductStatisticsService
    Map<RentStatus, Long> countByStatusForProduct(Long productId);
    BigDecimal sumRevenueByProduct(Long productId);
    Map<YearMonth, BigDecimal> sumRevenueByProductPerMonth(Long productId, LocalDate since);
    Set<YearMonth> findMonthsWithCompletedRents(Long productId);
    Optional<Double> avgRentDurationDaysByProduct(Long productId);
    long countRepeatRenters(Long productId);
}
