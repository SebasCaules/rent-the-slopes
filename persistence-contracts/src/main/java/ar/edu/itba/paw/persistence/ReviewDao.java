package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface ReviewDao {

    Page<Review> findByProductId(long productId, int pageNumber, int pageSize);

    Optional<Double> findAverageRatingByProductId(long productId);

    Review save(long productId, long reviewerId, long rentId, int rating, String comment);

    Optional<Long> findEligibleRentForReview(long userId, long productId);

    /** Returns the subset of {@code rentIds} for which {@code userId} already submitted a review. */
    Set<Long> findReviewedRentIds(long userId, Collection<Long> rentIds);
    boolean isEligibleForReview(long userId, long rentId);
}
