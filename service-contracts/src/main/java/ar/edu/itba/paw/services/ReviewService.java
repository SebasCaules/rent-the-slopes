package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface ReviewService {

    Page<Review> getReviewsByProduct(long productId, int pageNumber);

    Optional<Double> getAverageRating(long productId);

    Review createReview(long userId, long rentId, int rating, String comment);

    Optional<Long> findEligibleRentForReview(long userId, long productId);

    /** Returns the subset of {@code rentIds} that already have a review by {@code userId}.
     *  Empty input → empty output. Used by the dashboard to hide the review CTA on already-reviewed rents. */
    Set<Long> findReviewedRentIds(long userId, Collection<Long> rentIds);
    boolean isEligibleForReview(long userId, long rentId);
}
