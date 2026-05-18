package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.ReviewView;

import java.time.format.DateTimeFormatter;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface ReviewService {

    Page<Review> getReviewsByProduct(Long productId, int pageNumber);

    Optional<Review> findByRentId(Long rentId);

    Page<ReviewView> getReviewViewsByProduct(Long productId, int pageNumber, DateTimeFormatter dateFormatter);

    Optional<Double> getAverageRating(Long productId);

    Review createReview(Long userId, Long rentId, int rating, String comment);

    Optional<Long> findEligibleRentForReview(Long userId, Long productId);

    /** Returns the subset of {@code rentIds} that already have a review by {@code userId}.
     *  Empty input → empty output. Used by the dashboard to hide the review CTA on already-reviewed rents. */
    Set<Long> findReviewedRentIds(Long userId, Collection<Long> rentIds);
    boolean isEligibleForReview(Long userId, Long rentId);

    // Statistics — per-product aggregation used by ProductStatisticsService
    long countByProductId(Long productId);
}
