package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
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
public class ReviewJdbcDaoTest {

    private static final String REVIEWS_TABLE = "reviews";

    private static final long POPULATOR_REVIEWED_PRODUCT_ID = 1L;
    private static final long POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID = 2L;
    private static final long POPULATOR_ALREADY_REVIEWED_PRODUCT_ID = 17L;
    private static final long POPULATOR_ELIGIBLE_PRODUCT_ID = 18L;
    private static final long POPULATOR_REVIEW_ID_1 = 1L;
    private static final long POPULATOR_REVIEW_ID_2 = 2L;
    private static final long POPULATOR_REVIEW_ID_3 = 3L;
    private static final long POPULATOR_REVIEWER_ID = 2L;
    private static final long POPULATOR_RENTER_B_ID = 3L;
    private static final long POPULATOR_PROVIDER_2_ID = 4L;
    private static final long POPULATOR_USER_WITHOUT_TARGET_RENT_ID = 10L;
    private static final long POPULATOR_SAVE_RENT_ID = 4L;
    private static final long POPULATOR_DUPLICATE_RENT_ID = 1L;
    private static final long POPULATOR_ELIGIBLE_RENT_ID = 17L;
    private static final int PAGE_SIZE = 2;
    private static final int FIRST_PAGE = 1;
    private static final int SECOND_PAGE = 2;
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
        final int pageNumber = FIRST_PAGE;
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
        final int pageNumber = FIRST_PAGE;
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
        final int pageNumber = SECOND_PAGE;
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
        final int pageNumber = SECOND_PAGE;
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
    public void testFindAverageRatingByProductIdWhenProductHasReviews() {
        // 1. Arrange
        final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;

        // 2. Exercise
        final Optional<Double> result = reviewDao.findAverageRatingByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(4.0, result.get(), 0.001);
    }

    @Test
    public void testFindAverageRatingByProductIdWhenProductHasNoReviews() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID;

        // 2. Exercise
        final Optional<Double> result = reviewDao.findAverageRatingByProductId(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testSave() {
        // 1. Arrange
        final Long productId = POPULATOR_REVIEWED_PRODUCT_ID;
        final Long reviewerId = POPULATOR_REVIEWER_ID;
        final Long rentId = POPULATOR_SAVE_RENT_ID;
        final int rating = 5;
        final String comment = COMMENT;

        // 2. Exercise
        final Review result = reviewDao.save(productId, reviewerId, rentId, rating, comment);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(rentId, result.getRentId());
        Assertions.assertEquals(rating, result.getRating());
        Assertions.assertEquals(comment, result.getComment());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REVIEWS_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND reviewer_id = " + reviewerId
                        + " AND rent_id = " + rentId
                        + " AND rating = " + rating
                        + " AND comment = " + sqlString(comment)));
    }

    @Test
    public void testFindEligibleRentForReviewWhenEligibleReturnsRentId() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_B_ID;
        final Long productId = POPULATOR_ELIGIBLE_PRODUCT_ID;

        // 2. Exercise
        final Optional<Long> result = reviewDao.findEligibleRentForReview(userId, productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(POPULATOR_ELIGIBLE_RENT_ID, result.get());
    }

    @Test
    public void testFindEligibleRentForReviewWhenAlreadyReviewedReturnsEmpty() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_B_ID;
        final Long productId = POPULATOR_ALREADY_REVIEWED_PRODUCT_ID;

        // 2. Exercise
        final Optional<Long> result = reviewDao.findEligibleRentForReview(userId, productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindEligibleRentForReviewWhenUserHasNotRentedReturnsEmpty() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_WITHOUT_TARGET_RENT_ID;
        final Long productId = POPULATOR_ELIGIBLE_PRODUCT_ID;

        // 2. Exercise
        final Optional<Long> result = reviewDao.findEligibleRentForReview(userId, productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindEligibleRentForReviewWhenUserIsProviderReturnsEmpty() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_2_ID;
        final Long productId = POPULATOR_ELIGIBLE_PRODUCT_ID;

        // 2. Exercise
        final Optional<Long> result = reviewDao.findEligibleRentForReview(userId, productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindEligibleRentForReviewWhenRentNotCompletedReturnsEmpty() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_B_ID;
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REVIEWS_ID;

        // 2. Exercise
        final Optional<Long> result = reviewDao.findEligibleRentForReview(userId, productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }
}
