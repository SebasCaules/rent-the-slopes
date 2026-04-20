package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.HasDisplayName;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@Validated
public class PublishProductController {

    private final PublicationService publicationService;

    @Autowired
    public PublishProductController(final PublicationService publicationService) {
        this.publicationService = publicationService;
    }

    @RequestMapping(value = "/publish", method = RequestMethod.GET)
    public ModelAndView publishProduct(@ModelAttribute("publishForm") final PublishProductForm form) {
        final ModelAndView mav = publishView();
        mav.addObject("publishForm", form);
        return mav;
    }

    @RequestMapping(value = "/publish", method = RequestMethod.POST)
    public ModelAndView createProduct(@Valid @ModelAttribute("publishForm") final PublishProductForm form,
                                      final BindingResult errors,
                                      @ModelAttribute("loggedUser") final User loggedUser) {
        final List<byte[]> imageBytes = extractImages(form.getProductImages(), errors);

        if (imageBytes.isEmpty() && !errors.hasErrors()) {
            errors.rejectValue("productImages", "validation.publishProductForm.productImages.required",
                    "Debes subir al menos una imagen.");
        }

        if (errors.hasErrors()) {
            final ModelAndView mav = publishView();
            mav.addObject("publishForm", form);
            return mav;
        }

        final Publication publication = publicationService.createPublication(
                loggedUser.getId(),
                form.getTitle().trim(),
                form.getDescription().trim(),
                form.getLocation(),
                form.getCondition(),
                form.getSize(),
                normalizeOptionalText(form.getBrand()),
                form.getGender(),
                form.getCategory(),
                imageBytes,
                form.getPrice(),
                form.getCurrency()
        );

        final ModelAndView modelAndView = publishView();
        modelAndView.addObject("publishForm", new PublishProductForm());
        modelAndView.addObject("publishSuccessMessage", "Tu producto fue publicado correctamente.");
        modelAndView.addObject("successRedirectUrl", "/products/" + publication.getId());
        return modelAndView;
    }

    private ModelAndView publishView() {
        final ModelAndView mav = new ModelAndView("publish/index");
        addFormOptions(mav);
        return mav;
    }

    private void addFormOptions(final ModelAndView mav) {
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

    private String normalizeOptionalText(final String value) {
        return value == null ? "" : value.trim();
    }

    private List<byte[]> extractImages(final List<MultipartFile> files, final BindingResult errors) {
        final List<byte[]> result = new ArrayList<>();
        for (final MultipartFile file : files.stream().filter(f -> f != null && !f.isEmpty()).toList()) {
            try {
                result.add(file.getBytes());
            } catch (final IOException ex) {
                errors.rejectValue("productImages", "validation.publishProductForm.productImages.processing",
                        "Ocurrió un error al procesar las imágenes, intentá de nuevo.");
                return List.of();
            }
        }
        return result;
    }
}
