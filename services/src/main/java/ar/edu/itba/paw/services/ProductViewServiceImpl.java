package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductView;
import ar.edu.itba.paw.persistence.ProductViewDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProductViewServiceImpl implements ProductViewService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductViewServiceImpl.class);

    private static final int HISTORY_PAGE_SIZE = 12;

    private final ProductViewDao productViewDao;
    // A service depends on another service (not the foreign DAO) to reuse its image-loading rules.
    private final ProductImageService productImageService;
    // Performs the first-view INSERT in a nested transaction so a UNIQUE-violation race can be recovered
    // without poisoning this service's transaction. See recordView + ProductViewWriter.
    private final ProductViewWriter productViewWriter;

    @Autowired
    public ProductViewServiceImpl(final ProductViewDao productViewDao,
                                  final ProductImageService productImageService,
                                  final ProductViewWriter productViewWriter) {
        this.productViewDao = productViewDao;
        this.productImageService = productImageService;
        this.productViewWriter = productViewWriter;
    }

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Override
    public Boolean recordView(final Long productId, final Long providerId, final Long viewerUserId) {
        try {
            if (productId == null) {
                return false;
            }
            if (!shouldRecord(providerId, viewerUserId)) {
                LOGGER.info("Skipped self-view productId={} userId={}", productId, viewerUserId);
                return false;
            }

            final LocalDateTime now = LocalDateTime.now();
            if (viewerUserId == null) {
                productViewDao.save(productId, null, now);
                LOGGER.info("Product view recorded productId={} (anonymous)", productId);
                return true;
            }

            final Optional<ProductView> existing = productViewDao.findByUserAndProduct(viewerUserId, productId);
            if (existing.isPresent()) {
                productViewDao.touch(existing.get(), now);
                LOGGER.info("Product view updated productId={} userId={} viewCount={}",
                        productId, viewerUserId, existing.get().getViewCount());
                return true;
            }
            // First view by this user. Insert in a NESTED transaction (ProductViewWriter) so a concurrent
            // first view by the same user — which violates UNIQUE(user_id, product_id) — fails only that
            // nested tx, leaving this one usable to recover.
            try {
                productViewWriter.insertNewView(productId, viewerUserId, now);
                LOGGER.info("Product view recorded productId={} userId={}", productId, viewerUserId);
            } catch (final RuntimeException insertFailed) {
                // TOCTOU: if the row now exists, a parallel request won the insert — recover by touching
                // it so the view still counts. If it does NOT exist, this was a genuine failure: rethrow.
                final Optional<ProductView> raced = productViewDao.findByUserAndProduct(viewerUserId, productId);
                if (raced.isEmpty()) {
                    throw insertFailed;
                }
                productViewDao.touch(raced.get(), now);
                LOGGER.info("Concurrent first-view race recovered productId={} userId={}", productId, viewerUserId);
            }
            return true;
        } catch (final RuntimeException e) {
            // @Async swallows exceptions otherwise — log so failures are visible.
            LOGGER.error("Failed to record product view productId={} userId={}", productId, viewerUserId, e);
            return false;
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ProductView> getViewHistory(final Long userId, final int pageNumber) {
        if (userId == null) {
            return new Page<>(Collections.emptyList(), 1, HISTORY_PAGE_SIZE, 0L);
        }
        // Clamp the requested page into [1, lastPage] BEFORE fetching content, so an out-of-range page
        // (e.g. ?page=999) is served with a single paginated query. The controller used to fetch an
        // empty page and then re-query the last page (two round-trips) — that double query is the fix.
        final long totalCount = productViewDao.countByUser(userId);
        final int lastPage = totalCount == 0L
                ? 1 : (int) Math.ceil((double) totalCount / HISTORY_PAGE_SIZE);
        final int page = Math.min(Math.max(pageNumber, 1), lastPage);
        final Page<ProductView> result = productViewDao.findByUser(userId, page, HISTORY_PAGE_SIZE);
        if (result.getContent().isEmpty()) {
            return result;
        }
        // Product.imageIds is @Transient and the ProductView -> Product fetch leaves it empty, so the
        // history cards would fall back to the placeholder. Hydrate every product's image ids here.
        hydrateProductImages(result.getContent());
        return result;
    }

    /**
     * Batch-loads the image ids for every viewed product (a SINGLE query, not one per product)
     * and attaches them to each ProductView's product so the cards render real photos instead of the
     * placeholder. Mirrors {@code ProductServiceImpl.findByIds} / {@code RentServiceImpl.hydrateProductImages}.
     */
    private void hydrateProductImages(final List<ProductView> views) {
        final Set<Long> productIds = views.stream()
                .map(ProductView::getProduct)
                .filter(p -> p != null)
                .map(Product::getId)
                .collect(Collectors.toSet());
        if (productIds.isEmpty()) {
            return;
        }
        // Single batch query for every viewed product — never one lookup per product (avoids N+1).
        final Map<Long, List<Long>> imageIdsByProduct = productImageService.findByProductIds(productIds);
        for (final ProductView view : views) {
            final Product product = view.getProduct();
            if (product != null) {
                product.setImageIds(imageIdsByProduct.getOrDefault(product.getId(), Collections.emptyList()));
            }
        }
    }

    /**
     * Decides whether a view should be recorded. Visible for testing.
     * Returns false when the viewer is the product's provider (self-view); anonymous viewers
     * ({@code viewerUserId == null}) are always recorded.
     */
    /* package */ boolean shouldRecord(final Long providerId, final Long viewerUserId) {
        if (viewerUserId == null) {
            return true;
        }
        return !viewerUserId.equals(providerId);
    }

    @Override
    @Transactional(readOnly = true)
    public long sumViewCountByProduct(final Long productId) {
        return productViewDao.sumViewCountByProduct(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countIdentifiedViewers(final Long productId) {
        return productViewDao.countIdentifiedViewers(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countAnonymousViews(final Long productId) {
        return productViewDao.countAnonymousViews(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<YearMonth, Long> sumViewsByProductPerMonth(final Long productId, final LocalDateTime since) {
        return productViewDao.sumViewsByProductPerMonth(productId, since);
    }
}
