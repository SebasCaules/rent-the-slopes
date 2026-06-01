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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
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

    private static final Map<String, String> SORT_OPTIONS = buildSortOptions();
    private static final String DEFAULT_ORDER_BY_SLUG  = CatalogOrderBy.TITLE.getSlug();
    private static final String DEFAULT_DIRECTION_SLUG = OrderDirection.ASC.getSlug();

    private static final double MIN_RATING_MIN  = 0.5;
    private static final double MIN_RATING_MAX  = 5.0;
    private static final double MIN_RATING_STEP = 0.5;

    private static final String MIN_PRICE_PREFIX = "minPrice.";
    private static final String MAX_PRICE_PREFIX = "maxPrice.";
    // Message codes resolved by the catalog view (<spring:message>), mirroring how dateRangeErrors render.
    private static final String PRICE_RANGE_INVALID_NUMBER_CODE = "catalog.priceRange.invalidNumber";
    private static final String PRICE_RANGE_MIN_GT_MAX_CODE     = "catalog.priceRange.minGreaterThanMax";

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
            @ModelAttribute(value = "loggedUser", binding = false)    final User loggedUser) {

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

        // Per-currency price range (minPrice.<slug>/maxPrice.<slug>). These are GET params, not @Valid:
        // validate manually here. A range only applies to a checked currency; invalid input adds an
        // error code (rendered by the view) and that bound/range is dropped — never a 500.
        final Set<String> priceRangeErrorCodes = new LinkedHashSet<>();
        final Map<Currency, PriceRange> priceRanges =
                extractPriceRanges(allParams, currencies, priceRangeErrorCodes);
        if (!priceRangeErrorCodes.isEmpty()) {
            LOGGER.warn("Catalog price-range filter rejected: {}", priceRangeErrorCodes);
        }
        // Raw typed values (param name -> value) for the selected currencies, used by the view to
        // pre-fill the inputs and to mirror state into the search/pagination forms. Kept verbatim so
        // an invalid entry stays visible next to its error for the user to correct.
        final Map<String, String> priceRangeInputs = collectPriceRangeInputs(allParams, currencies);

        final LocalDate dateFrom;
        final LocalDate dateTo;
        final List<String> dateRangeErrors = new ArrayList<>();
        if (dateRangeBindingResult.hasErrors()) {
            for (final ObjectError error : dateRangeBindingResult.getAllErrors()) {
                if (error instanceof FieldError && ((FieldError) error).isBindingFailure()) {
                    continue;
                }
                dateRangeErrors.add(error.getDefaultMessage());
            }
            if (!dateRangeErrors.isEmpty()) {
                LOGGER.warn("Catalog date filter rejected: {}", dateRangeErrors);
            }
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

        // GET query-param validation lives in the controller (not @Valid). The service already clamps
        // page < 1 -> 1; here we additionally clamp page > last -> last so an out-of-range page renders
        // the last page (with results) instead of an empty page — and never 500s.
        CatalogCriteria criteria = buildCriteria(resolvedLocationIds, categoryFilters, genders, conditions,
                currencies, priceRanges, query, pageNumber, orderBy, direction, minRating, dateFrom, dateTo);

        Page<CatalogItem> resultPage = productService.searchCatalog(criteria);
        if (pageNumber > resultPage.getTotalPages()) {
            criteria = buildCriteria(resolvedLocationIds, categoryFilters, genders, conditions,
                    currencies, priceRanges, query, resultPage.getTotalPages(), orderBy, direction, minRating,
                    dateFrom, dateTo);
            resultPage = productService.searchCatalog(criteria);
        }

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
        mav.addObject("sortOptions",      SORT_OPTIONS);
        mav.addObject("currentOrderBy",   orderBy   != null ? orderBy.getSlug()   : DEFAULT_ORDER_BY_SLUG);
        mav.addObject("currentDirection", direction != null ? direction.getSlug() : DEFAULT_DIRECTION_SLUG);
        mav.addObject("currentMinRating", minRating);
        if (dateFrom != null && dateTo != null) {
            mav.addObject("daysCount", ChronoUnit.DAYS.between(dateFrom, dateTo) + 1);
        }
        if (!dateRangeErrors.isEmpty()) {
            mav.addObject("dateRangeErrors", dateRangeErrors);
        }
        if (!priceRangeErrorCodes.isEmpty()) {
            mav.addObject("priceRangeErrors", new ArrayList<>(priceRangeErrorCodes));
        }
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
     * Reads {@code minPrice.<slug>}/{@code maxPrice.<slug>} for each selected currency. Both inputs
     * empty → no bound for that currency. A lone bound is applied on its own. Invalid input (non-numeric
     * or non-positive) drops that bound; {@code min > max} drops the whole range — each adds an error
     * code to {@code errorCodes}. Currencies not in {@code selectedCurrencies} are ignored (the UI hides
     * their inputs).
     */
    private static Map<Currency, PriceRange> extractPriceRanges(final MultiValueMap<String, String> allParams,
                                                                final List<Currency> selectedCurrencies,
                                                                final Set<String> errorCodes) {
        if (selectedCurrencies.isEmpty()) {
            return Collections.emptyMap();
        }
        final Map<Currency, PriceRange> ranges = new LinkedHashMap<>();
        for (final Currency currency : selectedCurrencies) {
            final String rawMin = allParams.getFirst(MIN_PRICE_PREFIX + currency.getSlug());
            final String rawMax = allParams.getFirst(MAX_PRICE_PREFIX + currency.getSlug());
            if (isBlank(rawMin) && isBlank(rawMax)) {
                continue;
            }
            BigDecimal min = parsePositiveAmount(rawMin, errorCodes);
            BigDecimal max = parsePositiveAmount(rawMax, errorCodes);
            if (min != null && max != null && min.compareTo(max) > 0) {
                errorCodes.add(PRICE_RANGE_MIN_GT_MAX_CODE);
                min = null;
                max = null;
            }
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

    private static BigDecimal parsePositiveAmount(final String raw, final Set<String> errorCodes) {
        if (isBlank(raw)) {
            return null;
        }
        try {
            final BigDecimal value = new BigDecimal(raw.trim());
            if (value.compareTo(BigDecimal.ZERO) <= 0) {
                errorCodes.add(PRICE_RANGE_INVALID_NUMBER_CODE);
                return null;
            }
            return value;
        } catch (final NumberFormatException e) {
            errorCodes.add(PRICE_RANGE_INVALID_NUMBER_CODE);
            return null;
        }
    }

    private static boolean isBlank(final String value) {
        return value == null || value.isBlank();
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

    private static Map<String, String> buildSortOptions() {
        final Map<String, String> opts = new LinkedHashMap<>();
        opts.put("title-asc",      "catalog.sort.title.asc");
        opts.put("title-desc",     "catalog.sort.title.desc");
        opts.put("condition-asc",  "catalog.sort.condition.asc");
        opts.put("condition-desc", "catalog.sort.condition.desc");
        opts.put("price-asc",      "catalog.sort.price.asc");
        opts.put("price-desc",     "catalog.sort.price.desc");
        opts.put("rating-desc",    "catalog.sort.rating.desc");
        opts.put("rating-asc",     "catalog.sort.rating.asc");
        return Collections.unmodifiableMap(opts);
    }
}
