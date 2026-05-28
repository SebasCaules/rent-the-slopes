package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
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

import javax.sql.DataSource;
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ReviewJpaDaoTest {

    private static final String REVIEWS_TABLE = "reviews";

    private static final Long POPULATOR_REVIEWED_PRODUCT_ID = 1L;
    private static final Long POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID = 2L;
    private static final Long POPULATOR_ALREADY_REVIEWED_PRODUCT_ID = 15L;
    private static final Long POPULATOR_ELIGIBLE_PRODUCT_ID = 16L;
    private static final Long POPULATOR_REVIEW_ID_1 = 1L;
    private static final Long POPULATOR_REVIEW_ID_2 = 2L;
    private static final Long POPULATOR_REVIEW_ID_3 = 3L;
    private static final Long POPULATOR_REVIEWER_ID = 2L;
    private static final Long POPULATOR_RENTER_B_ID = 3L;
    private static final Long POPULATOR_USER_WITHOUT_TARGET_RENT_ID = 10L;
    private static final Long POPULATOR_SAVE_RENT_ID = 4L;
    private static final Long POPULATOR_RENT_ID_WITH_REVIEW = 1L;
    private static final Long POPULATOR_RENT_ID_WITHOUT_REVIEW = 4L;
    private static final int POPULATOR_REVIEW_1_RATING = 3;
    private static final String POPULATOR_REVIEW_1_COMMENT = "[COMMENT_1]";
    private static final Long POPULATOR_DUPLICATE_RENT_ID = 1L;
    private static final Long POPULATOR_ELIGIBLE_RENT_ID = 26L;
    private static final Long POPULATOR_ALREADY_REVIEWED_RENT_ID = 27L;
    private static final Long POPULATOR_APPROVED_RENT_ID = 7L;
    private static final Long POPULATOR_PAYMENT_ACCEPTED_RENT_ID = 8L;
    private static final int PAGE_SIZE = 2;
    private static final String COMMENT = "[COMMENT]";

    @Autowired
    private ReviewDao reviewDao;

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
    public void testFindByProductIdWhenSecondPageHasMatchesButTotalLessThanOrEqualToPageSizeReturnsEmptyContent() {
        // 1. Arrange
        final Long productId = POPULATOR_ALREADY_REVIEWED_PRODUCT_ID;
        final int pageNumber = 2;
        final List<Long> expectedReviewIds = List.of();

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedReviewIds, result.getContent().stream().map(Review::getId).toList());
        Assertions.assertTrue(result.hasPreviousPage());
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
    public void testFindByRentIdWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID_WITHOUT_REVIEW;

        // 2. Exercise
        final Optional<Review> result = reviewDao.findByRentId(rentId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindAverageRatingByProductIdWhenProductHasReviewsReturnsAverageRating() {
        // 1. Arrange
        final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;

        // 2. Exercise
        final Optional<Double> result = reviewDao.findAverageRatingByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(4.0, result.get(), 0.001);
    }

    @Test
    public void testFindAverageRatingByProductIdWhenProductHasNoReviewsReturnsEmptyOptional() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID;

        // 2. Exercise
        final Optional<Double> result = reviewDao.findAverageRatingByProductId(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testSaveReturnsReview() {
        // 1. Arrange
        final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;
        final Long reviewerId = POPULATOR_REVIEWER_ID;
        final Long rentId = POPULATOR_SAVE_RENT_ID;
        final int rating = 5;
        final String comment = COMMENT;

        // 2. Exercise
        final Review result = reviewDao.save(rentId, rating, comment);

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
        final Long userId = POPULATOR_USER_WITHOUT_TARGET_RENT_ID;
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
}
