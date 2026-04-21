package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;

import java.util.Collections;
import java.util.List;

public class CatalogCriteria {

    private final List<Location>  locations;
    private final List<Category>  categories;
    private final List<Gender>    genders;
    private final List<Condition> conditions;
    private final List<Size>      sizes;
    private final String          query;
    private final int             pageNumber;
    private final int             pageSize;

    public CatalogCriteria(final List<Location> locations, final List<Category> categories,
                           final List<Gender> genders, final List<Condition> conditions,
                           final List<Size> sizes, final String query,
                           final int pageNumber, final int pageSize) {
        this.locations  = locations  != null ? List.copyOf(locations)  : Collections.emptyList();
        this.categories = categories != null ? List.copyOf(categories) : Collections.emptyList();
        this.genders    = genders    != null ? List.copyOf(genders)    : Collections.emptyList();
        this.conditions = conditions != null ? List.copyOf(conditions) : Collections.emptyList();
        this.sizes      = sizes      != null ? List.copyOf(sizes)      : Collections.emptyList();
        this.query      = query;
        this.pageNumber = pageNumber;
        this.pageSize   = pageSize;
    }

    public List<Location>  getLocations()  { return locations; }
    public List<Category>  getCategories() { return categories; }
    public List<Gender>    getGenders()    { return genders; }
    public List<Condition> getConditions() { return conditions; }
    public List<Size>      getSizes()      { return sizes; }
    public String          getQuery()      { return query; }
    public int             getPageNumber() { return pageNumber; }
    public int             getPageSize()   { return pageSize; }
}
