package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.dashboard.DashboardFilter;
import ar.edu.itba.paw.services.dashboard.DashboardGroup;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.dto.FilterOption;
import ar.edu.itba.paw.webapp.dto.TabItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Controller
public class DashboardController {

    private final RentService rentService;

    @Autowired
    public DashboardController(final RentService rentService) {
        this.rentService = rentService;
    }

    @RequestMapping("/dashboard/my-rents")
    public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser,
                                @RequestParam(value = "tab", required = false) final String tabParam,
                                @RequestParam(value = "filter", required = false) final String filterParam) {
        return buildView(tabParam, filterParam, "renter", "rents",
                "/dashboard/my-rents", "dashboard.myRents.title",
                rentService.getStatusCountsAsRenter(authUser.getUserId()),
                (group, filter) -> rentService.getRenterRents(authUser.getUserId(), group, filter));
    }

    @RequestMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@AuthenticationPrincipal final AuthUser authUser,
                                       @RequestParam(value = "tab", required = false) final String tabParam,
                                       @RequestParam(value = "filter", required = false) final String filterParam) {
        return buildView(tabParam, filterParam, "provider", "received",
                "/dashboard/my-products-rents", "dashboard.received.title",
                rentService.getStatusCountsAsProvider(authUser.getUserId()),
                (group, filter) -> rentService.getProviderRents(authUser.getUserId(), group, filter));
    }

    private ModelAndView buildView(final String tabParam, final String filterParam,
                                   final String role, final String i18nPrefix,
                                   final String baseHref, final String pageTitleCode,
                                   final Map<RentStatus, Long> counts,
                                   final java.util.function.BiFunction<DashboardGroup, DashboardFilter, List<RentData>> fetch) {
        final DashboardGroup group = DashboardGroup.fromSlug(tabParam).orElse(DashboardGroup.defaultGroup());
        // If the filter belongs to the other group (e.g. tab changed), drop it.
        final DashboardFilter filter = DashboardFilter.fromSlug(filterParam)
                .filter(f -> f.getGroup() == group)
                .orElse(null);

        final List<RentData> rents = fetch.apply(group, filter);

        final List<TabItem> mainTabs = new ArrayList<>();
        for (final DashboardGroup g : DashboardGroup.values()) {
            mainTabs.add(new TabItem(
                    g.getSlug(),
                    "dashboard." + i18nPrefix + ".tab." + g.getSlug(),
                    g.countFrom(counts),
                    baseHref + "?tab=" + g.getSlug(),
                    g == group,
                    g == DashboardGroup.ACTIVE));
        }

        final List<FilterOption> filterOptions = new ArrayList<>();
        filterOptions.add(new FilterOption("", "dashboard.filter.all", filter == null));
        for (final DashboardFilter f : DashboardFilter.forGroup(group)) {
            filterOptions.add(new FilterOption(
                    f.getSlug(),
                    "dashboard." + i18nPrefix + ".filter." + f.getSlug(),
                    filter == f));
        }

        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("role", role);
        mav.addObject("baseHref", baseHref);
        mav.addObject("activeTab", group.getSlug());
        mav.addObject("activeFilter", filter != null ? filter.getSlug() : "");
        mav.addObject("mainTabs", mainTabs);
        mav.addObject("filterOptions", filterOptions);
        mav.addObject("rents", rents);
        mav.addObject("pageTitleCode", pageTitleCode);
        mav.addObject("emptyTitleCode", "dashboard." + i18nPrefix + ".empty." + group.getSlug() + ".title");
        mav.addObject("emptyMessageCode", "dashboard." + i18nPrefix + ".empty." + group.getSlug() + ".message");
        return mav;
    }
}
