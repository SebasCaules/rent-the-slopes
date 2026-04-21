package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.services.exceptions.InvalidFilterException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

@Controller
public class CatalogController {

    private final PublicationService publicationService;

    @Autowired
    public CatalogController(final PublicationService publicationService) {
        this.publicationService = publicationService;
    }

    @RequestMapping(value = "/catalog", method = RequestMethod.GET)
    public ModelAndView catalog(
            @RequestParam(value = "location",  required = false) final List<String> locationSlugs,
            @RequestParam(value = "category",  required = false) final List<String> categorySlugs,
            @RequestParam(value = "gender",    required = false) final List<String> genderSlugs,
            @RequestParam(value = "condition", required = false) final List<String> conditionSlugs,
            @RequestParam(value = "size",      required = false) final List<String> sizeSlugs,
            @RequestParam(value = "search",    required = false) final String query,
            @RequestParam(value = "page",      defaultValue = "1")  final int pageNumber,
            @RequestParam(value = "pageSize",  defaultValue = "12") final int pageSize) {

        final List<Location>  locations  = parseSlugs(locationSlugs,  Location::fromSlug,  "location");
        final List<Category>  categories = parseSlugs(categorySlugs,  Category::fromSlug,  "category");
        final List<Gender>    genders    = parseSlugs(genderSlugs,    Gender::fromSlug,    "gender");
        final List<Condition> conditions = parseSlugs(conditionSlugs, Condition::fromSlug, "condition");
        final List<Size>      sizes      = parseSlugs(sizeSlugs,      Size::fromSlug,      "size");

        final CatalogCriteria criteria = new CatalogCriteria(
                locations, categories, genders, conditions, sizes,
                query, pageNumber, pageSize
        );

        final Page<Publication> resultPage = publicationService.searchCatalog(criteria);

        final ModelAndView mav = new ModelAndView("catalog/catalog");
        mav.addObject("page",              resultPage);
        mav.addObject("publications",      resultPage.getContent());
        mav.addObject("criteria",          criteria);
        mav.addObject("filterQueryString", buildFilterQueryString(locationSlugs, categorySlugs,
                genderSlugs, conditionSlugs, sizeSlugs, query, pageSize));
        return mav;
    }

    // Funciones para mantener los filtros cuando nave
    private String buildFilterQueryString(final List<String> locations, final List<String> categories,
                                          final List<String> genders,   final List<String> conditions,
                                          final List<String> sizes,     final String query,
                                          final int pageSize) {
        final StringBuilder sb = new StringBuilder();
        appendMulti(sb, "location",  locations);
        appendMulti(sb, "category",  categories);
        appendMulti(sb, "gender",    genders);
        appendMulti(sb, "condition", conditions);
        appendMulti(sb, "size",      sizes);
        if (query != null && !query.isBlank()) appendParam(sb, "search", query);
        appendParam(sb, "pageSize", String.valueOf(pageSize));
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

    private <E> List<E> parseSlugs(final List<String> slugs,
                                   final Function<String, E> parser,
                                   final String paramName) {
        if (slugs == null || slugs.isEmpty()) return Collections.emptyList();
        final List<E> result = new ArrayList<>();
        for (final String slug : slugs) {
            try {
                result.add(parser.apply(slug));
            } catch (final IllegalArgumentException e) {
                throw new InvalidFilterException("Invalid " + paramName + " value: " + slug);
            }
        }
        return result;
    }
}
