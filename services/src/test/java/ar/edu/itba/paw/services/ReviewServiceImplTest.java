package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.RatingSummary;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.ReviewView;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.ReviewDao;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.exceptions.ReviewAlreadyRepliedException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
public class ReviewServiceImplTest {

    private static final long   RENT_ID   = 1L;
    private static final long   REVIEW_ID = 10L;
    private static final String REPLY     = "[REPLY]";

    private static final long USER_ID   = 5L;
    private static final long RENT_ID_A = 20L;
    private static final long RENT_ID_B = 21L;
    private static final long RENT_ID_C = 22L;

    @Mock
    private ReviewDao reviewDao;

    @Mock
    private RentService rentService;

    @Mock
    private ImageService imageService;

    @InjectMocks
    private ReviewServiceImpl reviewService;

    private Review buildReview(final int rating) {
        final Rent rent = Mockito.mock(Rent.class);
        return new Review(rent, rating, "[COMMENT]", LocalDateTime.now());
    }

    private static RentData buildRentData(final long rentId, final RentStatus status) {
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getId()).thenReturn(rentId);
        Mockito.when(rent.getStatus()).thenReturn(status);
        return RentData.of(rent, null, null, null);
    }

    @Test
    public void testGetReviewsByProductWhenNoReviewsReturnsEmptyPage() {
        // 1. Arrange
        final Page<Review> emptyPage = new Page<>(Collections.emptyList(), 1, 5, 0L);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(emptyPage);

        // 2. Exercise
        final Page<Review> result = reviewService.getReviewsByProduct(1L, 1);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testGetReviewsByProductWhenHasReviewsReturnsPage() {
        // 1. Arrange
        final List<Review> reviews = List.of(buildReview(4), buildReview(5));
        final Page<Review> page = new Page<>(reviews, 1, 5, 2L);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(page);

        // 2. Exercise
        final Page<Review> result = reviewService.getReviewsByProduct(10L, 1);

        // 3. Assert
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(2, result.getContent().size());
    }

    @Test
    public void testGetReviewsByProductNormalizesPageBelowOneReturnsFirstPage() {
        // 1. Arrange
        final Page<Review> emptyPage = new Page<>(Collections.emptyList(), 1, 5, 0L);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(emptyPage);

        // 2. Exercise
        final Page<Review> result = reviewService.getReviewsByProduct(1L, 0);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testGetReviewsByProductWhenPageBeyondLastClampsToLastPage() {
        // 1. Arrange — requesting page 9 of a single-page result (totalCount 2, size 5 -> 1 page) must
        // refetch the last page instead of returning an empty page (H-20 upper clamp).
        final List<Review> reviews = List.of(buildReview(4), buildReview(5));
        final Page<Review> beyondLast = new Page<>(Collections.emptyList(), 9, 5, 2L);
        final Page<Review> lastPage = new Page<>(reviews, 1, 5, 2L);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.eq(9), Mockito.anyInt()))
                .thenReturn(beyondLast);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(lastPage);

        // 2. Exercise
        final Page<Review> result = reviewService.getReviewsByProduct(10L, 9);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(2, result.getContent().size());
    }

    @Test
    public void testCreateReviewWhenStatusReturnedReturnsReview() {
        // 1. Arrange — return confirmed, renter matches userId
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getId()).thenReturn(10L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rent.getProduct()).thenReturn(product);
        final Review review = buildReview(5);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.save(1L, 5, "[COMMENT]")).thenReturn(review);

        // 2. Exercise
        final Review result = reviewService.createReview(1L, 5, "[COMMENT]", null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(5, result.getRating());
    }

    @Test
    public void testCreateReviewWhenStatusReturnPendingThrowsInvalidRentStateException() {
        // 1. Arrange — return not yet confirmed by provider; review requires RETURNED.
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURN_PENDING);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class,
                () -> reviewService.createReview(1L, 4, "[COMMENT]", null));
    }

    @Test
    public void testCreateReviewWithPhotosAssociatesImages() {
        // 1. Arrange — valid rent; two photos uploaded and turned into images by ImageService
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getId()).thenReturn(10L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rent.getProduct()).thenReturn(product);
        final Review review = buildReview(5);
        final List<byte[]> bytes = List.of(new byte[]{1, 2, 3}, new byte[]{4, 5, 6});
        final List<Image> images = List.of(new Image(5L, null), new Image(6L, null));
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.save(1L, 5, "[COMMENT]")).thenReturn(review);
        Mockito.when(imageService.createImages(bytes)).thenReturn(images);

        // 2. Exercise
        final Review result = reviewService.createReview(1L, 5, "[COMMENT]", bytes);

        // 3. Assert — the created images were associated to the review, in order
        Assertions.assertEquals(List.of(5L, 6L),
                result.getImages().stream().map(Image::getId).toList());
    }

    @Test
    public void testCreateReviewWithoutPhotosLeavesImagesEmpty() {
        // 1. Arrange — no photos uploaded; ImageService must not be involved
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getId()).thenReturn(10L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rent.getProduct()).thenReturn(product);
        final Review review = buildReview(5);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.save(1L, 5, "[COMMENT]")).thenReturn(review);

        // 2. Exercise
        final Review result = reviewService.createReview(1L, 5, "[COMMENT]", Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.getImages().isEmpty());
    }

    @Test
    public void testCreateReviewWhenStatusPaymentAcceptedReturnsException() {
        // 1. Arrange — the renter still has the product (PAYMENT_ACCEPTED); review must wait until return is initiated.
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class,
                () -> reviewService.createReview(1L, 5, null, null));
    }

    @Test
    public void testCreateReviewWhenRentNotCompletedReturnsException() {
        // 1. Arrange — APPROVED is not a completed state
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class,
                () -> reviewService.createReview(1L, 5, null, null));
    }

    @Test
    public void testCreateReviewWhenAlreadyReviewedReturnsException() {
        // 1. Arrange — valid rent, but a Review already exists for it
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.findByRentId(1L)).thenReturn(Optional.of(buildReview(5)));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(AlreadyReviewedException.class,
                () -> reviewService.createReview(1L, 5, null, null));
    }

    @Test
    public void testCreateReviewWhenConcurrentDuplicateThrowsException() {
        // 1. Arrange — pre-check passes, but the INSERT races with another
        // concurrent submit and the DB UNIQUE fires. The service must still
        // translate that into AlreadyReviewedException (not let it bubble as 500).
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.findByRentId(1L)).thenReturn(Optional.empty());
        Mockito.when(reviewDao.save(Mockito.anyLong(), Mockito.anyInt(), Mockito.any()))
                .thenThrow(new DataIntegrityViolationException("duplicate rent_id"));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(AlreadyReviewedException.class,
                () -> reviewService.createReview(1L, 5, null, null));
    }

    @Test
    public void testCreateReviewWhenRentNotFoundReturnsException() {
        // 1. Arrange
        Mockito.when(rentService.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(RentNotFoundException.class,
                () -> reviewService.createReview(1L, 5, null, null));
    }

    @Test
    public void testReplyToReviewWhenValidReturnsReview() {
        // 1. Arrange
        final Review review = Mockito.mock(Review.class);
        Mockito.when(review.getId()).thenReturn(REVIEW_ID);
        Mockito.when(review.hasReply()).thenReturn(false);

        Mockito.when(reviewDao.findByRentId(RENT_ID)).thenReturn(Optional.of(review));
        Mockito.when(reviewDao.addReply(Mockito.eq(REVIEW_ID), Mockito.eq(REPLY), Mockito.any()))
               .thenReturn(true);

        // 2. Exercise
        final Review result = reviewService.replyToReview(RENT_ID, REPLY);

        // 3. Assert
        Assertions.assertNotNull(result);
    }

    @Test
    public void testReplyToReviewWhenConcurrentDuplicateThrowsReviewAlreadyRepliedException() {
        // 1. Arrange
        final Review review = Mockito.mock(Review.class);
        Mockito.when(review.getId()).thenReturn(REVIEW_ID);
        Mockito.when(review.hasReply()).thenReturn(false);

        Mockito.when(reviewDao.findByRentId(RENT_ID)).thenReturn(Optional.of(review));
        Mockito.when(reviewDao.addReply(Mockito.eq(REVIEW_ID), Mockito.eq(REPLY), Mockito.any()))
               .thenReturn(false);

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ReviewAlreadyRepliedException.class,
                () -> reviewService.replyToReview(RENT_ID, REPLY));
    }

    @Test
    public void testReplyToReviewWhenNoReviewThrowsResourceNotFoundException() {
        // 1. Arrange
        Mockito.when(reviewDao.findByRentId(RENT_ID)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> reviewService.replyToReview(RENT_ID, REPLY));
    }

    @Test
    public void testReplyToReviewWhenAlreadyRepliedThrowsReviewAlreadyRepliedException() {
        // 1. Arrange
        final Review review = Mockito.mock(Review.class);
        Mockito.when(review.hasReply()).thenReturn(true);
        Mockito.when(reviewDao.findByRentId(RENT_ID)).thenReturn(Optional.of(review));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ReviewAlreadyRepliedException.class,
                () -> reviewService.replyToReview(RENT_ID, REPLY));
    }

    @Test
    public void testGetRatingSummariesWhenSomeProductsHaveNoReviewsDefaultsThemToZero() {
        // 1. Arrange — DAO returns a summary only for the reviewed product; the service must add the
        // unreviewed product to the result defaulted to (0.0, 0), so the caller never sees a missing key.
        final Long reviewedId   = 1L;
        final Long unreviewedId = 2L;
        final RatingSummary reviewedSummary = new RatingSummary(4.0, 3L);
        Mockito.when(reviewDao.findRatingSummariesByProductIds(List.of(reviewedId, unreviewedId)))
                .thenReturn(Map.of(reviewedId, reviewedSummary));

        // 2. Exercise
        final Map<Long, RatingSummary> result =
                reviewService.getRatingSummaries(List.of(reviewedId, unreviewedId));

        // 3. Assert — both ids present; reviewed keeps its value, unreviewed defaulted to (0.0, 0).
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(reviewedSummary, result.get(reviewedId));
        Assertions.assertEquals(new RatingSummary(0.0, 0L), result.get(unreviewedId));
    }

    @Test
    public void testGetRatingSummariesWhenInputEmptyReturnsEmptyMap() {
        // 1. Arrange — empty input short-circuits before hitting the DAO.

        // 2. Exercise
        final Map<Long, RatingSummary> result = reviewService.getRatingSummaries(Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // -------------------------------------------------------------------------
    // getReviewViewsByProduct
    // -------------------------------------------------------------------------

    @Test
    public void testGetReviewViewsByProductWhenHasReviewsReturnsMappedViews() {
        // 1. Arrange
        final Review review = buildReview(4);
        final Page<Review> page = new Page<>(List.of(review), 1, 5, 1L);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(page);

        // 2. Exercise
        final Page<ReviewView> result = reviewService.getReviewViewsByProduct(10L, 1);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        final ReviewView view = result.getContent().get(0);
        Assertions.assertEquals(4, view.getRating());
        Assertions.assertEquals("[COMMENT]", view.getComment());
        Assertions.assertTrue(view.getImageIds().isEmpty());
    }

    // -------------------------------------------------------------------------
    // findReviewViewByRentId
    // -------------------------------------------------------------------------

    @Test
    public void testFindReviewViewByRentIdWhenExistsReturnsMappedView() {
        // 1. Arrange
        final Review review = buildReview(4);
        Mockito.when(reviewDao.findByRentId(RENT_ID)).thenReturn(Optional.of(review));

        // 2. Exercise
        final Optional<ReviewView> result = reviewService.findReviewViewByRentId(RENT_ID);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(4, result.get().getRating());
        Assertions.assertEquals("[COMMENT]", result.get().getComment());
    }

    // -------------------------------------------------------------------------
    // isReviewWindowOpen
    // -------------------------------------------------------------------------

    @Test
    public void testIsReviewWindowOpenWhenReturnPendingReturnsFalse() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURN_PENDING);
        Mockito.when(rentService.findById(RENT_ID)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = reviewService.isReviewWindowOpen(RENT_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsReviewWindowOpenWhenReturnedReturnsTrue() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rentService.findById(RENT_ID)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = reviewService.isReviewWindowOpen(RENT_ID);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsReviewWindowOpenWhenNonReviewableStatusReturnsFalse() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rentService.findById(RENT_ID)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = reviewService.isReviewWindowOpen(RENT_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsReviewWindowOpenWhenRentNotFoundReturnsFalse() {
        // 1. Arrange
        Mockito.when(rentService.findById(RENT_ID)).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = reviewService.isReviewWindowOpen(RENT_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // -------------------------------------------------------------------------
    // findReviewableRentIds
    // -------------------------------------------------------------------------

    @Test
    public void testFindReviewableRentIdsWhenNullListReturnsEmptySet() {
        // 1. Arrange — null input short-circuits before filtering or hitting the DAO.

        // 2. Exercise
        final Set<Long> result = reviewService.findReviewableRentIds(USER_ID, null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindReviewableRentIdsWhenEmptyListReturnsEmptySet() {
        // 1. Arrange — empty input short-circuits before filtering or hitting the DAO.

        // 2. Exercise
        final Set<Long> result = reviewService.findReviewableRentIds(USER_ID, Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindReviewableRentIdsWhenNoReviewableStatusReturnsEmptySet() {
        // 1. Arrange — APPROVED is not a reviewable status; candidateIds stays empty so the DAO is never called.
        final RentData rd = buildRentData(RENT_ID_A, RentStatus.APPROVED);

        // 2. Exercise
        final Set<Long> result = reviewService.findReviewableRentIds(USER_ID, List.of(rd));

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindReviewableRentIdsWhenNoneReviewedReturnsAllCandidates() {
        // 1. Arrange
        final RentData rdA = buildRentData(RENT_ID_A, RentStatus.RETURNED);
        final RentData rdB = buildRentData(RENT_ID_B, RentStatus.RETURNED);
        Mockito.when(reviewDao.findReviewedRentIds(Mockito.eq(USER_ID), Mockito.anyCollection()))
                .thenReturn(Collections.emptySet());

        // 2. Exercise
        final Set<Long> result = reviewService.findReviewableRentIds(USER_ID, List.of(rdA, rdB));

        // 3. Assert
        Assertions.assertEquals(Set.of(RENT_ID_A, RENT_ID_B), result);
    }

    @Test
    public void testFindReviewableRentIdsWhenAllAlreadyReviewedReturnsEmptySet() {
        // 1. Arrange
        final RentData rdA = buildRentData(RENT_ID_A, RentStatus.RETURNED);
        Mockito.when(reviewDao.findReviewedRentIds(Mockito.eq(USER_ID), Mockito.anyCollection()))
                .thenReturn(Set.of(RENT_ID_A));

        // 2. Exercise
        final Set<Long> result = reviewService.findReviewableRentIds(USER_ID, List.of(rdA));

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindReviewableRentIdsFiltersOutAlreadyReviewed() {
        // 1. Arrange
        final RentData rdA = buildRentData(RENT_ID_A, RentStatus.RETURNED);
        final RentData rdB = buildRentData(RENT_ID_B, RentStatus.RETURNED);
        Mockito.when(reviewDao.findReviewedRentIds(Mockito.eq(USER_ID), Mockito.anyCollection()))
                .thenReturn(Set.of(RENT_ID_A));

        // 2. Exercise
        final Set<Long> result = reviewService.findReviewableRentIds(USER_ID, List.of(rdA, rdB));

        // 3. Assert
        Assertions.assertEquals(Set.of(RENT_ID_B), result);
    }

    @Test
    public void testFindReviewableRentIdsWhenMixedStatusesAndSomeReviewedReturnsOnlyUnreviewedReviewable() {
        // 1. Arrange — RENT_A: non-reviewable status (excluded before DAO call);
        //              RENT_B: reviewable and already reviewed; RENT_C: reviewable and not reviewed.
        final RentData rdA = buildRentData(RENT_ID_A, RentStatus.APPROVED);
        final RentData rdB = buildRentData(RENT_ID_B, RentStatus.RETURNED);
        final RentData rdC = buildRentData(RENT_ID_C, RentStatus.RETURNED);
        Mockito.when(reviewDao.findReviewedRentIds(Mockito.eq(USER_ID), Mockito.anyCollection()))
                .thenReturn(Set.of(RENT_ID_B));

        // 2. Exercise
        final Set<Long> result = reviewService.findReviewableRentIds(USER_ID, List.of(rdA, rdB, rdC));

        // 3. Assert
        Assertions.assertEquals(Set.of(RENT_ID_C), result);
    }
}
