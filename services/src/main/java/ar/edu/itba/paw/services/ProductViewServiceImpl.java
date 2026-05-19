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
import java.util.Map;
import java.util.Optional;

@Service
public class ProductViewServiceImpl implements ProductViewService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductViewServiceImpl.class);

    private static final int HISTORY_PAGE_SIZE = 12;

    private final ProductViewDao productViewDao;
    private final ProductService productService;

    @Autowired
    public ProductViewServiceImpl(final ProductViewDao productViewDao,
                                  final ProductService productService) {
        this.productViewDao = productViewDao;
        this.productService = productService;
    }

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Override
    public void recordView(final Long productId, final Long viewerUserId) {
        try {
            if (productId == null) {
                return;
            }
            final Product product = productService.getProductById(productId);
            if (!shouldRecord(product, viewerUserId)) {
                LOGGER.info("Skipped self-view productId={} userId={}", productId, viewerUserId);
                return;
            }

            final LocalDateTime now = LocalDateTime.now();
            if (viewerUserId == null) {
                productViewDao.save(productId, null, now);
                LOGGER.info("Product view recorded productId={} (anonymous)", productId);
                return;
            }

            final Optional<ProductView> existing = productViewDao.findByUserAndProduct(viewerUserId, productId);
            if (existing.isPresent()) {
                productViewDao.touch(existing.get(), now);
                LOGGER.info("Product view updated productId={} userId={} viewCount={}",
                        productId, viewerUserId, existing.get().getViewCount());
            } else {
                productViewDao.save(productId, viewerUserId, now);
                LOGGER.info("Product view recorded productId={} userId={}", productId, viewerUserId);
            }
        } catch (final RuntimeException e) {
            // @Async swallows exceptions otherwise — log so failures are visible.
            LOGGER.error("Failed to record product view productId={} userId={}", productId, viewerUserId, e);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ProductView> getViewHistory(final Long userId, final int pageNumber) {
        if (userId == null) {
            return new Page<>(Collections.emptyList(), 1, HISTORY_PAGE_SIZE, 0L);
        }
        final int page = pageNumber >= 1 ? pageNumber : 1;
        return productViewDao.findByUser(userId, page, HISTORY_PAGE_SIZE);
    }

    /**
     * Decides whether a view should be recorded. Visible for testing.
     * Returns false when the viewer is the product's provider (self-view).
     */
    /* package */ boolean shouldRecord(final Product product, final Long viewerUserId) {
        if (product == null) {
            return false;
        }
        if (viewerUserId == null) {
            return true;
        }
        return !viewerUserId.equals(product.getProviderId());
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
