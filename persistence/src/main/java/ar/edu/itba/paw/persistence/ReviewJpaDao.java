package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.TypedQuery;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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

        final List<Review> content = em.createQuery(
                "SELECT r FROM Review r JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product " +
                        "WHERE r.rent.product.id = :productId " +
                        "ORDER BY r.createdAt DESC", Review.class)
                .setParameter("productId", productId)
                .setFirstResult((pageNumber - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        return new Page<>(content, pageNumber, pageSize, total != null ? total : 0L);
    }

    @Override
    public Optional<Review> findByRentId(final Long rentId) {
        return em.createQuery(
                "SELECT r FROM Review r JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product " +
                        "WHERE r.rent.id = :rentId", Review.class)
                .setParameter("rentId", rentId)
                .getResultStream()
                .findFirst();
    }

    @Override
    public Optional<Double> findAverageRatingByProductId(final Long productId) {
        final Double avg = em.createQuery(
                "SELECT AVG(r.rating) FROM Review r WHERE r.rent.product.id = :productId", Double.class)
                .setParameter("productId", productId)
                .getSingleResult();
        return Optional.ofNullable(avg);
    }

    @Override
    public Review save( final Long rentId,
                       final int rating, final String comment) {
        final Rent rent = em.getReference(Rent.class, rentId);
        final Review review = new Review(rent, rating, comment, LocalDateTime.now());
        em.persist(review);
        em.flush();
        return review;
    }

    @Override
    public Optional<Long> findEligibleRentForReview(final Long userId, final Long productId) {
        final List<Long> results = em.createQuery(
                "SELECT r.id FROM Rent r " +
                        "WHERE r.renter.id = :userId AND r.product.id = :productId " +
                        "  AND r.status = :status " +
                        "  AND NOT EXISTS (SELECT 1 FROM Review rv WHERE rv.rent.id = r.id) " +
                        "ORDER BY r.id DESC", Long.class)
                .setParameter("userId", userId)
                .setParameter("productId", productId)
                .setParameter("status", RentStatus.PAYMENT_ACCEPTED)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    @Override
    public boolean isEligibleForReview(final Long userId, final Long rentId) {
        final List<Long> results = em.createQuery(
                "SELECT r.id FROM Rent r " +
                        "WHERE r.id = :rentId AND r.renter.id = :userId " +
                        "  AND (" +
                        "    (r.status = :paymentAccepted AND r.block.blockTo < :today)" +
                        "    OR r.status = :returnPending" +
                        "    OR r.status = :returned" +
                        "  ) " +
                        "  AND NOT EXISTS (SELECT 1 FROM Review rv WHERE rv.rent.id = r.id)", Long.class)
                .setParameter("rentId", rentId)
                .setParameter("userId", userId)
                .setParameter("paymentAccepted", RentStatus.PAYMENT_ACCEPTED)
                .setParameter("returnPending", RentStatus.RETURN_PENDING)
                .setParameter("returned", RentStatus.RETURNED)
                .setParameter("today", LocalDate.now())
                .setMaxResults(1)
                .getResultList();
        return !results.isEmpty();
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
}
