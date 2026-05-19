package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductView;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Map;

public interface ProductViewService {

    /**
     * Records a view of {@code productId} by {@code viewerUserId} (nullable for anonymous viewers).
     * Runs asynchronously and is a no-op when the viewer is the product's provider.
     */
    void recordView(Long productId, Long viewerUserId);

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
