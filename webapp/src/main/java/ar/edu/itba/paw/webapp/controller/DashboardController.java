package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReviewService;
import ar.edu.itba.paw.services.dto.RentDashboardView;
import ar.edu.itba.paw.webapp.dto.RentFilterTab;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@Controller
public class DashboardController {

    private final RentService rentService;
    private final ReviewService reviewService;

    @Autowired
    public DashboardController(final RentService rentService, final ReviewService reviewService) {
        this.rentService = rentService;
        this.reviewService = reviewService;
    }

    @GetMapping("/dashboard/my-rents")
    public ModelAndView myRents(@ModelAttribute("loggedUser") final User loggedUser,
                                @RequestParam(value = "filter", required = false) final String filterParam,
                                @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        final RentFilterTab selectedTab = RentFilterTab.fromSlugOrDefault(filterParam);
        final RentDashboardView view = rentService.buildRenterDashboardView(
                loggedUser.getId(), selectedTab.getCategory(), pageNumber);
        final Set<Long> reviewableRentIds =
                reviewService.findReviewableRentIds(loggedUser.getId(), view.getRents());
        return renderDashboard(view, selectedTab, reviewableRentIds,
                "renter", "rents", "/dashboard/my-rents", "dashboard.myRents.title");
    }

    @GetMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@ModelAttribute("loggedUser") final User loggedUser,
                                       @RequestParam(value = "filter", required = false) final String filterParam,
                                       @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        final RentFilterTab selectedTab = RentFilterTab.fromSlugOrDefault(filterParam);
        final RentDashboardView view = rentService.buildProviderDashboardView(
                loggedUser.getId(), selectedTab.getCategory(), pageNumber);
        return renderDashboard(view, selectedTab, Collections.emptySet(),
                "provider", "received", "/dashboard/my-products-rents", "dashboard.received.title");
    }

    private ModelAndView renderDashboard(final RentDashboardView view,
                                         final RentFilterTab selectedTab,
                                         final Set<Long> reviewableRentIds,
                                         final String role,
                                         final String i18nPrefix,
                                         final String baseHref,
                                         final String pageTitleCode) {
        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("role", role);
        mav.addObject("i18nPrefix", i18nPrefix);
        mav.addObject("baseHref", baseHref);
        mav.addObject("tabs", Arrays.asList(RentFilterTab.values()));
        mav.addObject("tabCounts", computeTabCounts(view.getCategoryCounts()));
        mav.addObject("selectedTab", selectedTab.getSlug());
        mav.addObject("pageTitleCode", pageTitleCode);
        mav.addObject("emptyTitleCode", "dashboard." + i18nPrefix + ".empty.title");
        mav.addObject("emptyMessageCode", "dashboard." + i18nPrefix + ".empty.message");
        mav.addObject("totalCount", view.getTotalCount());
        mav.addObject("shownCount", view.getPage().getTotalCount());
        mav.addObject("page", view.getPage());
        mav.addObject("reviewableRentIds", reviewableRentIds);

        if (view.getGroupedRows() != null) {
            mav.addObject("groupedRows", view.getGroupedRows());
        } else {
            mav.addObject("rents", view.getRents());
        }
        return mav;
    }

    private static Map<String, Long> computeTabCounts(final Map<RentDashboardCategory, Long> counts) {
        final Map<String, Long> result = new HashMap<>();
        for (final RentFilterTab tab : RentFilterTab.values()) {
            result.put(tab.getSlug(), counts.getOrDefault(tab.getCategory(), 0L));
        }
        return result;
    }
}
