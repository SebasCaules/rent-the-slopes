package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.dto.SidebarNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    private final RentService rentService;

    @Autowired
    public DashboardController(final RentService rentService) {
        this.rentService = rentService;
    }

    // Sidebar layout (stable, hardcoded — small and unlikely to change).
    private static final List<RentStatus> ACTIVAS = Arrays.asList(
            RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING);
    private static final List<RentStatus> CADUCADAS = Arrays.asList(
            RentStatus.EXPIRED, RentStatus.PAYMENT_EXPIRED, RentStatus.PAYMENT_ACCEPTANCE_EXPIRED);
    private static final List<RentStatus> RECHAZADAS = Arrays.asList(
            RentStatus.REJECTED, RentStatus.CANCELLED, RentStatus.PAYMENT_CANCELLED);

    @RequestMapping("/dashboard/my-rents")
    public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser,
                                @RequestParam(value = "filter", required = false) final String[] filterParam,
                                @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        return buildView(filterParam, pageNumber, "renter", "rents",
                "/dashboard/my-rents", "dashboard.myRents.title",
                rentService.getStatusCountsAsRenter(authUser.getUserId()),
                selected -> rentService.getRenterRents(authUser.getUserId(), selected, pageNumber));
    }

    @RequestMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@AuthenticationPrincipal final AuthUser authUser,
                                       @RequestParam(value = "filter", required = false) final String[] filterParam,
                                       @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        return buildView(filterParam, pageNumber, "provider", "received",
                "/dashboard/my-products-rents", "dashboard.received.title",
                rentService.getStatusCountsAsProvider(authUser.getUserId()),
                selected -> rentService.getProviderRents(authUser.getUserId(), selected, pageNumber));
    }

    private ModelAndView buildView(final String[] filterParam, final int pageNumber,
                                   final String role, final String i18nPrefix,
                                   final String baseHref, final String pageTitleCode,
                                   final Map<RentStatus, Long> counts,
                                   final java.util.function.Function<Set<RentStatus>, Page<RentData>> fetch) {
        final Set<RentStatus> selected = parseFilters(filterParam);
        final Page<RentData> page = fetch.apply(selected);

        final List<SidebarNode> sections = new ArrayList<>();
        sections.add(buildActivas(i18nPrefix, selected, counts));
        sections.add(buildCerradas(i18nPrefix, selected, counts));

        final long totalCount = counts.values().stream().mapToLong(Long::longValue).sum();
        final String filterQueryString = buildFilterQueryString(filterParam);

        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("role", role);
        mav.addObject("baseHref", baseHref);
        mav.addObject("sections", sections);
        mav.addObject("rents", page.getContent());
        mav.addObject("page", page);
        mav.addObject("filterQueryString", filterQueryString);
        mav.addObject("pageTitleCode", pageTitleCode);
        mav.addObject("emptyTitleCode", "dashboard." + i18nPrefix + ".empty.title");
        mav.addObject("emptyMessageCode", "dashboard." + i18nPrefix + ".empty.message");
        mav.addObject("hasFilters", !selected.isEmpty());
        mav.addObject("totalCount", totalCount);
        mav.addObject("shownCount", page.getTotalCount());
        return mav;
    }

    private static String buildFilterQueryString(final String[] filterParam) {
        if (filterParam == null || filterParam.length == 0) return "";
        return Arrays.stream(filterParam)
                .filter(s -> s != null && !s.isEmpty())
                .map(s -> "filter=" + s)
                .collect(Collectors.joining("&"));
    }

    private static Set<RentStatus> parseFilters(final String[] filterParam) {
        if (filterParam == null) return Collections.emptySet();
        final Set<RentStatus> result = EnumSet.noneOf(RentStatus.class);
        for (final String slug : filterParam) {
            try {
                if (slug != null && !slug.isEmpty()) result.add(RentStatus.fromSlug(slug));
            } catch (IllegalArgumentException ignored) { /* unknown slug → ignored */ }
        }
        return result;
    }

    private static SidebarNode buildActivas(final String i18nPrefix, final Set<RentStatus> selected,
                                            final Map<RentStatus, Long> counts) {
        final List<SidebarNode> children = leaves(ACTIVAS, i18nPrefix, selected, counts);
        return aggregateNode("activas", "dashboard." + i18nPrefix + ".section.activas",
                ACTIVAS, children, selected, counts, /*expanded=*/ true);
    }

    private static SidebarNode buildCerradas(final String i18nPrefix, final Set<RentStatus> selected,
                                             final Map<RentStatus, Long> counts) {
        final List<SidebarNode> children = new ArrayList<>();
        children.add(leaf(RentStatus.PAYMENT_ACCEPTED, i18nPrefix, selected, counts));
        children.add(aggregateNode("caducadas", "dashboard." + i18nPrefix + ".subgroup.caducadas",
                CADUCADAS, leaves(CADUCADAS, i18nPrefix, selected, counts), selected, counts,
                /*expanded=*/ anySelected(CADUCADAS, selected)));
        children.add(aggregateNode("rechazadas", "dashboard." + i18nPrefix + ".subgroup.rechazadas",
                RECHAZADAS, leaves(RECHAZADAS, i18nPrefix, selected, counts), selected, counts,
                /*expanded=*/ anySelected(RECHAZADAS, selected)));

        final List<RentStatus> allClosed = new ArrayList<>();
        allClosed.add(RentStatus.PAYMENT_ACCEPTED);
        allClosed.addAll(CADUCADAS);
        allClosed.addAll(RECHAZADAS);
        return aggregateNode("cerradas", "dashboard." + i18nPrefix + ".section.cerradas",
                allClosed, children, selected, counts, /*expanded=*/ anySelected(allClosed, selected));
    }

    private static List<SidebarNode> leaves(final List<RentStatus> statuses, final String i18nPrefix,
                                            final Set<RentStatus> selected, final Map<RentStatus, Long> counts) {
        return statuses.stream().map(s -> leaf(s, i18nPrefix, selected, counts)).collect(Collectors.toList());
    }

    private static SidebarNode leaf(final RentStatus s, final String i18nPrefix,
                                    final Set<RentStatus> selected, final Map<RentStatus, Long> counts) {
        return new SidebarNode(
                s.getSlug(),
                "dashboard." + i18nPrefix + ".filter." + s.getSlug(),
                counts.getOrDefault(s, 0L),
                selected.contains(s),
                false,
                false,
                Collections.emptyList(),
                s.getSlug());
    }

    private static SidebarNode aggregateNode(final String id, final String labelCode,
                                             final List<RentStatus> covered, final List<SidebarNode> children,
                                             final Set<RentStatus> selected, final Map<RentStatus, Long> counts,
                                             final boolean expanded) {
        final long total = sumCounts(counts, covered);
        final int chosen = (int) covered.stream().filter(selected::contains).count();
        final boolean allChecked = !covered.isEmpty() && chosen == covered.size();
        final boolean indeterminate = chosen > 0 && chosen < covered.size();
        return new SidebarNode(id, labelCode, total, allChecked, indeterminate, expanded, children,
                joinSlugs(covered));
    }

    private static long sumCounts(final Map<RentStatus, Long> counts, final List<RentStatus> statuses) {
        long total = 0L;
        for (final RentStatus s : statuses) total += counts.getOrDefault(s, 0L);
        return total;
    }

    private static boolean anySelected(final List<RentStatus> statuses, final Set<RentStatus> selected) {
        return statuses.stream().anyMatch(selected::contains);
    }

    private static String joinSlugs(final List<RentStatus> statuses) {
        return statuses.stream().map(RentStatus::getSlug).collect(Collectors.joining(","));
    }
}
