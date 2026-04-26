package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    private final RentService rentService;

    @Autowired
    public DashboardController(final RentService rentService) {
        this.rentService = rentService;
    }

    @RequestMapping("/dashboard/my-rents")
    public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser) {
        final List<RentData> rents = rentService.getRentsAsRenterWithCounterparty(authUser.getUserId());
        return buildDashboardView(rents, "renter", "dashboard.myRents.title",
                "dashboard.myRents.empty");
    }

    @RequestMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@AuthenticationPrincipal final AuthUser authUser) {
        final List<RentData> rents = rentService.getRentsAsProviderWithCounterparty(authUser.getUserId());
        return buildDashboardView(rents, "provider", "dashboard.received.title",
                "dashboard.received.empty");
    }

    private ModelAndView buildDashboardView(final List<RentData> rents, final String role,
                                            final String pageTitleCode, final String emptyMessageCode) {
        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("pendingRents", filterByStatus(rents, RentStatus.PENDING));
        mav.addObject("activeRents",  filterByStatus(rents, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING));
        mav.addObject("closedRents",  filterExcluding(rents, RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING));
        mav.addObject("pageTitleCode", pageTitleCode);
        mav.addObject("emptyMessageCode", emptyMessageCode);
        mav.addObject("role", role);
        return mav;
    }

    private List<RentData> filterByStatus(final List<RentData> list, final RentStatus... statuses) {
        final EnumSet<RentStatus> set = EnumSet.copyOf(Arrays.asList(statuses));
        return list.stream().filter(r -> set.contains(r.getRentStatus())).collect(Collectors.toList());
    }

    private List<RentData> filterExcluding(final List<RentData> list, final RentStatus... statuses) {
        final EnumSet<RentStatus> set = EnumSet.copyOf(Arrays.asList(statuses));
        return list.stream().filter(r -> !set.contains(r.getRentStatus())).collect(Collectors.toList());
    }
}
