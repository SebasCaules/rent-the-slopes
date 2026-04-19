package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.HasDisplayName;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class EditProductController {

    private static final int MAX_IMAGES = 7;

    private final ProductService productService;
    private final PriceService priceService;

    @Autowired
    public EditProductController(final ProductService productService, final PriceService priceService) {
        this.productService = productService;
        this.priceService = priceService;
    }

    @RequestMapping(value = "/products/{id}/edit", method = RequestMethod.GET)
    public ModelAndView editForm(@PathVariable("id") final Long id,  @ModelAttribute("loggedUser") final User loggedUser) {

        final Product product = getProductOrThrow(id, loggedUser.getId());
        final Price currentPrice = priceService.getPriceAt(id, LocalDate.now()).orElse(null);

        final PublishProductForm form = new PublishProductForm();
        form.setTitle(product.getTitle());
        form.setDescription(product.getDescription());
        form.setLocation(product.getLocation());
        form.setCondition(product.getCondition());
        form.setSize(product.getSize());
        form.setBrand(product.getBrand());
        form.setGender(product.getGender());
        form.setCategory(product.getCategory());
        if (currentPrice != null) {
            form.setPrice(currentPrice.getAmount());
            form.setCurrency(currentPrice.getCurrency());
        }

        final ModelAndView mav = new ModelAndView("edit/index");
        mav.addObject("publishForm", form);
        mav.addObject("product", product);
        mav.addObject("productId", id);
        addEnumMaps(mav);
        return mav;
    }

    @RequestMapping(value = "/products/{id}/edit", method = RequestMethod.POST)
    public ModelAndView saveEdit(@PathVariable("id") final Long id,
                                 @Valid @ModelAttribute("publishForm") final PublishProductForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser) {

        final Product product = getProductOrThrow(id, loggedUser.getId());
        final List<byte[]> imageBytes = extractImages(form.getProductImages(), errors);

        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("edit/index");
            mav.addObject("product", product);
            mav.addObject("productId", id);
            addEnumMaps(mav);
            return mav;
        }

        productService.updateProduct(
                id,
                form.getTitle().trim(),
                form.getDescription().trim(),
                form.getLocation(),
                form.getCondition(),
                form.getSize(),
                normalizeOptionalText(form.getBrand()),
                form.getGender(),
                form.getCategory()
        );

        if (!imageBytes.isEmpty()) {
            productService.addImages(id, imageBytes);
        }

        final Price currentPrice = priceService.getPriceAt(id, LocalDate.now()).orElse(null);
        final boolean priceChanged = currentPrice == null
                || currentPrice.getAmount().compareTo(form.getPrice()) != 0
                || !currentPrice.getCurrency().equals(form.getCurrency());

        if (priceChanged) {
            priceService.updatePrice(id, form.getPrice(), form.getCurrency());
        }

        return new ModelAndView("redirect:/my-listings");
    }

    @RequestMapping(value = "/products/{id}/status", method = RequestMethod.POST)
    public ModelAndView updateStatus(@PathVariable("id") final Long id,
                                     @RequestParam("status") final ProductStatus status,
                                     @ModelAttribute("loggedUser") final User loggedUser) {
        getProductOrThrow(id, loggedUser.getId());
        productService.updateStatus(id, status);
        return new ModelAndView("redirect:/my-listings");
    }

    private Product getProductOrThrow(final Long id, final Long userId) {
        final Product product = productService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (!product.getProviderId().equals(userId)) {
            throw new ForbiddenException("You are not the owner of this product");
        }
        return product;
    }

    private void addEnumMaps(final ModelAndView mav) {
        mav.addObject("categories", toOptions(Category.values()));
        mav.addObject("conditions", toOptions(Condition.values()));
        mav.addObject("genders", toOptions(Gender.values()));
        mav.addObject("sizes", toOptions(Size.values()));
        mav.addObject("locations", toOptions(Location.values()));
        mav.addObject("currencies", toOptions(Currency.values()));

        final Map<String, String> categoryGroupMap = new LinkedHashMap<>();
        for (final Category c : Category.values()) {
            categoryGroupMap.put(c.name(), c.getCategoryGroup().name());
        }
        mav.addObject("categoryGroupMap", categoryGroupMap);

        final Map<String, String> sizeGroupMap = new LinkedHashMap<>();
        for (final Size s : Size.values()) {
            sizeGroupMap.put(s.name(), s.getCategoryGroup().name());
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
            final String name = ((HasDisplayName) value).getDisplayName();
            if (name != null && !name.isEmpty()) return name;
        }
        return value.name();
    }

    private String normalizeOptionalText(final String value) {
        return value == null ? "" : value.trim();
    }

    private List<byte[]> extractImages(final List<MultipartFile> files, final BindingResult errors) {
        final List<MultipartFile> nonEmpty = files.stream()
                .filter(f -> f != null && !f.isEmpty())
                .collect(Collectors.toList());

        if (nonEmpty.size() > MAX_IMAGES) {
            errors.rejectValue("productImages", "validation.publishProductForm.productImages.max",
                    "Podés subir un máximo de " + MAX_IMAGES + " imágenes.");
            return List.of();
        }

        final List<byte[]> result = new ArrayList<>();
        for (final MultipartFile file : nonEmpty) {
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
