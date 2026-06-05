package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.RatingSummary;
import ar.edu.itba.paw.models.Review;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ReviewDao { // Jose

    Page<Review> findByProductId(Long productId, int pageNumber, int pageSize);

    /**
     * Bulk per-product review summary (average rating + count) for a batch of product ids, computed in
     * a single {@code GROUP BY} aggregation. Replaces the per-row {@code @Formula} subqueries that fired
     * for every Product entity Hibernate materialized on list pages. Products with no reviews are simply
     * absent from the returned map (the caller defaults them to {@code RatingSummary(0.0, 0)}).
     */
    Map<Long, RatingSummary> findRatingSummariesByProductIds(Collection<Long> productIds);

    Optional<Review> findByRentId(Long rentId);

    Review save(Long rentId, int rating, String comment);

    Optional<Long> findEligibleRentForReview(Long userId, Long productId);

    /** Returns the subset of {@code rentIds} for which {@code userId} already submitted a review. */
    Set<Long> findReviewedRentIds(Long userId, Collection<Long> rentIds);
    boolean isEligibleForReview(Long userId, Long rentId);

    long countByProductId(Long productId);

    /**
     * Conditionally persists the provider's reply. Uses a conditional UPDATE
     * ({@code WHERE reply IS NULL}) as second line of defense against concurrent submits.
     *
     * @return {@code true} if the reply was applied; {@code false} if the review already had a reply
     *         (i.e. a concurrent request wrote it first)
     */
    boolean addReply(Long reviewId, String reply, LocalDateTime repliedAt);
}
