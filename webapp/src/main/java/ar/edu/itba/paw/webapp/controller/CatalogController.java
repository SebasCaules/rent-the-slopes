package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.PriceRange;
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
import ar.edu.itba.paw.webapp.form.CatalogDateRangeForm;
import ar.edu.itba.paw.webapp.form.CatalogPriceRangeForm;
import ar.edu.itba.paw.webapp.util.UrlUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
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

    private static final String DEFAULT_ORDER_BY_SLUG  = CatalogOrderBy.TITLE.getSlug();
    private static final String DEFAULT_DIRECTION_SLUG = OrderDirection.ASC.getSlug();

    private static final Map<String, String> SORT_OPTIONS_NO_RANGE  = buildSortOptionsMap(false);
    private static final Map<String, String> SORT_OPTIONS_WITH_RANGE = buildSortOptionsMap(true);

    // Combined sort key the view posts back as orderBy+direction, split on the last '-' (see catalog.jsp).
    private static final String SORT_SLUG_SEPARATOR  = "-";
    private static final String SORT_MESSAGE_PREFIX  = "catalog.sort.";

    private static Map<String, String> buildSortOptionsMap(final boolean hasDateRange) {
        final Map<String, String> opts = new LinkedHashMap<>();
        putSortOption(opts, CatalogOrderBy.TITLE,     OrderDirection.ASC);
        putSortOption(opts, CatalogOrderBy.TITLE,     OrderDirection.DESC);
        putSortOption(opts, CatalogOrderBy.CONDITION, OrderDirection.ASC);
        putSortOption(opts, CatalogOrderBy.CONDITION, OrderDirection.DESC);
        if (CatalogOrderBy.PRICE.isApplicableWithDateRange(hasDateRange)) {
            putSortOption(opts, CatalogOrderBy.PRICE, OrderDirection.ASC);
            putSortOption(opts, CatalogOrderBy.PRICE, OrderDirection.DESC);
        }
        if (CatalogOrderBy.TOTAL_PRICE.isApplicableWithDateRange(hasDateRange)) {
            putSortOption(opts, CatalogOrderBy.TOTAL_PRICE, OrderDirection.ASC);
            putSortOption(opts, CatalogOrderBy.TOTAL_PRICE, OrderDirection.DESC);
        }
        putSortOption(opts, CatalogOrderBy.RATING, OrderDirection.DESC);
        putSortOption(opts, CatalogOrderBy.RATING, OrderDirection.ASC);
        return Collections.unmodifiableMap(opts);
    }

    // Key (orderBy-direction) and message code derive from the enum slugs 
    private static void putSortOption(final Map<String, String> opts,
                                      final CatalogOrderBy orderBy, final OrderDirection direction) {
        opts.put(orderBy.getSlug() + SORT_SLUG_SEPARATOR + direction.getSlug(),
                 SORT_MESSAGE_PREFIX + orderBy.getSlug() + "." + direction.getSlug());
    }

    private static final double MIN_RATING_MIN  = 0.5;
    private static final double MIN_RATING_MAX  = 5.0;
    private static final double MIN_RATING_STEP = 0.5;

    private static final String MIN_PRICE_PREFIX = "minPrice.";
    private static final String MAX_PRICE_PREFIX = "maxPrice.";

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

    @GetMapping("/catalog")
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
            @RequestParam(value = "minRating",  required = false)     final Double minRatingParam,
            @RequestParam                                             final MultiValueMap<String, String> allParams,
            @Valid @ModelAttribute("catalogDateRangeForm")            final CatalogDateRangeForm dateRangeForm,
            final BindingResult                                       dateRangeBindingResult,
            @Valid @ModelAttribute("catalogPriceRangeForm")           final CatalogPriceRangeForm priceRangeForm,
            final BindingResult                                       priceRangeBindingResult,
            @ModelAttribute(value = "loggedUser", binding = false)    final User loggedUser) {

        final ModelAndView catalogRedirect = UrlUtils.redirectIfEmptyParams("/catalog", allParams);
        if (catalogRedirect != null) return catalogRedirect;

        final List<Category>  categories = parseSlugs(categorySlugs,  Category::tryFromSlug);
        final List<Gender>    genders    = parseSlugs(genderSlugs,    Gender::tryFromSlug);
        final List<Condition> conditions = parseSlugs(conditionSlugs, Condition::tryFromSlug);
        final List<Currency>  currencies = parseSlugs(currencySlugs,  Currency::tryFromSlug);

        final CatalogOrderBy  orderBy   = parseEnum(orderBySlug,   CatalogOrderBy::tryFromSlug);
        final OrderDirection  direction = parseEnum(directionSlug, OrderDirection::tryFromSlug);

        // Accept only half-star multiples within [0.5, 5.0]; anything else (out of range,
        // not a 0.5 multiple, non-numeric -> null) falls back to "no filter".
        final Double minRating = (minRatingParam != null
                && minRatingParam >= MIN_RATING_MIN
                && minRatingParam <= MIN_RATING_MAX
                && (minRatingParam / MIN_RATING_STEP) % 1 == 0)
                ? minRatingParam : null;

        final Map<Category, Set<Size>> categoryFilters =
                productService.buildCategorySizeFilters(categories, extractSizeFilters(allParams));

        // Per-currency price range (minPrice.<slug>/maxPrice.<slug>), bound and validated via Bean
        // Validation (CatalogPriceRangeForm: @Positive per amount + class-level @ValidPriceRange for
        // min <= max). We only collect which selected currencies failed, to drop their bound from the
        // filter (an invalid entry never 500s). The messages are rendered by the view straight from the
        // BindingResult (<spring:bind>) — the controller only makes the drop decision, like the publish
        // form's @Valid + <form:errors> flow. Errors on unchecked currencies are ignored (inputs hidden).
        final Set<Currency> invalidPriceCurrencies = new LinkedHashSet<>();
        for (final FieldError error : priceRangeBindingResult.getFieldErrors()) {
            final Currency currency = currencyOfPriceField(error.getField());
            if (currency != null && currencies.contains(currency)) {
                invalidPriceCurrencies.add(currency);
            }
        }
        if (!invalidPriceCurrencies.isEmpty()) {
            LOGGER.warn("Catalog price-range filter rejected for currencies={}", invalidPriceCurrencies);
        }
        final Map<Currency, PriceRange> priceRanges =
                buildPriceRanges(priceRangeForm, currencies, invalidPriceCurrencies);
        // Raw typed values (param name -> value) for the selected currencies, used by the view to
        // pre-fill the inputs and to mirror state into the search/pagination forms. Kept verbatim so
        // an invalid entry stays visible next to its error for the user to correct.
        final Map<String, String> priceRangeInputs = collectPriceRangeInputs(allParams, currencies);

        // Invalid date filter (@FutureOrPresentDate / @ValidDateRange / malformed): drop it. The messages
        // are rendered by the view straight from the BindingResult (<spring:bind>) — the controller only
        // makes the drop decision, like the publish form's @Valid + <form:errors> flow.
        final LocalDate dateFrom;
        final LocalDate dateTo;
        if (dateRangeBindingResult.hasErrors()) {
            LOGGER.warn("Catalog date filter rejected: {}", dateRangeBindingResult.getAllErrors());
            dateFrom = null;
            dateTo   = null;
        } else {
            // Both null (no filter) or both non-null (valid range) are the expected states.
            // If only one is set (manual URL crafting), drop the filter silently.
            final boolean bothSet = dateRangeForm.getDateFrom() != null && dateRangeForm.getDateTo() != null;
            dateFrom = bothSet ? dateRangeForm.getDateFrom() : null;
            dateTo   = bothSet ? dateRangeForm.getDateTo()   : null;
        }
        
        final List<Location> resolvedLocations = resolveLocationSlugs(locationSlugs);
        final List<Long>     resolvedLocationIds = resolvedLocations.stream()
                .map(Location::getId).collect(Collectors.toList());
        final Set<String>    selectedLocationSlugs = resolvedLocations.stream()
                .map(Location::getSlug).collect(Collectors.toCollection(LinkedHashSet::new));

        // GET query-param validation lives in the controller (not @Valid). The service clamps the
        // lower bound (page < 1 -> 1) and the DAO clamps the upper bound (page > last -> last) in a
        // single pass, so an out-of-range page renders the last page (with results) instead of an
        // empty page — and never 500s. The clamped page is reflected back via resultPage.getPageNumber().
        final CatalogCriteria criteria = buildCriteria(resolvedLocationIds, categoryFilters, genders, conditions,
                currencies, priceRanges, query, pageNumber, orderBy, direction, minRating, dateFrom, dateTo);

        final Page<CatalogItem> resultPage = productService.searchCatalog(criteria);

        final Set<Long> favoriteProductIds = loggedUser != null
                ? favoriteService.getFavoriteProductIds(loggedUser.getId())
                : Collections.emptySet();

        final ModelAndView mav = new ModelAndView("catalog/catalog");
        mav.addObject("page",                       resultPage);
        mav.addObject("items",                      resultPage.getContent());
        mav.addObject("criteria",                   criteria);
        mav.addObject("selectedLocationSlugs",      selectedLocationSlugs);
        mav.addObject("applicableSizesByCategory",  productService.getApplicableSizesByCategory());
        mav.addObject("favoriteProductIds",         favoriteProductIds);
        // The two price sorts are mutually exclusive by date-range state. The service owns the rule: it
        // tells us which sort actually applies (PRICE<->TOTAL_PRICE swap) so currentOrderBy and the
        // dropdown options stay consistent with what searchCatalog will sort by. The controller only
        // renders the matching option — it does not decide the sort.
        final boolean hasDateRange = dateFrom != null && dateTo != null;
        final CatalogOrderBy effectiveOrderBy = productService.effectiveCatalogOrderBy(orderBy, hasDateRange);
        mav.addObject("sortOptions",      buildSortOptions(hasDateRange));
        mav.addObject("currentOrderBy",   effectiveOrderBy != null ? effectiveOrderBy.getSlug() : DEFAULT_ORDER_BY_SLUG);
        mav.addObject("currentDirection", direction != null ? direction.getSlug() : DEFAULT_DIRECTION_SLUG);
        mav.addObject("currentMinRating", minRating);
        if (dateFrom != null && dateTo != null) {
            mav.addObject("daysCount", ChronoUnit.DAYS.between(dateFrom, dateTo) + 1);
        }
        // UI-only flag so the date section stays expanded to show the error even though the filter was
        // dropped (the messages themselves come from the BindingResult via <spring:bind> in the view).
        mav.addObject("hasDateRangeError", dateRangeBindingResult.hasErrors());
        mav.addObject("priceRangeInputs", priceRangeInputs);
        return mav;
    }

    private static CatalogCriteria buildCriteria(final List<Long> locationIds,
                                                 final Map<Category, Set<Size>> categoryFilters,
                                                 final List<Gender> genders,
                                                 final List<Condition> conditions,
                                                 final List<Currency> currencies,
                                                 final Map<Currency, PriceRange> priceRanges,
                                                 final String query,
                                                 final int pageNumber,
                                                 final CatalogOrderBy orderBy,
                                                 final OrderDirection direction,
                                                 final Double minRating,
                                                 final LocalDate dateFrom,
                                                 final LocalDate dateTo) {
        return CatalogCriteria.builder()
                .locationIds(locationIds)
                .categoryFilters(categoryFilters)
                .genders(genders)
                .conditions(conditions)
                .currencies(currencies)
                .priceRanges(priceRanges)
                .query(query)
                .pageNumber(pageNumber)
                .orderBy(orderBy)
                .direction(direction)
                .minRating(minRating)
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .build();
    }

    /**
     * Resolves the currency of a {@code minPrice.<slug>}/{@code maxPrice.<slug>} binding path (e.g.
     * {@code "maxPrice.usd"} → {@code USD}), or {@code null} if the slug is unknown.
     */
    private static Currency currencyOfPriceField(final String field) {
        final int dot = field.lastIndexOf('.');
        if (dot < 0) {
            return null;
        }
        return Currency.tryFromSlug(field.substring(dot + 1)).orElse(null);
    }

    /**
     * Builds the per-currency {@link PriceRange} for each selected (checked) currency from the validated
     * form, skipping currencies whose input failed validation ({@code invalidCurrencies}). A currency with
     * both bounds empty yields no entry. The {@code min <= max} rule is enforced upstream by
     * {@code @ValidPriceRange}, so it is not re-checked here.
     */
    private static Map<Currency, PriceRange> buildPriceRanges(final CatalogPriceRangeForm form,
                                                              final List<Currency> selectedCurrencies,
                                                              final Set<Currency> invalidCurrencies) {
        final Map<Currency, PriceRange> ranges = new LinkedHashMap<>();
        for (final Currency currency : selectedCurrencies) {
            if (invalidCurrencies.contains(currency)) {
                continue;
            }
            final BigDecimal min = form.getMin(currency);
            final BigDecimal max = form.getMax(currency);
            if (min != null || max != null) {
                ranges.put(currency, new PriceRange(min, max));
            }
        }
        return ranges;
    }

    /**
     * Raw (trimmed) {@code minPrice.<slug>}/{@code maxPrice.<slug>} values for the selected currencies,
     * keyed by param name. Presentation state only — preserves exactly what the user typed (incl. values
     * that failed validation) so the view can re-render them next to the error and mirror them into the
     * search/pagination forms.
     */
    private static Map<String, String> collectPriceRangeInputs(final MultiValueMap<String, String> allParams,
                                                               final List<Currency> selectedCurrencies) {
        final Map<String, String> inputs = new LinkedHashMap<>();
        for (final Currency currency : selectedCurrencies) {
            putRawInput(inputs, MIN_PRICE_PREFIX + currency.getSlug(), allParams);
            putRawInput(inputs, MAX_PRICE_PREFIX + currency.getSlug(), allParams);
        }
        return inputs;
    }

    private static void putRawInput(final Map<String, String> inputs, final String key,
                                    final MultiValueMap<String, String> allParams) {
        final String raw = allParams.getFirst(key);
        if (!isBlank(raw)) {
            inputs.put(key, raw.trim());
        }
    }

    private static boolean isBlank(final String value) {
        return value == null || value.isBlank();
    }

    private List<Location> resolveLocationSlugs(final List<String> slugs) {
        if (slugs == null || slugs.isEmpty()) return Collections.emptyList();
        // H-56: one IN query instead of N findBySlug calls. Drop null/blank entries first.
        final List<String> cleaned = slugs.stream()
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toList());
        return locationService.findBySlugs(cleaned);
    }

    private static Map<String, List<String>> extractSizeFilters(final MultiValueMap<String, String> allParams) {
        final Map<String, List<String>> result = new LinkedHashMap<>();
        for (final Map.Entry<String, List<String>> entry : allParams.entrySet()) {
            final String key = entry.getKey();
            if (key == null || !key.startsWith(SIZE_PREFIX)) continue;
            result.put(key.substring(SIZE_PREFIX.length()), entry.getValue());
        }
        return result;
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

    private static Map<String, String> buildSortOptions(final boolean hasDateRange) {
        return hasDateRange ? SORT_OPTIONS_WITH_RANGE : SORT_OPTIONS_NO_RANGE;
    }
}
