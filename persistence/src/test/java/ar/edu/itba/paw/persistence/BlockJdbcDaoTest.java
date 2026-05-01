package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class BlockJdbcDaoTest {

    @Autowired
    private BlockDao blockDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    // ── helpers de arrange ────────────────────────────────────────────────────

    private static final String TEST_EMAIL = "[EMAIL]@example.com";

    private Long insertUser() {
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "[NAME]", "[SURNAME]", TEST_EMAIL, "[PASSWORD]");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, TEST_EMAIL);
    }

    private Long insertProduct(final Long providerId) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, "[TITLE]", "[DESCRIPTION]", "BARILOCHE", "NEW", "M", "[BRAND]", "MEN", "JACKET");
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    private Long insertBlock(final Long productId) {
        jdbcTemplate.update("INSERT INTO blocks (block_from, block_to, product_id) VALUES ('2026-06-01', '2026-06-07', ?)",
                productId);
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM blocks", Long.class);
    }

    // ── tests ─────────────────────────────────────────────────────────────────

    @Test
    public void testCreateBlock() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final LocalDate blockFrom = LocalDate.of(2026, 7, 1);
        final LocalDate blockTo = LocalDate.of(2026, 7, 7);

        // 2. Exercise
        final Block result = blockDao.createBlock(blockFrom, blockTo, productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(blockFrom, result.getBlockFrom());
        Assertions.assertEquals(blockTo, result.getBlockTo());
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "blocks"));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);

        // 2. Exercise
        final Optional<Block> result = blockDao.findById(blockId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(blockId, result.get().getId());
        Assertions.assertEquals(productId, result.get().getProductId());
        Assertions.assertEquals(LocalDate.of(2026, 6, 1), result.get().getBlockFrom());
        Assertions.assertEquals(LocalDate.of(2026, 6, 7), result.get().getBlockTo());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange — tabla vacía

        // 2. Exercise
        final Optional<Block> result = blockDao.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGetBlocksByProductIdWhenBlockHasPendingRent() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status, total_price, currency) VALUES (?, ?, ?, ?, 100.00, 'ARS')",
                productId, blockId, userId, "PENDING");

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(blockId, result.get(0).getId());
    }

    @Test
    public void testGetBlocksByProductIdWhenNoActiveRent() {
        // 1. Arrange — block exists but has no rent
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertBlock(productId);

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testGetBlocksByProductIdWhenBlockHasPaymentPendingRent() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status, total_price, currency) VALUES (?, ?, ?, ?, 100.00, 'ARS')",
                productId, blockId, userId, "PAYMENT_PENDING");

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(blockId, result.get(0).getId());
    }

    @Test
    public void testGetBlocksByProductIdWhenBlockHasPaymentAcceptedRent() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status, total_price, currency) VALUES (?, ?, ?, ?, 100.00, 'ARS')",
                productId, blockId, userId, "PAYMENT_ACCEPTED");

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(blockId, result.get(0).getId());
    }

    @Test
    public void testGetBlocksByProductIdWhenBlockHasCancelledRent() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long blockId = insertBlock(productId);
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status, total_price, currency) VALUES (?, ?, ?, ?, 100.00, 'ARS')",
                productId, blockId, userId, "CANCELLED");

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }
}
