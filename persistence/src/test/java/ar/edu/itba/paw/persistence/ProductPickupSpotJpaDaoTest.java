package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.PickupSpot;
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
import java.util.List;
import java.util.stream.Collectors;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ProductPickupSpotJpaDaoTest {

    private static final String BRIDGE_TABLE = "delivery_spots_per_product";

    // Populator bridge fixtures: (1,1,TRUE), (1,2,TRUE), (2,1,TRUE), (1,4,FALSE)
    private static final Long PRODUCT_1_ID = 1L;
    private static final Long PRODUCT_2_ID = 2L;

    private static final Long SPOT_1_ID = 1L;   // active in catalog, offered by products 1 and 2
    private static final Long SPOT_2_ID = 2L;   // active in catalog, offered by product 1
    private static final Long SPOT_4_ID = 4L;   // active in catalog, offered by product 1 but bridge INACTIVE
    private static final Long SPOT_5_ID = 5L;   // active in catalog, offered ONLY by product 23 (DELETED)

    @Autowired
    private ProductPickupSpotDao productPickupSpotDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testFindActiveSpotsByProductIdReturnsOnlyActiveOfferingsOrdered() {
        // 1. Arrange — product 1 offers spots 1,2 (active) and 4 (bridge inactive, catalog active)
        final Long productId = PRODUCT_1_ID;
        final List<Long> expectedIds = List.of(SPOT_1_ID, SPOT_2_ID);

        // 2. Exercise
        final List<PickupSpot> result = productPickupSpotDao.findActiveSpotsByProductId(productId);

        // 3. Assert — spot 4 excluded because its bridge row is inactive
        final List<Long> resultIds = result.stream().map(PickupSpot::getId).collect(Collectors.toList());
        Assertions.assertEquals(expectedIds, resultIds);
    }

    @Test
    public void testFindActiveSpotIdsByProductIdReturnsActiveOnly() {
        // 1. Arrange
        final Long productId = PRODUCT_1_ID;
        final List<Long> expectedIds = List.of(SPOT_1_ID, SPOT_2_ID);

        // 2. Exercise
        final List<Long> result = productPickupSpotDao.findActiveSpotIdsByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result);
    }

    @Test
    public void testFindAllSpotIdsByProductIdIncludesInactive() {
        // 1. Arrange — includes the inactive (1,4) row
        final Long productId = PRODUCT_1_ID;
        final List<Long> expectedIds = List.of(SPOT_1_ID, SPOT_2_ID, SPOT_4_ID);

        // 2. Exercise
        final List<Long> result = productPickupSpotDao.findAllSpotIdsByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result);
    }

    @Test
    public void testInsertPersistsActiveBridgeRow() {
        // 1. Arrange — product 2 does not offer spot 2 yet
        final Long productId = PRODUCT_2_ID;
        final Long spotId = SPOT_2_ID;

        // 2. Exercise
        productPickupSpotDao.insert(productId, spotId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BRIDGE_TABLE,
                "product_id = " + productId + " AND delivery_spot_id = " + spotId + " AND active = TRUE"));
    }

    @Test
    public void testSetActiveReactivatesExistingRow() {
        // 1. Arrange — (1,4) is inactive in the populator
        final Long productId = PRODUCT_1_ID;
        final Long spotId = SPOT_4_ID;

        // 2. Exercise
        productPickupSpotDao.setActive(productId, spotId, true);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BRIDGE_TABLE,
                "product_id = " + productId + " AND delivery_spot_id = " + spotId + " AND active = TRUE"));
    }

    @Test
    public void testSetActiveDeactivatesExistingRow() {
        // 1. Arrange — (1,1) is active in the populator
        final Long productId = PRODUCT_1_ID;
        final Long spotId = SPOT_1_ID;

        // 2. Exercise
        productPickupSpotDao.setActive(productId, spotId, false);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BRIDGE_TABLE,
                "product_id = " + productId + " AND delivery_spot_id = " + spotId + " AND active = FALSE"));
    }

    @Test
    public void testDeactivateAllForSpotSoftDeletesEveryOffering() {
        // 1. Arrange — spot 1 is offered (active) by products 1 and 2
        final Long spotId = SPOT_1_ID;

        // 2. Exercise
        productPickupSpotDao.deactivateAllForSpot(spotId);
        em.flush();

        // 3. Assert — both offerings now inactive, none deleted (2 rows remain for spot 1)
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BRIDGE_TABLE,
                "delivery_spot_id = " + spotId + " AND active = TRUE"));
        Assertions.assertEquals(2, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BRIDGE_TABLE,
                "delivery_spot_id = " + spotId + " AND active = FALSE"));
        Assertions.assertEquals(2, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BRIDGE_TABLE,
                "delivery_spot_id = " + spotId));
    }

    @Test
    public void testCountProductsOfferingOnlySpotWhenSpotIsSoleOfferingOfAProduct() {
        // 1. Arrange — product 2 offers ONLY spot 1; product 1 offers spots 1 and 2
        final Long spotId = SPOT_1_ID;

        // 2. Exercise
        final long result = productPickupSpotDao.countProductsOfferingOnlySpot(spotId);

        // 3. Assert — only product 2 has it as its single active offering
        Assertions.assertEquals(1L, result);
    }

    @Test
    public void testCountProductsOfferingOnlySpotWhenSpotIsNeverSole() {
        // 1. Arrange — spot 2 is only offered by product 1, which also offers spot 1
        final Long spotId = SPOT_2_ID;

        // 2. Exercise
        final long result = productPickupSpotDao.countProductsOfferingOnlySpot(spotId);

        // 3. Assert
        Assertions.assertEquals(0L, result);
    }

    @Test
    public void testCountProductsOfferingOnlySpotExcludesDeletedProducts() {
        // 1. Arrange — spot 5 is offered solely by product 23, which is DELETED
        final Long spotId = SPOT_5_ID;

        // 2. Exercise
        final long result = productPickupSpotDao.countProductsOfferingOnlySpot(spotId);

        // 3. Assert — the deleted product is excluded, so the spot counts as nobody's sole offering
        Assertions.assertEquals(0L, result);
    }
}
