package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;

import java.util.Optional;

public interface ReviewService {

    Page<Review> getReviewsByProduct(long productId, int pageNumber);

    Optional<Double> getAverageRating(long productId);

    Review createReview(long userId, long rentId, int rating, String comment);

    Optional<Long> findEligibleRentForReview(long userId, long productId);
}
