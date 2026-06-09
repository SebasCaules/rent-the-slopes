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

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class BlockJpaDaoTest {

    private static final String BLOCKS_TABLE = "blocks";

    @Autowired
    private BlockDao blockDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

    private JdbcTemplate jdbcTemplate;

    private static final Long POPULATOR_PRODUCT_ID = 1L;
    private static final Long POPULATOR_BLOCK_ID = 1L;
    private static final Long POPULATOR_PRODUCT_BLOCK_WITHOUT_RENT_ID = 23L;
    private static final Long POPULATOR_BLOCK_WITHOUT_RENT_ID = 4L;
    // Product 1 owns blocks 1 (PENDING rent) and 16/17/18 (CANCELLED rents) — every block has a rent.
    private static final List<Long> POPULATOR_PRODUCT_RENTED_BLOCK_IDS = List.of(1L, 16L, 17L, 18L);
    private static final LocalDate POPULATOR_BLOCK_FROM = LocalDate.of(2025, 1, 1);
    private static final LocalDate POPULATOR_BLOCK_TO = LocalDate.of(2025, 1, 31);

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlDate(final LocalDate value) {
        return "DATE '" + value + "'";
    }

    @Test
    public void testCreateBlockReturnsBlock() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final LocalDate blockFrom = LocalDate.of(2026, 7, 1);
        final LocalDate blockTo = LocalDate.of(2026, 7, 7);

        // 2. Exercise
        final Block result = blockDao.createBlock(blockFrom, blockTo, productId);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(blockFrom, result.getBlockFrom());
        Assertions.assertEquals(blockTo, result.getBlockTo());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BLOCKS_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + POPULATOR_PRODUCT_ID
                        + " AND block_from = " + sqlDate(blockFrom)
                        + " AND block_to = " + sqlDate(blockTo)));
    }

    @Test
    public void testFindByIdWhenExistsReturnsBlock() {
        // 1. Arrange
        final Long blockId = POPULATOR_BLOCK_ID;

        // 2. Exercise
        final Optional<Block> result = blockDao.findById(blockId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(blockId, result.get().getId());
        Assertions.assertEquals(POPULATOR_PRODUCT_ID, result.get().getProduct().getId());
        Assertions.assertEquals(POPULATOR_BLOCK_FROM, result.get().getBlockFrom());
        Assertions.assertEquals(POPULATOR_BLOCK_TO, result.get().getBlockTo());
    }

    @Test
    public void testFindByIdWhenNotExistsReturnsEmpty() {
        // 1. Arrange
        final Long blockId = 999L;

        // 2. Exercise
        final Optional<Block> result = blockDao.findById(blockId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindPauseBlocksByProductWhenPauseBlocksExistReturnsThem() {
        // 1. Arrange — product 23 has block 4 with no associated rent (empty exclusion list)
        final Long productId = POPULATOR_PRODUCT_BLOCK_WITHOUT_RENT_ID;
        final List<Long> rentedBlockIds = Collections.emptyList();
        final List<Long> expectedIds = List.of(POPULATOR_BLOCK_WITHOUT_RENT_ID);

        // 2. Exercise
        final List<Block> result = blockDao.findPauseBlocksByProduct(productId, rentedBlockIds);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Block::getId).toList());
    }

    @Test
    public void testFindPauseBlocksByProductWhenOnlyRentBlocksExistReturnsEmpty() {
        // 1. Arrange — product 1: blocks 1, 16, 17, 18 all have rents → all excluded
        final Long productId = POPULATOR_PRODUCT_ID;
        final List<Long> rentedBlockIds = POPULATOR_PRODUCT_RENTED_BLOCK_IDS;

        // 2. Exercise
        final List<Block> result = blockDao.findPauseBlocksByProduct(productId, rentedBlockIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindManualByProductWhenManualBlockExistsReturnsIt() {
        // 1. Arrange — product 23 has block 4 with no associated rent (manual pause block)
        final Long productId = POPULATOR_PRODUCT_BLOCK_WITHOUT_RENT_ID;
        final List<Long> rentedBlockIds = Collections.emptyList();
        final List<Long> expectedIds = List.of(POPULATOR_BLOCK_WITHOUT_RENT_ID);

        // 2. Exercise
        final List<Block> result = blockDao.findManualByProduct(productId, rentedBlockIds);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Block::getId).toList());
    }

    @Test
    public void testFindManualByProductWhenAllBlocksHaveRentsReturnsEmpty() {
        // 1. Arrange — product 1: blocks 1, 16, 17, 18 all linked to rents → all excluded
        final Long productId = POPULATOR_PRODUCT_ID;
        final List<Long> rentedBlockIds = POPULATOR_PRODUCT_RENTED_BLOCK_IDS;

        // 2. Exercise
        final List<Block> result = blockDao.findManualByProduct(productId, rentedBlockIds);

        // 3. Assert
        Assertions.assertEquals(List.of(), result);
    }

    @Test
    public void testDeleteBlockWhenBlockExistsRemovesFromDb() {
        // 1. Arrange — insert a fresh block via JdbcTemplate using SQL date literals
        // (HSQLDB cannot implicitly convert java.time.LocalDate via JDBC parameters)
        jdbcTemplate.update(
                "INSERT INTO blocks (block_from, block_to, product_id) VALUES (DATE '2027-01-01', DATE '2027-01-07', ?)",
                POPULATOR_PRODUCT_ID);
        final Long newBlockId = jdbcTemplate.queryForObject(
                "SELECT MAX(id) FROM blocks", Long.class);

        // 2. Exercise
        blockDao.deleteBlock(newBlockId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BLOCKS_TABLE,
                "id = " + newBlockId));
    }

    @Test
    public void testDeleteBlockWhenBlockDoesNotExistDoesNothing() {
        // 1. Arrange
        final Long nonExistentBlockId = 9999L;
        final int rowsBefore = JdbcTestUtils.countRowsInTable(jdbcTemplate, BLOCKS_TABLE);

        // 2. Exercise
        blockDao.deleteBlock(nonExistentBlockId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(rowsBefore, JdbcTestUtils.countRowsInTable(jdbcTemplate, BLOCKS_TABLE));
    }
}
