package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.OrderDirection;
import ar.edu.itba.paw.models.enums.Size;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CatalogCriteria {

    private final List<Long>                  locationIds;
    private final Map<Category, Set<Size>>    categoryFilters;
    private final List<Gender>                genders;
    private final List<Condition>             conditions;
    private final List<Currency>              currencies;
    private final Map<Currency, PriceRange>   priceRanges;
    private final String                      query;
    private final int                         pageNumber;
    private final int                         pageSize;
    private final CatalogOrderBy              orderBy;
    private final OrderDirection              direction;
    private final Double                      minRating;
    private final LocalDate                   dateFrom;
    private final LocalDate                   dateTo;

    private CatalogCriteria(final Builder builder) {
        this.locationIds     = builder.locationIds != null ? List.copyOf(builder.locationIds) : Collections.emptyList();
        this.genders         = builder.genders     != null ? List.copyOf(builder.genders)     : Collections.emptyList();
        this.conditions      = builder.conditions  != null ? List.copyOf(builder.conditions)  : Collections.emptyList();
        this.currencies      = builder.currencies  != null ? List.copyOf(builder.currencies)  : Collections.emptyList();
        this.categoryFilters = copyCategoryAndSizeFilters(builder.categoryFilters);
        this.priceRanges     = copyPriceRanges(builder.priceRanges);
        this.query      = builder.query;
        this.pageNumber = builder.pageNumber;
        this.pageSize   = builder.pageSize;
        this.orderBy    = builder.orderBy;
        this.direction  = builder.direction;
        this.minRating  = builder.minRating;
        this.dateFrom   = builder.dateFrom;
        this.dateTo     = builder.dateTo;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns a Builder pre-populated with this criteria's values, so a caller can derive a
     * modified copy (e.g. the service injecting its page-size policy or normalizing the sort)
     * without re-copying every field by hand — which would silently drop any field a future
     * change forgets to carry over. The collection fields are already immutable; build() copies
     * them again defensively, which is cheap (List.copyOf returns the same instance for an
     * already-immutable list).
     */
    public Builder toBuilder() {
        final Builder b = new Builder();
        b.locationIds     = this.locationIds;
        b.categoryFilters = this.categoryFilters;
        b.genders         = this.genders;
        b.conditions      = this.conditions;
        b.currencies      = this.currencies;
        b.priceRanges     = this.priceRanges;
        b.query           = this.query;
        b.pageNumber      = this.pageNumber;
        b.pageSize        = this.pageSize;
        b.orderBy         = this.orderBy;
        b.direction       = this.direction;
        b.minRating       = this.minRating;
        b.dateFrom        = this.dateFrom;
        b.dateTo          = this.dateTo;
        return b;
    }

    private static Map<Category, Set<Size>> copyCategoryAndSizeFilters(final Map<Category, Set<Size>> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyMap();
        }
        final Map<Category, Set<Size>> copy = new LinkedHashMap<>();
        for (final Map.Entry<Category, Set<Size>> entry : source.entrySet()) {
            final Set<Size> sizes = entry.getValue();
            copy.put(entry.getKey(),
                    sizes == null || sizes.isEmpty()
                            ? Collections.emptySet()
                            : Collections.unmodifiableSet(new LinkedHashSet<>(sizes)));
        }
        return Collections.unmodifiableMap(copy);
    }

    private static Map<Currency, PriceRange> copyPriceRanges(final Map<Currency, PriceRange> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyMap();
        }
        final Map<Currency, PriceRange> copy = new LinkedHashMap<>();
        for (final Map.Entry<Currency, PriceRange> entry : source.entrySet()) {
            final PriceRange range = entry.getValue();
            if (range == null || range.isEmpty()) {
                continue;
            }
            copy.put(entry.getKey(), range);
        }
        return Collections.unmodifiableMap(copy);
    }

    public List<Long>                  getLocationIds()     { return locationIds; }
    public Map<Category, Set<Size>>    getCategoryFilters() { return categoryFilters; }
    public List<Gender>                getGenders()         { return genders; }
    public List<Condition>             getConditions()      { return conditions; }
    public List<Currency>              getCurrencies()      { return currencies; }
    public Map<Currency, PriceRange>   getPriceRanges()     { return priceRanges; }
    public String                      getQuery()           { return query; }
    public int                         getPageNumber()      { return pageNumber; }
    public int                         getPageSize()        { return pageSize; }
    public CatalogOrderBy              getOrderBy()         { return orderBy; }
    public OrderDirection              getDirection()       { return direction; }
    public Double                      getMinRating()       { return minRating; }
    public LocalDate                   getDateFrom()        { return dateFrom; }
    public LocalDate                   getDateTo()          { return dateTo; }

    public Set<Category> getCategories() {
        return categoryFilters.keySet();
    }

    public static final class Builder {

        private List<Long>               locationIds;
        private Map<Category, Set<Size>> categoryFilters;
        private List<Gender>             genders;
        private List<Condition>          conditions;
        private List<Currency>           currencies;
        private Map<Currency, PriceRange> priceRanges;
        private String                   query;
        private int                      pageNumber = 1;
        // The catalog page size is a service-level policy, not a model concern: the owning service
        // (ProductServiceImpl.CATALOG_PAGE_SIZE) sets it explicitly. Criteria built without pageSize
        // are not page-query-ready (the DAO would issue LIMIT 0); callers must set it.
        private int                      pageSize;
        private CatalogOrderBy           orderBy;
        private OrderDirection           direction;
        private Double                   minRating;
        private LocalDate                dateFrom;
        private LocalDate                dateTo;

        private Builder() {
        }

        public Builder locationIds(final List<Long> locationIds) {
            this.locationIds = locationIds;
            return this;
        }

        public Builder categoryFilters(final Map<Category, Set<Size>> categoryFilters) {
            this.categoryFilters = categoryFilters;
            return this;
        }

        public Builder genders(final List<Gender> genders) {
            this.genders = genders;
            return this;
        }

        public Builder conditions(final List<Condition> conditions) {
            this.conditions = conditions;
            return this;
        }

        public Builder currencies(final List<Currency> currencies) {
            this.currencies = currencies;
            return this;
        }

        public Builder priceRanges(final Map<Currency, PriceRange> priceRanges) {
            this.priceRanges = priceRanges;
            return this;
        }

        public Builder query(final String query) {
            this.query = query;
            return this;
        }

        public Builder pageNumber(final int pageNumber) {
            this.pageNumber = pageNumber;
            return this;
        }

        public Builder pageSize(final int pageSize) {
            this.pageSize = pageSize;
            return this;
        }

        public Builder orderBy(final CatalogOrderBy orderBy) {
            this.orderBy = orderBy;
            return this;
        }

        public Builder direction(final OrderDirection direction) {
            this.direction = direction;
            return this;
        }

        public Builder minRating(final Double minRating) {
            this.minRating = minRating;
            return this;
        }

        public Builder dateFrom(final LocalDate dateFrom) {
            this.dateFrom = dateFrom;
            return this;
        }

        public Builder dateTo(final LocalDate dateTo) {
            this.dateTo = dateTo;
            return this;
        }

        public CatalogCriteria build() {
            return new CatalogCriteria(this);
        }
    }
}
