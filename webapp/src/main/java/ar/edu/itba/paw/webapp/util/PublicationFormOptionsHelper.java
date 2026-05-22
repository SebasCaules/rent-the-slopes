package ar.edu.itba.paw.webapp.util;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.LocationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PublicationFormOptionsHelper {

    private final ObjectMapper objectMapper;
    private final LocationService locationService;

    @Autowired
    public PublicationFormOptionsHelper(final ObjectMapper objectMapper,
                                        final LocationService locationService) {
        this.objectMapper = objectMapper;
        this.locationService = locationService;
    }

    public String buildPublishFormConfigJson(final boolean showCoverBadge, final boolean requirePhotos) {
        final Map<String, Object> config = new LinkedHashMap<>();
        config.put("maxMb", 10);
        config.put("maxFiles", 7);
        config.put("showCoverBadge", showCoverBadge);
        config.put("requirePhotos", requirePhotos);
        config.put("categoryGroupMap", buildCategoryGroupMap());
        config.put("sizeGroupMap", buildSizeGroupMap());
        return JsonUtils.writeOrFallback(objectMapper, config, "{}");
    }

    private Map<String, String> buildCategoryGroupMap() {
        final Map<String, String> map = new LinkedHashMap<>();
        for (final Category category : Category.values()) {
            map.put(category.name(), category.getCategoryGroup().name());
        }
        return map;
    }

    private Map<String, String> buildSizeGroupMap() {
        final Map<String, String> map = new LinkedHashMap<>();
        for (final Size size : Size.values()) {
            map.put(size.name(), size.getCategoryGroup().name());
        }
        return map;
    }

    public void addFormOptions(final ModelAndView mav) {
        mav.addObject("categories", Category.values());
        mav.addObject("conditions", Condition.values());
        mav.addObject("genders",    Gender.values());
        mav.addObject("sizes",      Size.values());
        mav.addObject("locations",  locationService.findAllActive());
        mav.addObject("currencies", Currency.values());
    }
}
