package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.AdminProductCriteria;
import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.dto.RentTotalSummary;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ProductDao { // Azu

    Product createProduct(Long providerId, String title, String description,
                          Long locationId, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          PaymentPreference paymentPreference, ProductStatus status);

    Optional<Product> findById(Long productId);

    /** True iff the provider has at least one non-deleted product offering bank transfer
     *  ({@code BANK_TRANSFER} or {@code BOTH}). Drives the "cannot remove CBU" invariant. */
    boolean providerOffersBankTransfer(Long providerId);

    /**
     * Loads a product acquiring a pessimistic write lock (SELECT ... FOR UPDATE) on its row.
     * Used to serialize concurrent booking creations for the same product, closing the
     * check-then-act race in {@code RentService.createRent} (the product row always exists, so
     * the lock works even for the first booking when no overlapping rents exist yet).
     */
    Optional<Product> findByIdForUpdate(Long productId);

    List<Product> findByProvider(Long providerId);

    Page<Product> findByProvider(Long providerId, int pageNumber, int pageSize);

    /**
     * Filtered variant of {@link #findByProvider(Long, int, int)} for the provider's
     * "my products" management panel. DELETED products are always excluded.
     *
     * @param statuses   if null or empty, no status filter is applied (other than excluding DELETED);
     *                   otherwise only products with a status in the list are returned.
     * @param categories if null or empty, no category filter is applied.
     * @param query      if null/blank, no title filter is applied; otherwise products whose title
     *                   contains the trimmed query (case-insensitive, with {@code %}/{@code _}
     *                   escaped) are returned.
     */
    Page<Product> findByProvider(Long providerId, List<ProductStatus> statuses,
                                 List<Category> categories, String query,
                                 int pageNumber, int pageSize);

    /** Admin moderation listing — paginated, filtered, newest first. DELETED always excluded. */
    Page<Product> findByCriteria(AdminProductCriteria criteria);

    /** @deprecated Use {@link #findByCriteria(AdminProductCriteria)} instead. */
    @Deprecated
    Page<Product> findAllPaginated(int pageNumber, int pageSize);

    Optional<Product> updateProduct(Long productId, String title, String description,
                                    Long locationId, Condition condition, Size size,
                                    String brand, Gender gender, Category category,
                                    PaymentPreference paymentPreference, ProductStatus status);

    void updateStatus(Long productId, ProductStatus status);

    /** Reactivates (sets to {@code ACTIVE}) every product of the given provider currently in
     *  {@code PAUSED_NO_PICKUP_SPOT}. Leaves {@code PAUSED} (manual pause) untouched. Returns the number
     *  of rows reactivated. Used after the provider sets up their first pickup spot. */
    int reactivatePickupPausedByProvider(Long providerId);

    /**
     * Atomically transitions every product with the given {@code locationId} whose current status
     * equals {@code from} to status {@code to}. Used by {@code LocationServiceImpl.approve(...)}
     * to flip products in {@code PENDING_LOCATION} to {@code ACTIVE} when their location is
     * approved by an admin.
     *
     * @return number of rows updated.
     */
    int updateStatusForLocation(Long locationId, ProductStatus from, ProductStatus to);

    /**
     * Atomically updates status and snapshots the previous status into status_before_review.
     * Only applies when the current status matches {@code expectedCurrent} — otherwise returns 0
     * and the caller must throw a conflict exception. Pass {@code statusBeforeReview = null} to
     * clear the snapshot column.
     *
     * @return number of rows updated (0 if the expectedCurrent guard did not match, 1 otherwise).
     */
    int updateStatusAndSnapshot(Long productId, ProductStatus newStatus,
                                ProductStatus statusBeforeReview, ProductStatus expectedCurrent);

    /** Clears status_before_review without touching status. Used after a terminal admin action. */
    void clearStatusBeforeReview(Long productId);

    boolean existsById(Long productId);

    /**
     * Whether the provider owns at least one non-DELETED product. Cheap existence check (no entity
     * load) backing the onboarding wall for migrated users with publications but no pickup spot.
     */
    boolean existsByProviderNotDeleted(Long providerId);

    List<Product> findByIds(Collection<Long> productIds);

    /**
     * Loads the products for {@code ids} hydrating {@code provider} and {@code location} in a single
     * {@code JOIN FETCH} and returning them in the <b>exact order</b> of the input list. Unlike
     * {@link #findByIds(Collection)} (which returns rows in DB order and does not fetch relations),
     * this is the catalog hydration path: it preserves a pre-computed ordering (e.g. the
     * {@code TOTAL_PRICE} sort) and avoids N+1 lazy loads when cards render provider/location.
     *
     * @return empty list if {@code ids} is null/empty.
     */
    List<Product> findByIdsOrdered(List<Long> ids);

    /**
     * Returns the subset of {@code productIds} whose {@code created_at} is strictly before
     * {@code cutoff}. Used by the my-listings "no recent reservations" alert: a product can only be
     * flagged stale once it has been published for more than 30 days, so the stale guard intersects
     * this set (published before the cutoff) with "no recent non-cancelled rent". The 30-day cutoff
     * is computed in the service; this DAO only applies the temporal filter in SQL.
     *
     * @return empty set if {@code productIds} is null/empty.
     */
    Set<Long> findProductIdsCreatedBefore(Collection<Long> productIds, LocalDateTime cutoff);

    /**
     * Paginated catalog search. An out-of-range page number is clamped to the last available page
     * in a single pass (the count is known before the page is fetched), so the returned
     * {@link Page#getPageNumber()} may differ from {@code criteria.getPageNumber()}. This avoids the
     * caller having to re-run the whole search to clamp, and renders the last page instead of an
     * empty page for crafted/stale {@code ?page=N} URLs (docs/pagination-and-search.md).
     */
    Page<Product> findByCriteria(CatalogCriteria criteria);

    /**
     * Computes, in SQL, the rent total per product for the inclusive date range {@code [from, to]},
     * picking each day's effective price with the same precedence as {@code Price.EFFECTIVE_ORDER}
     * (special over default, then most recent {@code inserted_at}, then highest {@code id}) and summing
     * the chosen amounts across the range. Read-only over the {@code prices} table.
     *
     * <p>Returns one {@link RentTotalSummary} per id that has prices covering the range — by domain
     * invariant (every product always has a covering default price), that is every id passed in. An
     * empty/blank {@code productIds} yields an empty map without touching the DB.
     *
     * <p>Used to hydrate the catalog card's {@code rentTotal} when the date-range filter is active,
     * replacing the previous "load overlapping prices + compute in Java" path. The same SQL skeleton is
     * the basis for the future {@code CatalogOrderBy.TOTAL_PRICE} sort-before-pagination.
     */
    Map<Long, RentTotalSummary> computeRentTotals(Collection<Long> productIds, LocalDate from, LocalDate to);

    /**
     * Catalog search ordered by the <b>rent total over the inclusive range {@code [dateFrom, dateTo]}</b>
     * (the {@code CatalogOrderBy.TOTAL_PRICE} sort). The range total per product is summed in SQL with the
     * same effective-price precedence as {@link #computeRentTotals} and ordered across currencies by its
     * USD-normalized value; the page rows carry the total in the product's own currency so the caller can
     * hydrate the card without recomputing it (a single query orders <i>and</i> yields the display total).
     *
     * <p>Requires a complete date range ({@code criteria.getDateFrom()/getDateTo()} non-null) — the caller
     * (service) only routes {@code TOTAL_PRICE} here when the range is active. Membership (filters, the
     * {@code NOT EXISTS blocks} availability test) and {@code totalCount} are identical to
     * {@link #findByCriteria}; only the ordering differs. The out-of-range page number is clamped to the
     * last available page in the same single pass as {@link #findByCriteria}.
     *
     * <p>PostgreSQL-specific (uses {@code generate_series} and a window function), like
     * {@link #computeRentTotals}.
     */
    Page<RentTotalSummary> findPagedRentTotalsByCriteria(CatalogCriteria criteria);
}
