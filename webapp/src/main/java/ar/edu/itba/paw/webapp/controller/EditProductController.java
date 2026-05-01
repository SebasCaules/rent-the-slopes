package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.EditProductForm;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.time.LocalDate;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class EditProductController {

    private final ProductService productService;
    private final PriceService priceService;
    private final PublicationFormOptionsHelper formOptionsHelper;
    private final PublicationFormInputHelper formInputHelper;

    @Autowired
    public EditProductController(final ProductService productService,
                                 final PriceService priceService,
                                 final PublicationFormOptionsHelper formOptionsHelper,
                                 final PublicationFormInputHelper formInputHelper) {
        this.productService = productService;
        this.priceService = priceService;
        this.formOptionsHelper = formOptionsHelper;
        this.formInputHelper = formInputHelper;
    }

    @RequestMapping(value = "/products/{id}/edit", method = RequestMethod.GET)
    public ModelAndView editForm(@PathVariable("id") final Long id,
                                 @ModelAttribute("loggedUser") final User loggedUser) {
        final Product product = productService.getOwnedProduct(id, loggedUser.getId());
        final EditProductForm form = buildFormFromProduct(product);
        return editView(product, id, form);
    }

    @RequestMapping(value = "/products/{id}/edit", method = RequestMethod.POST)
    public ModelAndView saveEdit(@PathVariable("id") final Long id,
                                 @Valid @ModelAttribute("publishForm") final EditProductForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser,
                                 final RedirectAttributes redirectAttrs) {
        final Product product = productService.getOwnedProduct(id, loggedUser.getId());

        final List<byte[]> newImageBytes = extractNewImageBytes(form, errors);
        if (errors.hasErrors()) {
            return editView(product, id, form);
        }

        if (form.getExistingImageOrder().isEmpty() && newImageBytes.isEmpty()) {
            errors.rejectValue("productImages", "validation.editProductForm.productImages.required");
            return editView(product, id, form);
        }

        productService.updateProduct(
                id,
                loggedUser.getId(),
                formInputHelper.normalizeRequiredText(form.getTitle()),
                formInputHelper.normalizeRequiredText(form.getDescription()),
                form.getLocation(),
                form.getCondition(),
                form.getSize(),
                formInputHelper.normalizeOptionalText(form.getBrand()),
                form.getGender(),
                form.getCategory(),
                form.getExistingImageOrder(),
                newImageBytes,
                form.getPrice(),
                form.getCurrency(),
                product.getStatus(),
                form.getSpecialPriceDtos()
        );

        redirectAttrs.addFlashAttribute("editSuccess", true);
        return new ModelAndView("redirect:/my-listings");
    }

    @RequestMapping(value = "/products/{id}/status", method = RequestMethod.POST)
    public ModelAndView updateStatus(@PathVariable("id") final Long id,
                                     @RequestParam("status") final ProductStatus status,
                                     @ModelAttribute("loggedUser") final User loggedUser,
                                     final RedirectAttributes redirectAttrs) {
        productService.updateStatus(id, loggedUser.getId(), status);
        switch (status) {
            case ACTIVE:  redirectAttrs.addFlashAttribute("statusActivated", true); break;
            case PAUSED:  redirectAttrs.addFlashAttribute("statusPaused",    true); break;
            case DELETED: redirectAttrs.addFlashAttribute("statusDeleted",   true); break;
            default:      redirectAttrs.addFlashAttribute("editSuccess",     true); break;
        }
        return new ModelAndView("redirect:/my-listings");
    }

    private List<byte[]> extractNewImageBytes(final EditProductForm form, final BindingResult errors) {
        final List<byte[]> result = new ArrayList<>();
        for (final MultipartFile file : form.getProductImages()) {
            if (file == null || file.isEmpty()) continue;
            try {
                result.add(file.getBytes());
            } catch (final IOException ex) {
                errors.rejectValue("productImages", "validation.publishProductForm.productImages.processing");
                return List.of();
            }
        }
        return result;
    }

    private EditProductForm buildFormFromProduct(final Product product) {
        final Price currentPrice = product.getCurrentPrice();
        final EditProductForm form = new EditProductForm();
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
        form.setExistingImageOrder(
                product.getImages().stream().map(Image::getId).collect(Collectors.toList())
        );
        final LocalDate defaultEnd = LocalDate.of(9999, 12, 31);
        final List<PublishProductForm.SpecialPrice> specials = priceService.findAllCurrentPrices(productId)
                .stream()
                .filter(p -> !defaultEnd.equals(p.getPriceTo()))
                .map(p -> {
                    final PublishProductForm.SpecialPrice sp = new PublishProductForm.SpecialPrice();
                    sp.setPriceFrom(p.getPriceFrom());
                    sp.setPriceTo(p.getPriceTo());
                    sp.setAmount(p.getAmount());
                    return sp;
                })
                .collect(Collectors.toList());
        form.setSpecialPrices(specials);
        return form;
    }

    private ModelAndView editView(final Product product, final Long productId, final EditProductForm form) {
        final ModelAndView mav = new ModelAndView("edit/editProduct");
        mav.addObject("publishForm", form);
        mav.addObject("publication", product);
        mav.addObject("productId", productId);
        formOptionsHelper.addFormOptions(mav);
        mav.addObject("publishFormConfigJson",
                formOptionsHelper.buildPublishFormConfigJson(false, false));
        return mav;
    }
}
