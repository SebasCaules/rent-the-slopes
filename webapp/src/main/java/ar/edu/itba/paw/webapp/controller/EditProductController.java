package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.EditProductForm;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.form.UpdateProductStatusForm;
import ar.edu.itba.paw.webapp.util.PublicationFormOptionsHelper;

import javax.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.validation.annotation.Validated;
import ar.edu.itba.paw.webapp.validation.groups.EditGroup;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class EditProductController {

    private final ProductService productService;
    private final PriceService priceService;
    private final PublicationFormOptionsHelper formOptionsHelper;

    @Autowired
    public EditProductController(final ProductService productService,
                                 final PriceService priceService,
                                 final PublicationFormOptionsHelper formOptionsHelper) {
        this.productService = productService;
        this.priceService = priceService;
        this.formOptionsHelper = formOptionsHelper;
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
                                 @Validated(EditGroup.class) @ModelAttribute("publishForm") final EditProductForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser,
                                 final RedirectAttributes redirectAttrs) {
        final Product product = productService.getOwnedProduct(id, loggedUser.getId());

        if (errors.hasErrors()) {
            return editView(product, id, form);
        }

        final Price currentPrice = priceService.getEffectivePriceAt(product, java.time.LocalDate.now());
        final Currency currency = currentPrice.getCurrency();

        productService.updateProduct(
                id,
                loggedUser.getId(),
                form.getTitle().trim(),
                form.getDescription().trim(),
                form.getLocation(),
                form.getCondition(),
                form.getSize(),
                form.getBrand() == null ? "" : form.getBrand().trim(),
                form.getGender(),
                form.getCategory(),
                form.getExistingImageOrder(),
                form.getImageBytes(),
                form.getPrice(),
                currency,
                product.getStatus(),
                form.getSpecialPriceDtos()
        );

        redirectAttrs.addFlashAttribute("editSuccess", true);
        return new ModelAndView("redirect:/my-listings");
    }

    @RequestMapping(value = "/products/{id}/status", method = RequestMethod.POST)
    public ModelAndView updateStatus(@PathVariable("id") final Long id,
                                     @Valid @ModelAttribute("updateProductStatusForm") final UpdateProductStatusForm form,
                                     final BindingResult errors,
                                     @ModelAttribute("loggedUser") final User loggedUser,
                                     final RedirectAttributes redirectAttrs) {
        if (errors.hasErrors()) {
            return new ModelAndView("redirect:/my-listings");
        }
        final ProductStatus status = form.getStatus();
        productService.updateStatus(id, loggedUser.getId(), status);
        switch (status) {
            case ACTIVE:  redirectAttrs.addFlashAttribute("statusActivated", true); break;
            case PAUSED:  redirectAttrs.addFlashAttribute("statusPaused",    true); break;
            case DELETED: redirectAttrs.addFlashAttribute("statusDeleted",   true); break;
            default:      redirectAttrs.addFlashAttribute("editSuccess",     true); break;
        }
        return new ModelAndView("redirect:/my-listings");
    }

    private EditProductForm buildFormFromProduct(final Product product) {
        final Price currentPrice = priceService.getEffectivePriceAt(product, java.time.LocalDate.now());
        final EditProductForm form = new EditProductForm();
        form.setTitle(product.getTitle());
        form.setDescription(product.getDescription());
        form.setLocation(product.getLocation());
        form.setCondition(product.getCondition());
        form.setSize(product.getSize());
        form.setBrand(product.getBrand());
        form.setGender(product.getGender());
        form.setCategory(product.getCategory());
        form.setPrice(currentPrice.getAmount());
        form.setCurrency(currentPrice.getCurrency());
        form.setExistingImageOrder(
                product.getImages().stream().map(Image::getId).collect(Collectors.toList())
        );
        final List<PublishProductForm.SpecialPrice> specials = priceService.findActiveSpecialPrices(product.getId())
                .stream()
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
