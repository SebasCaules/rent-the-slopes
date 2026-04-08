package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.exception.EmailAlreadyUsedException;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
@Validated
public class PublishProductController {

    private static final int MAX_IMAGES = 7;
    private static final long MAX_IMAGE_SIZE_BYTES = 10L * 1024L * 1024L;

    private final ProductService productService;
    private final PriceService priceService;
    private final UserService userService;

    @Autowired
    public PublishProductController(final ProductService productService,
                                    final PriceService priceService,
                                    final UserService userService) {
        this.productService = productService;
        this.priceService = priceService;
        this.userService = userService;
    }

    @ModelAttribute("publishForm")
    public PublishProductForm publishForm() {
        return new PublishProductForm();
    }

    @ModelAttribute("categories")
    public Map<String, String> categories() {
        return toOptions(Category.values());
    }

    @ModelAttribute("conditions")
    public Map<String, String> conditions() {
        return toOptions(Condition.values());
    }

    @ModelAttribute("genders")
    public Map<String, String> genders() {
        return toOptions(Gender.values());
    }

    @ModelAttribute("sizes")
    public Map<String, String> sizes() {
        return toOptions(Size.values());
    }

    @ModelAttribute("locations")
    public Map<String, String> locations() {
        return toOptions(Location.values());
    }

    @ModelAttribute("currencies")
    public Map<String, String> currencies() {
        return toOptions(Currency.values());
    }

    @ModelAttribute("categoryGroupMap")
    public Map<String, String> categoryGroupMap() {
        final Map<String, String> map = new LinkedHashMap<>();
        for (final Category c : Category.values()) {
            map.put(c.name(), c.getCategoryGroup().name());
        }
        return map;
    }

    @ModelAttribute("sizeGroupMap")
    public Map<String, String> sizeGroupMap() {
        final Map<String, String> map = new LinkedHashMap<>();
        for (final Size s : Size.values()) {
            map.put(s.name(), s.getCategoryGroup().name());
        }
        return map;
    }

    @RequestMapping(value = "/publish", method = RequestMethod.GET)
    public ModelAndView publishProduct() {
        return new ModelAndView("publish/index");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ModelAndView handleBigFileUploadError(MaxUploadSizeExceededException maxSizeException) {
        ModelAndView modelAndView = new ModelAndView("publish/index");
    
        // 1. Le pasamos un formulario vacío para que el JSP no explote al renderizar
        modelAndView.addObject("publishForm", new PublishProductForm()); 
        
        // 2. Reutilizamos tu variable de error que ya usas en el catch
        modelAndView.addObject("formError", "Las imágenes son demasiado pesadas. Por favor, subí archivos más chicos.");
        
        return modelAndView;    
    }


    @RequestMapping(value = "/publish", method = RequestMethod.POST)
    public ModelAndView createProduct(@Valid @ModelAttribute("publishForm") final PublishProductForm form,
                                      final BindingResult errors) {
        final Currency parsedCurrency = parseEnum(
                form.getCurrency(),
                Currency.class,
                "currency",
                "validation.publishProductForm.currency.invalid",
                errors
        );
        final Category parsedCategory = parseEnum(
                form.getCategory(),
                Category.class,
                "category",
                "validation.publishProductForm.category.invalid",
                errors
        );
        final Size parsedSize = parseEnum(
                form.getSize(),
                Size.class,
                "size",
                "validation.publishProductForm.size.invalid",
                errors
        );
        final Gender parsedGender = parseEnum(
                form.getGender(),
                Gender.class,
                "gender",
                "validation.publishProductForm.gender.invalid",
                errors
        );
        final Condition parsedCondition = parseEnum(
                form.getCondition(),
                Condition.class,
                "condition",
                "validation.publishProductForm.condition.invalid",
                errors
        );

        validateRequiredSize(form.getSize(), parsedCategory, errors);

        final List<byte[]> imageBytes = extractImages(form.getProductImages(), errors);

        if (errors.hasErrors()) {
            return new ModelAndView("publish/index");
        }

        try {
            final User publisher = resolvePublisher(
                    form.getPublisherName().trim(),
                    form.getPublisherSurname().trim(),
                    form.getPublisherEmail().trim()
            );

            final Product product = productService.createProduct(
                    publisher.getId(),
                    form.getTitle().trim(),
                    form.getDescription().trim(),
                    form.getLocation(),
                    parsedCondition,
                    parsedSize,
                    normalizeOptionalText(form.getBrand()),
                    parsedGender,
                    parsedCategory,
                    imageBytes
            );

            priceService.createPrice(
                    product.getId(),
                    form.getPrice(),
                    parsedCurrency,
                    LocalDate.now(),
                    LocalDate.of(9999, 12, 31)
            );

            final ModelAndView modelAndView = new ModelAndView("publish/index");
            modelAndView.addObject("publishForm", new PublishProductForm());
            modelAndView.addObject("publishSuccessMessage", "Tu producto fue publicado correctamente.");
            modelAndView.addObject("successRedirectUrl", "/");
            return modelAndView;
//        } catch (final EmailAlreadyUsedException ex) {
//            errors.rejectValue(
//                    "publisherEmail",
//                    "validation.publishProductForm.publisherEmail.alreadyUsed"
//            );
//            return new ModelAndView("publish/index");
        } catch (final DataAccessException | IllegalArgumentException ex) {
            final ModelAndView modelAndView = new ModelAndView("publish/index");
            modelAndView.addObject("formError", "No se pudo publicar el producto. Verificá que la base esté actualizada y que los datos sean válidos.");
            return modelAndView;
        }
    }

    private Map<String, String> toOptions(final Enum<?>[] values) {
        final Map<String, String> options = new LinkedHashMap<>();
        Arrays.stream(values).forEach(value -> options.put(value.name(), formatEnumLabel(value)));
        return options;
    }

    private String formatEnumLabel(final Enum<?> value) {
        final String displayName = getEnumDisplayName(value);
        if (displayName != null && !displayName.isEmpty()) {
            return displayName;
        }

        return value.name();
    }

    private String getEnumDisplayName(final Enum<?> value) {
        try {
            final Method method = value.getClass().getMethod("getDisplayName");
            final Object result = method.invoke(value);
            return result instanceof String ? (String) result : null;
        } catch (final NoSuchMethodException | IllegalAccessException | InvocationTargetException ex) {
            return null;
        }
    }

    private String normalizeOptionalText(final String value) {
        return value == null ? "" : value.trim();
    }

    private <E extends Enum<E>> E parseEnum(final String value,
                                            final Class<E> enumClass,
                                            final String field,
                                            final String errorCode,
                                            final BindingResult errors) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        try {
            return Enum.valueOf(enumClass, value.trim());
        } catch (final IllegalArgumentException ex) {
            errors.rejectValue(field, errorCode);
            return null;
        }
    }

