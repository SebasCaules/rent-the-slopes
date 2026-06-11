package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Pagination;
import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class RentJpaDao implements RentDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Rent createRent(final Long productId, final Long blockId, final Long renterId,
                           final BigDecimal totalPrice, final Currency currency,
                           final PaymentPreference paymentPreference,
                           final Long pickupSpotId) {
        final Product product = em.getReference(Product.class, productId);
        final Block block = em.getReference(Block.class, blockId);
        final User renter = em.getReference(User.class, renterId);
        final PickupSpot spot = (pickupSpotId != null) ? em.getReference(PickupSpot.class, pickupSpotId) : null;
        final Rent rent = new Rent(product, block, renter, totalPrice, currency, paymentPreference, spot);
        em.persist(rent);
        return rent;
    }

    @Override
    public boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate) {
        // Only rents that actually occupy their dates conflict. A dead rent (REJECTED / CANCELLED /
        // EXPIRED / PAYMENT_CANCELLED / PAYMENT_ACCEPTANCE_EXPIRED) keeps its block row but frees the
        // dates, so it must NOT count here — otherwise the availability calendar (which paints only
        // RentStatus.occupyingDateStatuses()) would show those dates as free while this check rejects
        // them, producing a phantom 409. The two now share the same SSOT set.
        return em.createQuery(
                "SELECT COUNT(r) FROM Rent r " +
                "WHERE r.product.id = :productId " +
                "AND r.status IN :occupying " +
                "AND r.block.blockFrom <= :endDate " +
                "AND r.block.blockTo >= :startDate",
                Long.class)
                .setParameter("productId", productId)
                .setParameter("occupying", RentStatus.occupyingDateStatuses())
                .setParameter("endDate", endDate)
                .setParameter("startDate", startDate)
                .getSingleResult() > 0;
    }

    @Override
    public boolean providerHasUnsettledBankTransferRent(final Long providerId) {
        if (providerId == null) {
            return false;
        }
        return !em.createQuery(
                "SELECT 1 FROM Rent r WHERE r.product.provider.id = :pid " +
                "AND r.paymentPreference IN :prefs AND r.status IN :statuses", Integer.class)
                .setParameter("pid", providerId)
                .setParameter("prefs", List.of(PaymentPreference.BANK_TRANSFER, PaymentPreference.BOTH))
                .setParameter("statuses", List.of(RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING))
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    @Override
    public Optional<Rent> findById(final Long id) {
        return Optional.ofNullable(em.find(Rent.class, id));
    }

    @Override
    public Rent applyStatus(final Long rentId, final RentStatus status) {
        em.createQuery("UPDATE Rent r SET r.status = :status WHERE r.id = :id")
                .setParameter("status", status)
                .setParameter("id", rentId)
                .executeUpdate();
        return em.find(Rent.class, rentId);
    }

    @Override
    public void updateStatus(final Long rentId, final RentStatus status) {
        em.createQuery("UPDATE Rent r SET r.status = :status WHERE r.id = :id")
                .setParameter("status", status)
                .setParameter("id", rentId)
                .executeUpdate();
    }

    @Override
    public void updatePaymentAndStatus(final Long rentId, final Image image,
                                       final PaymentMethod paymentMethod, final RentStatus status) {
        // Single round-trip for initiatePayment: payment proof image (null for CASH), method and
        // status set together. Replaces the previous three separate UPDATEs.
        em.createQuery("UPDATE Rent r SET r.paymentImage = :image, r.paymentMethod = :method, " +
                "r.status = :status WHERE r.id = :id")
                .setParameter("image", image)
                .setParameter("method", paymentMethod)
                .setParameter("status", status)
                .setParameter("id", rentId)
                .executeUpdate();
    }

    @Override
    public void markReminderSent(final Long rentId) {
        em.createQuery("UPDATE Rent r SET r.reminderSent = TRUE WHERE r.id = :id")
                .setParameter("id", rentId)
                .executeUpdate();
    }

    @Override
    public void markReturnReminderSent(final Long rentId) {
        em.createQuery("UPDATE Rent r SET r.returnReminderSent = TRUE WHERE r.id = :id")
                .setParameter("id", rentId)
                .executeUpdate();
    }

    @Override
    public List<Rent> findRentsByStatusAndBlockFrom(final RentStatus status, final LocalDate blockFrom,
                                                    final boolean reminderSent) {
        return em.createQuery(
                "FROM Rent r WHERE r.status = :status " +
                "AND r.block.blockFrom = :blockFrom " +
                "AND r.reminderSent = :reminderSent",
                Rent.class)
                .setParameter("status", status)
                .setParameter("blockFrom", blockFrom)
                .setParameter("reminderSent", reminderSent)
                .getResultList();
    }

    @Override
    public List<Rent> findRentsByStatusAndBlockTo(final RentStatus status, final LocalDate blockTo,
                                                   final boolean returnReminderSent) {
        return em.createQuery(
                "FROM Rent r WHERE r.status = :status " +
                "AND r.block.blockTo = :blockTo " +
                "AND r.returnReminderSent = :returnReminderSent",
                Rent.class)
                .setParameter("status", status)
                .setParameter("blockTo", blockTo)
                .setParameter("returnReminderSent", returnReminderSent)
                .getResultList();
    }

    @Override
    public List<Rent> findRentsByStatusAndBlockToBefore(final RentStatus status, final LocalDate date) {
        return em.createQuery(
                "FROM Rent r WHERE r.status = :status AND r.block.blockTo < :date ORDER BY r.id",
                Rent.class)
                .setParameter("status", status)
                .setParameter("date", date)
                .getResultList();
    }

    @Override
    public List<Rent> findRentsByStatusesAndBlockFrom(final List<RentStatus> statuses, final LocalDate blockFrom) {
        return em.createQuery(
                "FROM Rent r WHERE r.status IN :statuses AND r.block.blockFrom = :blockFrom",
                Rent.class)
                .setParameter("statuses", statuses)
                .setParameter("blockFrom", blockFrom)
                .getResultList();
    }

    @Override
    public Page<Rent> getRentsAsRenter(final Long renterId, final Set<RentStatus> statusFilter,
                                       final int pageNumber, final int pageSize) {
        // Normalize: null or empty set means "no filter" → include all statuses unconditionally.
        // This lets both the JPQL count and the native SQL ID-page use a single static string
        // with r.status IN :statuses, binding the parameter on every path.
        final Set<RentStatus> effectiveStatuses =
                (statusFilter == null || statusFilter.isEmpty())
                        ? EnumSet.allOf(RentStatus.class)
                        : statusFilter;

        final long total = em.createQuery(
                "SELECT COUNT(r) FROM Rent r WHERE r.renter.id = :userId AND r.status IN :statuses",
                Long.class)
                .setParameter("userId", renterId)
                .setParameter("statuses", effectiveStatuses)
                .getSingleResult();

        if (total == 0) return new Page<>(Collections.emptyList(), pageNumber, pageSize, 0L);

        @SuppressWarnings("unchecked")
        final List<Number> rawIds = em.createNativeQuery(
                "SELECT r.id FROM rents r WHERE r.renter_id = :userId AND r.status IN :statuses" +
                " ORDER BY r.id DESC")
                .setParameter("userId", renterId)
                .setParameter("statuses", effectiveStatuses.stream()
                        .map(RentStatus::name).collect(Collectors.toList()))
                .setFirstResult((pageNumber - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        if (rawIds.isEmpty()) return new Page<>(Collections.emptyList(), pageNumber, pageSize, total);

        final List<Long> ids = rawIds.stream().map(Number::longValue).collect(Collectors.toList());
        return new Page<>(fetchByIds(ids), pageNumber, pageSize, total);
    }

    @Override
    public Page<Rent> getRentsAsProvider(final Long providerId, final Set<RentStatus> statusFilter,
                                         final int pageNumber, final int pageSize) {
        // Normalize: null or empty set means "no filter" → include all statuses unconditionally.
        final Set<RentStatus> effectiveStatuses =
                (statusFilter == null || statusFilter.isEmpty())
                        ? EnumSet.allOf(RentStatus.class)
                        : statusFilter;

        final long total = em.createQuery(
                "SELECT COUNT(r) FROM Rent r" +
                " WHERE r.product.provider.id = :userId AND r.status IN :statuses",
                Long.class)
                .setParameter("userId", providerId)
                .setParameter("statuses", effectiveStatuses)
                .getSingleResult();

        if (total == 0) return new Page<>(Collections.emptyList(), pageNumber, pageSize, 0L);

        @SuppressWarnings("unchecked")
        final List<Number> rawIds = em.createNativeQuery(
                "SELECT r.id FROM rents r" +
                " JOIN products p ON p.id = r.product_id" +
                " WHERE p.provider_id = :userId AND r.status IN :statuses" +
                " ORDER BY r.id DESC")
                .setParameter("userId", providerId)
                .setParameter("statuses", effectiveStatuses.stream()
                        .map(RentStatus::name).collect(Collectors.toList()))
                .setFirstResult((pageNumber - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        if (rawIds.isEmpty()) return new Page<>(Collections.emptyList(), pageNumber, pageSize, total);

        final List<Long> ids = rawIds.stream().map(Number::longValue).collect(Collectors.toList());
        return new Page<>(fetchByIds(ids), pageNumber, pageSize, total);
    }

    @Override
    public boolean existsRenterPendingAction(final Long renterId, final LocalDate today) {
        // Renter must act on: APPROVED (pay / upload the payment proof) or PAYMENT_ACCEPTED whose
        // rental period has ended (initiate return — initiateReturn requires today >= block_to).
        // PAYMENT_PENDING is excluded on purpose: there the renter is waiting on the provider.
        // Parentheses are explicit so the OR cannot swallow the renter-id filter.
        return !em.createQuery(
                "SELECT 1 FROM Rent r WHERE r.renter.id = :renterId AND " +
                "(r.status = :approved OR (r.status = :paymentAccepted AND r.block.blockTo <= :today))",
                Integer.class)
                .setParameter("renterId", renterId)
                .setParameter("approved", RentStatus.APPROVED)
                .setParameter("paymentAccepted", RentStatus.PAYMENT_ACCEPTED)
                .setParameter("today", today)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    @Override
    public boolean existsProviderPendingAction(final Long providerId) {
        // Provider must act on: PENDING (approve/reject), PAYMENT_PENDING (accept the payment)
        // and RETURN_PENDING (confirm the return).
        return !em.createQuery(
                "SELECT 1 FROM Rent r WHERE r.product.provider.id = :providerId AND r.status IN :statuses",
                Integer.class)
                .setParameter("providerId", providerId)
                .setParameter("statuses", List.of(
                        RentStatus.PENDING, RentStatus.PAYMENT_PENDING, RentStatus.RETURN_PENDING))
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    @Override
    public Map<RentStatus, Long> countByStatusForRenter(final Long renterId) {
        final List<Object[]> rows = em.createQuery(
                "SELECT r.status, COUNT(r) FROM Rent r WHERE r.renter.id = :renterId GROUP BY r.status",
                Object[].class)
                .setParameter("renterId", renterId)
                .getResultList();
        return toStatusCountMap(rows);
    }

    @Override
    public Map<RentStatus, Long> countByStatusForProvider(final Long providerId) {
        final List<Object[]> rows = em.createQuery(
                "SELECT r.status, COUNT(r) FROM Rent r WHERE r.product.provider.id = :providerId GROUP BY r.status",
                Object[].class)
                .setParameter("providerId", providerId)
                .getResultList();
        return toStatusCountMap(rows);
    }

    @Override
    public Page<Rent> findDashboardRentsAsRenter(final Long renterId, final RentDashboardCategory category,
                                                  final LocalDate today, final int pageNumber, final int pageSize) {
        final List<RentStatus> statuses = RentStatus.valuesForDashboardCategory(category);

        final long total = em.createQuery(
                "SELECT COUNT(r) FROM Rent r WHERE r.renter.id = :userId AND r.status IN :statuses",
                Long.class)
                .setParameter("userId", renterId)
                .setParameter("statuses", statuses)
                .getSingleResult();

        // Clamp an out-of-range page to the last page in a single pass (same contract as findByCriteria):
        // ?page=999 renders the last page, never an empty ghost page, and the caller never re-queries.
        final int clampedPage = Pagination.clamp(pageNumber, total, pageSize);

        if (total == 0) return new Page<>(Collections.emptyList(), clampedPage, pageSize, 0L);

        @SuppressWarnings("unchecked")
        final List<Number> rawIds = em.createNativeQuery(
                "SELECT r.id FROM rents r WHERE r.renter_id = :userId AND r.status IN :statuses" +
                " ORDER BY r.id DESC")
                .setParameter("userId", renterId)
                .setParameter("statuses", statuses.stream().map(RentStatus::name).collect(Collectors.toList()))
                .setFirstResult((clampedPage - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        final List<Long> ids = rawIds.stream().map(Number::longValue).collect(Collectors.toList());
        return new Page<>(fetchByIds(ids), clampedPage, pageSize, total);
    }

    @Override
    public Page<Rent> findDashboardRentsAsProvider(final Long providerId, final RentDashboardCategory category,
                                                    final LocalDate today, final int pageNumber, final int pageSize) {
        final List<RentStatus> statuses = RentStatus.valuesForDashboardCategory(category);

        final long total = em.createQuery(
                "SELECT COUNT(r) FROM Rent r WHERE r.product.provider.id = :userId AND r.status IN :statuses",
                Long.class)
                .setParameter("userId", providerId)
                .setParameter("statuses", statuses)
                .getSingleResult();

        // Clamp an out-of-range page to the last page in a single pass (same contract as findByCriteria):
        // ?page=999 renders the last page, never an empty ghost page, and the caller never re-queries.
        final int clampedPage = Pagination.clamp(pageNumber, total, pageSize);

        if (total == 0) return new Page<>(Collections.emptyList(), clampedPage, pageSize, 0L);

        @SuppressWarnings("unchecked")
        final List<Number> rawIds = em.createNativeQuery(
                "SELECT r.id FROM rents r JOIN products p ON p.id = r.product_id" +
                " WHERE p.provider_id = :userId AND r.status IN :statuses" +
                " ORDER BY r.id DESC")
                .setParameter("userId", providerId)
                .setParameter("statuses", statuses.stream().map(RentStatus::name).collect(Collectors.toList()))
                .setFirstResult((clampedPage - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        final List<Long> ids = rawIds.stream().map(Number::longValue).collect(Collectors.toList());
        return new Page<>(fetchByIds(ids), clampedPage, pageSize, total);
    }

    @Override
    public Map<RentDashboardCategory, Long> countDashboardCategoriesForRenter(final Long renterId,
                                                                               final LocalDate today) {
        final Object[] row = (Object[]) em.createQuery(
                "SELECT " +
                "  SUM(CASE WHEN r.status IN :active   THEN 1 ELSE 0 END), " +
                "  SUM(CASE WHEN r.status IN :finished THEN 1 ELSE 0 END), " +
                "  SUM(CASE WHEN r.status IN :expired  THEN 1 ELSE 0 END), " +
                "  SUM(CASE WHEN r.status IN :rejected THEN 1 ELSE 0 END) " +
                "FROM Rent r WHERE r.renter.id = :renterId")
                .setParameter("renterId", renterId)
                .setParameter("active",   RentStatus.valuesForDashboardCategory(RentDashboardCategory.ACTIVE))
                .setParameter("finished", RentStatus.valuesForDashboardCategory(RentDashboardCategory.FINISHED))
                .setParameter("expired",  RentStatus.valuesForDashboardCategory(RentDashboardCategory.EXPIRED))
                .setParameter("rejected", RentStatus.valuesForDashboardCategory(RentDashboardCategory.REJECTED))
                .getSingleResult();
        return toDashboardCountMap(row);
    }

    @Override
    public Map<RentDashboardCategory, Long> countDashboardCategoriesForProvider(final Long providerId,
                                                                                 final LocalDate today) {
        final Object[] row = (Object[]) em.createQuery(
                "SELECT " +
                "  SUM(CASE WHEN r.status IN :active   THEN 1 ELSE 0 END), " +
                "  SUM(CASE WHEN r.status IN :finished THEN 1 ELSE 0 END), " +
                "  SUM(CASE WHEN r.status IN :expired  THEN 1 ELSE 0 END), " +
                "  SUM(CASE WHEN r.status IN :rejected THEN 1 ELSE 0 END) " +
                "FROM Rent r WHERE r.product.provider.id = :providerId")
                .setParameter("providerId", providerId)
                .setParameter("active",   RentStatus.valuesForDashboardCategory(RentDashboardCategory.ACTIVE))
                .setParameter("finished", RentStatus.valuesForDashboardCategory(RentDashboardCategory.FINISHED))
                .setParameter("expired",  RentStatus.valuesForDashboardCategory(RentDashboardCategory.EXPIRED))
                .setParameter("rejected", RentStatus.valuesForDashboardCategory(RentDashboardCategory.REJECTED))
                .getSingleResult();
        return toDashboardCountMap(row);
    }

    @Override
    public Map<RentStatus, Long> countByStatusForProduct(final Long productId) {
        final List<Object[]> rows = em.createQuery(
                "SELECT r.status, COUNT(r) FROM Rent r WHERE r.product.id = :pid GROUP BY r.status",
                Object[].class)
                .setParameter("pid", productId)
                .getResultList();
        final Map<RentStatus, Long> result = new EnumMap<>(RentStatus.class);
        for (final RentStatus s : RentStatus.values()) result.put(s, 0L);
        for (final Object[] row : rows) result.put((RentStatus) row[0], (Long) row[1]);
        return result;
    }

    @Override
    public BigDecimal sumRevenueByProduct(final Long productId) {
        final BigDecimal sum = em.createQuery(
                "SELECT SUM(r.totalPrice) FROM Rent r " +
                "WHERE r.product.id = :pid AND r.status IN :statuses",
                BigDecimal.class)
                .setParameter("pid", productId)
                .setParameter("statuses", RentStatus.valuesForDashboardCategory(RentDashboardCategory.FINISHED))
                .getSingleResult();
        return sum != null ? sum : BigDecimal.ZERO;
    }

    // FINISHED-status names as plain strings, for native queries whose status column stores enum.name().
    private static List<String> finishedStatusNames() {
        return RentStatus.valuesForDashboardCategory(RentDashboardCategory.FINISHED)
                .stream().map(RentStatus::name).collect(Collectors.toList());
    }

    @Override
    public Map<YearMonth, BigDecimal> sumRevenueByProductPerMonth(final Long productId, final LocalDate since) {
        // H-12/H-14: aggregate the revenue per (year, month) in SQL. Java only maps each already-summed
        // row to a YearMonth key — no per-rent materialization + merge loop.
        @SuppressWarnings("unchecked")
        final List<Object[]> rows = em.createNativeQuery(
                "SELECT EXTRACT(YEAR FROM b.block_to) AS yr, EXTRACT(MONTH FROM b.block_to) AS mo, SUM(r.total_price) AS total " +
                "FROM rents r JOIN blocks b ON r.block_id = b.id " +
                "WHERE r.product_id = :pid AND r.status IN :statuses AND b.block_to >= :since " +
                "GROUP BY EXTRACT(YEAR FROM b.block_to), EXTRACT(MONTH FROM b.block_to)")
                .setParameter("pid", productId)
                .setParameter("statuses", finishedStatusNames())
                .setParameter("since", since)
                .getResultList();
        final Map<YearMonth, BigDecimal> result = new HashMap<>();
        for (final Object[] row : rows) {
            result.put(YearMonth.of(((Number) row[0]).intValue(), ((Number) row[1]).intValue()),
                    (BigDecimal) row[2]);
        }
        return result;
    }

    @Override
    public Set<YearMonth> findMonthsWithCompletedRents(final Long productId) {
        // H-14: DISTINCT (year, month) pairs in SQL; Java only maps rows to YearMonth keys.
        @SuppressWarnings("unchecked")
        final List<Object[]> rows = em.createNativeQuery(
                "SELECT DISTINCT EXTRACT(YEAR FROM b.block_to) AS yr, EXTRACT(MONTH FROM b.block_to) AS mo " +
                "FROM rents r JOIN blocks b ON r.block_id = b.id " +
                "WHERE r.product_id = :pid AND r.status IN :statuses")
                .setParameter("pid", productId)
                .setParameter("statuses", finishedStatusNames())
                .getResultList();
        final Set<YearMonth> result = new HashSet<>();
        for (final Object[] row : rows) {
            result.add(YearMonth.of(((Number) row[0]).intValue(), ((Number) row[1]).intValue()));
        }
        return result;
    }

    @Override
    public Optional<Double> avgRentDurationDaysByProduct(final Long productId) {
        // H-12: AVG of the inclusive day span (block_to - block_from + 1) computed in SQL, instead of
        // materializing every rent and averaging in Java. PostgreSQL returns an integer from DATE
        // subtraction directly; HSQLDB (sql.syntax_pgs=true) returns an INTERVAL, so the explicit
        // CAST(... AS INTEGER) coerces it to a day count and is a harmless no-op on PostgreSQL. AVG over
        // no rows is NULL -> Optional.empty().
        final Object avg = em.createNativeQuery(
                "SELECT AVG(CAST(b.block_to - b.block_from AS INTEGER) + 1) FROM rents r " +
                "JOIN blocks b ON r.block_id = b.id " +
                "WHERE r.product_id = :pid AND r.status IN :statuses")
                .setParameter("pid", productId)
                .setParameter("statuses", finishedStatusNames())
                .getSingleResult();
        return avg == null ? Optional.empty() : Optional.of(((Number) avg).doubleValue());
    }

    @Override
    public boolean hasRentsInStatuses(final Long userId, final Set<RentStatus> liveStatuses) {
        if (userId == null || liveStatuses == null || liveStatuses.isEmpty()) return false;
        // Parentheses make the OR/AND precedence explicit: any rent in the live set where the
        // user is either the renter OR the provider of the product.
        return !em.createQuery(
                "SELECT 1 FROM Rent r " +
                "WHERE r.status IN :statuses " +
                "AND (r.renter.id = :userId OR r.product.provider.id = :userId)",
                Integer.class)
                .setParameter("statuses", liveStatuses)
                .setParameter("userId", userId)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    @Override
    public Set<Long> findProductIdsWithRecentRents(final Collection<Long> productIds, final LocalDate since) {
        if (productIds == null || productIds.isEmpty()) return Collections.emptySet();
        final List<Long> ids = em.createQuery(
                "SELECT DISTINCT r.product.id FROM Rent r " +
                "WHERE r.product.id IN :productIds " +
                "AND r.status NOT IN :excluded " +
                "AND r.block.blockFrom >= :since",
                Long.class)
                .setParameter("productIds", productIds)
                .setParameter("excluded", List.of(RentStatus.CANCELLED, RentStatus.PAYMENT_CANCELLED))
                .setParameter("since", since)
                .getResultList();
        return new LinkedHashSet<>(ids);
    }

    @Override
    public long countRepeatRenters(final Long productId) {
        // H-13: count renters with >= 2 FINISHED rents entirely in SQL (COUNT over the grouped subquery),
        // instead of materializing the grouped renter ids and calling List.size() in Java.
        final Number count = (Number) em.createNativeQuery(
                "SELECT COUNT(*) FROM (" +
                "SELECT r.renter_id FROM rents r " +
                "WHERE r.product_id = :pid AND r.status IN :statuses " +
                "GROUP BY r.renter_id HAVING COUNT(*) >= 2) t")
                .setParameter("pid", productId)
                .setParameter("statuses", finishedStatusNames())
                .getSingleResult();
        return count.longValue();
    }

    @Override
    public List<Rent> findByProduct(final Long productId, final Set<RentStatus> statuses) {
        // Calendar query: returns ALL live rents for a product (cardinality bounded per product).
        // Intentionally NOT paginated. Both JOIN FETCH targets (block, renter) are @ManyToOne, so no
        // row multiplication and no HHH000104 risk — the 1+1 model is unnecessary here (no collection fetch).
        return em.createQuery(
                "SELECT r FROM Rent r " +
                "JOIN FETCH r.block b " +
                "JOIN FETCH r.renter " +
                "WHERE r.product.id = :productId " +
                "AND r.status IN :statuses " +
                "ORDER BY b.blockFrom ASC",
                Rent.class)
                .setParameter("productId", productId)
                .setParameter("statuses", statuses)
                .getResultList();
    }

    @Override
    public List<Block> findBlocksByProductAndStatuses(final Long productId, final Set<RentStatus> statuses) {
        // Moved from BlockJpaDao: reads the rents table, so it must live in the rents-owning DAO
        // (one table = one DAO).
        return em.createQuery(
                "SELECT r.block FROM Rent r " +
                "WHERE r.block.product.id = :productId " +
                "AND r.status IN :statuses",
                Block.class)
                .setParameter("productId", productId)
                .setParameter("statuses", statuses)
                .getResultList();
    }

    @Override
    public List<Long> findRentedBlockIdsByProduct(final Long productId) {
        // Several rents can share a block (re-booked ranges), hence DISTINCT. Ordered for determinism.
        return em.createQuery(
                "SELECT DISTINCT r.block.id FROM Rent r WHERE r.product.id = :productId " +
                "ORDER BY r.block.id ASC",
                Long.class)
                .setParameter("productId", productId)
                .getResultList();
    }

    private List<Rent> fetchByIds(final List<Long> ids) {
        // 1+1 pagination: hydrate product, block, renter and provider in a single JOIN FETCH so
        // downstream JSP rendering (rent-card etc.) doesn't trigger N+1 lazy loads per rent.
        // NOTE: Product.imageIds is @Transient — Hibernate cannot JOIN FETCH it. Callers that need
        // product image ids must batch-load them separately via ProductImageService.findByProductIds()
        // (see RentServiceImpl.hydrateProductImages for the established pattern).
        return em.createQuery(
                "FROM Rent r " +
                "JOIN FETCH r.product p " +
                "JOIN FETCH p.provider " +
                "JOIN FETCH r.block " +
                "JOIN FETCH r.renter " +
                "WHERE r.id IN :ids " +
                "ORDER BY r.id DESC", Rent.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    private static Map<RentStatus, Long> toStatusCountMap(final List<Object[]> rows) {
        final Map<RentStatus, Long> result = new EnumMap<>(RentStatus.class);
        for (final Object[] row : rows) {
            result.put((RentStatus) row[0], (Long) row[1]);
        }
        return result;
    }

    private static Map<RentDashboardCategory, Long> toDashboardCountMap(final Object[] row) {
        final Map<RentDashboardCategory, Long> result = new EnumMap<>(RentDashboardCategory.class);
        result.put(RentDashboardCategory.ACTIVE,   toLong(row[0]));
        result.put(RentDashboardCategory.FINISHED, toLong(row[1]));
        result.put(RentDashboardCategory.EXPIRED,  toLong(row[2]));
        result.put(RentDashboardCategory.REJECTED, toLong(row[3]));
        return result;
    }

    private static long toLong(final Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }
}
