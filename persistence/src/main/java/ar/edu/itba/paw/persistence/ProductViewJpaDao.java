package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Pagination;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductView;
import ar.edu.itba.paw.models.User;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ProductViewJpaDao implements ProductViewDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Optional<ProductView> findByUserAndProduct(final Long userId, final Long productId) {
        if (userId == null || productId == null) {
            return Optional.empty();
        }
        return em.createQuery(
                "SELECT pv FROM ProductView pv " +
                        "WHERE pv.user.id = :uid AND pv.product.id = :pid", ProductView.class)
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst();
    }

    @Override
    public ProductView save(final Long productId, final Long userId, final LocalDateTime now) {
        final Product product = em.getReference(Product.class, productId);
        final User user = userId != null ? em.getReference(User.class, userId) : null;
        final ProductView view = new ProductView(product, user, now);
        em.persist(view);
        return view;
    }

    @Override
    public void touch(final ProductView view, final LocalDateTime now) {
        view.touch(now);
    }

    @Override
    public Page<ProductView> findByUser(final Long userId, final int pageNumber, final int pageSize) {
        final Long total = em.createQuery(
                "SELECT COUNT(pv) FROM ProductView pv WHERE pv.user.id = :uid", Long.class)
                .setParameter("uid", userId)
                .getSingleResult();
        final long totalCount = total != null ? total : 0L;
        // Clamp an out-of-range page to the last page in a single pass (same contract as findByCriteria):
        // ?page=999 renders the last page, never an empty ghost page, and the caller never re-queries.
        final int clampedPage = Pagination.clamp(pageNumber, totalCount, pageSize);

        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), clampedPage, pageSize, totalCount);
        }

        // Pattern 1+1: paginate IDs first, then hydrate with JOIN FETCH.
        final List<Long> ids = em.createQuery(
                "SELECT pv.id FROM ProductView pv WHERE pv.user.id = :uid " +
                        "ORDER BY pv.lastViewedAt DESC, pv.id DESC",
                Long.class)
                .setParameter("uid", userId)
                .setFirstResult((clampedPage - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        final List<ProductView> content = em.createQuery(
                "SELECT pv FROM ProductView pv JOIN FETCH pv.product " +
                        "WHERE pv.id IN :ids ORDER BY pv.lastViewedAt DESC, pv.id DESC",
                ProductView.class)
                .setParameter("ids", ids)
                .getResultList();

        return new Page<>(content, clampedPage, pageSize, totalCount);
    }

    @Override
    public long countByUser(final Long userId) {
        if (userId == null) {
            return 0L;
        }
        final Long total = em.createQuery(
                "SELECT COUNT(pv) FROM ProductView pv WHERE pv.user.id = :uid", Long.class)
                .setParameter("uid", userId)
                .getSingleResult();
        return total != null ? total : 0L;
    }

    @Override
    public long sumViewCountByProduct(final Long productId) {
        final Long sum = em.createQuery(
                "SELECT SUM(pv.viewCount) FROM ProductView pv WHERE pv.product.id = :pid",
                Long.class)
                .setParameter("pid", productId)
                .getSingleResult();
        return sum != null ? sum : 0L;
    }

    @Override
    public long countIdentifiedViewers(final Long productId) {
        return em.createQuery(
                "SELECT COUNT(pv) FROM ProductView pv WHERE pv.product.id = :pid AND pv.user IS NOT NULL",
                Long.class)
                .setParameter("pid", productId)
                .getSingleResult();
    }

    @Override
    public long countAnonymousViews(final Long productId) {
        return em.createQuery(
                "SELECT COUNT(pv) FROM ProductView pv WHERE pv.product.id = :pid AND pv.user IS NULL",
                Long.class)
                .setParameter("pid", productId)
                .getSingleResult();
    }

    @Override
    public Map<YearMonth, Long> sumViewsByProductPerMonth(final Long productId, final LocalDateTime since) {
        // H-15: SUM(view_count) grouped by (year, month) in SQL; Java only maps each pre-aggregated row
        // to a YearMonth key — no per-row materialization + merge loop.
        @SuppressWarnings("unchecked")
        final List<Object[]> rows = em.createNativeQuery(
                "SELECT EXTRACT(YEAR FROM pv.last_viewed_at), EXTRACT(MONTH FROM pv.last_viewed_at), SUM(pv.view_count) " +
                "FROM product_views pv " +
                "WHERE pv.product_id = :pid AND pv.last_viewed_at >= :since " +
                "GROUP BY EXTRACT(YEAR FROM pv.last_viewed_at), EXTRACT(MONTH FROM pv.last_viewed_at)")
                .setParameter("pid", productId)
                .setParameter("since", since)
                .getResultList();
        final Map<YearMonth, Long> result = new HashMap<>();
        for (final Object[] row : rows) {
            result.put(YearMonth.of(((Number) row[0]).intValue(), ((Number) row[1]).intValue()),
                    ((Number) row[2]).longValue());
        }
        return result;
    }
}
