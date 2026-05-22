package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductView;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Map;

public interface ProductViewService {

    /**
     * Records a view of {@code productId} by {@code viewerUserId} (nullable for anonymous viewers).
     * Runs asynchronously. Returns {@code true} when a view row is inserted or an existing row is
     * touched; returns {@code false} when the recording is a no-op (null product id, self-view) or
     * when an internal failure is swallowed by the {@code @Async} boundary.
     * <p>
     * The {@code providerId} parameter is used for the self-view check (skip when
     * {@code viewerUserId.equals(providerId)}); callers should pass {@code product.getProviderId()}
     * from a freshly loaded {@link ar.edu.itba.paw.models.Product}.
     * <p>
     * The intended caller is {@link ProductService#getProductDetailAndRecordView(Long, Long)}.
     * Controllers should not call this method directly.
     */
    boolean recordView(Long productId, Long providerId, Long viewerUserId);

    /**
     * Paginated list of products viewed by {@code userId}, most-recently-viewed first.
     * Anonymous rows (user_id IS NULL) are excluded.
     */
    Page<ProductView> getViewHistory(Long userId, int pageNumber);

    // Statistics — per-product aggregations used by ProductStatisticsService
    long sumViewCountByProduct(Long productId);
    long countIdentifiedViewers(Long productId);
    long countAnonymousViews(Long productId);
    Map<YearMonth, Long> sumViewsByProductPerMonth(Long productId, LocalDateTime since);
}
