package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.OrderDirection;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.FavoriteService;
import ar.edu.itba.paw.services.LocationService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.dto.CatalogItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
public class CatalogController {

    private static final Logger LOGGER = LoggerFactory.getLogger(CatalogController.class);

    private static final String SIZE_PREFIX = "size.";

    private static final Map<Category, List<Size>> APPLICABLE_SIZES_BY_CATEGORY =
            buildApplicableSizesByCategory();

    private static final Map<String, String> SORT_OPTIONS = buildSortOptions();
    private static final String DEFAULT_ORDER_BY_SLUG  = CatalogOrderBy.TITLE.getSlug();
    private static final String DEFAULT_DIRECTION_SLUG = OrderDirection.ASC.getSlug();

    private final ProductService productService;
    private final FavoriteService favoriteService;
    private final LocationService locationService;

    @Autowired
    public CatalogController(final ProductService productService,
                             final FavoriteService favoriteService,
                             final LocationService locationService) {
        this.productService = productService;
        this.favoriteService = favoriteService;
        this.locationService = locationService;
    }

    @ModelAttribute("locations")
    public List<Location> locations() {
        return locationService.findAllActive();
    }

    @ModelAttribute("categories")
    public Category[] categories() {
        return Category.values();
    }

    @ModelAttribute("genders")
    public Gender[] genders() {
        return Gender.values();
    }

    @ModelAttribute("conditions")
    public Condition[] conditions() {
        return Condition.values();
    }

    @ModelAttribute("currencies")
    public Currency[] currencies() {
        return Currency.values();
    }

    @RequestMapping(value = "/catalog", method = RequestMethod.GET)
    public ModelAndView catalog(
            @RequestParam(value = "location",   required = false) final List<String> locationSlugs,
            @RequestParam(value = "category",   required = false) final List<String> categorySlugs,
            @RequestParam(value = "gender",     required = false) final List<String> genderSlugs,
            @RequestParam(value = "condition",  required = false) final List<String> conditionSlugs,
            @RequestParam(value = "currency",   required = false) final List<String> currencySlugs,
            @RequestParam(value = "search",     required = false) final String query,
            @RequestParam(value = "orderBy",    required = false) final String orderBySlug,
            @RequestParam(value = "direction",  required = false) final String directionSlug,
            @RequestParam(value = "page",       defaultValue = "1")  final int pageNumber,
            @RequestParam(value = "dateFrom",  required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)       final LocalDate dateFromParam,
            @RequestParam(value = "dateTo",    required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)       final LocalDate dateToParam,
            @RequestParam                                             final MultiValueMap<String, String> allParams,
            @ModelAttribute(value = "loggedUser", binding = false)    final User loggedUser) {

        final List<Category>  categories = parseSlugs(categorySlugs,  Category::tryFromSlug);
        final List<Gender>    genders    = parseSlugs(genderSlugs,    Gender::tryFromSlug);
        final List<Condition> conditions = parseSlugs(conditionSlugs, Condition::tryFromSlug);
        final List<Currency>  currencies = parseSlugs(currencySlugs,  Currency::tryFromSlug);

        final CatalogOrderBy  orderBy   = parseEnum(orderBySlug,   CatalogOrderBy::tryFromSlug);
        final OrderDirection  direction = parseEnum(directionSlug, OrderDirection::tryFromSlug);

        final Map<Category, Set<Size>> categoryFilters = parseCategoryFilters(categories, allParams);

        final LocalDate[] dateRange = normalizeDateFilter(dateFromParam, dateToParam);
        final LocalDate dateFrom = dateRange[0];
        final LocalDate dateTo   = dateRange[1];
        
        final List<Location> resolvedLocations = resolveLocationSlugs(locationSlugs);
        final List<Long>     resolvedLocationIds = resolvedLocations.stream()
                .map(Location::getId).collect(Collectors.toList());
        final Set<String>    selectedLocationSlugs = resolvedLocations.stream()
                .map(Location::getSlug).collect(Collectors.toCollection(LinkedHashSet::new));

        final CatalogCriteria criteria = new CatalogCriteria(
                resolvedLocationIds, categoryFilters, genders, conditions, currencies,
                query, pageNumber, orderBy, direction, dateFrom, dateTo
        );

        final Page<CatalogItem> resultPage = productService.searchCatalog(criteria);

        final Set<Long> favoriteProductIds = loggedUser != null
                ? favoriteService.getFavoriteProductIds(loggedUser.getId())
                : Collections.emptySet();

        final ModelAndView mav = new ModelAndView("catalog/catalog");
        mav.addObject("page",                       resultPage);
        mav.addObject("items",                      resultPage.getContent());
        mav.addObject("criteria",                   criteria);
        mav.addObject("selectedLocationSlugs",      selectedLocationSlugs);
        mav.addObject("applicableSizesByCategory",  APPLICABLE_SIZES_BY_CATEGORY);
        mav.addObject("favoriteProductIds",         favoriteProductIds);
        mav.addObject("filterQueryString",          buildFilterQueryString(selectedLocationSlugs, categorySlugs,
                genderSlugs, conditionSlugs, currencySlugs, categoryFilters, query, orderBy, direction, dateFrom, dateTo));
        mav.addObject("sortOptions",      SORT_OPTIONS);
        mav.addObject("currentOrderBy",   orderBy   != null ? orderBy.getSlug()   : DEFAULT_ORDER_BY_SLUG);
        mav.addObject("currentDirection", direction != null ? direction.getSlug() : DEFAULT_DIRECTION_SLUG);
        if (dateFrom != null && dateTo != null) {
            mav.addObject("daysCount", ChronoUnit.DAYS.between(dateFrom, dateTo) + 1);
        }
        return mav;
    }

