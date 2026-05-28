package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.LocationStatus;
import ar.edu.itba.paw.persistence.LocationDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class LocationServiceImplTest {

    private static final Long LOCATION_ID = 42L;
    private static final Long ADMIN_ID = 99L;
    private static final String LOCATION_NAME = "[LOCATION_NAME]";
    private static final String COUNTRY_REGION = "[COUNTRY_REGION]";
    private static final String SLUG = "new-slug";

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
        final Location loc = new Location(LOCATION_NAME, COUNTRY_REGION, (ar.edu.itba.paw.models.User) null);
        // Force id so DAO mocks can return a "persisted" location with an identity.
        ReflectionTestUtils.setField(loc, "id", LOCATION_ID);
        return loc;
    }

    private Location activeLocation() {
        final Location loc = new Location(LOCATION_NAME, COUNTRY_REGION, "already-active");
        ReflectionTestUtils.setField(loc, "id", LOCATION_ID);
        return loc;
    }

    @Test
    public void testApproveWhenLocationIsPendingReturnsActivatedLocation() {
        // 1. Arrange
        final Location pending = pendingLocationWithoutRequester();
        Mockito.when(locationDao.findById(LOCATION_ID)).thenReturn(Optional.of(pending));

        // 2. Exercise
        final Location result = locationService.approve(LOCATION_ID, ADMIN_ID, SLUG);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(LOCATION_ID, result.getId());
        Assertions.assertEquals(LocationStatus.ACTIVE, result.getStatus());
        Assertions.assertEquals(SLUG, result.getSlug());
    }

    @Test
    public void testApproveWhenLocationNotFoundThrowsResourceNotFoundException() {
        // 1. Arrange
        Mockito.when(locationDao.findById(LOCATION_ID)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> locationService.approve(LOCATION_ID, ADMIN_ID, SLUG));
    }

    @Test
    public void testApproveWhenLocationNotPendingThrowsForbiddenException() {
        // 1. Arrange — already ACTIVE; cannot be approved again.
        Mockito.when(locationDao.findById(LOCATION_ID)).thenReturn(Optional.of(activeLocation()));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> locationService.approve(LOCATION_ID, ADMIN_ID, SLUG));
    }
}
