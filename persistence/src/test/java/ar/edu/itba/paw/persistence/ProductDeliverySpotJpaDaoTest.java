package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.ProductDeliverySpot;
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
public class ProductDeliverySpotJpaDaoTest {

    private static final String SPOTS_TABLE = "product_delivery_spots";

    private static final Long POPULATOR_PRODUCT_WITH_SPOTS_ID = 1L;
    private static final Long POPULATOR_PRODUCT_WITHOUT_SPOTS_ID = 2L;
    private static final Long NON_EXISTENT_PRODUCT_ID = 9999L;

    private static final Long POPULATOR_ACTIVE_SPOT_ID_1 = 1L;
    private static final Long POPULATOR_ACTIVE_SPOT_ID_2 = 2L;
    private static final String POPULATOR_ACTIVE_SPOT_1_DESCRIPTION = "Centro de la ciudad";

    private static final String NEW_SPOT_DESCRIPTION = "Terminal de micros";

    @Autowired
    private ProductDeliverySpotDao deliverySpotDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    @Test
    public void testFindActiveByProductIdWhenExistsReturnsOnlyActive() {
        // 1. Arrange — product 1 has spots 1,2 active and 3 inactive (populator)
        final Long productId = POPULATOR_PRODUCT_WITH_SPOTS_ID;
        final List<Long> expectedIds = List.of(POPULATOR_ACTIVE_SPOT_ID_1, POPULATOR_ACTIVE_SPOT_ID_2);

        // 2. Exercise
        final List<ProductDeliverySpot> result = deliverySpotDao.findActiveByProductId(productId);

        // 3. Assert
        final List<Long> resultIds = result.stream().map(ProductDeliverySpot::getId).collect(Collectors.toList());
        Assertions.assertEquals(expectedIds, resultIds);
        Assertions.assertTrue(result.stream().allMatch(ProductDeliverySpot::isActive));
    }

    @Test
    public void testFindActiveByProductIdWhenNoneExistReturnsEmpty() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;

        // 2. Exercise
        final List<ProductDeliverySpot> result = deliverySpotDao.findActiveByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testCreatePersistsActiveRow() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_SPOTS_ID;
        final String description = NEW_SPOT_DESCRIPTION;

        // 2. Exercise
        final ProductDeliverySpot result = deliverySpotDao.create(productId, description);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(description, result.getDescription());
        Assertions.assertTrue(result.isActive());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND description = " + sqlString(description)
                        + " AND active = TRUE"));
    }

    @Test
    public void testDeactivateSoftDeletesRow() {
        // 1. Arrange — spot 1 (product 1) is active in the populator
        final Long spotId = POPULATOR_ACTIVE_SPOT_ID_1;

        // 2. Exercise
        deliverySpotDao.deactivate(spotId);
        em.flush();

        // 3. Assert — the row still exists, now inactive (soft delete, not physical delete)
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
                "id = " + spotId + " AND active = FALSE"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
                "id = " + spotId));
    }

    @Test
    public void testCreateAllowsDuplicateDescriptionForSameProduct() {
        // 1. Arrange — product 1 already has an active spot 'Centro de la ciudad' (id 1).
        // There is NO UNIQUE constraint: uniqueness of active spots is enforced by the form
        // validator, not the DB, so inserting the same (product_id, description) must NOT throw.
        final Long productId = POPULATOR_PRODUCT_WITH_SPOTS_ID;
        final String duplicatedDescription = POPULATOR_ACTIVE_SPOT_1_DESCRIPTION;

        // 2. Exercise
        Assertions.assertDoesNotThrow(() -> {
            deliverySpotDao.create(productId, duplicatedDescription);
            em.flush();
        });

        // 3. Assert — both rows coexist (the populator one + the new one)
        Assertions.assertEquals(2, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
                "product_id = " + productId + " AND description = " + sqlString(duplicatedDescription)));
    }
}
