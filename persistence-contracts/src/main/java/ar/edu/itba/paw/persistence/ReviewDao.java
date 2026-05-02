package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;

import java.util.Optional;

public interface ReviewDao {

    Page<Review> findByProductId(long productId, int pageNumber, int pageSize);

    Optional<Double> findAverageRatingByProductId(long productId);
}
