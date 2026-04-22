package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CatalogCriteria {

    private final List<Location>              locations;
    private final Map<Category, Set<Size>>    categoryFilters;
    private final List<Gender>                genders;
    private final List<Condition>             conditions;
    private final String                      query;
    private final int                         pageNumber;
    private final int                         pageSize;

    public CatalogCriteria(final List<Location> locations,
                           final Map<Category, Set<Size>> categoryFilters,
                           final List<Gender> genders, final List<Condition> conditions,
                           final String query,
                           final int pageNumber, final int pageSize) {
        this.locations  = locations  != null ? List.copyOf(locations)  : Collections.emptyList();
        this.genders    = genders    != null ? List.copyOf(genders)    : Collections.emptyList();
        this.conditions = conditions != null ? List.copyOf(conditions) : Collections.emptyList();
        this.categoryFilters = copyCategoryFilters(categoryFilters);
        this.query      = query;
        this.pageNumber = pageNumber;
        this.pageSize   = pageSize;
    }

    private static Map<Category, Set<Size>> copyCategoryFilters(final Map<Category, Set<Size>> source) {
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

    public List<Location>              getLocations()       { return locations; }
    public Map<Category, Set<Size>>    getCategoryFilters() { return categoryFilters; }
    public List<Gender>                getGenders()         { return genders; }
    public List<Condition>             getConditions()      { return conditions; }
    public String                      getQuery()           { return query; }
    public int                         getPageNumber()      { return pageNumber; }
    public int                         getPageSize()        { return pageSize; }

    public Set<Category> getCategories() {
        return categoryFilters.keySet();
    }
}
