package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface ReviewDao { // Jose

    Page<Review> findByProductId(Long productId, int pageNumber, int pageSize);

    Optional<Review> findByRentId(Long rentId);

    Review save(Long rentId, int rating, String comment);

    Optional<Long> findEligibleRentForReview(Long userId, Long productId);

    /** Returns the subset of {@code rentIds} for which {@code userId} already submitted a review. */
    Set<Long> findReviewedRentIds(Long userId, Collection<Long> rentIds);
    boolean isEligibleForReview(Long userId, Long rentId);

    long countByProductId(Long productId);

    /** Persists the provider's reply on an existing review. Returns the updated review. */
    Review addReply(Long reviewId, String reply, LocalDateTime repliedAt);
}
