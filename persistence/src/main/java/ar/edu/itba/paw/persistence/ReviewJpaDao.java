package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Pagination;
import ar.edu.itba.paw.models.RatingSummary;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import javax.persistence.TypedQuery;
import java.util.HashMap;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class ReviewJpaDao implements ReviewDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Page<Review> findByProductId(final Long productId, final int pageNumber, final int pageSize) {
        final Long total = em.createQuery(
                "SELECT COUNT(r) FROM Review r WHERE r.rent.product.id = :productId", Long.class)
                .setParameter("productId", productId)
                .getSingleResult();

        final long totalCount = total != null ? total : 0L;
        // Clamp an out-of-range page to the last page in a single pass (same contract as findByCriteria):
        // ?page=999 renders the last page, never an empty ghost page, and the caller never re-queries.
        final int clampedPage = Pagination.clamp(pageNumber, totalCount, pageSize);

        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), clampedPage, pageSize, 0L);
        }

        // Pattern 1+1: fetch paginated IDs first, then hydrate with JOIN FETCH.
        // Avoids Hibernate in-memory pagination if relations ever grow beyond to-one.
        final List<Long> ids = em.createQuery(
                "SELECT r.id FROM Review r WHERE r.rent.product.id = :productId ORDER BY r.createdAt DESC",
                Long.class)
                .setParameter("productId", productId)
                .setFirstResult((clampedPage - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        final List<Review> content = em.createQuery(
                "SELECT r FROM Review r JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product " +
                        "WHERE r.id IN :ids ORDER BY r.createdAt DESC",
                Review.class)
                .setParameter("ids", ids)
                .getResultList();

        hydrateImageIds(content);

        return new Page<>(content, clampedPage, pageSize, totalCount);
    }

    /**
     * Modelo 1+1: proyección nativa de {@code review_images} que trae solo {@code (review_id,
     * image_id)} — nunca toca la tabla {@code images} y por tanto nunca materializa los BLOBs.
     * Hidrata el {@code @Transient imageIds} de cada review. Positional placeholders (?, ?, …)
     * para portabilidad HSQLDB/PostgreSQL, mismo patrón de {@code ProductImagesJpaDao.findByProductIds}.
     */
    private void hydrateImageIds(final List<Review> reviews) {
        if (reviews.isEmpty()) return;
        final List<Long> ids = reviews.stream().map(Review::getId).collect(Collectors.toList());
        final Query query = em.createNativeQuery(
                "SELECT review_id, image_id FROM review_images " +
                "WHERE review_id IN (" + String.join(",", Collections.nCopies(ids.size(), "?")) + ") " +
                "ORDER BY review_id, position, image_id");
        for (int i = 0; i < ids.size(); i++) {
            query.setParameter(i + 1, ids.get(i));
        }
        @SuppressWarnings("unchecked")
        final List<Object[]> rows = query.getResultList();
        final Map<Long, List<Long>> byReview = new HashMap<>();
        for (final Object[] row : rows) {
            byReview.computeIfAbsent(((Number) row[0]).longValue(), k -> new ArrayList<>())
                    .add(((Number) row[1]).longValue());
        }
        for (final Review review : reviews) {
            review.setImageIds(byReview.getOrDefault(review.getId(), Collections.emptyList()));
        }
    }

    @Override
    public Optional<Review> findByRentId(final Long rentId) {
        final Optional<Review> review = em.createQuery(
                "SELECT r FROM Review r JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product " +
                        "WHERE r.rent.id = :rentId", Review.class)
                .setParameter("rentId", rentId)
                .getResultStream()
                .findFirst();
        review.ifPresent(r -> hydrateImageIds(Collections.singletonList(r)));
        return review;
    }

    @Override
    public Review save( final Long rentId,
                       final int rating, final String comment) {
        final Rent rent = em.getReference(Rent.class, rentId);
        final Review review = new Review(rent, rating, comment, LocalDateTime.now());
        em.persist(review);
        return review;
    }

    @Override
    public Optional<Long> findEligibleRentForReview(final Long userId, final Long productId) {
        final List<Long> results = em.createQuery(
                "SELECT r.id FROM Rent r " +
                        "WHERE r.renter.id = :userId AND r.product.id = :productId " +
                        "  AND r.status = :returned " +
                        "  AND NOT EXISTS (SELECT 1 FROM Review rv WHERE rv.rent.id = r.id) " +
                        "ORDER BY r.id DESC", Long.class)
                .setParameter("userId", userId)
                .setParameter("productId", productId)
                .setParameter("returned", RentStatus.RETURNED)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    @Override
    public boolean isEligibleForReview(final Long userId, final Long rentId) {
        final List<Long> results = em.createQuery(
                "SELECT r.id FROM Rent r " +
                        "WHERE r.id = :rentId AND r.renter.id = :userId " +
                        "  AND r.status = :returned " +
                        "  AND NOT EXISTS (SELECT 1 FROM Review rv WHERE rv.rent.id = r.id)", Long.class)
                .setParameter("rentId", rentId)
                .setParameter("userId", userId)
                .setParameter("returned", RentStatus.RETURNED)
                .setMaxResults(1)
                .getResultList();
        return !results.isEmpty();
    }

    @Override
    public Map<Long, RatingSummary> findRatingSummariesByProductIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // AVG(rating * 1.0) — the "* 1.0" coerces SMALLINT to floating-point so HSQLDB does not
        // truncate the average to an integer. PostgreSQL does not need it but it is harmless.
        // ProductJpaDao.AVG_RATING_SUBQUERY uses the same idiom for the same reason; both must
        // be updated together if the `rating` column type changes.
        final String jpqlRatingAvg = "AVG(r.rating * 1.0)";
        // One GROUP BY aggregation for the whole batch. Products with no reviews simply do not
        // appear here; the service defaults them to RatingSummary(0.0, 0), mirroring the
        // old @Formula's COALESCE(..., 0).
        @SuppressWarnings("unchecked")
        final List<Object[]> rows = em.createQuery(
                "SELECT r.rent.product.id, " + jpqlRatingAvg + ", COUNT(r) " +
                        "FROM Review r " +
                        "WHERE r.rent.product.id IN :ids " +
                        "GROUP BY r.rent.product.id")
                .setParameter("ids", new ArrayList<>(productIds))
                .getResultList();
        final Map<Long, RatingSummary> result = new LinkedHashMap<>();
        for (final Object[] row : rows) {
            final Long productId = ((Number) row[0]).longValue();
            final double average = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
            final long count = ((Number) row[2]).longValue();
            result.put(productId, new RatingSummary(average, count));
        }
        return result;
    }

    @Override
    public long countByProductId(final Long productId) {
        return em.createQuery(
                "SELECT COUNT(r) FROM Review r WHERE r.rent.product.id = :pid",
                Long.class)
                .setParameter("pid", productId)
                .getSingleResult();
    }

    @Override
    public Set<Long> findReviewedRentIds(final Long userId, final Collection<Long> rentIds) {
        if (rentIds == null || rentIds.isEmpty()) {
            return Collections.emptySet();
        }
        final TypedQuery<Long> query = em.createQuery(
                "SELECT r.rent.id FROM Review r " +
                        "WHERE r.rent.id IN :rentIds AND r.rent.renter.id = :userId", Long.class)
                .setParameter("rentIds", rentIds)
                .setParameter("userId", userId);
        return new HashSet<>(query.getResultList());
    }

    @Override
    public boolean addReply(final Long reviewId, final String reply, final LocalDateTime repliedAt) {
        // Conditional UPDATE: only applies when reply IS NULL, acting as second line of defense
        // against concurrent provider submits (the service pre-check is the first).
        final int updated = em.createQuery(
                "UPDATE Review r SET r.reply = :reply, r.replyCreatedAt = :repliedAt " +
                "WHERE r.id = :id AND r.reply IS NULL")
                .setParameter("reply", reply)
                .setParameter("repliedAt", repliedAt)
                .setParameter("id", reviewId)
                .executeUpdate();
        return updated > 0;
    }
}
