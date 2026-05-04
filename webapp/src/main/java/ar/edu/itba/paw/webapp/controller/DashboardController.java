package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReviewService;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.dto.RentFilterTab;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

@Controller
public class DashboardController {

    private final RentService rentService;
    private final ReviewService reviewService;

    @Autowired
    public DashboardController(final RentService rentService, final ReviewService reviewService) {
        this.rentService = rentService;
        this.reviewService = reviewService;
    }

    @RequestMapping("/dashboard/my-rents")
    public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser,
                                @RequestParam(value = "filter", required = false) final String filterParam,
                                @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        return buildView(filterParam, pageNumber, "renter", "rents",
                "/dashboard/my-rents", "dashboard.myRents.title",
                authUser.getUserId(),
                rentService.getDashboardCountsAsRenter(authUser.getUserId()),
                category -> rentService.getRenterDashboardRents(authUser.getUserId(), category, pageNumber),
                rentService::assembleAsRenter);
    }

    @RequestMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@AuthenticationPrincipal final AuthUser authUser,
                                       @RequestParam(value = "filter", required = false) final String filterParam,
                                       @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        return buildView(filterParam, pageNumber, "provider", "received",
                "/dashboard/my-products-rents", "dashboard.received.title",
                authUser.getUserId(),
                rentService.getDashboardCountsAsProvider(authUser.getUserId()),
                category -> rentService.getProviderDashboardRents(authUser.getUserId(), category, pageNumber),
                rentService::assembleAsProvider);
    }

    private ModelAndView buildView(final String filterParam, final int pageNumber,
                                   final String role, final String i18nPrefix,
                                   final String baseHref, final String pageTitleCode,
                                   final Long userId,
                                   final Map<RentDashboardCategory, Long> counts,
                                   final Function<RentDashboardCategory, Page<Rent>> fetch,
                                   final Function<List<Rent>, List<RentData>> assembler) {
        final RentFilterTab selectedTab = RentFilterTab.fromSlugOrDefault(filterParam);
        final Page<Rent> page = fetch.apply(selectedTab.getCategory());
        final List<RentData> rents = assembler.apply(page.getContent());
        final Map<String, Long> tabCounts = computeTabCounts(counts);
        final long totalCount = counts.values().stream().mapToLong(Long::longValue).sum();
        final String filterQueryString = buildFilterQueryString(filterParam);
        final Set<Long> reviewableRentIds = "renter".equals(role)
                ? computeReviewableRentIds(userId, rents)
                : Collections.emptySet();

        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("role", role);
        mav.addObject("i18nPrefix", i18nPrefix);
        mav.addObject("baseHref", baseHref);
        mav.addObject("tabs", Arrays.asList(RentFilterTab.values()));
        mav.addObject("tabCounts", tabCounts);
        mav.addObject("selectedTab", selectedTab.getSlug());
        mav.addObject("pageTitleCode", pageTitleCode);
        mav.addObject("emptyTitleCode", "dashboard." + i18nPrefix + ".empty.title");
        mav.addObject("emptyMessageCode", "dashboard." + i18nPrefix + ".empty.message");
        mav.addObject("totalCount", totalCount);
        mav.addObject("shownCount", page.getTotalCount());
        mav.addObject("page", page);
        mav.addObject("filterQueryString", filterQueryString);
        mav.addObject("reviewableRentIds", reviewableRentIds);

        if (selectedTab == RentFilterTab.ACTIVAS) {
            mav.addObject("groupedRows", rentService.groupForActiveTab(rents));
        } else if (selectedTab == RentFilterTab.FINALIZADAS) {
            mav.addObject("groupedRows", rentService.groupForFinishedTab(rents));
        } else {
            mav.addObject("rents", rents);
        }
        return mav;
    }

    private Set<Long> computeReviewableRentIds(final Long userId, final List<RentData> rents) {
        final List<Long> finishedRentIds = new ArrayList<>();
        for (final RentData r : rents) {
            if (r.isFinished()) finishedRentIds.add(r.getRentId());
        }
        if (finishedRentIds.isEmpty()) return Collections.emptySet();
        final Set<Long> reviewed = reviewService.findReviewedRentIds(userId, finishedRentIds);
        final Set<Long> reviewable = new HashSet<>(finishedRentIds);
        reviewable.removeAll(reviewed);
        return reviewable;
    }

    private static String buildFilterQueryString(final String filterParam) {
        if (filterParam == null || filterParam.isEmpty()) return "";
        return "filter=" + filterParam;
    }

    private static Map<String, Long> computeTabCounts(final Map<RentDashboardCategory, Long> counts) {
        final Map<String, Long> result = new HashMap<>();
        for (final RentFilterTab tab : RentFilterTab.values()) {
            result.put(tab.getSlug(), counts.getOrDefault(tab.getCategory(), 0L));
        }
        return result;
    }

}
