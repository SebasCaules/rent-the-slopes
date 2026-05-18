package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductView;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Map;
import java.util.Optional;

public interface ProductViewDao {

    Optional<ProductView> findByUserAndProduct(Long userId, Long productId);

    ProductView save(Long productId, Long userId, LocalDateTime now);

    void touch(ProductView view, LocalDateTime now);

    Page<ProductView> findByUser(Long userId, int pageNumber, int pageSize);

    /** SUM(view_count) across all rows (identified + anonymous) for a product. */
    long sumViewCountByProduct(Long productId);

    /** Count of rows where user_id IS NOT NULL for a product. */
    long countIdentifiedViewers(Long productId);

    /** Count of rows where user_id IS NULL for a product. */
    long countAnonymousViews(Long productId);

    /** Monthly SUM(view_count) bucketed by YearMonth of last_viewed_at, restricted to >= since. */
    Map<YearMonth, Long> sumViewsByProductPerMonth(Long productId, LocalDateTime since);
}
