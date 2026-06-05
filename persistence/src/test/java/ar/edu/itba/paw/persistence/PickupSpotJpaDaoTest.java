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
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class PickupSpotJpaDaoTest {

    private static final String SPOTS_TABLE = "user_delivery_spots";

    private static final Long POPULATOR_USER_ID = 1L;
    private static final Long NON_EXISTENT_USER_ID = 9999L;

    private static final Long SPOT_1_ID = 1L;   // Centro de la ciudad, active
    private static final Long SPOT_2_ID = 2L;   // Aeropuerto, active
    private static final Long SPOT_3_ID = 3L;   // Spot borrado, inactive
    private static final Long SPOT_4_ID = 4L;   // Terminal de buses, active
    private static final Long NON_EXISTENT_SPOT_ID = 9999L;

    private static final String SPOT_1_DESCRIPTION = "Centro de la ciudad";
    private static final LocalTime SPOT_1_FROM = LocalTime.of(10, 0);
    private static final LocalTime SPOT_1_TO   = LocalTime.of(18, 0);

    private static final String NEW_DESCRIPTION = "Terminal de micros";
    private static final LocalTime NEW_FROM = LocalTime.of(11, 0);
    private static final LocalTime NEW_TO   = LocalTime.of(19, 0);

    @Autowired
    private PickupSpotDao pickupSpotDao;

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
    public void testFindActiveByUserIdWhenExistsReturnsOnlyActiveOrdered() {
        // 1. Arrange — user 1 has spots 1,2,4 active and 3 inactive (populator)
        final Long userId = POPULATOR_USER_ID;
        final List<Long> expectedIds = List.of(SPOT_1_ID, SPOT_2_ID, SPOT_4_ID);

        // 2. Exercise
        final List<PickupSpot> result = pickupSpotDao.findActiveByUserId(userId);

        // 3. Assert
        final List<Long> resultIds = result.stream().map(PickupSpot::getId).collect(Collectors.toList());
        Assertions.assertEquals(expectedIds, resultIds);
        Assertions.assertTrue(result.stream().allMatch(PickupSpot::isActive));
    }

    @Test
    public void testFindActiveByUserIdWhenNoneReturnsEmpty() {
        // 1. Arrange
        final Long userId = NON_EXISTENT_USER_ID;

        // 2. Exercise
        final List<PickupSpot> result = pickupSpotDao.findActiveByUserId(userId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByIdWhenExistsReturnsSpot() {
        // 1. Arrange
        final Long spotId = SPOT_1_ID;

        // 2. Exercise
        final PickupSpot result = pickupSpotDao.findById(spotId).orElseThrow();

        // 3. Assert
        Assertions.assertEquals(SPOT_1_ID, result.getId());
        Assertions.assertEquals(POPULATOR_USER_ID, result.getUserId());
        Assertions.assertEquals(SPOT_1_DESCRIPTION, result.getDescription());
        Assertions.assertEquals(SPOT_1_FROM, result.getAvailabilityFrom());
        Assertions.assertEquals(SPOT_1_TO, result.getAvailabilityTo());
        Assertions.assertTrue(result.isActive());
    }

    @Test
    public void testFindByIdWhenNotExistsReturnsEmpty() {
        // 1. Arrange
        final Long spotId = NON_EXISTENT_SPOT_ID;

        // 2. Exercise
        final boolean present = pickupSpotDao.findById(spotId).isPresent();

        // 3. Assert
        Assertions.assertFalse(present);
    }

    @Test
    public void testFindByIdsWhenExistReturnsOnlyActiveOrdered() {
        // 1. Arrange — spot 3 is inactive, so it must be excluded even if requested
        final List<Long> requestedIds = List.of(SPOT_1_ID, SPOT_3_ID, SPOT_4_ID);
        final List<Long> expectedIds = List.of(SPOT_1_ID, SPOT_4_ID);

        // 2. Exercise
        final List<PickupSpot> result = pickupSpotDao.findByIds(requestedIds);

        // 3. Assert
        final List<Long> resultIds = result.stream().map(PickupSpot::getId).collect(Collectors.toList());
        Assertions.assertEquals(expectedIds, resultIds);
    }

    @Test
    public void testFindByIdsWhenNoneMatchReturnsEmpty() {
        // 1. Arrange
        final List<Long> requestedIds = List.of(NON_EXISTENT_SPOT_ID);

        // 2. Exercise
        final List<PickupSpot> result = pickupSpotDao.findByIds(requestedIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testCreatePersistsActiveRow() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final String description = NEW_DESCRIPTION;
        final LocalTime from = NEW_FROM;
        final LocalTime to = NEW_TO;

        // 2. Exercise
        final PickupSpot result = pickupSpotDao.create(userId, description, from, to);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
                "id = " + result.getId()
                        + " AND user_id = " + userId
                        + " AND description = " + sqlString(description)
                        + " AND availability_from = '11:00:00'"
                        + " AND availability_to = '19:00:00'"
                        + " AND active = TRUE"));
    }

    @Test
    public void testUpdatePersistsNewValues() {
        // 1. Arrange
        final Long spotId = SPOT_1_ID;
        final String description = NEW_DESCRIPTION;
        final LocalTime from = NEW_FROM;
        final LocalTime to = NEW_TO;

        // 2. Exercise
        pickupSpotDao.update(spotId, description, from, to);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
                "id = " + spotId
                        + " AND description = " + sqlString(description)
                        + " AND availability_from = '11:00:00'"
                        + " AND availability_to = '19:00:00'"));
    }

    @Test
    public void testDeactivateSoftDeletesRow() {
        // 1. Arrange — spot 1 is active in the populator
        final Long spotId = SPOT_1_ID;

        // 2. Exercise
        pickupSpotDao.deactivate(spotId);
        em.flush();

        // 3. Assert — the row still exists, now inactive (soft delete, not physical delete)
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
                "id = " + spotId + " AND active = FALSE"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
                "id = " + spotId));
    }
}
