package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.services.dto.NavbarCounters;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class NavbarServiceImplTest {

    private static final Long USER_ID = 7L;

    @Mock private RentService rentService;
    @Mock private ReportService reportService;
    @Mock private LocationService locationService;

    @InjectMocks private NavbarServiceImpl navbarService;

    @Test
    public void testGetNavbarCountersWhenNullUserReturnsEmpty() {
        // 1. Arrange — anonymous request (no logged user)

        // 2. Exercise
        final NavbarCounters result = navbarService.getNavbarCounters(null);

        // 3. Assert
        Assertions.assertFalse(result.isAnyPending());
    }

    @Test
    public void testGetNavbarCountersWhenNonAdminAggregatesUserSignalsOnly() {
        // 1. Arrange — non-admin user: provider action + a pending listings question + unverified email,
        // no renter action. The admin-only signals must NOT be queried for a non-admin.
        final User user = Mockito.mock(User.class);
        Mockito.when(user.getId()).thenReturn(USER_ID);
        Mockito.when(user.isVerified()).thenReturn(false);
        Mockito.when(user.getRole()).thenReturn(UserRole.USER);
        Mockito.when(rentService.hasRenterPendingAction(USER_ID)).thenReturn(false);
        Mockito.when(rentService.hasProviderPendingAction(USER_ID)).thenReturn(true);
        Mockito.when(reportService.countReportsAwaitingProviderResponse(USER_ID)).thenReturn(2L);

        // 2. Exercise
        final NavbarCounters result = navbarService.getNavbarCounters(user);

        // 3. Assert
        Assertions.assertFalse(result.isRenterPending());
        Assertions.assertTrue(result.isProviderPending());
        Assertions.assertTrue(result.isListingsPending());
        Assertions.assertTrue(result.isEmailUnverified());
        Assertions.assertFalse(result.isAdminReportsPending());
        Assertions.assertFalse(result.isAdminLocationsPending());
    }

    @Test
    public void testGetNavbarCountersWhenAdminIncludesAdminSignals() {
        // 1. Arrange — admin user: verified, no rent/listings signals, but a pending reports queue.
        final User user = Mockito.mock(User.class);
        Mockito.when(user.getId()).thenReturn(USER_ID);
        Mockito.when(user.isVerified()).thenReturn(true);
        Mockito.when(user.getRole()).thenReturn(UserRole.ADMIN);
        Mockito.when(rentService.hasRenterPendingAction(USER_ID)).thenReturn(false);
        Mockito.when(rentService.hasProviderPendingAction(USER_ID)).thenReturn(false);
        Mockito.when(reportService.countReportsAwaitingProviderResponse(USER_ID)).thenReturn(0L);
        Mockito.when(reportService.hasPendingReports()).thenReturn(true);
        Mockito.when(locationService.hasPendingLocations()).thenReturn(false);

        // 2. Exercise
        final NavbarCounters result = navbarService.getNavbarCounters(user);

        // 3. Assert
        Assertions.assertFalse(result.isEmailUnverified());
        Assertions.assertTrue(result.isAdminReportsPending());
        Assertions.assertFalse(result.isAdminLocationsPending());
        Assertions.assertTrue(result.isAdminPending());
    }
}
