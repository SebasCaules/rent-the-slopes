package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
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
import java.util.Map;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class RentJdbcDaoTest {

    @Autowired
    private RentDao rentDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }


    private static final String TEST_EMAIL = "[EMAIL]@example.com";
    private static final String TEST_PRODUCT_TITLE = "[TITLE]";

    private Long insertUser() {
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "[NAME]", "[SURNAME]", TEST_EMAIL, "[PASSWORD]");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, TEST_EMAIL);
    }

    private Long insertProduct(final Long providerId) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, TEST_PRODUCT_TITLE, "[DESCRIPTION]", "BARILOCHE", "NEW", "M", "[BRAND]", "MEN", "JACKET");
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    private Long insertBlock(final Long productId) {
        jdbcTemplate.update("INSERT INTO blocks (block_from, block_to, product_id) VALUES ('2026-06-01', '2026-06-07', ?)",
                productId);
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM blocks", Long.class);
    }

    @Test
    public void testCreateRent() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);

        // 2. Exercise
        final Rent result = rentDao.createRent(productId, blockId, userId, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(blockId, result.getBlockId());
        Assertions.assertEquals(userId, result.getRenterId());
        Assertions.assertEquals(RentStatus.PENDING, result.getStatus());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "rents"));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, userId, "PENDING");
        final Long rentId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM rents", Long.class);

        // 2. Exercise
        final Optional<Rent> result = rentDao.findById(rentId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(rentId, result.get().getId());
        Assertions.assertEquals(productId, result.get().getProductId());
        Assertions.assertNotNull(result.get().getProduct());
        Assertions.assertEquals(productId, result.get().getProduct().getId());
        Assertions.assertEquals(userId, result.get().getProduct().getProviderId());
        Assertions.assertEquals(TEST_PRODUCT_TITLE, result.get().getProduct().getTitle());
        Assertions.assertEquals(blockId, result.get().getBlockId());
        Assertions.assertEquals(userId, result.get().getRenterId());
        Assertions.assertEquals(RentStatus.PENDING, result.get().getStatus());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange — tabla vacía

        // 2. Exercise
        final Optional<Rent> result = rentDao.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testUpdateStatus() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, userId, "PENDING");
        final Long rentId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM rents", Long.class);

        // 2. Exercise
        rentDao.updateStatus(rentId, RentStatus.APPROVED);

        // 3. Assert
        final String status = jdbcTemplate.queryForObject(
                "SELECT status FROM rents WHERE id = ?", String.class, rentId);
        Assertions.assertEquals(RentStatus.APPROVED.name(), status);
    }

    @Test
    public void testUpdatePaymentImageId() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, userId, "APPROVED");
        final Long rentId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM rents", Long.class);
        jdbcTemplate.update("INSERT INTO images (bytes) VALUES (?)", new byte[]{1, 2, 3});
        final Long imageId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM images", Long.class);

        // 2. Exercise
        rentDao.updatePaymentImageId(rentId, imageId);

        // 3. Assert
        final Long storedImageId = jdbcTemplate.queryForObject(
                "SELECT payment_image_id FROM rents WHERE id = ?", Long.class, rentId);
        Assertions.assertEquals(imageId, storedImageId);
    }

        @Test
        public void testHasConflictingRentWhenActiveRentOverlaps() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
            productId, blockId, userId, "PENDING");

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(
            productId,
            java.time.LocalDate.of(2026, 6, 2),
            java.time.LocalDate.of(2026, 6, 6));

        // 3. Assert
        Assertions.assertTrue(result);
        }

        @Test
        public void testHasConflictingRentWhenOnlyCancelledRentOverlaps() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
            productId, blockId, userId, "CANCELLED");

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(
            productId,
            java.time.LocalDate.of(2026, 6, 2),
            java.time.LocalDate.of(2026, 6, 6));

        // 3. Assert
        Assertions.assertFalse(result);
        }

    @Test
    public void testCountByStatusForRenterWhenMultipleStatuses() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, userId, "PENDING");
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, userId, "PENDING");
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, userId, "APPROVED");
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, userId, "PAYMENT_ACCEPTED");

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForRenter(userId);

        // 3. Assert
        Assertions.assertEquals(2L, counts.get(RentStatus.PENDING));
        Assertions.assertEquals(1L, counts.get(RentStatus.APPROVED));
        Assertions.assertEquals(1L, counts.get(RentStatus.PAYMENT_ACCEPTED));
        Assertions.assertNull(counts.get(RentStatus.REJECTED));
    }

    @Test
    public void testCountByStatusForProviderWhenNoRents() {
        // 1. Arrange
        final Long userId = insertUser();

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForProvider(userId);

        // 3. Assert
        Assertions.assertNotNull(counts);
        Assertions.assertTrue(counts.isEmpty());
    }

    @Test
    public void testCountByStatusForProviderJoinsByProductOwner() {
        // 1. Arrange
        final Long providerId = insertUser();
        final Long productId = insertProduct(providerId);
        final Long blockId = insertBlock(productId);
        // Insert a different user to act as renter
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "[OTHER]", "[OTHER]", "[OTHER]@example.com", "[PASSWORD]");
        final Long renterId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = ?", Long.class, "[OTHER]@example.com");
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, renterId, "PAYMENT_PENDING");
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status) VALUES (?, ?, ?, ?)",
                productId, blockId, renterId, "PAYMENT_ACCEPTANCE_EXPIRED");

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForProvider(providerId);

        // 3. Assert
        Assertions.assertEquals(1L, counts.get(RentStatus.PAYMENT_PENDING));
        Assertions.assertEquals(1L, counts.get(RentStatus.PAYMENT_ACCEPTANCE_EXPIRED));
    }
}
