package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
public class MyListingsController {

    // Statuses the provider can filter by from the my-listings panel.
    // DELETED is intentionally excluded — it is hidden from the panel entirely
    // (the DAO also enforces this server-side regardless of what the client sends).
    private static final List<ProductStatus> FILTERABLE_STATUSES =
            List.of(ProductStatus.ACTIVE, ProductStatus.PAUSED);

    private final ProductService productService;
    private final ReportService reportService;
    private final RentService rentService;

    @Autowired
    public MyListingsController(final ProductService productService, final ReportService reportService,
                                final RentService rentService) {
        this.productService = productService;
        this.reportService = reportService;
        this.rentService = rentService;
    }

    @ModelAttribute("filterableStatuses")
    public List<ProductStatus> filterableStatuses() {
        return FILTERABLE_STATUSES;
    }

    @ModelAttribute("categories")
    public Category[] categories() {
        return Category.values();
    }

    @GetMapping("/my-listings")
    public ModelAndView myListings(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
            @RequestParam(value = "status",   required = false) final List<String> statusSlugs,
            @RequestParam(value = "category", required = false) final List<String> categorySlugs,
            @RequestParam(value = "search",   required = false) final String search,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {

        final List<ProductStatus> statuses = parseSlugs(statusSlugs, MyListingsController::tryParseStatusForFilter);
        final List<Category>      categories = parseSlugs(categorySlugs, Category::tryFromSlug);

        // Service normalizes the query (trim + null-on-empty) and clamps the page number.
        final Page<Product> page = productService.getProductsByProvider(
                loggedUser.getId(), statuses, categories, search, pageNumber);
        final List<Product> publications = page.getContent();
        final long reportsAwaitingCount = reportService.countReportsAwaitingProviderResponse(loggedUser.getId());

        // "Stale" alert: products in the current page that are ACTIVE and have no non-cancelled
        // rent activity in the last 30 days. Computed on the displayed page only — keeps the
        // query scoped and avoids any N+1 risk. Non-ACTIVE products are not flagged.
        final List<Long> activeIdsOnPage = publications.stream()
                .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                .map(Product::getId)
                .collect(Collectors.toList());
        final Set<Long> staleProductIds = rentService.findStaleProductIds(activeIdsOnPage);

        final Set<String> selectedStatusSlugs = statuses.stream()
                .map(ProductStatus::getSlug)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        final Set<String> selectedCategorySlugs = categories.stream()
                .map(Category::getSlug)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        final ModelAndView mav = new ModelAndView("my-listings/products");
        mav.addObject("page", page);
        mav.addObject("publications", publications);
        mav.addObject("reportsAwaitingCount", reportsAwaitingCount);
        mav.addObject("selectedStatusSlugs",   selectedStatusSlugs);
        mav.addObject("selectedCategorySlugs", selectedCategorySlugs);
        mav.addObject("searchQuery",           search == null ? "" : search.trim());
        mav.addObject("staleProductIds",       staleProductIds);
        mav.addObject("staleCount",            (long) staleProductIds.size());
        return mav;
    }

    private static Optional<ProductStatus> tryParseStatusForFilter(final String slug) {
        // Defence-in-depth: even if a client crafts ?status=deleted manually, the DAO still
        // excludes DELETED, but we also drop it here so it never reaches the WHERE IN clause.
        if (slug == null) return Optional.empty();
        for (final ProductStatus s : FILTERABLE_STATUSES) {
            if (s.getSlug().equalsIgnoreCase(slug)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    private static <E> List<E> parseSlugs(final List<String> slugs,
                                          final Function<String, Optional<E>> parser) {
        if (slugs == null || slugs.isEmpty()) return Collections.emptyList();
        final List<E> result = new ArrayList<>();
        for (final String slug : slugs) {
            if (slug == null || slug.isBlank()) continue;
            parser.apply(slug).ifPresent(result::add);
        }
        return result;
    }
}
