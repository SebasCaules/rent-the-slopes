package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface RentDao { // Jose
    Rent createRent(final Product product, final Block block, final User renter,
                    final BigDecimal totalPrice, final Currency currency);
    boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate);
    Optional<Rent> findById(final Long id);
    void updateStatus(final Long rentId, final RentStatus status);
    void updatePaymentImage(final Long rentId, final Image image);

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

    List<Rent> findRentsByStatusAndBlockFrom(final RentStatus status, final LocalDate blockFrom, final boolean reminderSent);
    List<Rent> findRentsByStatusesAndBlockFrom(final List<RentStatus> statuses, final LocalDate blockFrom);
    void markReminderSent(final Long rentId);
}
