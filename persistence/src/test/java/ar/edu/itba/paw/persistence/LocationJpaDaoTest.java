package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.LocationStatus;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class LocationJpaDaoTest {

    private static final String LOCATIONS_TABLE = "locations";

    @Autowired
    private LocationDao locationDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

    private JdbcTemplate jdbcTemplate;

    private static final Long POPULATOR_REQUESTER_ID = 2L;
    private static final Long POPULATOR_BARILOCHE_ID = 1L;
    private static final Long POPULATOR_SAN_MARTIN_ID = 2L;
    private static final Long POPULATOR_MENDOZA_ID = 3L;
    private static final Long POPULATOR_USHUAIA_ID = 4L;
    private static final Long POPULATOR_PENDING_ID = 5L;
    private static final Long POPULATOR_REJECTED_ID = 6L;
    private static final Long NON_EXISTENT_LOCATION_ID = 9999L;

    private static final String POPULATOR_BARILOCHE_SLUG = "bariloche";
    private static final String POPULATOR_BARILOCHE_NAME = "Bariloche";
    private static final String POPULATOR_BARILOCHE_COUNTRY_REGION = "Río Negro, Argentina";
    private static final String NON_EXISTENT_SLUG = "non-existent-slug";
    private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 1, 1, 10, 0);

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    // ---------------------------------------------------------------------
    // create — pending (requester path) y active (admin path)
    // ---------------------------------------------------------------------

    @Test
    public void testCreateWhenPendingLocationFromRequesterReturnsPersistedLocation() {
        // 1. Arrange
        final String name = "[PENDING_NAME]";
        final String countryRegion = "[PENDING_REGION]";
        final User requester = em.getReference(User.class, POPULATOR_REQUESTER_ID);
        final Location toPersist = new Location(name, countryRegion, requester, REQUESTED_AT);

        // 2. Exercise
        final Location result = locationDao.create(toPersist);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(name, result.getName());
        Assertions.assertEquals(countryRegion, result.getCountryRegion());
        Assertions.assertEquals(LocationStatus.PENDING, result.getStatus());
        Assertions.assertNull(result.getSlug());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, LOCATIONS_TABLE,
                "id = " + result.getId()
                        + " AND name = " + sqlString(name)
                        + " AND country_region = " + sqlString(countryRegion)
                        + " AND status = " + sqlString(LocationStatus.PENDING.name())
                        + " AND requester_id = " + POPULATOR_REQUESTER_ID
                        + " AND slug IS NULL"
                        + " AND requested_at IS NOT NULL"));
    }

    @Test
    public void testCreateWhenActiveLocationFromAdminReturnsPersistedLocation() {
        // 1. Arrange
        final String name = "[ACTIVE_NAME]";
        final String countryRegion = "[ACTIVE_REGION]";
        final String slug = "new-active-slug";
        final Location toPersist = new Location(name, countryRegion, slug, REQUESTED_AT);

        // 2. Exercise
        final Location result = locationDao.create(toPersist);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(name, result.getName());
        Assertions.assertEquals(countryRegion, result.getCountryRegion());
        Assertions.assertEquals(LocationStatus.ACTIVE, result.getStatus());
        Assertions.assertEquals(slug, result.getSlug());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, LOCATIONS_TABLE,
                "id = " + result.getId()
                        + " AND name = " + sqlString(name)
                        + " AND country_region = " + sqlString(countryRegion)
                        + " AND status = " + sqlString(LocationStatus.ACTIVE.name())
                        + " AND slug = " + sqlString(slug)
                        + " AND requester_id IS NULL"
                        + " AND requested_at IS NOT NULL"));
    }

    // ---------------------------------------------------------------------
    // findById
    // ---------------------------------------------------------------------

    @Test
    public void testFindByIdWhenExistsReturnsLocation() {
        // 1. Arrange
        final Long locationId = POPULATOR_BARILOCHE_ID;

        // 2. Exercise
        final Optional<Location> result = locationDao.findById(locationId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(locationId, result.get().getId());
        Assertions.assertEquals(POPULATOR_BARILOCHE_NAME, result.get().getName());
        Assertions.assertEquals(POPULATOR_BARILOCHE_COUNTRY_REGION, result.get().getCountryRegion());
        Assertions.assertEquals(LocationStatus.ACTIVE, result.get().getStatus());
        Assertions.assertEquals(POPULATOR_BARILOCHE_SLUG, result.get().getSlug());
    }

    @Test
    public void testFindByIdWhenNotExistsReturnsEmpty() {
        // 1. Arrange
        final Long locationId = NON_EXISTENT_LOCATION_ID;

        // 2. Exercise
        final Optional<Location> result = locationDao.findById(locationId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ---------------------------------------------------------------------
    // findBySlug
    // ---------------------------------------------------------------------

    @Test
    public void testFindBySlugWhenExistsReturnsLocation() {
        // 1. Arrange
        final String slug = POPULATOR_BARILOCHE_SLUG;

        // 2. Exercise
        final Optional<Location> result = locationDao.findBySlug(slug);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(POPULATOR_BARILOCHE_ID, result.get().getId());
        Assertions.assertEquals(POPULATOR_BARILOCHE_NAME, result.get().getName());
    }

    @Test
    public void testFindBySlugWhenNotExistsReturnsEmpty() {
        // 1. Arrange
        final String slug = NON_EXISTENT_SLUG;

        // 2. Exercise
        final Optional<Location> result = locationDao.findBySlug(slug);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ---------------------------------------------------------------------
    // findAll — ordered by name ASC
    // ---------------------------------------------------------------------

    @Test
    public void testFindAllReturnsAllLocationsOrderedByNameAsc() {
        // 1. Arrange — populator IDs are 1..6 (Bariloche, San Martín de los Andes, Mendoza, Ushuaia,
        // Cerro Catedral PENDING, Las Leñas REJECTED). Alphabetical: Bariloche, Cerro Catedral,
        // Las Leñas, Mendoza, San Martín de los Andes, Ushuaia.
        final List<Long> expectedIds = List.of(POPULATOR_BARILOCHE_ID,
                POPULATOR_PENDING_ID,
                POPULATOR_REJECTED_ID,
                POPULATOR_MENDOZA_ID,
                POPULATOR_SAN_MARTIN_ID,
                POPULATOR_USHUAIA_ID);

        // 2. Exercise
        final List<Location> result = locationDao.findAll();

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Location::getId).toList());
    }

    // ---------------------------------------------------------------------
    // findByStatus
    // ---------------------------------------------------------------------

    @Test
    public void testFindByStatusWhenActiveReturnsAllActiveOrdered() {
        // 1. Arrange — ACTIVE locations sorted by name: Bariloche, Mendoza, San Martín, Ushuaia.
        final LocationStatus status = LocationStatus.ACTIVE;
        final List<Long> expectedIds = List.of(POPULATOR_BARILOCHE_ID,
                POPULATOR_MENDOZA_ID,
                POPULATOR_SAN_MARTIN_ID,
                POPULATOR_USHUAIA_ID);

        // 2. Exercise
        final List<Location> result = locationDao.findByStatus(status);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Location::getId).toList());
    }

    @Test
    public void testFindByStatusWhenPendingReturnsOnlyPendingLocations() {
        // 1. Arrange
        final LocationStatus status = LocationStatus.PENDING;
        final List<Long> expectedIds = List.of(POPULATOR_PENDING_ID);

        // 2. Exercise
        final List<Location> result = locationDao.findByStatus(status);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Location::getId).toList());
    }

    @Test
    public void testFindByStatusWhenRejectedReturnsOnlyRejectedLocations() {
        // 1. Arrange
        final LocationStatus status = LocationStatus.REJECTED;
        final List<Long> expectedIds = List.of(POPULATOR_REJECTED_ID);

        // 2. Exercise
        final List<Location> result = locationDao.findByStatus(status);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Location::getId).toList());
    }

    // ---------------------------------------------------------------------
    // findFeatured — filters by status = ACTIVE and id IN (:ids) in SQL, ordered by name ASC
    // ---------------------------------------------------------------------

    @Test
    public void testFindFeaturedWhenIdsAreActiveReturnsThemOrderedByNameAsc() {
        // 1. Arrange — request ids 1..4 (all ACTIVE). Alphabetical: Bariloche(1), Mendoza(3),
        // San Martín(2), Ushuaia(4).
        final List<Long> featuredIds = List.of(POPULATOR_BARILOCHE_ID,
                POPULATOR_SAN_MARTIN_ID,
                POPULATOR_MENDOZA_ID,
                POPULATOR_USHUAIA_ID);
        final List<Long> expectedIds = List.of(POPULATOR_BARILOCHE_ID,
                POPULATOR_MENDOZA_ID,
                POPULATOR_SAN_MARTIN_ID,
                POPULATOR_USHUAIA_ID);

        // 2. Exercise
        final List<Location> result = locationDao.findFeatured(featuredIds);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Location::getId).toList());
    }

    @Test
    public void testFindFeaturedExcludesNonActiveAndNonRequestedIds() {
        // 1. Arrange — request a featured ACTIVE id (Bariloche=1), a non-ACTIVE id whose id is in the
        // set (Cerro Catedral=5 is PENDING) and a non-existent id; only the ACTIVE one is returned.
        final List<Long> featuredIds = List.of(POPULATOR_BARILOCHE_ID,
                POPULATOR_PENDING_ID,
                NON_EXISTENT_LOCATION_ID);
        final List<Long> expectedIds = List.of(POPULATOR_BARILOCHE_ID);

        // 2. Exercise
        final List<Location> result = locationDao.findFeatured(featuredIds);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Location::getId).toList());
    }

    @Test
    public void testFindFeaturedWhenNoIdsMatchReturnsEmptyList() {
        // 1. Arrange — only a non-existent id is requested.
        final List<Long> featuredIds = List.of(NON_EXISTENT_LOCATION_ID);

        // 2. Exercise
        final List<Location> result = locationDao.findFeatured(featuredIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // ---------------------------------------------------------------------
    // existsByStatus
    // ---------------------------------------------------------------------

    @Test
    public void testExistsByStatusWhenPendingHasLocationsReturnsTrue() {
        // 1. Arrange
        final LocationStatus status = LocationStatus.PENDING;

        // 2. Exercise
        final boolean result = locationDao.existsByStatus(status);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByStatusWhenActiveHasLocationsReturnsTrue() {
        // 1. Arrange
        final LocationStatus status = LocationStatus.ACTIVE;

        // 2. Exercise
        final boolean result = locationDao.existsByStatus(status);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    // ---------------------------------------------------------------------
    // updateStatus
    // ---------------------------------------------------------------------

    @Test
    public void testUpdateStatusWhenLocationExistsPersistsNewStatus() {
        // 1. Arrange — populator location id=5 is PENDING; promote to ACTIVE.
        final Long locationId = POPULATOR_PENDING_ID;
        final LocationStatus newStatus = LocationStatus.ACTIVE;

        // 2. Exercise
        locationDao.updateStatus(locationId, newStatus);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, LOCATIONS_TABLE,
                "id = " + locationId
                        + " AND status = " + sqlString(newStatus.name())));
    }

    @Test
    public void testUpdateStatusWhenLocationDoesNotExistDoesNotPersistAnyRow() {
        // 1. Arrange
        final Long locationId = NON_EXISTENT_LOCATION_ID;
        final LocationStatus newStatus = LocationStatus.REJECTED;

        // 2. Exercise
        locationDao.updateStatus(locationId, newStatus);
        em.flush();

        // 3. Assert — no row exists with that id.
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, LOCATIONS_TABLE,
                "id = " + locationId));
    }

    // ---------------------------------------------------------------------
    // updateSlug
    // ---------------------------------------------------------------------

    @Test
    public void testUpdateSlugWhenLocationExistsPersistsNewSlug() {
        // 1. Arrange — populator location id=5 has slug NULL.
        final Long locationId = POPULATOR_PENDING_ID;
        final String newSlug = "cerro-catedral";

        // 2. Exercise
        locationDao.updateSlug(locationId, newSlug);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, LOCATIONS_TABLE,
                "id = " + locationId
                        + " AND slug = " + sqlString(newSlug)));
    }
}
