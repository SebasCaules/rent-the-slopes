package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.services.LocationService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReportService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.dto.NavbarCounters;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")
public class CurrentUserAdvice {

    private final UserService userService;
    private final RentService rentService;
    private final ReportService reportService;
    private final LocationService locationService;

    @Autowired
    public CurrentUserAdvice(final UserService userService,
                             final RentService rentService,
                             final ReportService reportService,
                             final LocationService locationService) {
        this.userService = userService;
        this.rentService = rentService;
        this.reportService = reportService;
        this.locationService = locationService;
    }

    @ModelAttribute("loggedUser")
    public User loggedUser() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        final Object principal = auth.getPrincipal();
        if (!(principal instanceof AuthUser)) {
            return null;
        }
        final AuthUser authUser = (AuthUser) principal;
        return userService.findById(authUser.getUserId()).orElse(authUser.getUser());
    }

    @ModelAttribute("navbarCounters")
    public NavbarCounters navbarCounters(@ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (loggedUser == null) {
            return NavbarCounters.EMPTY;
        }
        final Long userId = loggedUser.getId();
        final boolean renterPending = rentService.hasRenterPendingAction(userId);
        final boolean providerPending = rentService.hasProviderPendingAction(userId);
        // Pending admin question on a moderation report → dot on "My listings" (the inbox lives
        // under /my-listings/reports), kept separate from the rent-request dot on "Requests".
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