    private void validateRequiredSize(final String rawSize,
                                      final Category category,
                                      final BindingResult errors) {
        if (category == null || !requiresSize(category)) {
            return;
        }

        if (rawSize == null || rawSize.trim().isEmpty()) {
            errors.rejectValue("size", "validation.publishProductForm.size.required");
        }
    }

    private boolean requiresSize(final Category category) {
        switch (category.getCategoryGroup()) {
            case CLOTHING:
            case FOOTWEAR:
                return true;
            default:
                return false;
        }
    }

    private List<byte[]> extractImages(final List<MultipartFile> files, final BindingResult errors) {
        if (files == null) {
            errors.rejectValue("productImages", "validation.publishProductForm.productImages.required",
                    "Tenés que subir al menos una imagen.");
            return List.of();
        }

        final List<MultipartFile> nonEmptyFiles = files.stream()
                .filter(file -> file != null && !file.isEmpty())
                .collect(Collectors.toList());

        if (nonEmptyFiles.isEmpty()) {
            errors.rejectValue("productImages", "validation.publishProductForm.productImages.required",
                    "Tenés que subir al menos una imagen.");
            return List.of();
        }

        if (nonEmptyFiles.size() > MAX_IMAGES) {
            errors.rejectValue("productImages", "validation.publishProductForm.productImages.max",
                    "Podés subir un máximo de 7 imágenes.");
            return List.of();
        }

        final List<byte[]> result = new ArrayList<>();
        for (final MultipartFile file : nonEmptyFiles) {
            final String contentType = file.getContentType();
            if (!"image/png".equalsIgnoreCase(contentType)
                    && !"image/jpeg".equalsIgnoreCase(contentType)
                    && !"image/jpg".equalsIgnoreCase(contentType)) {
                errors.rejectValue("productImages", "validation.publishProductForm.productImages.type",
                        "Solo se aceptan imágenes en formato PNG o JPG.");
                return List.of();
            }
            if (file.getSize() > MAX_IMAGE_SIZE_BYTES) {
                errors.rejectValue("productImages", "validation.publishProductForm.productImages.size",
                        "Cada imagen no puede superar los 10 MB.");
                return List.of();
            }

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

    private User resolvePublisher(final String name, final String surname, final String email) {
        final Optional<User> existing = userService.findByEmail(email);
        if (existing.isPresent()) {
            return existing.get();
        }

        return userService.createUser(name, surname, email, null, null);
    }
}
