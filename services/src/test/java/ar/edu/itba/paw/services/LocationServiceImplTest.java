package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.LocationStatus;
import ar.edu.itba.paw.persistence.LocationDao;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class LocationServiceImplTest {

    private static final Long LOCATION_ID = 42L;
    private static final Long ADMIN_ID = 99L;
    private static final Long REQUESTER_ID = 7L;
    private static final Long NON_EXISTENT_USER_ID = 9999L;
    private static final String LOCATION_NAME = "[LOCATION_NAME]";
    private static final String COUNTRY_REGION = "[COUNTRY_REGION]";
    private static final String SLUG = "new-slug";
    private static final String PREFERRED_LANGUAGE = "es";
    private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 1, 1, 10, 0);

    @Mock
    private LocationDao locationDao;

    @Mock
    private ProductService productService;

    @Mock
    private EmailService emailService;

    @Mock
    private UserService userService;

    @InjectMocks
    private LocationServiceImpl locationService;

    private Location pendingLocationWithoutRequester() {
        final Location loc = new Location(LOCATION_NAME, COUNTRY_REGION, (User) null, REQUESTED_AT);
        // Force id so DAO mocks can return a "persisted" location with an identity.
        ReflectionTestUtils.setField(loc, "id", LOCATION_ID);
        return loc;
    }

    private Location pendingLocationWithRequester() {
        final User requester = userWithId(REQUESTER_ID, PREFERRED_LANGUAGE);
        final Location loc = new Location(LOCATION_NAME, COUNTRY_REGION, requester, REQUESTED_AT);
        ReflectionTestUtils.setField(loc, "id", LOCATION_ID);
        return loc;
    }

    private Location activeLocation() {
        final Location loc = new Location(LOCATION_NAME, COUNTRY_REGION, "already-active", REQUESTED_AT);
        ReflectionTestUtils.setField(loc, "id", LOCATION_ID);
        return loc;
    }

    private User userWithId(final Long id, final String preferredLanguage) {
        return User.builder()
                .id(id)
                .name("[NAME]")
                .surname("[SURNAME]")
                .email("user-" + id + "@example.test")
                .password("[PASSWORD]")
                .preferredLanguage(preferredLanguage)
                .build();
    }

    private Location locationWithIdAndStatus(final Long id, final LocationStatus status) {
        final Location loc = new Location(LOCATION_NAME, COUNTRY_REGION, "slug-" + id, REQUESTED_AT);
        ReflectionTestUtils.setField(loc, "id", id);
        ReflectionTestUtils.setField(loc, "status", status);
        return loc;
    }

    // ---------------------------------------------------------------------
    // requestLocation
    // ---------------------------------------------------------------------

    @Test
    public void testRequestLocationWhenUserExistsReturnsPendingLocation() {
        // 1. Arrange
        final User requester = userWithId(REQUESTER_ID, PREFERRED_LANGUAGE);
        Mockito.when(userService.findById(REQUESTER_ID)).thenReturn(Optional.of(requester));
        final Location persisted = new Location(LOCATION_NAME, COUNTRY_REGION, requester, REQUESTED_AT);
        ReflectionTestUtils.setField(persisted, "id", LOCATION_ID);
        Mockito.when(locationDao.createPending(LOCATION_NAME, COUNTRY_REGION, REQUESTER_ID)).thenReturn(persisted);

        // 2. Exercise
        final Location result = locationService.requestLocation(LOCATION_NAME, COUNTRY_REGION, REQUESTER_ID);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(LOCATION_ID, result.getId());
        Assertions.assertEquals(LOCATION_NAME, result.getName());
        Assertions.assertEquals(COUNTRY_REGION, result.getCountryRegion());
        Assertions.assertEquals(LocationStatus.PENDING, result.getStatus());
        Assertions.assertNull(result.getSlug());
        Assertions.assertEquals(requester, result.getRequester());
    }

    @Test
    public void testRequestLocationWhenUserNotFoundThrowsResourceNotFoundException() {
        // 1. Arrange
        Mockito.when(userService.findById(NON_EXISTENT_USER_ID)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> locationService.requestLocation(LOCATION_NAME, COUNTRY_REGION, NON_EXISTENT_USER_ID));
    }

    // ---------------------------------------------------------------------
    // createByAdmin
    // ---------------------------------------------------------------------

    @Test
    public void testCreateByAdminReturnsActiveLocation() {
        // 1. Arrange
        final Location persisted = new Location(LOCATION_NAME, COUNTRY_REGION, SLUG, REQUESTED_AT);
        ReflectionTestUtils.setField(persisted, "id", LOCATION_ID);
        Mockito.when(locationDao.createActive(LOCATION_NAME, COUNTRY_REGION, SLUG)).thenReturn(persisted);

        // 2. Exercise
        final Location result = locationService.createByAdmin(LOCATION_NAME, COUNTRY_REGION, SLUG);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(LOCATION_ID, result.getId());
        Assertions.assertEquals(LOCATION_NAME, result.getName());
        Assertions.assertEquals(COUNTRY_REGION, result.getCountryRegion());
        Assertions.assertEquals(LocationStatus.ACTIVE, result.getStatus());
        Assertions.assertEquals(SLUG, result.getSlug());
        Assertions.assertNull(result.getRequester());
    }

    // ---------------------------------------------------------------------
    // approve
    // ---------------------------------------------------------------------

    @Test
    public void testApproveWhenLocationIsPendingWithoutRequesterReturnsActivatedLocation() {
        // 1. Arrange
        final Location pending = pendingLocationWithoutRequester();
        Mockito.when(locationDao.findByIdWithRequester(LOCATION_ID)).thenReturn(Optional.of(pending));

        // 2. Exercise
        final Location result = locationService.approve(LOCATION_ID, ADMIN_ID, SLUG);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(LOCATION_ID, result.getId());
        Assertions.assertEquals(LocationStatus.ACTIVE, result.getStatus());
        Assertions.assertEquals(SLUG, result.getSlug());
    }

    @Test
    public void testApproveWhenLocationIsPendingWithRequesterReturnsActivatedLocation() {
        // 1. Arrange — happy path with email cascade. The observable contract is the location
        // mutated to ACTIVE and the slug set; the email side-effect is asserted indirectly through
        // not throwing (no Mockito.verify per docs/testing.md).
        final Location pending = pendingLocationWithRequester();
        Mockito.when(locationDao.findByIdWithRequester(LOCATION_ID)).thenReturn(Optional.of(pending));
        Mockito.when(productService.activatePendingForLocation(LOCATION_ID)).thenReturn(2);

        // 2. Exercise
        final Location result = locationService.approve(LOCATION_ID, ADMIN_ID, SLUG);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(LOCATION_ID, result.getId());
        Assertions.assertEquals(LocationStatus.ACTIVE, result.getStatus());
        Assertions.assertEquals(SLUG, result.getSlug());
        Assertions.assertEquals(REQUESTER_ID, result.getRequester().getId());
    }

    @Test
    public void testApproveWhenLocationNotFoundThrowsResourceNotFoundException() {
        // 1. Arrange
        Mockito.when(locationDao.findByIdWithRequester(LOCATION_ID)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> locationService.approve(LOCATION_ID, ADMIN_ID, SLUG));
    }

    @Test
    public void testApproveWhenLocationNotPendingThrowsConflictException() {
        // 1. Arrange — already ACTIVE; cannot be approved again.
        Mockito.when(locationDao.findByIdWithRequester(LOCATION_ID)).thenReturn(Optional.of(activeLocation()));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> locationService.approve(LOCATION_ID, ADMIN_ID, SLUG));
    }

    // ---------------------------------------------------------------------
    // reject
    // ---------------------------------------------------------------------

    @Test
    public void testRejectWhenLocationIsPendingWithoutRequesterReturnsRejectedLocation() {
        // 1. Arrange
        final Location pending = pendingLocationWithoutRequester();
        Mockito.when(locationDao.findByIdWithRequester(LOCATION_ID)).thenReturn(Optional.of(pending));

        // 2. Exercise
        final Location result = locationService.reject(LOCATION_ID, ADMIN_ID);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(LOCATION_ID, result.getId());
        Assertions.assertEquals(LocationStatus.REJECTED, result.getStatus());
    }

    @Test
    public void testRejectWhenLocationIsPendingWithRequesterReturnsRejectedLocation() {
        // 1. Arrange — happy path with email cascade.
        final Location pending = pendingLocationWithRequester();
        Mockito.when(locationDao.findByIdWithRequester(LOCATION_ID)).thenReturn(Optional.of(pending));

        // 2. Exercise
        final Location result = locationService.reject(LOCATION_ID, ADMIN_ID);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(LOCATION_ID, result.getId());
        Assertions.assertEquals(LocationStatus.REJECTED, result.getStatus());
        Assertions.assertEquals(REQUESTER_ID, result.getRequester().getId());
    }

    @Test
    public void testRejectWhenLocationNotFoundThrowsResourceNotFoundException() {
        // 1. Arrange
        Mockito.when(locationDao.findByIdWithRequester(LOCATION_ID)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> locationService.reject(LOCATION_ID, ADMIN_ID));
    }

    @Test
    public void testRejectWhenLocationNotPendingThrowsConflictException() {
        // 1. Arrange
        Mockito.when(locationDao.findByIdWithRequester(LOCATION_ID)).thenReturn(Optional.of(activeLocation()));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> locationService.reject(LOCATION_ID, ADMIN_ID));
    }

    // ---------------------------------------------------------------------
    // findFeatured — passthrough to the DAO featured query (the id/status filtering
    // now lives in SQL: see LocationJpaDaoTest#testFindFeatured*)
    // ---------------------------------------------------------------------

    @Test
    public void testFindFeaturedReturnsTheFeaturedLocationsResolvedByTheDao() {
        // 1. Arrange — the DAO already filters by ACTIVE status and featured ids in SQL; the
        // service just returns what it gets back.
        final Location featured1 = locationWithIdAndStatus(1L, LocationStatus.ACTIVE);
        final Location featured2 = locationWithIdAndStatus(2L, LocationStatus.ACTIVE);
        Mockito.when(locationDao.findFeatured())
                .thenReturn(List.of(featured1, featured2));
        final List<Long> expectedIds = List.of(1L, 2L);

        // 2. Exercise
        final List<Location> result = locationService.findFeatured();

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Location::getId).toList());
    }
}
