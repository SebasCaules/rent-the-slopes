package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.services.dto.NavbarCounters;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NavbarServiceImpl implements NavbarService {

    private final RentService rentService;
    private final ReportService reportService;
    private final LocationService locationService;

    @Autowired
    public NavbarServiceImpl(final RentService rentService,
                             final ReportService reportService,
                             final LocationService locationService) {
        this.rentService = rentService;
        this.reportService = reportService;
        this.locationService = locationService;
    }

    @Override
    @Transactional(readOnly = true)
    public NavbarCounters getNavbarCounters(final User loggedUser) {
        if (loggedUser == null) {
            return NavbarCounters.EMPTY;
        }
        final Long userId = loggedUser.getId();
        final boolean renterPending = rentService.hasRenterPendingAction(userId);
        final boolean providerPending = rentService.hasProviderPendingAction(userId);
        // Pending admin question on a moderation report → dot on "My listings" (the inbox lives under
        // /my-listings/reports), kept separate from the rent-request dot on "Requests".
        final boolean listingsPending = reportService.countReportsAwaitingProviderResponse(userId) > 0;
        final boolean emailUnverified = !loggedUser.isVerified();
        boolean adminReports = false;
        boolean adminLocations = false;
        if (loggedUser.getRole() == UserRole.ADMIN) {
            adminReports = reportService.hasPendingReports();
            adminLocations = locationService.hasPendingLocations();
        }
        return new NavbarCounters(renterPending, providerPending, listingsPending, emailUnverified,
                adminReports, adminLocations);
    }
}
