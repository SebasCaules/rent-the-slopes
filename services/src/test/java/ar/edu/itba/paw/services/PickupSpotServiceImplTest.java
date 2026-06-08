package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.persistence.PickupSpotDao;
import ar.edu.itba.paw.services.exceptions.DuplicatePickupSpotException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.PickupSpotInUseException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class PickupSpotServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final Long NON_EXISTENT_SPOT_ID = 999L;
    private static final String DESC = "Centro";
    private static final LocalTime FROM = LocalTime.of(10, 0);
    private static final LocalTime TO = LocalTime.of(18, 0);

    private FakePickupSpotDao fakeDao;
    private FakeProductPickupSpotService fakeProductSpots;
    private PickupSpotServiceImpl service;

    @BeforeEach
    public void setUp() {
        fakeDao = new FakePickupSpotDao();
        fakeProductSpots = new FakeProductPickupSpotService();
        service = new PickupSpotServiceImpl(fakeDao, fakeProductSpots);
    }

    private static User userWithId(final Long id) {
        return User.builder().id(id).name("[N]").surname("[S]").email("u" + id + "@example.com")
                .password("[P]").role(UserRole.USER).build();
    }

    @Test
    public void testAddSpotPersistsActiveSpot() {
        // 2. Exercise
        final PickupSpot result = service.addSpot(OWNER_ID, DESC, FROM, TO);

        // 3. Assert
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(DESC, result.getDescription());
        Assertions.assertEquals(FROM, result.getAvailabilityFrom());
        Assertions.assertEquals(TO, result.getAvailabilityTo());
        Assertions.assertTrue(result.isActive());
        Assertions.assertEquals(1, fakeDao.findActiveByUserId(OWNER_ID).size());
    }

    @Test
    public void testAddSpotWhenDuplicateActiveDescriptionThrows() {
        // 1. Arrange — the user already has an active spot with this description
        fakeDao.create(OWNER_ID, DESC, FROM, TO);

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(DuplicatePickupSpotException.class,
                () -> service.addSpot(OWNER_ID, DESC, FROM, TO));
    }

    @Test
    public void testAddSpotWhenDuplicateDescriptionDifferentCaseAndSpacingThrows() {
        // 1. Arrange — existing "Centro"; the new one differs only in case/whitespace
        fakeDao.create(OWNER_ID, DESC, FROM, TO);
        final String duplicateVariant = "  centro  ";

        // 2. Exercise + 3. Assert — normalization (trim + case-insensitive) catches it
        Assertions.assertThrows(DuplicatePickupSpotException.class,
                () -> service.addSpot(OWNER_ID, duplicateVariant, FROM, TO));
    }

    @Test
    public void testUpdateSpotWhenOwnerPersistsNewValues() {
        // 1. Arrange
        final PickupSpot spot = fakeDao.create(OWNER_ID, DESC, FROM, TO);

        // 2. Exercise
        service.updateSpot(OWNER_ID, spot.getId(), "Aeropuerto", LocalTime.of(9, 0), LocalTime.of(20, 0));

        // 3. Assert
        final PickupSpot updated = fakeDao.findById(spot.getId()).orElseThrow();
        Assertions.assertEquals("Aeropuerto", updated.getDescription());
        Assertions.assertEquals(LocalTime.of(9, 0), updated.getAvailabilityFrom());
        Assertions.assertEquals(LocalTime.of(20, 0), updated.getAvailabilityTo());
    }

    @Test
    public void testUpdateSpotWhenNotOwnerThrowsForbidden() {
        // 1. Arrange — spot belongs to another user
        final PickupSpot spot = fakeDao.create(OTHER_USER_ID, DESC, FROM, TO);

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> service.updateSpot(OWNER_ID, spot.getId(), "X", FROM, TO));
    }

    @Test
    public void testUpdateSpotWhenNotFoundThrowsResourceNotFound() {
        // 1. Arrange — no spot with this id
        final Long spotId = NON_EXISTENT_SPOT_ID;

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> service.updateSpot(OWNER_ID, spotId, "X", FROM, TO));
    }

    @Test
    public void testRemoveSpotWhenNotSoleSoftDeletesAndCascades() {
        // 1. Arrange — the spot is not the only one of any product
        final PickupSpot spot = fakeDao.create(OWNER_ID, DESC, FROM, TO);
        fakeProductSpots.countResult = 0;

        // 2. Exercise
        service.removeSpot(OWNER_ID, spot.getId());

        // 3. Assert — catalog spot inactive AND offerings cascade-deactivated
        Assertions.assertFalse(fakeDao.findById(spot.getId()).orElseThrow().isActive());
        Assertions.assertEquals(List.of(spot.getId()), fakeProductSpots.deactivatedSpotIds);
    }

    @Test
    public void testRemoveSpotWhenSoleOfSomeProductThrowsAndChangesNothing() {
        // 1. Arrange — the spot is the only one of some product
        final PickupSpot spot = fakeDao.create(OWNER_ID, DESC, FROM, TO);
        fakeProductSpots.countResult = 1;

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(PickupSpotInUseException.class, () -> service.removeSpot(OWNER_ID, spot.getId()));
        Assertions.assertTrue(fakeDao.findById(spot.getId()).orElseThrow().isActive());
        Assertions.assertTrue(fakeProductSpots.deactivatedSpotIds.isEmpty());
    }

    @Test
    public void testRemoveSpotWhenNotOwnerThrowsForbidden() {
        // 1. Arrange
        final PickupSpot spot = fakeDao.create(OTHER_USER_ID, DESC, FROM, TO);

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ForbiddenException.class, () -> service.removeSpot(OWNER_ID, spot.getId()));
    }

    @Test
    public void testUserHasAnySpotWhenNoneReturnsFalse() {
        // 2. Exercise
        final boolean result = service.userHasAnySpot(OWNER_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testUserHasAnySpotWhenHasOneReturnsTrue() {
        // 1. Arrange
        fakeDao.create(OWNER_ID, DESC, FROM, TO);

        // 2. Exercise
        final boolean result = service.userHasAnySpot(OWNER_ID);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    /** In-memory fake of {@link PickupSpotDao}: create/update/deactivate actually mutate state. */
    private static final class FakePickupSpotDao implements PickupSpotDao {
        private final List<PickupSpot> rows = new ArrayList<>();
        private long seq = 1;

        @Override
        public List<PickupSpot> findActiveByUserId(final Long userId) {
            return rows.stream().filter(PickupSpot::isActive)
                    .filter(s -> userId.equals(s.getUserId())).collect(Collectors.toList());
        }

        @Override
        public Optional<PickupSpot> findById(final Long spotId) {
            return rows.stream().filter(s -> spotId.equals(s.getId())).findFirst();
        }

        @Override
        public PickupSpot create(final Long userId, final String description,
                                 final LocalTime availabilityFrom, final LocalTime availabilityTo) {
            final PickupSpot spot = new PickupSpot(userWithId(userId), description, availabilityFrom, availabilityTo);
            ReflectionTestUtils.setField(spot, "id", seq++);
            rows.add(spot);
            return spot;
        }

        @Override
        public void update(final Long spotId, final String description,
                           final LocalTime availabilityFrom, final LocalTime availabilityTo) {
            findById(spotId).ifPresent(s -> s.updateDetails(description, availabilityFrom, availabilityTo));
        }

        @Override
        public void deactivate(final Long spotId) {
            findById(spotId).ifPresent(PickupSpot::deactivate);
        }
    }

    /** Fake collaborator: records cascade requests and returns a configurable "sole spot" count. */
    private static final class FakeProductPickupSpotService implements ProductPickupSpotService {
        private long countResult = 0;
        private final List<Long> deactivatedSpotIds = new ArrayList<>();

        @Override
        public List<PickupSpot> findOfferedByProductId(final Long productId) { return List.of(); }

        @Override
        public List<PickupSpot> syncOfferedSpots(final Long productId, final Long ownerUserId, final List<Long> desiredSpotIds) { return List.of(); }

        @Override
        public long countProductsOfferingOnlySpot(final Long spotId) { return countResult; }

        @Override
        public void deactivateOfferingsForSpot(final Long spotId) { deactivatedSpotIds.add(spotId); }
    }
}