    /**
     * Normalizes the dateFrom/dateTo pair received from query params. Returns {null, null}
     * (filter disabled) if either is null, either is in the past, or from is after to.
     * A non-trivial invalid combination is logged at WARN; a malformed-but-empty filter is silent.
     */
    private static LocalDate[] normalizeDateFilter(final LocalDate from, final LocalDate to) {
        if (from == null && to == null) return new LocalDate[]{null, null};
        if (from == null || to == null) {
            LOGGER.warn("Catalog date filter ignored: only one bound provided dateFrom={} dateTo={}", from, to);
            return new LocalDate[]{null, null};
        }
        final LocalDate today = LocalDate.now();
        if (from.isBefore(today) || to.isBefore(today)) {
            LOGGER.warn("Catalog date filter ignored: bound in the past dateFrom={} dateTo={}", from, to);
            return new LocalDate[]{null, null};
        }
        if (from.isAfter(to)) {
            LOGGER.warn("Catalog date filter ignored: from after to dateFrom={} dateTo={}", from, to);
            return new LocalDate[]{null, null};
        }
        return new LocalDate[]{from, to};
    }

    private List<Location> resolveLocationSlugs(final List<String> slugs) {
        if (slugs == null || slugs.isEmpty()) return Collections.emptyList();
        final List<Location> result = new ArrayList<>();
        for (final String slug : slugs) {
            if (slug == null || slug.isBlank()) continue;
            locationService.findBySlug(slug).ifPresent(result::add);
        }
        return result;
    }

    private static Map<Category, Set<Size>> parseCategoryFilters(final List<Category> selectedCategories,
                                                                 final MultiValueMap<String, String> allParams) {
        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        for (final Category category : selectedCategories) {
            filters.put(category, new LinkedHashSet<>());
        }

        for (final Map.Entry<String, List<String>> entry : allParams.entrySet()) {
            final String key = entry.getKey();
            if (key == null || !key.startsWith(SIZE_PREFIX)) continue;

            final String catSlug = key.substring(SIZE_PREFIX.length());
            final Optional<Category> catOpt = Category.tryFromSlug(catSlug);
            if (!catOpt.isPresent()) continue;
            final Category category = catOpt.get();

            if (!filters.containsKey(category)) continue;
            if (!category.usesSize()) continue;

            final Set<Size> sizes = filters.get(category);
            for (final String sizeSlug : entry.getValue()) {
                if (sizeSlug == null || sizeSlug.isEmpty()) continue;
                final Optional<Size> sizeOpt = Size.tryFromSlug(sizeSlug);
                if (!sizeOpt.isPresent()) continue;
                final Size size = sizeOpt.get();
                if (!size.isValidForCategory(category)) continue;
                sizes.add(size);
            }
        }
        return filters;
    }

