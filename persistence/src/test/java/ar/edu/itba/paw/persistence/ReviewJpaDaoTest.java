package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.RatingSummary;
import ar.edu.itba.paw.models.Review;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ReviewJpaDaoTest {

    private static final String REVIEWS_TABLE       = "reviews";
    private static final String REVIEW_IMAGES_TABLE = "review_images";

    // ── Test infrastructure (not from populator) ─────────────────────────────
    private static final int    PAGE_SIZE             = 2;
    private static final String COMMENT               = "[COMMENT]";
    private static final double RATING_DELTA          = 0.0001;
    private static final Long   NON_EXISTENT_PRODUCT_ID = -1L;

    // ── Products ──────────────────────────────────────────────────────────────
    private static final Long POPULATOR_REVIEWED_PRODUCT_ID      = 1L;
    private static final Long POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID = 2L;
    private static final Long POPULATOR_PRODUCT_WITH_ONE_REVIEW_ID = 15L;

    // ── Reviews ───────────────────────────────────────────────────────────────
    private static final Long POPULATOR_REVIEW_ID_1            = 1L;
    private static final Long POPULATOR_REVIEW_ID_2            = 2L;
    private static final Long POPULATOR_REVIEW_ID_3            = 3L;
    private static final Long POPULATOR_REVIEW_ID_4            = 4L;  // review for rent 11 (product 15)
    private static final Long POPULATOR_REVIEW_ID_WITH_REPLY   = 5L;

    // ── Users ─────────────────────────────────────────────────────────────────
    private static final Long POPULATOR_RENTER_A_ID            = 2L;
    private static final Long POPULATOR_RENTER_B_ID            = 3L;
    private static final Long POPULATOR_UNRELATED_USER_ID      = 10L;
    private static final Long POPULATOR_RENTER_RETURN_PENDING_ID = 4L;

    // ── Rents ─────────────────────────────────────────────────────────────────
    private static final Long POPULATOR_RENT_ID_WITH_REVIEW       = 1L;
    private static final Long POPULATOR_RENT_ID_WITH_REVIEW_2     = 2L;
    private static final Long POPULATOR_RENT_ID_WITH_REVIEW_3     = 3L;
    private static final Long POPULATOR_RENT_ID_WITHOUT_REVIEW    = 4L;
    private static final Long POPULATOR_APPROVED_RENT_ID          = 7L;
    private static final Long POPULATOR_PAYMENT_ACCEPTED_RENT_ID  = 8L;
    private static final Long POPULATOR_ELIGIBLE_RENT_ID          = 26L;
    private static final Long POPULATOR_ALREADY_REVIEWED_RENT_ID  = 27L;
    private static final Long POPULATOR_RENT_ID_RETURN_PENDING    = 29L;

    // ── Images ────────────────────────────────────────────────────────────────
    private static final Long POPULATOR_REVIEW_1_IMAGE_ID_1 = 5L;
    private static final Long POPULATOR_REVIEW_1_IMAGE_ID_2 = 6L;
    private static final Long POPULATOR_FREE_IMAGE_ID_1     = 1L;
    private static final Long POPULATOR_FREE_IMAGE_ID_2     = 4L;

    // ── Expected values from populator ────────────────────────────────────────
    private static final int    POPULATOR_REVIEW_1_RATING  = 3;
    private static final String POPULATOR_REVIEW_1_COMMENT = "[COMMENT_1]";
    private static final double PRODUCT_1_AVG_RATING       = 4.0;
    private static final long   PRODUCT_1_REVIEW_COUNT     = 3L;

    @Autowired
    private ReviewDao reviewDao;

    @PersistenceContext
    private EntityManager em;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    @Test
    public void testFindByProductIdWhenFirstPageHasNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID;
        final int pageNumber = 1;
        final List<Long> expectedReviewIds = List.of();

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(expectedReviewIds, result.getContent().stream().map(Review::getId).toList());
    }

    @Test
    public void testFindByProductIdWhenFirstPageHasMatchesReturnsContent() {
        // 1. Arrange
        final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;
        final int pageNumber = 1;
        final List<Long> expectedReviewIds = List.of(POPULATOR_REVIEW_ID_2, POPULATOR_REVIEW_ID_3);

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(expectedReviewIds, result.getContent().stream().map(Review::getId).toList());
        Assertions.assertTrue(result.hasNextPage());
    }

    @Test
    public void testFindByProductIdWhenSecondPageHasMatchesAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange
        final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;
        final int pageNumber = 2;
        final List<Long> expectedReviewIds = List.of(POPULATOR_REVIEW_ID_1);

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(expectedReviewIds, result.getContent().stream().map(Review::getId).toList());
        Assertions.assertTrue(result.hasPreviousPage());
    }

    @Test
    public void testFindByProductIdWhenSecondPageButTotalLessThanOrEqualToPageSizeClampsToLastPage() {
        // 1. Arrange — product 15 has a single review (id 4); page 2 is out of range, so the DAO clamps
        // to the last page (1) and returns its content instead of an empty ghost page.
        final Long productId = POPULATOR_PRODUCT_WITH_ONE_REVIEW_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final List<Long> expectedReviewIds = List.of(POPULATOR_REVIEW_ID_4);

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedReviewIds, result.getContent().stream().map(Review::getId).toList());
        Assertions.assertFalse(result.hasPreviousPage());
    }

    @Test
    public void testFindByRentIdWhenExistsReturnsReview() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID_WITH_REVIEW;

        // 2. Exercise
        final Optional<Review> result = reviewDao.findByRentId(rentId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(POPULATOR_REVIEW_ID_1, result.get().getId());
        Assertions.assertEquals(rentId, result.get().getRentId());
        Assertions.assertEquals(POPULATOR_REVIEWED_PRODUCT_ID, result.get().getProductId());
        Assertions.assertEquals(POPULATOR_REVIEW_1_RATING, result.get().getRating());
        Assertions.assertEquals(POPULATOR_REVIEW_1_COMMENT, result.get().getComment());
    }

    @Test
    public void testFindByRentIdWhenReviewHasImagesReturnsOrderedImages() {
        // 1. Arrange — review 1 (rent 1) has photos image 5 (position 1) and image 6 (position 2)
        final Long rentId = POPULATOR_RENT_ID_WITH_REVIEW;
        final List<Long> expectedImageIds = List.of(POPULATOR_REVIEW_1_IMAGE_ID_1, POPULATOR_REVIEW_1_IMAGE_ID_2);

        // 2. Exercise
        final Optional<Review> result = reviewDao.findByRentId(rentId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(expectedImageIds, result.get().getImageIds());
    }

    @Test
    public void testFindByProductIdInitializesReviewImages() {
        // 1. Arrange — product 1, page 2 returns review 1 (the only one with photos: 5, 6)
        final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;
        final int pageNumber = 2;
        final List<Long> expectedImageIds = List.of(POPULATOR_REVIEW_1_IMAGE_ID_1, POPULATOR_REVIEW_1_IMAGE_ID_2);

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(List.of(POPULATOR_REVIEW_ID_1),
                result.getContent().stream().map(Review::getId).toList());
        Assertions.assertEquals(expectedImageIds, result.getContent().get(0).getImageIds());
    }

    @Test
    public void testAddImagesPersistsReviewImagesWithPositions() {
        // 1. Arrange — review 2 has no photos yet
        final Long reviewId = POPULATOR_REVIEW_ID_2;
        final Review review = em.find(Review.class, reviewId);

        // 2. Exercise — write-once association via the entity mapping
        review.addImages(List.of(
                em.getReference(Image.class, POPULATOR_FREE_IMAGE_ID_1),
                em.getReference(Image.class, POPULATOR_FREE_IMAGE_ID_2)));
        em.flush();

        // 3. Assert — both join rows persisted with 1-based positions in insertion order
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REVIEW_IMAGES_TABLE,
                "review_id = " + reviewId + " AND image_id = " + POPULATOR_FREE_IMAGE_ID_1 + " AND position = 1"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REVIEW_IMAGES_TABLE,
                "review_id = " + reviewId + " AND image_id = " + POPULATOR_FREE_IMAGE_ID_2 + " AND position = 2"));
    }

    @Test
    public void testFindByRentIdWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID_WITHOUT_REVIEW;

        // 2. Exercise
        final Optional<Review> result = reviewDao.findByRentId(rentId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testSaveReturnsReview() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID_WITHOUT_REVIEW;
        final int rating = 5;
        final String comment = COMMENT;

        // 2. Exercise
        final Review result = reviewDao.save(rentId, rating, comment);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(rentId, result.getRentId());
        Assertions.assertEquals(rating, result.getRating());
        Assertions.assertEquals(comment, result.getComment());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REVIEWS_TABLE,
                "id = " + result.getId()
                        + " AND rent_id = " + rentId
                        + " AND rating = " + rating
                        + " AND comment = " + sqlString(comment)));
    }

    @Test
    public void testIsEligibleForReviewWhenEligibleReturnsTrue() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_B_ID;
        final Long rentId = POPULATOR_ELIGIBLE_RENT_ID;

        // 2. Exercise
        final boolean result = reviewDao.isEligibleForReview(userId, rentId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsEligibleForReviewWhenAlreadyReviewedReturnsFalse() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_B_ID;
        final Long rentId = POPULATOR_ALREADY_REVIEWED_RENT_ID;

        // 2. Exercise
        final boolean result = reviewDao.isEligibleForReview(userId, rentId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsEligibleForReviewWhenNotRenterReturnsFalse() {
        // 1. Arrange
        final Long userId = POPULATOR_UNRELATED_USER_ID;
        final Long rentId = POPULATOR_ELIGIBLE_RENT_ID;

        // 2. Exercise
        final boolean result = reviewDao.isEligibleForReview(userId, rentId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsEligibleForReviewWhenStatusApprovedReturnsFalse() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_B_ID;
        final Long rentId = POPULATOR_APPROVED_RENT_ID;

        // 2. Exercise
        final boolean result = reviewDao.isEligibleForReview(userId, rentId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsEligibleForReviewWhenStatusPaymentAcceptedReturnsFalse() {
        // 1. Arrange — review is gated on the return flow: PAYMENT_ACCEPTED is not enough.
        final Long userId = POPULATOR_RENTER_B_ID;
        final Long rentId = POPULATOR_PAYMENT_ACCEPTED_RENT_ID;

        // 2. Exercise
        final boolean result = reviewDao.isEligibleForReview(userId, rentId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsEligibleForReviewWhenStatusReturnPendingReturnsFalse() {
        // 1. Arrange — rent 29 is RETURN_PENDING; only RETURNED qualifies for review
        final Long userId = POPULATOR_RENTER_RETURN_PENDING_ID;
        final Long rentId = POPULATOR_RENT_ID_RETURN_PENDING;

        // 2. Exercise
        final boolean result = reviewDao.isEligibleForReview(userId, rentId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testCountByProductIdWhenHasReviewsReturnsCount() {
        // 1. Arrange — product 1 has reviews 1, 2, 3
        final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;

        // 2. Exercise
        final long result = reviewDao.countByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(3L, result);
    }

    @Test
    public void testCountByProductIdWhenNoReviewsReturnsZero() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID;

        // 2. Exercise
        final long result = reviewDao.countByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(0L, result);
    }

    @Test
    public void testFindRatingSummariesByProductIdsWhenProductHasReviewsReturnsAvgAndCount() {
        // 1. Arrange — product 1 has reviews 1/2/3 (ratings 3/5/4): avg 4.0, count 3.
        final List<Long> productIds = List.of(POPULATOR_REVIEWED_PRODUCT_ID);

        // 2. Exercise
        final Map<Long, RatingSummary> result = reviewDao.findRatingSummariesByProductIds(productIds);

        // 3. Assert
        final RatingSummary summary = result.get(POPULATOR_REVIEWED_PRODUCT_ID);
        Assertions.assertNotNull(summary);
        Assertions.assertEquals(PRODUCT_1_AVG_RATING, summary.getAverage(), RATING_DELTA);
        Assertions.assertEquals(PRODUCT_1_REVIEW_COUNT, summary.getCount());
    }

    @Test
    public void testFindRatingSummariesByProductIdsWhenBatchMixesReviewedAndUnreviewedReturnsOnlyReviewed() {
        // 1. Arrange — product 1 has reviews, product 2 has none. Unreviewed products are absent from
        // the map (the service layer defaults them to (0.0, 0)).
        final List<Long> productIds = List.of(
                POPULATOR_REVIEWED_PRODUCT_ID, POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID);

        // 2. Exercise
        final Map<Long, RatingSummary> result = reviewDao.findRatingSummariesByProductIds(productIds);

        // 3. Assert — exactly one entry (product 1); product 2 (no reviews) is not a key.
        Assertions.assertEquals(1, result.size());
        Assertions.assertTrue(result.containsKey(POPULATOR_REVIEWED_PRODUCT_ID));
        Assertions.assertFalse(result.containsKey(POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID));
        final RatingSummary summary = result.get(POPULATOR_REVIEWED_PRODUCT_ID);
        Assertions.assertEquals(PRODUCT_1_AVG_RATING, summary.getAverage(), RATING_DELTA);
        Assertions.assertEquals(PRODUCT_1_REVIEW_COUNT, summary.getCount());
    }

    @Test
    public void testFindRatingSummariesByProductIdsWhenNoneMatchReturnsEmptyMap() {
        // 1. Arrange — a non-existent product id has no reviews.
        final List<Long> productIds = List.of(NON_EXISTENT_PRODUCT_ID);

        // 2. Exercise
        final Map<Long, RatingSummary> result = reviewDao.findRatingSummariesByProductIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testAddReplyWhenReviewExistsPersistsReply() {
        // 1. Arrange
        final Long reviewId = POPULATOR_REVIEW_ID_1;
        final String reply = "[REPLY]";
        final LocalDateTime repliedAt = LocalDateTime.of(2025, 6, 1, 10, 0);

        // 2. Exercise
        final boolean result = reviewDao.addReply(reviewId, reply, repliedAt);
        em.flush();

        // 3. Assert
        Assertions.assertTrue(result);
        Assertions.assertEquals(1,
                JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REVIEWS_TABLE,
                        "id = " + reviewId
                        + " AND reply = " + sqlString(reply)
                        + " AND reply_created_at = '2025-06-01 10:00:00'"));
    }

    @Test
    public void testAddReplyWhenAlreadyHasReplyReturnsFalse() {
        // 1. Arrange
        final Long reviewId = POPULATOR_REVIEW_ID_WITH_REPLY;
        final String newReply = "[NEW_REPLY]";
        final LocalDateTime repliedAt = LocalDateTime.of(2025, 6, 1, 10, 0);

        // 2. Exercise
        final boolean result = reviewDao.addReply(reviewId, newReply, repliedAt);

        // 3. Assert
        Assertions.assertFalse(result);
        Assertions.assertEquals(0,
                JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REVIEWS_TABLE,
                        "id = " + reviewId + " AND reply = " + sqlString(newReply)));
    }

    @Test
    public void testFindByRentIdWhenReviewHasReplyReturnsReply() {
        // 1. Arrange
        final Long rentId = POPULATOR_ALREADY_REVIEWED_RENT_ID;

        // 2. Exercise
        final Optional<Review> result = reviewDao.findByRentId(rentId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals("[REPLY_5]", result.get().getReply());
        Assertions.assertNotNull(result.get().getReplyCreatedAt());
        Assertions.assertTrue(result.get().hasReply());
    }

    @Test
    public void testFindByRentIdWhenReviewHasNoReplyReturnsNullReply() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID_WITH_REVIEW;

        // 2. Exercise
        final Optional<Review> result = reviewDao.findByRentId(rentId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertNull(result.get().getReply());
        Assertions.assertFalse(result.get().hasReply());
    }

    @Test
    public void testFindReviewedRentIdsWhenSomeRentsReviewedReturnsSubset() {
        // 1. Arrange — renter A has reviews for rents 1/2/3 but not for rent 4
        final Long userId = POPULATOR_RENTER_A_ID;
        final Collection<Long> rentIds = List.of(
                POPULATOR_RENT_ID_WITH_REVIEW,
                POPULATOR_RENT_ID_WITH_REVIEW_2,
                POPULATOR_RENT_ID_WITH_REVIEW_3,
                POPULATOR_RENT_ID_WITHOUT_REVIEW);

        // 2. Exercise
        final Set<Long> result = reviewDao.findReviewedRentIds(userId, rentIds);

        // 3. Assert
        Assertions.assertEquals(Set.of(
                POPULATOR_RENT_ID_WITH_REVIEW,
                POPULATOR_RENT_ID_WITH_REVIEW_2,
                POPULATOR_RENT_ID_WITH_REVIEW_3), result);
    }

    @Test
    public void testFindReviewedRentIdsWhenNoneReviewedReturnsEmptySet() {
        // 1. Arrange — renter B has no review for rent 26
        final Long userId = POPULATOR_RENTER_B_ID;
        final Collection<Long> rentIds = List.of(POPULATOR_ELIGIBLE_RENT_ID);

        // 2. Exercise
        final Set<Long> result = reviewDao.findReviewedRentIds(userId, rentIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }
}
