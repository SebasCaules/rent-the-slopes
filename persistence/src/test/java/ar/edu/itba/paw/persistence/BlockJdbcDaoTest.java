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

    private static final String BLOCKS_TABLE = "blocks";

    @Autowired
    private BlockDao blockDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    private static final long POPULATOR_PRODUCT_ID = 1L;
    private static final long POPULATOR_PRODUCT_NO_ACTIVE_BLOCKS_ID = 16L;
    private static final long POPULATOR_BLOCK_ID = 1L;
    private static final long POPULATOR_RENTER_ID = 2L;
    private static final LocalDate POPULATOR_BLOCK_FROM = LocalDate.of(2025, 1, 1);
    private static final LocalDate POPULATOR_BLOCK_TO = LocalDate.of(2025, 1, 31);

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private Long insertBlock(final Long productId) {
        jdbcTemplate.update("INSERT INTO blocks (block_from, block_to, product_id) VALUES ('2026-06-01', '2026-06-07', ?)",
                productId);
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM blocks", Long.class);
    }

    private void insertRent(final Long productId, final Long blockId, final String status) {
        jdbcTemplate.update("INSERT INTO rents (product_id, block_id, renter_id, status, total_price, currency) VALUES (?, ?, ?, ?, 100.00, 'ARS')",
                productId, blockId, POPULATOR_RENTER_ID, status);
    }

    @Test
    public void testCreateBlock() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final LocalDate blockFrom = LocalDate.of(2026, 7, 1);
        final LocalDate blockTo = LocalDate.of(2026, 7, 7);

        // 2. Exercise
        final Block result = blockDao.createBlock(blockFrom, blockTo, productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(blockFrom, result.getBlockFrom());
        Assertions.assertEquals(blockTo, result.getBlockTo());
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BLOCKS_TABLE, "id = " + result.getId()));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long blockId = POPULATOR_BLOCK_ID;

        // 2. Exercise
        final Optional<Block> result = blockDao.findById(blockId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(blockId, result.get().getId());
        Assertions.assertEquals(POPULATOR_PRODUCT_ID, result.get().getProductId());
        Assertions.assertEquals(POPULATOR_BLOCK_FROM, result.get().getBlockFrom());
        Assertions.assertEquals(POPULATOR_BLOCK_TO, result.get().getBlockTo());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange
        final Long blockId = 999L;

        // 2. Exercise
        final Optional<Block> result = blockDao.findById(blockId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGetBlocksByProductIdWhenBlockHasPendingRent() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertFalse(result.isEmpty());
        Assertions.assertEquals(POPULATOR_BLOCK_ID, result.get(0).getId());
    }

    @Test
    public void testGetBlocksByProductIdWhenNoActiveRent() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_NO_ACTIVE_BLOCKS_ID;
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
        final Long productId = POPULATOR_PRODUCT_NO_ACTIVE_BLOCKS_ID;
        final Long blockId = insertBlock(productId);
        insertRent(productId, blockId, "PAYMENT_PENDING");

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertTrue(result.stream().anyMatch(block -> block.getId().equals(blockId)));
    }

    @Test
    public void testGetBlocksByProductIdWhenBlockHasPaymentAcceptedRent() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_NO_ACTIVE_BLOCKS_ID;
        final Long blockId = insertBlock(productId);
        insertRent(productId, blockId, "PAYMENT_ACCEPTED");

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertTrue(result.stream().anyMatch(block -> block.getId().equals(blockId)));
    }

    @Test
    public void testGetBlocksByProductIdWhenBlockHasCancelledRent() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_NO_ACTIVE_BLOCKS_ID;
        final Long blockId = insertBlock(productId);
        insertRent(productId, blockId, "CANCELLED");

        // 2. Exercise
        final List<Block> result = blockDao.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
        Assertions.assertFalse(result.stream().anyMatch(block -> block.getId().equals(blockId)));
    }
}
