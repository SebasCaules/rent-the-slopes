package ar.edu.itba.paw.webapp.util;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.LocationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class PublicationFormOptionsHelper {

    private final ObjectMapper objectMapper;
    private final LocationService locationService;
    private final MessageSource messageSource;

    @Autowired
    public PublicationFormOptionsHelper(final ObjectMapper objectMapper,
                                        final LocationService locationService,
                                        final MessageSource messageSource) {
        this.objectMapper = objectMapper;
        this.locationService = locationService;
        this.messageSource = messageSource;
    }

    public String buildUploadConfigJson(final int maxFiles, final int maxSizeMb) {
        final Map<String, Object> config = new LinkedHashMap<>();
        config.put("maxFiles",  maxFiles);
        config.put("maxSizeMb", maxSizeMb);
        config.put("i18n", buildJsMessages());
        return JsonUtils.writeOrFallback(objectMapper, config, "{}");
    }

    // Ordered image ids for the interactive edit/replicate gallery, rendered into a data-* attribute
    // (read by edit-images.js via JSON.parse) — keeps the array out of a raw-EL <script> block.
    public String buildImageIdsJson(final List<Long> imageIds) {
        return JsonUtils.writeArrayOrEmpty(objectMapper, imageIds != null ? imageIds : new ArrayList<>());
    }

    public String buildPublishFormConfigJson(final boolean showCoverBadge, final boolean requirePhotos) {
        final Map<String, Object> config = new LinkedHashMap<>();
        config.put("maxMb", 10);
        config.put("maxFiles", 7);
        config.put("showCoverBadge", showCoverBadge);
        config.put("requirePhotos", requirePhotos);
        config.put("categoryGroupMap", buildCategoryGroupMap());
        config.put("sizeGroupMap", buildSizeGroupMap());
        config.put("sizelessGroups", buildSizelessGroups());
        config.put("i18n", buildJsMessages());
        return JsonUtils.writeOrFallback(objectMapper, config, "{}");
    }

    // Strings the JS injects into the DOM (publish-form.js, edit-images.js). Resolved here once so the
    // scripts never carry hardcoded text. Locale comes from the request thread (this runs during a
    // synchronous render, not @Async), so LocaleContextHolder holds the resolved request locale.
    private Map<String, String> buildJsMessages() {
        final Locale locale = LocaleContextHolder.getLocale();
        final Map<String, String> messages = new LinkedHashMap<>();
        messages.put("summaryEmpty",   msg("publishForm.upload.summaryEmpty", locale));
        messages.put("summaryOne",     msg("publishForm.upload.summaryOne", locale));
        messages.put("summaryMany",    msg("publishForm.upload.summaryMany", locale));
        messages.put("remainingOne",   msg("publishForm.upload.remainingOne", locale));
        messages.put("remainingMany",  msg("publishForm.upload.remainingMany", locale));
        messages.put("max",            msg("publishForm.upload.max", locale));
        messages.put("sizeError",      msg("publishForm.upload.sizeError", locale));
        messages.put("coverBadge",     msg("publishForm.image.coverBadge", locale));
        messages.put("dragToReorder",  msg("publishForm.image.dragToReorder", locale));
        messages.put("removeImage",    msg("publishForm.image.remove", locale));
        messages.put("numberInvalid",  msg("publishForm.number.invalid", locale));
        messages.put("photoAlt",       msg("edit.photo.alt", locale));
        return messages;
    }

    // Null args → no MessageFormat is applied, so {0} placeholders and apostrophes are returned
    // verbatim for the JS to substitute.
    private String msg(final String code, final Locale locale) {
        return messageSource.getMessage(code, null, locale);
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

    // Category groups whose categories take no size, derived from Category.usesSize() (the domain
    // SSOT). publish-form.js hides/clears the size select from this list instead of hardcoding
    // group names client-side.
    private List<String> buildSizelessGroups() {
        final List<String> groups = new ArrayList<>();
        for (final Category category : Category.values()) {
            final String group = category.getCategoryGroup().name();
            if (!category.usesSize() && !groups.contains(group)) {
                groups.add(group);
            }
        }
        return groups;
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
