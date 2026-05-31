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

    public static final int PAGE_SIZE = 12;

    private final List<Long>                  locationIds;
    private final Map<Category, Set<Size>>    categoryFilters;
    private final List<Gender>                genders;
    private final List<Condition>             conditions;
    private final List<Currency>              currencies;
    private final String                      query;
    private final int                         pageNumber;
    private final int                         pageSize;
    private final CatalogOrderBy              orderBy;
    private final OrderDirection              direction;
    private final Integer                     minRating;
    private final LocalDate                   dateFrom;
    private final LocalDate                   dateTo;

    public CatalogCriteria(final List<Long> locationIds,
                           final Map<Category, Set<Size>> categoryFilters,
                           final List<Gender> genders, final List<Condition> conditions,
                           final List<Currency> currencies,
                           final String query,
                           final int pageNumber,
                           final LocalDate dateFrom, final LocalDate dateTo) {
        this(locationIds, categoryFilters, genders, conditions, currencies, query, pageNumber, null, null, dateFrom, dateTo);
    }

    public CatalogCriteria(final List<Long> locationIds,
                           final Map<Category, Set<Size>> categoryFilters,
                           final List<Gender> genders, final List<Condition> conditions,
                           final List<Currency> currencies,
                           final String query,
                           final int pageNumber,
                           final CatalogOrderBy orderBy, final OrderDirection direction,
                           final LocalDate dateFrom, final LocalDate dateTo) {
        this(locationIds, categoryFilters, genders, conditions, currencies, query, pageNumber, PAGE_SIZE, orderBy, direction, null, dateFrom, dateTo);
    }

    public CatalogCriteria(final List<Long> locationIds,
                           final Map<Category, Set<Size>> categoryFilters,
                           final List<Gender> genders, final List<Condition> conditions,
                           final List<Currency> currencies,
                           final String query,
                           final int pageNumber,
                           final CatalogOrderBy orderBy, final OrderDirection direction,
                           final Integer minRating,
                           final LocalDate dateFrom, final LocalDate dateTo) {
        this(locationIds, categoryFilters, genders, conditions, currencies, query, pageNumber, PAGE_SIZE, orderBy, direction, minRating, dateFrom, dateTo);
    }

    public CatalogCriteria(final List<Long> locationIds,
                           final Map<Category, Set<Size>> categoryFilters,
                           final List<Gender> genders, final List<Condition> conditions,
                           final List<Currency> currencies,
                           final String query,
                           final int pageNumber,
                           final int pageSize,
                           final CatalogOrderBy orderBy, final OrderDirection direction,
                           final Integer minRating,
                           final LocalDate dateFrom, final LocalDate dateTo) {
        this.locationIds   = locationIds   != null ? List.copyOf(locationIds)   : Collections.emptyList();
        this.genders     = genders     != null ? List.copyOf(genders)     : Collections.emptyList();
        this.conditions  = conditions  != null ? List.copyOf(conditions)  : Collections.emptyList();
        this.currencies  = currencies  != null ? List.copyOf(currencies)  : Collections.emptyList();
        this.categoryFilters = copyCategoryAndSizeFilters(categoryFilters);
        this.query      = query;
        this.pageNumber = pageNumber;
        this.pageSize   = pageSize;
        this.orderBy    = orderBy;
        this.direction  = direction;
        this.minRating  = minRating;
        this.dateFrom   = dateFrom;
        this.dateTo     = dateTo;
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

    public List<Long>                  getLocationIds()     { return locationIds; }
    public Map<Category, Set<Size>>    getCategoryFilters() { return categoryFilters; }
    public List<Gender>                getGenders()         { return genders; }
    public List<Condition>             getConditions()      { return conditions; }
    public List<Currency>              getCurrencies()      { return currencies; }
    public String                      getQuery()           { return query; }
    public int                         getPageNumber()      { return pageNumber; }
    public int                         getPageSize()        { return pageSize; }
    public CatalogOrderBy              getOrderBy()         { return orderBy; }
    public OrderDirection              getDirection()       { return direction; }
    public Integer                     getMinRating()       { return minRating; }
    public LocalDate                   getDateFrom()        { return dateFrom; }
    public LocalDate                   getDateTo()          { return dateTo; }

    public Set<Category> getCategories() {
        return categoryFilters.keySet();
    }
}
