package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.HasDisplayName;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PublicationFormOptionsHelper {

    public void addFormOptions(final ModelAndView mav) {
        mav.addObject("categories", toOptions(Category.values()));
        mav.addObject("conditions", toOptions(Condition.values()));
        mav.addObject("genders", toOptions(Gender.values()));
        mav.addObject("sizes", toOptions(Size.values()));
        mav.addObject("locations", toOptions(Location.values()));
        mav.addObject("currencies", toOptions(Currency.values()));

        final Map<String, String> categoryGroupMap = new LinkedHashMap<>();
        for (final Category category : Category.values()) {
            categoryGroupMap.put(category.name(), category.getCategoryGroup().name());
        }
        mav.addObject("categoryGroupMap", categoryGroupMap);

        final Map<String, String> sizeGroupMap = new LinkedHashMap<>();
        for (final Size size : Size.values()) {
            sizeGroupMap.put(size.name(), size.getCategoryGroup().name());
        }
        mav.addObject("sizeGroupMap", sizeGroupMap);
    }

    private Map<String, String> toOptions(final Enum<?>[] values) {
        final Map<String, String> options = new LinkedHashMap<>();
        Arrays.stream(values).forEach(value -> options.put(value.name(), formatEnumLabel(value)));
        return options;
    }

    private String formatEnumLabel(final Enum<?> value) {
        if (value instanceof HasDisplayName) {
            final String displayName = ((HasDisplayName) value).getDisplayName();
            if (displayName != null && !displayName.isEmpty()) {
                return displayName;
            }
        }
        return value.name();
    }
}

