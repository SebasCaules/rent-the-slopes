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
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ReviewJdbcDaoTest {

    @Autowired
    private ReviewDao reviewDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private Long insertUser(final String email) {
        jdbcTemplate.update(
                "INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "[NAME]", "[SURNAME]", email, "[PASSWORD]");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private Long insertProduct(final Long providerId) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category, status)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, "[TITLE]", "[DESCRIPTION]", "BARILOCHE", "NEW", "M", "[BRAND]", "MEN", "JACKET", "ACTIVE");
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    private Long insertBlock(final Long productId) {
        jdbcTemplate.update(
                "INSERT INTO blocks (block_from, block_to, product_id) VALUES ('2025-01-01', '2025-01-10', ?)",
                productId);
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM blocks", Long.class);
    }

    private Long insertRent(final Long productId, final Long blockId, final Long renterId) {
        return insertRentWithStatus(productId, blockId, renterId, "PAYMENT_ACCEPTED");
    }

    private Long insertRentWithStatus(final Long productId, final Long blockId, final Long renterId,
                                      final String status) {
        jdbcTemplate.update(
                "INSERT INTO rents (product_id, block_id, renter_id, status, total_price, currency)"
                + " VALUES (?, ?, ?, ?, ?, ?)",
                productId, blockId, renterId, status, 1000.00, "ARS");
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM rents", Long.class);
    }

    private Long insertReview(final Long productId, final Long reviewerId, final Long rentId,
                              final int rating, final String comment) {
        jdbcTemplate.update(
                "INSERT INTO reviews (product_id, reviewer_id, rent_id, rating, comment) VALUES (?, ?, ?, ?, ?)",
                productId, reviewerId, rentId, rating, comment);
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM reviews", Long.class);
    }

    @Test
    public void testFindByProductIdWhenNoReviews() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long productId = insertProduct(providerId);

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, 1, 5);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByProductIdWhenOneReview() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long reviewerId = insertUser("[EMAIL_REVIEWER]@example.com");
        final Long productId = insertProduct(providerId);
        final Long blockId = insertBlock(productId);
        final Long rentId = insertRent(productId, blockId, reviewerId);
        insertReview(productId, reviewerId, rentId, 4, "[COMMENT]");

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, 1, 5);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(4, result.getContent().get(0).getRating());
        Assertions.assertEquals("[NAME]", result.getContent().get(0).getReviewer().getName());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "reviews"));
    }

    @Test
    public void testFindByProductIdOrderIsNewestFirst() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long reviewerId1 = insertUser("[EMAIL_R1]@example.com");
        final Long reviewerId2 = insertUser("[EMAIL_R2]@example.com");
        final Long productId = insertProduct(providerId);
        final Long blockId1 = insertBlock(productId);
        final Long blockId2 = insertBlock(productId);
        final Long rentId1 = insertRent(productId, blockId1, reviewerId1);
        final Long rentId2 = insertRent(productId, blockId2, reviewerId2);
        jdbcTemplate.update(
                "INSERT INTO reviews (product_id, reviewer_id, rent_id, rating, created_at) VALUES (?, ?, ?, ?, ?)",
                productId, reviewerId1, rentId1, 3, "2024-01-01 10:00:00");
        jdbcTemplate.update(
                "INSERT INTO reviews (product_id, reviewer_id, rent_id, rating, created_at) VALUES (?, ?, ?, ?, ?)",
                productId, reviewerId2, rentId2, 5, "2024-06-01 10:00:00");

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, 1, 5);

        // 3. Assert
        Assertions.assertEquals(5, result.getContent().get(0).getRating());
        Assertions.assertEquals(3, result.getContent().get(1).getRating());
    }

    @Test
    public void testFindByProductIdPaginationFirstPage() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long productId = insertProduct(providerId);
        for (int i = 0; i < 6; i++) {
            final Long reviewerId = insertUser("[EMAIL_R" + i + "]@example.com");
            final Long blockId = insertBlock(productId);
            final Long rentId = insertRent(productId, blockId, reviewerId);
            insertReview(productId, reviewerId, rentId, 4, null);
        }

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, 1, 5);

        // 3. Assert
        Assertions.assertEquals(6L, result.getTotalCount());
        Assertions.assertEquals(5, result.getContent().size());
        Assertions.assertTrue(result.hasNextPage());
    }

    @Test
    public void testFindByProductIdPaginationSecondPage() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long productId = insertProduct(providerId);
        for (int i = 0; i < 6; i++) {
            final Long reviewerId = insertUser("[EMAIL_R" + i + "]@example.com");
            final Long blockId = insertBlock(productId);
            final Long rentId = insertRent(productId, blockId, reviewerId);
            insertReview(productId, reviewerId, rentId, 4, null);
        }

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId, 2, 5);

        // 3. Assert
        Assertions.assertEquals(6L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertTrue(result.hasPreviousPage());
    }

    @Test
    public void testFindByProductIdReturnsOnlyForProduct() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long reviewerId = insertUser("[EMAIL_REVIEWER]@example.com");
        final Long productId1 = insertProduct(providerId);
        final Long productId2 = insertProduct(providerId);
        final Long blockId1 = insertBlock(productId1);
        final Long rentId1 = insertRent(productId1, blockId1, reviewerId);
        insertReview(productId1, reviewerId, rentId1, 5, null);

        // 2. Exercise
        final Page<Review> result = reviewDao.findByProductId(productId2, 1, 5);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindAverageRatingWhenNoReviews() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long productId = insertProduct(providerId);

        // 2. Exercise
        final Optional<Double> result = reviewDao.findAverageRatingByProductId(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindAverageRatingWhenReviewsExist() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long reviewerId1 = insertUser("[EMAIL_R1]@example.com");
        final Long reviewerId2 = insertUser("[EMAIL_R2]@example.com");
        final Long productId = insertProduct(providerId);
        final Long blockId1 = insertBlock(productId);
        final Long blockId2 = insertBlock(productId);
        final Long rentId1 = insertRent(productId, blockId1, reviewerId1);
        final Long rentId2 = insertRent(productId, blockId2, reviewerId2);
        insertReview(productId, reviewerId1, rentId1, 3, null);
        insertReview(productId, reviewerId2, rentId2, 5, null);

        // 2. Exercise
        final Optional<Double> result = reviewDao.findAverageRatingByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(4.0, result.get(), 0.001);
    }

    @Test
    public void testSaveWhenValid() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long reviewerId = insertUser("[EMAIL_REVIEWER]@example.com");
        final Long productId = insertProduct(providerId);
        final Long blockId = insertBlock(productId);
        final Long rentId = insertRent(productId, blockId, reviewerId);

        // 2. Exercise
        final Review result = reviewDao.save(productId, reviewerId, rentId, 5, "[COMMENT]");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(5, result.getRating());
        Assertions.assertEquals("[COMMENT]", result.getComment());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "reviews"));
    }

    @Test
    public void testSaveWhenDuplicateRent() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long reviewerId = insertUser("[EMAIL_REVIEWER]@example.com");
        final Long productId = insertProduct(providerId);
        final Long blockId = insertBlock(productId);
        final Long rentId = insertRent(productId, blockId, reviewerId);
        insertReview(productId, reviewerId, rentId, 4, null);

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(DuplicateKeyException.class,
                () -> reviewDao.save(productId, reviewerId, rentId, 5, null));
    }

    @Test
    public void testFindEligibleRentWhenEligible() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long renterId = insertUser("[EMAIL_RENTER]@example.com");
        final Long productId = insertProduct(providerId);
        final Long blockId = insertBlock(productId);
        final Long rentId = insertRent(productId, blockId, renterId);

        // 2. Exercise
        final Optional<Long> result = reviewDao.findEligibleRentForReview(renterId, productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(rentId, result.get());
    }

    @Test
    public void testFindEligibleRentWhenAlreadyReviewed() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long renterId = insertUser("[EMAIL_RENTER]@example.com");
        final Long productId = insertProduct(providerId);
        final Long blockId = insertBlock(productId);
        final Long rentId = insertRent(productId, blockId, renterId);
        insertReview(productId, renterId, rentId, 4, null);

        // 2. Exercise
        final Optional<Long> result = reviewDao.findEligibleRentForReview(renterId, productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindEligibleRentWhenRentNotCompleted() {
        // 1. Arrange
        final Long providerId = insertUser("[EMAIL_PROVIDER]@example.com");
        final Long renterId = insertUser("[EMAIL_RENTER]@example.com");
        final Long productId = insertProduct(providerId);
        final Long blockId = insertBlock(productId);
        insertRentWithStatus(productId, blockId, renterId, "APPROVED");

        // 2. Exercise
        final Optional<Long> result = reviewDao.findEligibleRentForReview(renterId, productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }
}
