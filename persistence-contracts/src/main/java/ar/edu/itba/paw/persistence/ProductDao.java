package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ProductDao { // Azu

    Product createProduct(Long providerId, String title, String description,
                          Long locationId, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          ProductStatus status);

    Optional<Product> findById(Long productId);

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

    /** Admin moderation listing — paginated across ALL products and statuses, newest first. */
    Page<Product> findAllPaginated(int pageNumber, int pageSize);

    Optional<Product> updateProduct(Long productId, String title, String description,
                                    Long locationId, Condition condition, Size size,
                                    String brand, Gender gender, Category category,
                                    ProductStatus status);

    void updateStatus(Long productId, ProductStatus status);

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
}
