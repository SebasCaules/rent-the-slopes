package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.RatingSummary;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.ReviewView;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.ReviewDao;
import ar.edu.itba.paw.services.dto.RentData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.exceptions.ReviewAlreadyRepliedException;
import java.time.LocalDateTime;

import java.util.Collection;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewServiceImpl implements ReviewService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReviewServiceImpl.class);

    private static final int PAGE_SIZE = 5;

    private static final Set<RentStatus> REVIEWABLE_STATUSES =
            EnumSet.of(RentStatus.RETURN_PENDING, RentStatus.RETURNED);

    // Summary for a product with no reviews: average 0, count 0 (mirrors the old @Formula COALESCE).
    private static final RatingSummary EMPTY_RATING = new RatingSummary(0.0, 0L);

    private final ReviewDao reviewDao;
    private final RentService rentService;
    private final ImageService imageService;

    @Autowired
    public ReviewServiceImpl(final ReviewDao reviewDao, final RentService rentService,
                             final ImageService imageService) {
        this.reviewDao = reviewDao;
        this.rentService = rentService;
        this.imageService = imageService;
    }

    @Transactional(readOnly = true)
    @Override
    public Page<Review> getReviewsByProduct(final Long productId, final int pageNumber) {
        final int page = Math.max(pageNumber, 1);
        final Page<Review> result = reviewDao.findByProductId(productId, page, PAGE_SIZE);
        // H-20: upper clamp — a page past the end refetches the last page instead of an empty page
        // (cátedra rule: clamp, don't show an empty page N of a shorter list).
        final int totalPages = result.getTotalPages();
        if (page > totalPages && result.getTotalCount() > 0) {
            return reviewDao.findByProductId(productId, totalPages, PAGE_SIZE);
        }
        return result;
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Review> findByRentId(final Long rentId) {
        return reviewDao.findByRentId(rentId);
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ReviewView> getReviewViewsByProduct(final Long productId, final int pageNumber) {
        final Page<Review> page = getReviewsByProduct(productId, pageNumber);
        final List<ReviewView> views = page.getContent().stream()
                .map(r -> new ReviewView(
                        r.getReviewer(),
                        r.getRating(),
                        r.getComment(),
                        r.getCreatedAt(),
                        r.getReply(),
                        r.getReplyCreatedAt(),
                        r.getImageIds()
                ))
                .collect(Collectors.toList());
        return new Page<>(views, page.getPageNumber(), page.getPageSize(), page.getTotalCount());
    }

    @Transactional
    @Override
    public Review createReview(final Long rentId, final int rating, final String comment,
                               final List<byte[]> imageBytes) {
        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        if (!REVIEWABLE_STATUSES.contains(rent.getStatus())) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        // Pre-check inside the same transaction: avoids the race-window of
        // relying on a DataIntegrityViolationException to translate a real
        // duplicate (JPA does not surface Spring's DuplicateKeyException).
        if (reviewDao.findByRentId(rentId).isPresent()) {
            LOGGER.warn("Review rejected rentId={} reason=already-reviewed", rentId);
            throw new AlreadyReviewedException();
        }
        try {
            final Review review = reviewDao.save(rentId, rating, comment);
            LOGGER.info("Review created rentId={} productId={} rating={}", rentId, rent.getProduct().getId(), rating);
            if (imageBytes != null && !imageBytes.isEmpty()) {
                // Images table is owned by ImageService; review_images is owned by the Review aggregate,
                // so mutating the managed entity lets Hibernate insert the join rows on flush.
                final List<Image> imgs = imageService.createImages(imageBytes);
                review.addImages(imgs);
                LOGGER.info("Review photos added reviewId={} count={}", review.getId(), imgs.size());
            }
            return review;
        } catch (final DataIntegrityViolationException e) {
            // Second line of defense: covers the narrow race between the
            // pre-check above and the INSERT (two concurrent submits).
            LOGGER.warn("Review rejected rentId={} reason=concurrent-duplicate", rentId);
            throw new AlreadyReviewedException();
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Long> findEligibleRentForReview(final Long userId, final Long productId) {
        return reviewDao.findEligibleRentForReview(userId, productId);
    }

    @Transactional(readOnly = true)
    @Override
    public boolean isEligibleForReview(final Long userId, final Long rentId) {
        return reviewDao.isEligibleForReview(userId, rentId);
    }

    @Transactional(readOnly = true)
    @Override
    public boolean isReviewWindowOpen(final Long rentId) {
        return rentService.findById(rentId)
                .map(rent -> REVIEWABLE_STATUSES.contains(rent.getStatus()))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<Long> findReviewedRentIds(final Long userId, final Collection<Long> rentIds) {
        return reviewDao.findReviewedRentIds(userId, rentIds);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<Long> findReviewableRentIds(final Long userId, final List<RentData> rents) {
        if (rents == null || rents.isEmpty()) return Collections.emptySet();
        final List<Long> candidateIds = new ArrayList<>();
        for (final RentData r : rents) {
            if (REVIEWABLE_STATUSES.contains(r.getRentStatus())) {
                candidateIds.add(r.getRentId());
            }
        }
        if (candidateIds.isEmpty()) return Collections.emptySet();
        final Set<Long> reviewed = reviewDao.findReviewedRentIds(userId, candidateIds);
        final Set<Long> reviewable = new HashSet<>(candidateIds);
        reviewable.removeAll(reviewed);
        return reviewable;
    }

    @Override
    @Transactional(readOnly = true)
    public long countByProductId(final Long productId) {
        return reviewDao.countByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, RatingSummary> getRatingSummaries(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        final Map<Long, RatingSummary> persisted = reviewDao.findRatingSummariesByProductIds(productIds);
        // Default every requested id that has no reviews to (0.0, 0), mirroring the old @Formula's
        // COALESCE(..., 0). The caller can then read the map for any requested id without null checks.
        final Map<Long, RatingSummary> result = new LinkedHashMap<>();
        for (final Long productId : productIds) {
            if (productId == null) {
                continue;
            }
            result.put(productId, persisted.getOrDefault(productId, EMPTY_RATING));
        }
        return result;
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<ReviewView> findReviewViewByRentId(final Long rentId) {
        return reviewDao.findByRentId(rentId).map(r -> new ReviewView(
                r.getReviewer(),
                r.getRating(),
                r.getComment(),
                r.getCreatedAt(),
                r.getReply(),
                r.getReplyCreatedAt(),
                r.getImageIds()
        ));
    }

    @Transactional
    @Override
    public Review replyToReview(final Long rentId, final String reply) {
        final Review review = reviewDao.findByRentId(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found for rentId=" + rentId));
        if (review.hasReply()) {
            LOGGER.warn("Reply rejected rentId={} reason=already-replied", rentId);
            throw new ReviewAlreadyRepliedException();
        }
        // Second line of defense: conditional UPDATE covers the race window between the pre-check
        // above and the write (two concurrent provider submits both passing hasReply() == false).
        final boolean applied = reviewDao.addReply(review.getId(), reply, LocalDateTime.now());
        if (!applied) {
            LOGGER.warn("Reply rejected rentId={} reason=concurrent-duplicate", rentId);
            throw new ReviewAlreadyRepliedException();
        }
        LOGGER.info("Review reply added rentId={} reviewId={}", rentId, review.getId());
        return review;
    }
}