    private String buildFilterQueryString(final Set<String> locationSlugs, final List<String> categories,
                                          final List<String> genders,    final List<String> conditions,
                                          final List<String> currencies,
                                          final Map<Category, Set<Size>> categoryFilters,
                                          final String query,
                                          final CatalogOrderBy orderBy, final OrderDirection direction,
                                          final LocalDate dateFrom, final LocalDate dateTo) {
        final StringBuilder sb = new StringBuilder();
        if (locationSlugs != null) {
            for (final String slug : locationSlugs) appendParam(sb, "location", slug);
        }
        appendMulti(sb, "category",  categories);
        appendMulti(sb, "gender",    genders);
        appendMulti(sb, "condition", conditions);
        appendMulti(sb, "currency",  currencies);
        for (final Map.Entry<Category, Set<Size>> entry : categoryFilters.entrySet()) {
            final String paramName = SIZE_PREFIX + entry.getKey().getSlug();
            for (final Size size : entry.getValue()) {
                appendParam(sb, paramName, size.getSlug());
            }
        }
        if (query != null && !query.isBlank()) appendParam(sb, "search", query);
        if (orderBy   != null) appendParam(sb, "orderBy",   orderBy.getSlug());
        if (direction != null) appendParam(sb, "direction", direction.getSlug());
        if (dateFrom != null) appendParam(sb, "dateFrom", dateFrom.toString());
        if (dateTo   != null) appendParam(sb, "dateTo",   dateTo.toString());
        return sb.toString();
    }

    private void appendMulti(final StringBuilder sb, final String name, final List<String> values) {
        if (values == null) return;
        for (final String v : values) appendParam(sb, name, v);
    }

    private void appendParam(final StringBuilder sb, final String name, final String value) {
        if (sb.length() > 0) sb.append('&');
        sb.append(name).append('=').append(value);
    }

    private static Map<Category, List<Size>> buildApplicableSizesByCategory() {
        final Map<Category, List<Size>> result = new EnumMap<>(Category.class);
        for (final Category category : Category.values()) {
            if (!category.usesSize()) continue;
            final List<Size> sizes = new ArrayList<>();
            for (final Size size : Size.values()) {
                if (size.isValidForCategory(category)) {
                    sizes.add(size);
                }
            }
            result.put(category, Collections.unmodifiableList(sizes));
        }
        return Collections.unmodifiableMap(result);
    }

    private <E> List<E> parseSlugs(final List<String> slugs,
                                   final Function<String, Optional<E>> parser) {
        if (slugs == null || slugs.isEmpty()) return Collections.emptyList();
        final List<E> result = new ArrayList<>();
        for (final String slug : slugs) {
            parser.apply(slug).ifPresent(result::add);
        }
        return result;
    }

    private <E> E parseEnum(final String slug, final Function<String, Optional<E>> parser) {
        if (slug == null) return null;
        return parser.apply(slug).orElse(null);
    }

    private static Map<String, String> buildSortOptions() {
        final Map<String, String> opts = new LinkedHashMap<>();
        opts.put("title-asc",      "catalog.sort.title.asc");
        opts.put("title-desc",     "catalog.sort.title.desc");
        opts.put("condition-asc",  "catalog.sort.condition.asc");
        opts.put("condition-desc", "catalog.sort.condition.desc");
        opts.put("price-asc",      "catalog.sort.price.asc");
        opts.put("price-desc",     "catalog.sort.price.desc");
        return Collections.unmodifiableMap(opts);
    }
}
