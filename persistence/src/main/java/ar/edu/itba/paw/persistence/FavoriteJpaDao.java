package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Pagination;
import ar.edu.itba.paw.models.enums.ProductStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class FavoriteJpaDao implements FavoriteDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public void addFavorite(final Long userId, final Long productId) {
        // The PRIMARY KEY (user_id, product_id) already prevents duplicates.
        // The WHERE NOT EXISTS is a defence-in-depth guard: it avoids a constraint-violation
        // exception on concurrent double-clicks and keeps the operation idempotent.
        em.createNativeQuery(
                "INSERT INTO user_favorites (user_id, product_id) " +
                "SELECT :uid, :pid FROM (VALUES(0)) AS dual(x) " +
                "WHERE NOT EXISTS (" +
                "  SELECT 1 FROM user_favorites WHERE user_id = :uid AND product_id = :pid)")
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .executeUpdate();
    }

    @Override
    public void removeFavorite(final Long userId, final Long productId) {
        em.createNativeQuery(
                "DELETE FROM user_favorites WHERE user_id = :uid AND product_id = :pid")
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .executeUpdate();
    }

    @Override
    public boolean isFavorite(final Long userId, final Long productId) {
        return !em.createQuery(
                "SELECT p FROM User u JOIN u.favorites p " +
                "WHERE u.id = :uid AND p.id = :pid")
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .setMaxResults(1)
                .getResultList().isEmpty();
    }

    @Override
    public Set<Long> findProductIdsByUser(final Long userId) {
        // ORDER BY p.id provides a stable ordering; user_favorites has no added_at column.
        final List<Long> ids = em.createQuery(
                "SELECT p.id FROM User u JOIN u.favorites p " +
                "WHERE u.id = :uid ORDER BY p.id ASC", Long.class)
                .setParameter("uid", userId)
                .getResultList();
        return new LinkedHashSet<>(ids);
    }

    @Override
    public Page<Long> findProductIdsByUser(final Long userId, final int pageNumber, final int pageSize) {
        // H-19: exclude DELETED products from BOTH the count and the page so totalCount matches what is
        // actually shown (a favourited product that was later deleted must not inflate the count nor
        // leave a short page). The two queries must apply the same filter.
        final Long total = em.createQuery(
                "SELECT COUNT(p) FROM User u JOIN u.favorites p WHERE u.id = :uid AND p.status <> :deleted",
                Long.class)
                .setParameter("uid", userId)
                .setParameter("deleted", ProductStatus.DELETED)
                .getSingleResult();
        final long totalCount = total != null ? total : 0L;
        // Clamp an out-of-range page to the last page in a single pass (same contract as findByCriteria):
        // ?page=999 renders the last page, never an empty ghost page, and the caller never re-queries.
        final int clampedPage = Pagination.clamp(pageNumber, totalCount, pageSize);

        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), clampedPage, pageSize, totalCount);
        }

        @SuppressWarnings("unchecked")
        final List<Number> rawIds = em.createNativeQuery(
                "SELECT uf.product_id FROM user_favorites uf " +
                "JOIN products pr ON uf.product_id = pr.id " +
                "WHERE uf.user_id = :uid AND pr.status <> :deleted " +
                "ORDER BY uf.product_id ASC")
                .setParameter("uid", userId)
                .setParameter("deleted", ProductStatus.DELETED.name())
                .setFirstResult((clampedPage - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        final List<Long> ids = rawIds.stream().map(Number::longValue).collect(Collectors.toList());
        return new Page<>(ids, clampedPage, pageSize, totalCount);
    }
}
