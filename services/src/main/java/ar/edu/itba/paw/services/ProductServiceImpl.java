package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminProductCriteria;
import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.CategoryGroup;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.enums.SizeForCategoryViolation;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.persistence.dto.RentTotalSummary;
import ar.edu.itba.paw.services.dto.CatalogItem;
import ar.edu.itba.paw.services.dto.NewPickupSpotDto;
import ar.edu.itba.paw.services.dto.PriceSegment;
import ar.edu.itba.paw.services.dto.ProductPriceBundle;
import ar.edu.itba.paw.services.dto.RentPriceResult;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.MissingPickupSpotException;
import ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException;
import ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.util.LocaleUtils;
import ar.edu.itba.paw.models.RatingSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
public class ProductServiceImpl implements ProductService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductServiceImpl.class);

    private final ProductDao productDao;
    private final PriceService priceService;
    private final ProductImageService productImageService;
    private final ImageService imageService;
    private final EmailService emailService;
    private final AdminActionService adminActionService;
    private final ProductViewService productViewService;
    private final PickupSpotService pickupSpotService;
    private final ProductPickupSpotService productPickupSpotService;
    // reviews/rents are owned by ReviewService, so we depend on it (never on ReviewDao) to bulk-hydrate
    // the read-model rating. @Lazy breaks the bean cycle ProductService -> ReviewService -> RentService
    // -> ProductService (RentService injects ProductService); same pattern as EmailServiceImpl's
    // @Lazy UserService. The proxy is only dereferenced at request time, never during construction.
    private final ReviewService reviewService;
    // reports are owned by ReportService, so we depend on it (never on ReportDao) to auto-conclude a
    // product's pending reports when it is deleted. @Lazy breaks the bean cycle ProductService ->
    // ReportService -> ProductService (ReportServiceImpl injects ProductService); same pattern as the
    // @Lazy reviewService above. The proxy is only dereferenced at request time, never at construction.
    private final ReportService reportService;

    @Autowired
    public ProductServiceImpl(final ProductDao productDao, final PriceService priceService,
                              final ProductImageService productImageService,
                              final ImageService imageService,
                              final EmailService emailService,
                              final AdminActionService adminActionService,
                              final ProductViewService productViewService,
                              final PickupSpotService pickupSpotService,
                              final ProductPickupSpotService productPickupSpotService,
                              @Lazy final ReviewService reviewService,
                              @Lazy final ReportService reportService) {
        this.productDao = productDao;
        this.priceService = priceService;
        this.productImageService = productImageService;
        this.imageService = imageService;
        this.emailService = emailService;
        this.productViewService = productViewService;
        this.adminActionService = adminActionService;
        this.pickupSpotService = pickupSpotService;
        this.productPickupSpotService = productPickupSpotService;
        this.reviewService = reviewService;
        this.reportService = reportService;
    }

    @Override
    @Transactional(readOnly = true)
    public Product getProductById(final Long productId) {
        final Product shell = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        final Map<Long, Price> pricesMap = priceService.getEffectivePricesMap(
                Collections.singletonList(productId), LocalDate.now());
        final List<Long> imageIds = productImageService.getImageIdsByProductId(productId);
        final Product product = rebuild(shell, imageIds, pricesMap.get(productId));
        product.setPickupSpots(productPickupSpotService.findOfferedByProductId(productId));
        hydrateRating(product);
        return product;
    }

    @Override
    @Transactional
    public Product getProductByIdForUpdate(final Long productId) {
        // Returns the managed entity holding a pessimistic write lock. Callers (createRent) only
        // read status + provider off it; no price/image hydration is needed here, and the lock is
        // what matters — it serializes concurrent bookings for the same product until commit.
        return productDao.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<Product> findById(final Long productId) {
        return productDao.findById(productId).map(shell -> {
            final Map<Long, Price> pricesMap = priceService.getEffectivePricesMap(
                    Collections.singletonList(productId), LocalDate.now());
            final List<Long> imageIds = productImageService.getImageIdsByProductId(productId);
            final Product product = rebuild(shell, imageIds, pricesMap.get(productId));
            hydrateRating(product);
            return product;
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Product getProductDetail(final Long productId) {
        final Product shell = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        final ProductPriceBundle bundle = priceService.getPriceBundle(productId);
        final List<Long> imageIds = productImageService.getImageIdsByProductId(productId);
        final Product product = rebuild(shell, imageIds, bundle.getEffective(), bundle.getDefaultPrice(), bundle.getEffectiveSpecials());
        product.setPickupSpots(productPickupSpotService.findOfferedByProductId(productId));
        hydrateRating(product);
        return product;
    }

    @Override
    @Transactional(readOnly = true)
    public Product getProductForForm(final Long productId) {
        // Same hydration as getProductDetail (prices, delivery spots, availability override, rating).
        // Images are hydrated as ids via getImageIdsByProductId — the form only needs the ids to render
        // the existing-image order, and the aggregate never carries the BLOB bytes anyway.
        final Product shell = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        final ProductPriceBundle bundle = priceService.getPriceBundle(productId);
        final List<Long> imageIds = productImageService.getImageIdsByProductId(productId);
        final Product product = rebuild(shell, imageIds, bundle.getEffective(),
                bundle.getDefaultPrice(), bundle.getEffectiveSpecials());
        product.setPickupSpots(productPickupSpotService.findOfferedByProductId(productId));
        hydrateRating(product);
        return product;
    }

    @Override
    @Transactional(readOnly = true)
    public Product getProductDetailAndRecordView(final Long productId, final Long viewerUserId) {
        final Product product = getProductDetail(productId);
        // C-01: hide detail of products whose provider was disabled by an admin.
        // Mirrors the catalog filter — public detail must not leak moderated providers.
        final User provider = product.getProvider();
        if (provider != null && !provider.isEnabled()) {
            LOGGER.warn("Public product detail rejected productId={} reason=provider-disabled providerId={}",
                    productId, provider.getId());
            throw new ResourceNotFoundException("Product not found: " + productId);
        }
        // Non-active products are not a public commerce page:
        //   anonymous     → 404 (no historical context to show);
        //   authenticated → return for a read-only "historical" render (no view recorded).
        if (!product.isActive()) {
            if (viewerUserId == null) {
                LOGGER.warn("Public product detail rejected productId={} reason=not-active-anonymous status={}",
                        productId, product.getStatus());
                throw new ResourceNotFoundException("Product not found: " + productId);
            }
            return product;
        }
        productViewService.recordView(productId, product.getProviderId(), viewerUserId);
        return product;
    }

    @Override
    public List<SpecialPriceDto> getActiveSpecialDtos(final Product product) {
        if (product == null) return Collections.emptyList();
        return filterTombstones(product.getEffectiveSpecialPrices(), product.getDefaultPrice());
    }

    private static List<SpecialPriceDto> filterTombstones(final List<Price> specials,
                                                          final Price defaultPrice) {
        if (specials == null || specials.isEmpty()) return Collections.emptyList();
        final BigDecimal defaultAmount = defaultPrice != null ? defaultPrice.getAmount() : null;
        return specials.stream()
                .filter(p -> defaultAmount == null || p.getAmount().compareTo(defaultAmount) != 0)
                .map(p -> new SpecialPriceDto(p.getAmount(), p.getPriceFrom(), p.getPriceTo()))
                .collect(Collectors.toList());
    }

    // Catalog page size — owned here (the service is the authority on the catalog query), set
    // explicitly on the normalized CatalogCriteria in searchCatalog. The model carries no default.
    private static final int CATALOG_PAGE_SIZE = 12;

    private static final int MY_LISTINGS_PAGE_SIZE = 12;

    @Override
    @Transactional(readOnly = true)
    public List<Product> findByIds(final Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return Collections.emptyList();
        return hydrateProducts(productDao.findByIds(new java.util.ArrayList<>(ids)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findByIdsOrdered(final List<Long> ids) {
        // H-54: same hydration as findByIds but preserves the given id order (the DAO orders by the
        // IN-list), so callers like the favourites page render products in a stable order.
        if (ids == null || ids.isEmpty()) return Collections.emptyList();
        return hydrateProducts(productDao.findByIdsOrdered(ids));
    }

    // Hydrates partial Product rows (from a findByIds*/criteria query) with images, effective price and
    // ratings, preserving the order of the given partials.
    private List<Product> hydrateProducts(final List<Product> partials) {
        if (partials == null || partials.isEmpty()) return Collections.emptyList();
        final List<Long> resolvedIds = partials.stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Long>> imagesMap = productImageService.findByProductIds(resolvedIds);
        final Map<Long, Price> pricesMap = priceService.getEffectivePricesMap(resolvedIds, LocalDate.now());
        final List<Product> products = partials.stream()
                .map(p -> rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()),
                        pricesMap.get(p.getId())))
                .collect(Collectors.toList());
        hydrateRatings(products);
        return products;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> findProductIdsPublishedBefore(final Collection<Long> productIds, final LocalDateTime cutoff) {
        if (productIds == null || productIds.isEmpty() || cutoff == null) return Collections.emptySet();
        return productDao.findProductIdsCreatedBefore(productIds, cutoff);
    }

    private static final int ADMIN_PRODUCTS_PAGE_SIZE = 12;

    @Override
    @Transactional(readOnly = true)
    public Page<Product> findByCriteria(final AdminProductCriteria criteria) {
        final int pageNumber = Math.max(criteria.getPageNumber(), 1);
        final AdminProductCriteria normalized = AdminProductCriteria.builder()
                .status(criteria.getStatus())
                .category(criteria.getCategory())
                .titleQuery(criteria.getTitleQuery())
                .providerQuery(criteria.getProviderQuery())
                .pageNumber(pageNumber)
                .pageSize(ADMIN_PRODUCTS_PAGE_SIZE)
                .build();
        final Page<Product> partialPage = productDao.findByCriteria(normalized);
        if (partialPage.getContent().isEmpty()) {
            return partialPage;
        }
        final List<Long> ids = partialPage.getContent().stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Long>> imagesMap = productImageService.findByProductIds(ids);
        final List<Product> products = partialPage.getContent().stream()
                .map(p -> rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), null))
                .collect(Collectors.toList());
        return new Page<>(products, partialPage.getPageNumber(), partialPage.getPageSize(), partialPage.getTotalCount());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> getProductsByProvider(final Long userId, final int pageNumber) {
        return getProductsByProvider(userId, Collections.emptyList(), Collections.emptyList(),
                null, pageNumber);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> getProductsByProvider(final Long userId, final List<ProductStatus> statuses,
                                               final List<Category> categories, final String query,
                                               final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        final String normalizedQuery = normalizeQuery(query);
        final List<ProductStatus> normalizedStatuses = statuses != null ? statuses : Collections.emptyList();
        final List<Category> normalizedCategories = categories != null ? categories : Collections.emptyList();
        final Page<Product> partialPage = productDao.findByProvider(userId, normalizedStatuses,
                normalizedCategories, normalizedQuery, page, MY_LISTINGS_PAGE_SIZE);
        if (partialPage.getContent().isEmpty()) {
            return partialPage;
        }
        final List<Long> ids = partialPage.getContent().stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Long>> imagesMap = productImageService.findByProductIds(ids);
        final Map<Long, Price> pricesMap = priceService.getEffectivePricesMap(ids, LocalDate.now());
        final List<Product> products = partialPage.getContent().stream()
                .map(p -> rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()),
                        pricesMap.get(p.getId())))
                .collect(Collectors.toList());
        hydrateRatings(products);
        return new Page<>(products, partialPage.getPageNumber(), partialPage.getPageSize(), partialPage.getTotalCount());
    }

    // Statuses a provider can filter by from the my-listings panel.
    // DELETED is intentionally excluded — it is hidden from the panel entirely (DAO enforces this too).
    private static final List<ProductStatus> PROVIDER_FILTERABLE_STATUSES =
            List.of(ProductStatus.ACTIVE, ProductStatus.PAUSED, ProductStatus.PAUSED_NO_PICKUP_SPOT);

    @Override
    public List<ProductStatus> getProviderFilterableStatuses() {
        return PROVIDER_FILTERABLE_STATUSES;
    }

    @Override
    public List<ProductStatus> parseProviderStatusFilters(final List<String> slugs) {
        if (slugs == null || slugs.isEmpty()) {
            return Collections.emptyList();
        }
        // LinkedHashSet de-duplicates while preserving first-seen insertion order, so a slug repeated
        // (in any case) resolves to its status exactly once.
        final Set<ProductStatus> result = new LinkedHashSet<>();
        for (final String slug : slugs) {
            if (slug == null || slug.isBlank()) {
                continue;
            }
            for (final ProductStatus s : PROVIDER_FILTERABLE_STATUSES) {
                if (s.getSlug().equalsIgnoreCase(slug)) {
                    result.add(s);
                    break;
                }
            }
        }
        return new ArrayList<>(result);
    }

    @Override
    @Transactional
    public Product createProduct(final Long userId, final String title, final String description,
                                 final Long locationId, final Condition condition, final Size size,
                                 final String brand, final Gender gender, final Category category,
                                 final PaymentPreference paymentPreference,
                                 final List<byte[]> imageBytes, final BigDecimal price, final Currency currency,
                                 final List<SpecialPriceDto> specialPrices,
                                 final List<Long> selectedSpotIds, final List<NewPickupSpotDto> newSpots) {
        if (imageBytes == null || imageBytes.isEmpty()) {
            LOGGER.warn("Product creation rejected providerId={}: no images", userId);
            throw new MissingRequiredFieldException("images");
        }

        final Product shell = createProductShell(userId, title, description, locationId, condition, size,
                brand, gender, category, paymentPreference, price, currency, specialPrices, selectedSpotIds, newSpots);
        productImageService.addImages(shell.getId(), imageBytes);
        LOGGER.info("Product created id={} providerId={} category={} locationId={} images={}",
                shell.getId(), userId, category, locationId, imageBytes.size());
        // Return the managed shell (it already carries the generated id and the scalar fields it was
        // created with) instead of re-loading the full aggregate via getProductById. Every caller of
        // createProduct/replicateProduct only reads the id for the post-create redirect, so re-fetching
        // the images (BLOBs), effective prices, delivery spots and the rating aggregation here is pure
        // wasted work — the same redundant-reload class already removed from updateStatus.
        return shell;
    }

    /**
     * Creates a product's non-image parts (shell, offered pickup spots, prices), shared by
     * {@link #createProduct} and {@link #replicateProduct} which differ only in how they attach images.
     */
    private Product createProductShell(final Long userId, final String title, final String description,
                                       final Long locationId, final Condition condition, final Size size,
                                       final String brand, final Gender gender, final Category category,
                                       final PaymentPreference paymentPreference,
                                       final BigDecimal price, final Currency currency,
                                       final List<SpecialPriceDto> specialPrices,
                                       final List<Long> selectedSpotIds, final List<NewPickupSpotDto> newSpots) {
        final Product shell = productDao.createProduct(userId, title, description, locationId, condition,
                size, brand, gender, category, paymentPreference, ProductStatus.ACTIVE);
        assignPickupSpots(shell.getId(), userId, selectedSpotIds, newSpots);
        priceService.createPrice(shell.getId(), price, currency, LocalDate.now(), null);
        if (specialPrices != null) {
            for (final SpecialPriceDto sp : specialPrices) {
                // A special equal to the default is a no-op override (and would read as a tombstone —
                // see updateProduct). The service owns this rule; the form's price-conflict modal is
                // only a UX confirmation of the same thing.
                if (sp.getAmount().compareTo(price) == 0) {
                    continue;
                }
                priceService.createPrice(shell.getId(), sp.getAmount(), currency, sp.getPriceFrom(), sp.getPriceTo());
            }
        }
        return shell;
    }

    @Override
    @Transactional
    public Product updateProduct(final Long productId, final String title,
                                 final String description, final Long locationId, final Condition condition,
                                 final Size size, final String brand, final Gender gender, final Category category,
                                 final PaymentPreference paymentPreference,
                                 final List<Long> existingImageOrder, final List<byte[]> newImageBytes,
                                 final BigDecimal price, final List<SpecialPriceDto> specialPrices,
                                 final List<Long> selectedSpotIds, final List<NewPickupSpotDto> newSpots) {
        final Product product = getProductDetail(productId);
        final Long providerId = product.getProviderId();
        // The edit form never changes the status; the product keeps the status it already has. Reuse the
        // status off the loaded entity instead of having the controller re-read it from the DB and pass
        // it back down (a dead parameter that forced a redundant read).
        final ProductStatus status = product.getStatus();
        if (status == ProductStatus.UNDER_REVIEW) {
            LOGGER.warn("Provider product update rejected productId={} providerId={} reason=under-review",
                    productId, providerId);
            throw new ConflictException("Product is under administrative review");
        }

        productDao.updateProduct(productId, title, description, locationId, condition, size,
                brand, gender, category, paymentPreference, status);

        final Price currentDefault = product.getDefaultPrice();
        final BigDecimal oldDefaultAmount = currentDefault != null ? currentDefault.getAmount() : null;
        final Currency currency = currentDefault != null ? currentDefault.getCurrency() : null;

        final List<Price> allCurrentSpecials = product.getEffectiveSpecialPrices() != null
                ? product.getEffectiveSpecialPrices() : Collections.emptyList();
        // Tombstones are specials that were inserted to neutralise a deleted special (amount == old default).
        // Active specials are real user-defined price overrides.
        final List<Price> tombstones = allCurrentSpecials.stream()
                .filter(p -> oldDefaultAmount != null && p.getAmount().compareTo(oldDefaultAmount) == 0)
                .collect(Collectors.toList());
        final List<Price> activeSpecials = allCurrentSpecials.stream()
                .filter(p -> oldDefaultAmount == null || p.getAmount().compareTo(oldDefaultAmount) != 0)
                .collect(Collectors.toList());

        final boolean priceChanged = oldDefaultAmount == null || oldDefaultAmount.compareTo(price) != 0;
        if (priceChanged) {
            priceService.createPrice(productId, price, currency, LocalDate.now(), null);
            for (final Price tombstone : tombstones) {
                priceService.createPrice(productId, price, currency, tombstone.getPriceFrom(), tombstone.getPriceTo());
            }
        }

        // Drop submitted specials whose amount equals the (new) default: they are no-op overrides,
        // indistinguishable from tombstones. The service is the single source of truth for this rule
        // (the form's price-conflict modal only mirrors it as UX). A previously-active special the
        // user re-typed as the default thus counts as "removed" below and gets its tombstone.
        final List<SpecialPriceDto> submitted = (specialPrices != null ? specialPrices : Collections.<SpecialPriceDto>emptyList())
                .stream()
                .filter(sp -> sp.getAmount().compareTo(price) != 0)
                .collect(Collectors.toList());

        for (final SpecialPriceDto sp : submitted) {
            final Price existing = activeSpecials.stream()
                    .filter(p -> p.getPriceFrom().equals(sp.getPriceFrom()) && p.getPriceTo().equals(sp.getPriceTo()))
                    .findFirst().orElse(null);
            if (existing == null || existing.getAmount().compareTo(sp.getAmount()) != 0) {
                priceService.createPrice(productId, sp.getAmount(), currency, sp.getPriceFrom(), sp.getPriceTo());
            }
        }

        for (final Price old : activeSpecials) {
            final boolean stillPresent = submitted.stream()
                    .anyMatch(sp -> sp.getPriceFrom().equals(old.getPriceFrom()) && sp.getPriceTo().equals(old.getPriceTo()));
            if (!stillPresent) {
                priceService.createPrice(productId, price, currency, old.getPriceFrom(), old.getPriceTo());
            }
        }

        productImageService.syncImages(productId, existingImageOrder, newImageBytes);

        // Reconcile the offered pickup spots (selected existing + new inline) through the dedicated services.
        assignPickupSpots(productId, providerId, selectedSpotIds, newSpots);

        LOGGER.info("Product updated id={} providerId={} status={} priceChanged={} imagesAdded={}",
                productId, providerId, status, priceChanged,
                newImageBytes != null ? newImageBytes.size() : 0);
        return getProductById(productId);
    }

    /**
     * Reconciles which pickup spots a product offers: any inline-created spots are added to the owner's
     * catalog first (yielding ids), then the full desired set (selected existing + the new ones) is synced
     * through {@link ProductPickupSpotService}. Spot ownership/validity is enforced inside that service.
     */
    private void assignPickupSpots(final Long productId, final Long ownerUserId,
                                   final List<Long> selectedSpotIds, final List<NewPickupSpotDto> newSpots) {
        final List<Long> desired = new ArrayList<>(selectedSpotIds != null ? selectedSpotIds : Collections.emptyList());
        if (newSpots != null) {
            for (final NewPickupSpotDto ns : newSpots) {
                final PickupSpot created = pickupSpotService.addSpot(ownerUserId, ns.getDescription(),
                        ns.getAvailabilityFrom(), ns.getAvailabilityTo());
                desired.add(created.getId());
            }
        }
        productPickupSpotService.syncOfferedSpots(productId, ownerUserId, desired);
    }

    @Override
    @Transactional
    public int activatePendingForLocation(final Long locationId) {
        final int updated = productDao.updateStatusForLocation(
                locationId, ProductStatus.PENDING_LOCATION, ProductStatus.ACTIVE);
        LOGGER.info("Products activated after location approval locationId={} count={}",
                locationId, updated);
        return updated;
    }

    @Override
    @Transactional
    public Product updateStatus(final Long productId, final ProductStatus status) {
        // Load the lightweight shell only to read provider + current status for the guard/log. We do NOT
        // call getProductById (which also fetches images, effective prices and delivery spots): the DAO
        // mutates this same managed shell and returns it, so the method exposes a testable, non-void
        // result without a second hydrated load.
        final Product product = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        final Long providerId = product.getProviderId();
        // Defense in depth for the @ProviderSettableStatus form validator: never let a forged POST move
        // the publication into a system/admin-managed state (PENDING_LOCATION, UNDER_REVIEW,
        // PAUSED_NO_PICKUP_SPOT). The provider may only target ACTIVE/PAUSED/DELETED.
        if (!status.isProviderSettable()) {
            LOGGER.warn("Provider status update rejected productId={} providerId={} reason=non-settable-target status={}",
                    productId, providerId, status);
            throw new ConflictException("Provider cannot set product to status " + status);
        }
        if (product.getStatus() == ProductStatus.UNDER_REVIEW) {
            LOGGER.warn("Provider status update rejected productId={} providerId={} reason=under-review",
                    productId, providerId);
            throw new ConflictException("Product is under administrative review");
        }
        // A publication cannot be (re)activated while it offers no active pickup spot — it would be
        // unrentable. Defense in depth: spot-less products are normally PAUSED_NO_PICKUP_SPOT and
        // auto-reactivate when the provider sets up a spot; this blocks a manual resume that races ahead.
        if (status == ProductStatus.ACTIVE
                && productPickupSpotService.findOfferedByProductId(productId).isEmpty()) {
            LOGGER.warn("Resume rejected productId={} providerId={} reason=no-pickup-spot", productId, providerId);
            throw new MissingPickupSpotException(
                    "Product " + productId + " has no pickup spot and cannot be reactivated");
        }
        final Product updated = productDao.updateStatus(productId, status);
        LOGGER.info("Product status updated id={} providerId={} status={}", productId, providerId, status);
        if (status == ProductStatus.DELETED) {
            // The provider deleted their own product: any pending report on it is now moot. Conclude
            // them with PROVIDER_DELETED_PRODUCT so no further moderation action is possible.
            reportService.concludeReportsOnProductDeletion(providerId, productId,
                    ReportResolution.PROVIDER_DELETED_PRODUCT);
        }
        return updated;
    }

    @Override
    @Transactional
    public Product adminForceDelete(final Long actorUserId, final Long productId) {
        // Ownership intentionally NOT checked: this method is reachable only from
        // /admin/** endpoints, gated by hasRole("ADMIN") in WebAuthConfig.
        final Product product = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        final User provider = product.getProvider();

        productDao.updateStatus(productId, ProductStatus.DELETED);
        LOGGER.info("Admin action actor={} action=FORCE_DELETE productId={} providerId={}",
                actorUserId, productId, provider.getId());
        adminActionService.log(actorUserId, AdminActionType.PRODUCT_DELETED,
                AdminActionTargetType.PRODUCT, productId, null);
        emailService.sendProductRemovedByAdmin(provider.getId(), product.getTitle(),
                LocaleUtils.fromLanguageTag(provider.getPreferredLanguage()));
        return product;
    }

    @Override
    @Transactional
    public Product adminDeleteProduct(final Long actorUserId, final Long productId) {
        // Admin products-panel delete: delete (audit + provider email) then auto-conclude the
        // product's pending reports with PRODUCT_DELETED. Kept separate from adminForceDelete so the
        // report-resolution cascade (resolveReport / bulkResolveProductReports) does NOT double-conclude.
        final Product product = adminForceDelete(actorUserId, productId);
        reportService.concludeReportsOnProductDeletion(actorUserId, productId,
                ReportResolution.PRODUCT_DELETED);
        return product;
    }

    @Override
    @Transactional
    public Product adminForcePause(final Long actorUserId, final Long productId) {
        // Ownership intentionally NOT checked: same justification as adminForceDelete.
        final Product product = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        // Idempotent: a double-POST must not re-log the action nor re-email the provider.
        if (product.getStatus() == ProductStatus.PAUSED) {
            return product;
        }
        // DELETED is terminal; pausing an UNDER_REVIEW product with a plain updateStatus would silently
        // clobber its status_before_review snapshot (adminEndReview owns the exit from review).
        if (product.getStatus() == ProductStatus.DELETED || product.getStatus() == ProductStatus.UNDER_REVIEW) {
            throw new ConflictException(
                    "Product " + productId + " cannot be paused from status " + product.getStatus());
        }
        final User provider = product.getProvider();

        productDao.updateStatus(productId, ProductStatus.PAUSED);
        LOGGER.info("Admin action actor={} action=FORCE_PAUSE productId={} providerId={}",
                actorUserId, productId, provider.getId());
        adminActionService.log(actorUserId, AdminActionType.PRODUCT_PAUSED,
                AdminActionTargetType.PRODUCT, productId, null);
        emailService.sendProductPausedByAdmin(provider.getId(), product.getTitle(),
                LocaleUtils.fromLanguageTag(provider.getPreferredLanguage()));
        return product;
    }

    @Override
    @Transactional
    public Product adminForceResume(final Long actorUserId, final Long productId) {
        // Ownership intentionally NOT checked: same justification as adminForceDelete.
        final Product product = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        // Idempotent: a double-POST must not re-log the action nor re-email the provider.
        if (product.getStatus() == ProductStatus.ACTIVE) {
            return product;
        }
        // DELETED is terminal; an UNDER_REVIEW product must exit review via adminEndReview (which
        // restores the snapshotted status), not by forcing it ACTIVE here.
        if (product.getStatus() == ProductStatus.DELETED || product.getStatus() == ProductStatus.UNDER_REVIEW) {
            throw new ConflictException(
                    "Product " + productId + " cannot be resumed from status " + product.getStatus());
        }
        final User provider = product.getProvider();

        productDao.updateStatus(productId, ProductStatus.ACTIVE);
        LOGGER.info("Admin action actor={} action=FORCE_RESUME productId={} providerId={}",
                actorUserId, productId, provider.getId());
        adminActionService.log(actorUserId, AdminActionType.PRODUCT_RESUMED,
                AdminActionTargetType.PRODUCT, productId, null);
        emailService.sendProductResumedByAdmin(provider.getId(), product.getTitle(),
                LocaleUtils.fromLanguageTag(provider.getPreferredLanguage()));
        return product;
    }

    @Override
    @Transactional
    public Product adminStartReview(final Long actorUserId, final Long sourceReportId) {
        // Ownership intentionally NOT checked: gated by /admin/** + hasRole("ADMIN").
        // The product is derived from the report itself so the caller cannot point the review at an
        // unrelated product (the controller used to forward a client-supplied productId — IDOR risk).
        final Report report = reportService.findById(sourceReportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + sourceReportId));
        final Product reported = report.getProduct();
        if (reported == null) {
            throw new ResourceNotFoundException("Report " + sourceReportId + " has no associated product");
        }
        final Long productId = reported.getId();
        final Product product = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (product.getStatus() == ProductStatus.UNDER_REVIEW) {
            throw new ConflictException("Product " + productId + " is already under review");
        }
        if (product.getStatus() == ProductStatus.DELETED) {
            throw new ConflictException("Product " + productId + " is deleted");
        }
        final ProductStatus current = product.getStatus();
        final int updated = productDao.updateStatusAndSnapshot(
                productId, ProductStatus.UNDER_REVIEW, current, current);
        if (updated != 1) {
            // Race: another admin transitioned the product in parallel.
            throw new ConflictException("Product " + productId + " status changed concurrently");
        }
        final User provider = product.getProvider();
        LOGGER.info("Admin action actor={} action=REVIEW_STARTED productId={} prevStatus={} sourceReportId={}",
                actorUserId, productId, current, sourceReportId);
        adminActionService.log(actorUserId, AdminActionType.PRODUCT_REVIEW_STARTED,
                AdminActionTargetType.PRODUCT, productId, null);
        emailService.sendProductUnderReviewToProvider(provider.getId(), product.getTitle(),
                LocaleUtils.fromLanguageTag(provider.getPreferredLanguage()));
        return productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    @Override
    @Transactional
    public Product adminEndReview(final Long actorUserId, final Long productId) {
        final Product product = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (product.getStatus() != ProductStatus.UNDER_REVIEW) {
            throw new ConflictException("Product " + productId + " is not under review");
        }
        ProductStatus restore = product.getStatusBeforeReview();
        if (restore == null) {
            LOGGER.warn("Product {} ending review with null snapshot; defaulting restore=ACTIVE", productId);
            restore = ProductStatus.ACTIVE;
        }
        final int updated = productDao.updateStatusAndSnapshot(
                productId, restore, null, ProductStatus.UNDER_REVIEW);
        if (updated != 1) {
            throw new ConflictException("Product " + productId + " status changed concurrently");
        }
        final User provider = product.getProvider();
        LOGGER.info("Admin action actor={} action=REVIEW_ENDED productId={} restoredStatus={}",
                actorUserId, productId, restore);
        adminActionService.log(actorUserId, AdminActionType.PRODUCT_REVIEW_ENDED,
                AdminActionTargetType.PRODUCT, productId, null);
        emailService.sendProductReviewEndedToProvider(provider.getId(), product.getTitle(),
                LocaleUtils.fromLanguageTag(provider.getPreferredLanguage()));
        return productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    @Override
    @Transactional
    public void clearReviewSnapshot(final Long productId) {
        productDao.clearStatusBeforeReview(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public RentPriceResult computeRentPrice(final Long productId,
                                            final LocalDate from, final LocalDate to) {
        final List<Price> prices = priceService.findOverlappingPrices(productId, from, to);
        return computeRentPriceFromPrices(productId, from, to, prices);
    }

    private static RentPriceResult computeRentPriceFromPrices(final Long productId,
                                                              final LocalDate from, final LocalDate to,
                                                              final List<Price> prices) {
        final TreeSet<LocalDate> bpSet = new TreeSet<>();
        bpSet.add(from);
        bpSet.add(to.plusDays(1));
        for (final Price p : prices) {
            if (p.getPriceFrom().isAfter(from) && !p.getPriceFrom().isAfter(to)) {
                bpSet.add(p.getPriceFrom());
            }
            if (p.getPriceTo() != null) {
                final LocalDate next = p.getPriceTo().plusDays(1);
                if (next.isAfter(from) && !next.isAfter(to.plusDays(1))) {
                    bpSet.add(next);
                }
            }
        }

        final List<LocalDate> breakpoints = new ArrayList<>(bpSet);
        BigDecimal total = BigDecimal.ZERO;
        Currency currency = null;
        final List<PriceSegment> segments = new ArrayList<>();

        for (int i = 0; i < breakpoints.size() - 1; i++) {
            final LocalDate segFrom = breakpoints.get(i);
            final LocalDate segTo   = breakpoints.get(i + 1).minusDays(1);
            final Price eff = prices.stream()
                    .filter(p -> !segFrom.isBefore(p.getPriceFrom())
                              && (p.getPriceTo() == null || !segFrom.isAfter(p.getPriceTo())))
                    .max(Price.EFFECTIVE_ORDER)
                    .orElse(null);
            if (eff == null) continue;
            final long days = ChronoUnit.DAYS.between(segFrom, segTo) + 1;
            final BigDecimal subtotal = eff.getAmount().multiply(BigDecimal.valueOf(days));
            total = total.add(subtotal);
            segments.add(new PriceSegment(segFrom, segTo, eff.getAmount(), days, subtotal));
            if (currency == null) {
                currency = eff.getCurrency();
            }
        }

        if (currency == null) {
            throw new NoPriceForRentRangeException(productId, from, to);
        }
        return new RentPriceResult(total, currency, segments);
    }

    @Override
    public Optional<SizeForCategoryViolation> validateSizeForCategory(final Size size, final Category category) {
        final CategoryGroup group = category.getCategoryGroup();

        if (group == CategoryGroup.ACCESSORIES || group == CategoryGroup.EQUIPMENT) {
            if (size != null) {
                LOGGER.warn("Size validation failed: size={} not allowed for category={}", size, category);
                return Optional.of(SizeForCategoryViolation.SIZE_NOT_ALLOWED);
            }
            return Optional.empty();
        }

        if (group == CategoryGroup.CLOTHING || group == CategoryGroup.FOOTWEAR) {
            if (size == null) {
                LOGGER.warn("Size validation failed: size required for category={}", category);
                return Optional.of(SizeForCategoryViolation.SIZE_REQUIRED);
            }
            if (!size.isValidForCategory(category)) {
                LOGGER.warn("Size validation failed: size={} invalid for category={}", size, category);
                return Optional.of(SizeForCategoryViolation.SIZE_INVALID_FOR_CATEGORY);
            }
        }
        return Optional.empty();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsById(final Long productId) {
        return productDao.existsById(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean userHasAnyProduct(final Long providerId) {
        return productDao.existsByProviderNotDeleted(providerId);
    }

    @Override
    @Transactional
    public PickupSpot createFirstPickupSpotWithBackfill(final Long userId, final String description,
                                                        final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        final PickupSpot spot = pickupSpotService.addSpot(userId, description, availabilityFrom, availabilityTo);
        // The wall only reaches here for a user with no catalog spot, so none of their publications can
        // offer any spot yet — offer the new one on every non-DELETED publication to satisfy "≥1 spot".
        final List<Product> products = productDao.findByProvider(userId);
        for (final Product product : products) {
            productPickupSpotService.syncOfferedSpots(product.getId(), userId, List.of(spot.getId()));
        }
        // Now that every publication has a spot, auto-reactivate the ones we had system-paused for lacking
        // one (PAUSED_NO_PICKUP_SPOT → ACTIVE). Manually PAUSED publications are intentionally left paused.
        final int reactivated = productDao.reactivatePickupPausedByProvider(userId);
        LOGGER.info("First pickup spot created with backfill userId={} spotId={} publicationsBackfilled={} reactivated={}",
                userId, spot.getId(), products.size(), reactivated);
        return spot;
    }

    @Override
    public CatalogOrderBy effectiveCatalogOrderBy(final CatalogOrderBy requested, final boolean hasDateRange) {
        if (hasDateRange && requested == CatalogOrderBy.PRICE) {
            return CatalogOrderBy.TOTAL_PRICE;
        }
        if (!hasDateRange && requested == CatalogOrderBy.TOTAL_PRICE) {
            return CatalogOrderBy.PRICE;
        }
        return requested;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CatalogItem> searchCatalog(final CatalogCriteria raw) {
        final int pageNumber = normalizePageNumber(raw.getPageNumber());
        final String query = normalizeQuery(raw.getQuery());

        final LocalDate dateFrom = raw.getDateFrom();
        final LocalDate dateTo   = raw.getDateTo();
        final boolean dateFilterActive = dateFrom != null && dateTo != null;
        // Defense in depth: normalize the price sort to the date-range state (PRICE<->TOTAL_PRICE swap),
        // so a direct caller cannot ask for TOTAL_PRICE without a range or PRICE with one. The controller
        // already shows the matching dropdown option; here we make the DAO query coherent regardless.
        final CatalogOrderBy effectiveOrderBy = effectiveCatalogOrderBy(raw.getOrderBy(), dateFilterActive);

        final CatalogCriteria normalized = CatalogCriteria.builder()
                .locationIds(raw.getLocationIds())
                .categoryFilters(raw.getCategoryFilters())
                .genders(raw.getGenders())
                .conditions(raw.getConditions())
                .currencies(raw.getCurrencies())
                .priceRanges(raw.getPriceRanges())
                .query(query)
                .pageNumber(pageNumber)
                .pageSize(CATALOG_PAGE_SIZE)
                .orderBy(effectiveOrderBy)
                .direction(raw.getDirection())
                .minRating(raw.getMinRating())
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .build();

        // TOTAL_PRICE sort: a single DAO query orders by the range total AND returns that total per page
        // product, so the card is hydrated from the same result — the total is computed only once (it does
        // NOT go through findByCriteria, whose ORDER BY has no range-total expression).
        if (dateFilterActive && effectiveOrderBy == CatalogOrderBy.TOTAL_PRICE) {
            return searchCatalogByTotalPrice(normalized);
        }

        final Page<Product> partialPage = productDao.findByCriteria(normalized);
        if (partialPage.getContent().isEmpty()) {
            return new Page<>(Collections.emptyList(), partialPage.getPageNumber(),
                    partialPage.getPageSize(), partialPage.getTotalCount());
        }

        final List<Long> ids = partialPage.getContent().stream()
                .map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Long>> imagesMap = productImageService.findByProductIds(ids);

        if (!dateFilterActive) {
            final Map<Long, Price> pricesMap = priceService.getEffectivePricesMap(ids, LocalDate.now());
            final List<CatalogItem> items = partialPage.getContent().stream()
                    .map(p -> new CatalogItem(
                            rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()),
                                    pricesMap.get(p.getId())),
                            null))
                    .collect(Collectors.toList());
            hydrateRatings(items.stream().map(CatalogItem::getProduct).collect(Collectors.toList()));
            return new Page<>(items, partialPage.getPageNumber(), partialPage.getPageSize(),
                    partialPage.getTotalCount());
        }

        // Date range active but the sort is NOT by total (title/condition/rating): the page order comes
        // from findByCriteria; computeRentTotals supplies the per-card total for the page's ids only — one
        // total computation, for display.
        final Map<Long, RentTotalSummary> totals = productDao.computeRentTotals(ids, dateFrom, dateTo);

        // Domain invariant: every product always has a default price (price_from in the past,
        // price_to = NULL) that covers any future-or-present range, and the catalog date filter is
        // @FutureOrPresentDate. computeRentTotals therefore always returns a summary per product here,
        // so we keep totalCount exactly as the DAO reported it. Decrementing it per-page would make
        // totalCount/totalPages drift between pages of the same search (ghost/empty pages). A missing
        // summary would signal a data bug and is allowed to surface (NPE on the impossible state).
        final List<CatalogItem> items = new ArrayList<>();
        for (final Product p : partialPage.getContent()) {
            final RentTotalSummary summary = totals.get(p.getId());
            final RentPriceResult rentTotal = new RentPriceResult(summary.getTotal(), summary.getCurrency());
            items.add(new CatalogItem(
                    rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), null),
                    rentTotal));
        }
        hydrateRatings(items.stream().map(CatalogItem::getProduct).collect(Collectors.toList()));
        return new Page<>(items, partialPage.getPageNumber(), partialPage.getPageSize(),
                partialPage.getTotalCount());
    }

    // TOTAL_PRICE sort path: the DAO orders by the range total and returns it per page product; we hydrate
    // the products in that order (JOIN FETCH, no N+1) and reuse the same totals for each card — no second
    // total computation. Membership/totalCount match findByCriteria (the DAO uses the same WHERE/count).
    private Page<CatalogItem> searchCatalogByTotalPrice(final CatalogCriteria normalized) {
        final Page<RentTotalSummary> totalsPage = productDao.findPagedRentTotalsByCriteria(normalized);
        if (totalsPage.getContent().isEmpty()) {
            return new Page<>(Collections.emptyList(), totalsPage.getPageNumber(),
                    totalsPage.getPageSize(), totalsPage.getTotalCount());
        }

        final List<Long> ids = totalsPage.getContent().stream()
                .map(RentTotalSummary::getProductId).collect(Collectors.toList());
        final Map<Long, RentTotalSummary> totalsById = totalsPage.getContent().stream()
                .collect(Collectors.toMap(RentTotalSummary::getProductId, s -> s));
        final Map<Long, List<Long>> imagesMap = productImageService.findByProductIds(ids);

        // findByIdsOrdered returns the products in the exact `ids` (= total-sorted) order.
        final List<CatalogItem> items = new ArrayList<>();
        for (final Product p : productDao.findByIdsOrdered(ids)) {
            final RentTotalSummary summary = totalsById.get(p.getId());
            final RentPriceResult rentTotal = new RentPriceResult(summary.getTotal(), summary.getCurrency());
            items.add(new CatalogItem(
                    rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), null),
                    rentTotal));
        }
        hydrateRatings(items.stream().map(CatalogItem::getProduct).collect(Collectors.toList()));
        return new Page<>(items, totalsPage.getPageNumber(), totalsPage.getPageSize(),
                totalsPage.getTotalCount());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Price> getCurrentEffectivePrices(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // "Effective today" is the domain decision: LocalDate.now() is the reference date, resolved
        // here in the service so the controller never makes the price-vigente call itself.
        return priceService.getEffectivePricesMap(productIds, LocalDate.now());
    }

    @Override
    public Map<Category, Set<Size>> buildCategorySizeFilters(
            final List<Category> selectedCategories,
            final Map<String, List<String>> sizeSlugsByCategorySlug) {
        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        if (selectedCategories == null) {
            return filters;
        }
        for (final Category category : selectedCategories) {
            filters.put(category, new LinkedHashSet<>());
        }
        if (sizeSlugsByCategorySlug == null) {
            return filters;
        }
        for (final Map.Entry<String, List<String>> entry : sizeSlugsByCategorySlug.entrySet()) {
            final Optional<Category> catOpt = Category.tryFromSlug(entry.getKey());
            if (!catOpt.isPresent()) continue;
            final Category category = catOpt.get();
            if (!filters.containsKey(category) || !category.usesSize()) continue;
            final Set<Size> sizes = filters.get(category);
            final List<String> values = entry.getValue();
            if (values == null) continue;
            for (final String sizeSlug : values) {
                if (sizeSlug == null || sizeSlug.isEmpty()) continue;
                final Optional<Size> sizeOpt = Size.tryFromSlug(sizeSlug);
                if (!sizeOpt.isPresent()) continue;
                final Size size = sizeOpt.get();
                if (!size.isValidForCategory(category)) continue;
                sizes.add(size);
            }
        }
        return filters;
    }

    @Override
    public Map<Category, List<Size>> getApplicableSizesByCategory() {
        return APPLICABLE_SIZES_BY_CATEGORY;
    }

    private static final Map<Category, List<Size>> APPLICABLE_SIZES_BY_CATEGORY =
            buildApplicableSizesByCategory();

    private static Map<Category, List<Size>> buildApplicableSizesByCategory() {
        final Map<Category, List<Size>> result = new EnumMap<>(Category.class);
        for (final Category category : Category.values()) {
            if (!category.usesSize()) continue;
            final List<Size> sizes = new ArrayList<>();
            for (final Size size : Size.values()) {
                if (size.isValidForCategory(category)) {
                    sizes.add(size);
                }
            }
            result.put(category, Collections.unmodifiableList(sizes));
        }
        return Collections.unmodifiableMap(result);
    }

    /**
     * Hydrates the bulk-computed review summary (average + count) onto a batch of read-model products in
     * ONE aggregation, replacing the per-row {@code @Formula} subqueries that used to fire for every
     * entity Hibernate loaded. A product with no reviews stays at (0.0, 0) (the map already defaults it).
     * Mutates the @Transient rating fields only; never touches the DB.
     */
    private void hydrateRatings(final List<Product> products) {
        if (products.isEmpty()) {
            return;
        }
        final List<Long> ids = products.stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, RatingSummary> summaries = reviewService.getRatingSummaries(ids);
        for (final Product product : products) {
            final RatingSummary summary = summaries.get(product.getId());
            if (summary != null) {
                product.setRatingSummary(summary.getAverage(), summary.getCount());
            }
        }
    }

    /** Single-product convenience over {@link #hydrateRatings(List)}. */
    private void hydrateRating(final Product product) {
        hydrateRatings(Collections.singletonList(product));
    }

    private static Product rebuild(final Product shell, final List<Long> imageIds, final Price effectivePrice) {
        return rebuild(shell, imageIds, effectivePrice, null, Collections.emptyList());
    }

    private static Product rebuild(final Product shell, final List<Long> imageIds,
                                   final Price effectivePrice, final Price defaultPrice,
                                   final List<Price> effectiveSpecialPrices) {
        final Product rebuilt = new Product(shell.getId(), shell.getProvider(), shell.getTitle(),
                shell.getDescription(), shell.getLocation(), shell.getCondition(),
                shell.getSize(), shell.getBrand(), shell.getGender(), shell.getCategory(),
                shell.getPaymentPreference(), shell.getStatus(), imageIds, effectivePrice, defaultPrice,
                effectiveSpecialPrices);
        // The review summary (rating / ratingCount) is no longer carried from the shell: it is hydrated
        // separately in a single bulk aggregation per page by hydrateRatings(...), so it stays at (0.0, 0)
        // here until the caller hydrates it. Pickup spots are @Transient and hydrated separately by the
        // caller via productPickupSpotService.findOfferedByProductId.
        // Carry the DB-set publication timestamp; the constructor does not take it, so without this
        // the read-model would lose createdAt (used nowhere in the read path today, but kept faithful
        // so future consumers see the real value rather than null).
        rebuilt.setCreatedAt(shell.getCreatedAt());
        return rebuilt;
    }

    private int normalizePageNumber(final int pageNumber) {
        return pageNumber >= 1 ? pageNumber : 1;
    }

    private String normalizeQuery(final String query) {
        if (query == null || query.isBlank()) return null;
        return query.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean providerOffersBankTransfer(final Long providerId) {
        return productDao.providerOffersBankTransfer(providerId);
    }

    @Override
    @Transactional
    public Product replicateProduct(final Long sourceProductId,
                                    final String title, final String description,
                                    final Long locationId, final Condition condition, final Size size,
                                    final String brand, final Gender gender, final Category category,
                                    final PaymentPreference paymentPreference,
                                    final List<Long> sourceImageIds, final List<byte[]> newImageBytes,
                                    final BigDecimal price, final Currency currency,
                                    final List<SpecialPriceDto> specialPrices,
                                    final List<Long> selectedSpotIds, final List<NewPickupSpotDto> newSpots) {
        final Long providerId = productDao.findById(sourceProductId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + sourceProductId))
                .getProviderId();

        // IDOR guard: clamp sourceImageIds to only those belonging to the source product.
        // A tampered request could include image IDs from other products; discard them silently.
        final List<Long> safeSourceImageIds;
        if (sourceImageIds != null && !sourceImageIds.isEmpty()) {
            final Set<Long> ownedIds = Set.copyOf(
                    productImageService.getImageIdsByProductId(sourceProductId));
            safeSourceImageIds = sourceImageIds.stream()
                    .filter(ownedIds::contains)
                    .collect(Collectors.toList());
        } else {
            safeSourceImageIds = Collections.emptyList();
        }

        final int keptCount = safeSourceImageIds.size();
        final int newCount = newImageBytes != null ? newImageBytes.size() : 0;
        if (keptCount + newCount == 0) {
            LOGGER.warn("Product replication rejected sourceId={} providerId={}: no images",
                    sourceProductId, providerId);
            throw new MissingRequiredFieldException("images");
        }

        // The replica carries over the selected pickup spots (and any inline-created ones) from the
        // (editable) form; createProductShell reconciles them via the dedicated services.
        final Product shell = createProductShell(providerId, title, description, locationId, condition,
                size, brand, gender, category, paymentPreference, price, currency, specialPrices, selectedSpotIds, newSpots);

        // Duplicate the retained source images by copying their bytes column-to-column INSIDE the database
        // and attach the new ids — the BLOBs never enter the JVM heap (the whole point of the fix). Attach
        // the copies first to preserve source order, then append the freshly uploaded images.
        if (keptCount > 0) {
            final List<Long> copiedImageIds = imageService.copyImages(safeSourceImageIds);
            productImageService.attachImageIds(shell.getId(), copiedImageIds);
        }
        if (newCount > 0) {
            productImageService.addImages(shell.getId(), newImageBytes);
        }

        LOGGER.info("Product replicated sourceId={} newId={} providerId={} copiedImages={} newImages={}",
                sourceProductId, shell.getId(), providerId, keptCount, newCount);
        return shell;
    }
}
