package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminProductCriteria;
import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.TimeRange;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.enums.SizeForCategoryViolation;
import ar.edu.itba.paw.services.dto.CatalogItem;
import ar.edu.itba.paw.services.dto.NewPickupSpotDto;
import ar.edu.itba.paw.services.dto.RentPriceResult;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ProductService {

    Product getProductById(Long productId);

    /**
     * Like {@link #getProductById(Long)} but acquires a pessimistic write lock on the product row.
     * Callers that create bookings use this to serialize concurrent requests for the same product
     * and close the check-then-act double-booking race. Must run inside a write transaction.
     */
    Product getProductByIdForUpdate(Long productId);

    /**
     * Non-throwing variant of {@link #getProductById(Long)}: returns an empty optional when the
     * product does not exist. Used by admin views that defensively render details for products
     * which may have been deleted between the report being filed and the page being rendered.
     */
    Optional<Product> findById(Long productId);

    /** Full detail: hydrates effectivePrice, defaultPrice, effectiveSpecialPrices and images. */
    Product getProductDetail(Long productId);

    /**
     * Lightweight detail for pre-populating the EDIT / REPLICATE forms. Hydrates everything the
     * publish form needs exactly like {@link #getProductDetail(Long)} (effective/default price,
     * special prices, delivery spots, availability override, …) EXCEPT the images, which are
     * returned id-only (id set, bytes {@code null}). The form only maps {@code Image::getId}, so
     * reading the image BLOBs there is pure wasted IO. Use this for the form-prefill GET handlers;
     * the public detail page must keep using {@link #getProductDetail(Long)} (its images are served
     * with their bytes). Throws {@code ResourceNotFoundException} when the product does not exist.
     */
    Product getProductForForm(Long productId);

    /**
     * Returns the same product detail as {@link #getProductDetail(Long)} and additionally records a
     * view via {@link ProductViewService#recordView(Long, Long, Long)} for the given
     * {@code viewerUserId} (nullable for anonymous viewers). This is the intended entry point for
     * public detail-page rendering; other callers that just need the detail (form-error re-render,
     * owner management screens) should keep using {@link #getProductDetail(Long)}.
     */
    Product getProductDetailAndRecordView(Long productId, Long viewerUserId);

    List<SpecialPriceDto> getActiveSpecialDtos(Product product);

    List<Product> findByIds(Collection<Long> ids);

    /** Like {@link #findByIds} but preserves the given id order (the favourites page relies on this). */
    List<Product> findByIdsOrdered(List<Long> ids);

    /**
     * Returns the subset of {@code productIds} published (created) strictly before {@code cutoff}.
     * Owner of the {@code products} table, so it owns this read; consumed by the stale-publication
     * guard ({@code RentService.findStaleProductIds}) to require a product be older than 30 days
     * before it can be flagged "no recent reservations". The cutoff is computed by the caller; the
     * temporal filter runs in SQL (no in-memory filtering).
     */
    Set<Long> findProductIdsPublishedBefore(Collection<Long> productIds, LocalDateTime cutoff);

    Page<Product> getProductsByProvider(Long userId, int pageNumber);

    /**
     * Filtered variant of {@link #getProductsByProvider(Long, int)} for the provider's
     * "my products" management panel. Filters are independent and combinable; null/empty
     * lists and blank queries mean "no filter for that dimension". DELETED is always hidden.
     */
    Page<Product> getProductsByProvider(Long userId, List<ProductStatus> statuses,
                                        List<Category> categories, String query, int pageNumber);

    /**
     * Returns the full list of statuses a provider is allowed to filter by in the my-listings
     * panel. DELETED is excluded — it is hidden from the panel entirely.
     */
    List<ProductStatus> getProviderFilterableStatuses();

    /**
     * Parses a list of status slugs from the provider's my-listings filter form, keeping only
     * statuses that are valid filter options (ACTIVE, PAUSED). DELETED is
     * always excluded — this is both a domain rule and a defence-in-depth guard.
     */
    List<ProductStatus> parseProviderStatusFilters(List<String> slugs);

    /** Admin moderation listing — paginated, filtered, newest first. DELETED always excluded. */
    Page<Product> findByCriteria(AdminProductCriteria criteria);

    Product createProduct(Long userId, String title, String description,
                          Long locationId, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          PaymentPreference paymentPreference,
                          List<byte[]> imageBytes, BigDecimal price, Currency currency,
                          List<SpecialPriceDto> specialPrices,
                          List<Long> selectedSpotIds, List<NewPickupSpotDto> newSpots);

    Product updateProduct(Long productId, String title, String description,
                          Long locationId, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          PaymentPreference paymentPreference,
                          List<Long> existingImageOrder, List<byte[]> newImageBytes,
                          BigDecimal price, List<SpecialPriceDto> specialPrices,
                          List<Long> selectedSpotIds, List<NewPickupSpotDto> newSpots);

    /**
     * Transitions the product's status (provider-driven: pause / resume / soft-delete).
     * Returns nothing: the caller redirects after the write, so a hydrated reload would only
     * re-fire the rating subqueries. Throws {@code ConflictException} if the product is currently
     * under administrative review, {@code ResourceNotFoundException} if it does not exist.
     */
    /** Transitions a product's status (with the provider-side guards) and returns the updated product. */
    Product updateStatus(Long productId, ProductStatus status);

    /**
     * Activates every product currently in {@code PENDING_LOCATION} whose location matches the
     * given {@code locationId} by transitioning them to {@code ACTIVE}. Invoked by
     * {@link LocationService#approve(Long, Long, String)} once the admin approves the location so
     * the products that were waiting on that location become catalog-visible immediately.
     *
     * @return number of products activated.
     */
    int activatePendingForLocation(Long locationId);

    /** Forces a product to DELETED bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. Pure delete: does NOT auto-conclude the
     *  product's pending reports — that belongs to {@link #adminDeleteProduct(Long, Long)} (admin
     *  products panel) and the report-resolution cascade, which manage report state themselves. */
    Product adminForceDelete(Long actorUserId, Long productId);

    /** Admin products-panel delete: {@link #adminForceDelete(Long, Long)} plus auto-concluding the
     *  product's pending reports (resolution PRODUCT_DELETED). Only callable from admin-protected
     *  endpoints. Use this from the panel, not from the report-resolution cascade. */
    Product adminDeleteProduct(Long actorUserId, Long productId);

    /** Forces a product to PAUSED bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. */
    Product adminForcePause(Long actorUserId, Long productId);

    /** Forces a product back to ACTIVE bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. */
    Product adminForceResume(Long actorUserId, Long productId);

    /**
     * Sets the product targeted by the given report to UNDER_REVIEW as a preventive measure while
     * the report is investigated. The product is derived authoritatively from the report (never from
     * a client-supplied id) so an admin cannot start a review over a product unrelated to the report.
     * Snapshots the current status into status_before_review so it can be restored if the report
     * is rejected. Throws ConflictException if the product is already UNDER_REVIEW or DELETED.
     * Only callable from admin-protected endpoints.
     */
    Product adminStartReview(Long actorUserId, Long sourceReportId);

    /**
     * Ends an administrative review and restores the previous status from status_before_review
     * (defaults to ACTIVE if the snapshot is missing). Throws ConflictException if the product is
     * not currently UNDER_REVIEW. Only callable from admin-protected endpoints.
     */
    Product adminEndReview(Long actorUserId, Long productId);

    /**
     * Clears the status_before_review snapshot without changing status. Called by ReportService
     * after a terminal admin resolution (pause / delete / deactivate) so the snapshot doesn't
     * linger.
     */
    void clearReviewSnapshot(Long productId);

    /**
     * Computes the total price and currency for a rent of this product across [from, to],
     * applying the effective-price-per-segment algorithm.
     *
     * @throws NoPriceForRentRangeException if no price row covers any part of the requested range
     */
    RentPriceResult computeRentPrice(Long productId, LocalDate from, LocalDate to);

    /**
     * Validates the size/category compatibility rule.
     *
     * @return {@code Optional.empty()} when the size is valid for the category; otherwise an
     *         {@code Optional} holding the {@link SizeForCategoryViolation} that occurred. Returning the
     *         outcome (instead of throwing) keeps the rule observable for the form validator and unit
     *         tests, while leaving the localized message to the webapp layer.
     */
    Optional<SizeForCategoryViolation> validateSizeForCategory(Size size, Category category);

    boolean existsById(Long productId);

    /**
     * Whether the user has at least one non-DELETED publication. Backs the onboarding wall (stage 09):
     * a migrated user with an empty profile AND publications must create a first pickup spot.
     */
    boolean userHasAnyProduct(Long providerId);

    /**
     * Onboarding of the first pickup spot for a migrated user: creates the spot in the user's catalog
     * and offers it on ALL their non-DELETED publications (which, having had no catalog spot, currently
     * offer none), restoring the "≥1 pickup spot per publication" invariant. Returns the created spot.
     */
    PickupSpot createFirstPickupSpotWithBackfill(Long userId, String description,
                                                 LocalTime availabilityFrom, LocalTime availabilityTo);

    Page<CatalogItem> searchCatalog(CatalogCriteria criteria);

    /**
     * Resolves which sort actually applies given whether the catalog has a complete date range, enforcing
     * the mutual exclusion between the two price sorts: {@code PRICE} (today's per-day price) is only valid
     * <em>without</em> a range, {@code TOTAL_PRICE} (the range total) only <em>with</em> one. Requesting the
     * wrong one for the current state is normalized — swapped to its counterpart — rather than rejected:
     * {@code PRICE} with a range becomes {@code TOTAL_PRICE} and vice versa, preserving the user's
     * "sort by price" intent and the direction. {@code TITLE}/{@code CONDITION}/{@code RATING} and
     * {@code null} (no sort) pass through unchanged.
     *
     * <p>The rule lives here (not in the controller/enum) because choosing the valid sort for the search
     * state is a business decision; the controller calls this only to render the matching dropdown option,
     * and {@link #searchCatalog} applies it internally as defense in depth.
     */
    CatalogOrderBy effectiveCatalogOrderBy(CatalogOrderBy requested, boolean hasDateRange);

    /**
     * Resolves the price that is effective <em>as of today</em> for each given product id, keyed by
     * product id. "Effective today" is a domain decision (which of a product's price rows is in force
     * on the current date) and therefore lives in the service layer — callers (e.g. the view-history
     * page) must not compute the reference date themselves. Products with no effective price today are
     * simply absent from the returned map.
     */
    Map<Long, Price> getCurrentEffectivePrices(Collection<Long> productIds);

    /**
     * Applies the domain rules for catalog size filters: only categories present in
     * {@code selectedCategories} produce entries, only categories where {@code usesSize()} is true
     * accept sizes, and only sizes valid for the category are kept. The input map keys are category
     * slugs (matching {@link Category#getSlug()}); values are lists of size slugs.
     */
    Map<Category, Set<Size>> buildCategorySizeFilters(List<Category> selectedCategories,
                                                      Map<String, List<String>> sizeSlugsByCategorySlug);

    /**
     * Materializes the size options shown in the catalog UI per category (in enum-declared order),
     * skipping categories where {@code usesSize()} is false.
     */
    Map<Category, List<Size>> getApplicableSizesByCategory();

    /** True iff the provider has at least one non-deleted product offering bank transfer. Used to gate
     *  CBU removal in the profile. */
    boolean providerOffersBankTransfer(Long providerId);

    Product replicateProduct(Long sourceProductId,
                             String title, String description,
                             Long locationId, Condition condition, Size size,
                             String brand, Gender gender, Category category,
                             PaymentPreference paymentPreference,
                             List<Long> sourceImageIds, List<byte[]> newImageBytes,
                             BigDecimal price, Currency currency,
                             List<SpecialPriceDto> specialPrices,
                             List<Long> selectedSpotIds, List<NewPickupSpotDto> newSpots);
}
