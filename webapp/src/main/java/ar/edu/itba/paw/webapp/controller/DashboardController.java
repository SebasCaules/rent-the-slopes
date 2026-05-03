package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.dto.RentData;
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
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    private static final List<RentStatus> ACTIVE_ROW_ORDER = Arrays.asList(
            RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING);

    private final RentService rentService;
    private final UserService userService;

    @Autowired
    public DashboardController(final RentService rentService, final UserService userService) {
        this.rentService = rentService;
        this.userService = userService;
    }

    @RequestMapping("/dashboard/my-rents")
    public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser,
                                @RequestParam(value = "filter", required = false) final String filterParam,
                                @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        return buildView(filterParam, pageNumber, "renter", "rents",
                "/dashboard/my-rents", "dashboard.myRents.title",
                rentService.getStatusCountsAsRenter(authUser.getUserId()),
                tab -> rentService.getRenterRents(authUser.getUserId(), tab.getStatuses(), pageNumber),
                rent -> rent.getProduct() != null ? rent.getProduct().getProviderId() : null);
    }

    @RequestMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@AuthenticationPrincipal final AuthUser authUser,
                                       @RequestParam(value = "filter", required = false) final String filterParam,
                                       @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        return buildView(filterParam, pageNumber, "provider", "received",
                "/dashboard/my-products-rents", "dashboard.received.title",
                rentService.getStatusCountsAsProvider(authUser.getUserId()),
                tab -> rentService.getProviderRents(authUser.getUserId(), tab.getStatuses(), pageNumber),
                Rent::getRenterId);
    }

    private ModelAndView buildView(final String filterParam, final int pageNumber,
                                   final String role, final String i18nPrefix,
                                   final String baseHref, final String pageTitleCode,
                                   final Map<RentStatus, Long> counts,
                                   final Function<RentFilterTab, Page<Rent>> fetch,
                                   final Function<Rent, Long> counterpartyIdFn) {
        final RentFilterTab selectedTab = RentFilterTab.fromSlugOrDefault(filterParam);
        final Page<Rent> page = fetch.apply(selectedTab);
        final List<RentData> rents = toRentDataList(page.getContent(), counterpartyIdFn);
        final Map<String, Long> tabCounts = computeTabCounts(counts);
        final long totalCount = counts.values().stream().mapToLong(Long::longValue).sum();
        final String filterQueryString = buildFilterQueryString(filterParam);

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

        if (selectedTab == RentFilterTab.ACTIVAS) {
            mav.addObject("activeRows", groupForActiveRows(rents));
        } else {
            mav.addObject("rents", rents);
        }
        return mav;
    }

    private List<RentData> toRentDataList(final List<Rent> rents,
                                          final Function<Rent, Long> counterpartyIdFn) {
        if (rents.isEmpty()) return Collections.emptyList();
        final Set<Long> ids = rents.stream()
                .map(counterpartyIdFn)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        final Map<Long, User> byId = userService.findByIds(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a, HashMap::new));
        return rents.stream()
                .map(r -> {
                    final User other = byId.get(counterpartyIdFn.apply(r));
                    return other != null ? RentData.of(r, other) : null;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    private static String buildFilterQueryString(final String filterParam) {
        if (filterParam == null || filterParam.isEmpty()) return "";
        return "filter=" + filterParam;
    }

    private static Map<String, Long> computeTabCounts(final Map<RentStatus, Long> counts) {
        final Map<String, Long> result = new HashMap<>();
        for (final RentFilterTab tab : RentFilterTab.values()) {
            long total = 0L;
            for (final RentStatus s : tab.getStatuses()) total += counts.getOrDefault(s, 0L);
            result.put(tab.getSlug(), total);
        }
        return result;
    }

    /**
     * Groups the active-tab rents by their RentStatus, preserving the row order
     * (PENDING → APPROVED → PAYMENT_PENDING). Empty rows are kept so the UI can
     * render placeholders.
     */
    private static Map<String, List<RentData>> groupForActiveRows(final List<RentData> rents) {
        final Map<RentStatus, List<RentData>> bucket = new EnumMap<>(RentStatus.class);
        for (final RentStatus s : ACTIVE_ROW_ORDER) bucket.put(s, new ArrayList<>());
        for (final RentData r : rents) {
            final List<RentData> list = bucket.get(r.getRentStatus());
            if (list != null) list.add(r);
        }
        final Map<String, List<RentData>> ordered = new LinkedHashMap<>();
        for (final RentStatus s : ACTIVE_ROW_ORDER) ordered.put(s.getSlug(), bucket.get(s));
        return ordered;
    }
}
