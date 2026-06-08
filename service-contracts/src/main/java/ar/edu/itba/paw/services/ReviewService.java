package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.RatingSummary;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.ReviewView;
import ar.edu.itba.paw.services.dto.RentData;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ReviewService {

    Page<Review> getReviewsByProduct(Long productId, int pageNumber);

    Optional<Review> findByRentId(Long rentId);

    Page<ReviewView> getReviewViewsByProduct(Long productId, int pageNumber);

    /** Maps the review for the given rent to a {@link ReviewView} ready for rendering.
     *  Returns empty if the rent has no review yet. */
    Optional<ReviewView> findReviewViewByRentId(Long rentId);

    /**
     * Creates the review for the given rent, optionally attaching public photos. The caller being the
     * renter of the rent is enforced by {@code @PreAuthorize} on the controller, not here.
     *
     * @param imageBytes the photos to attach (may be {@code null} or empty for a photo-less review)
     */
    Review createReview(Long rentId, int rating, String comment, List<byte[]> imageBytes);

    Optional<Long> findEligibleRentForReview(Long userId, Long productId);

    /** Returns the subset of {@code rentIds} that already have a review by {@code userId}.
     *  Empty input → empty output. Used by the dashboard to hide the review CTA on already-reviewed rents. */
    Set<Long> findReviewedRentIds(Long userId, Collection<Long> rentIds);
    boolean isEligibleForReview(Long userId, Long rentId);

    /** Whether the rent has reached a state in which the renter is expected to leave a review
     *  (status RETURN_PENDING or RETURNED), regardless of who is asking or whether a review
     *  already exists. Lets the provider's view distinguish "the booking is still running" from
     *  "the booking ended and the renter hasn't reviewed yet". Returns false if the rent is absent. */
    boolean isReviewWindowOpen(Long rentId);

    /** Given a list of {@link RentData} (a dashboard page), returns the rent IDs that are eligible
     *  for review by {@code userId} (status RETURN_PENDING or RETURNED, no existing review). */
    Set<Long> findReviewableRentIds(Long userId, List<RentData> rents);

    // Statistics — per-product aggregation used by ProductStatisticsService
    long countByProductId(Long productId);

    /**
     * Bulk per-product rating summary (average + count) for a batch of product ids, computed in a
     * single aggregation. {@code reviews}/{@code rents} are owned by this service, so ProductService
     * depends on it (never on the DAOs directly) to hydrate the read-model rating on list pages,
     * replacing the per-row {@code @Formula} subqueries. Products with no reviews are returned as
     * {@code RatingSummary(0.0, 0)} so the caller never has to handle missing keys. Empty/null input
     * → empty map.
     */
    Map<Long, RatingSummary> getRatingSummaries(Collection<Long> productIds);

    /**
     * Adds the product owner's reply to the review of the given rent.
     * Authorization (caller == provider) is enforced by @PreAuthorize on the controller, not here.
     *
     * @throws ar.edu.itba.paw.services.exceptions.ResourceNotFoundException     if the rent has no review
     * @throws ar.edu.itba.paw.services.exceptions.ReviewAlreadyRepliedException if the review already has a reply
     */
    Review replyToReview(Long rentId, String reply);
}
