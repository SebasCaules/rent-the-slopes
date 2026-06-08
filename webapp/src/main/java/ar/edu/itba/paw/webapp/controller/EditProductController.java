package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.EditProductForm;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.form.UpdateProductStatusForm;
import ar.edu.itba.paw.webapp.util.PublicationFormOptionsHelper;


import javax.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.validation.annotation.Validated;
import ar.edu.itba.paw.webapp.validation.groups.EditGroup;

@Controller
public class EditProductController extends BaseProductFormController {

    @Autowired
    public EditProductController(final ProductService productService,
                                 final PickupSpotService pickupSpotService,
                                 final PublicationFormOptionsHelper formOptionsHelper) {
        super(productService, pickupSpotService, formOptionsHelper);
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    @GetMapping("/products/{id}/edit")
    public ModelAndView editForm(@PathVariable("id") final Long id,
                                 @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        // Form prefill only needs image ids (buildFormFromProduct maps Image::getId), so use the
        // metadata-only read that skips loading the image BLOBs.
        final Product product = productService.getProductForForm(id);
        final EditProductForm form = buildFormFromProduct(product);
        form.setProviderHasCbu(hasCbu(loggedUser));
        return editView(product, id, form);
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    @PostMapping("/products/{id}/edit")
    public ModelAndView saveEdit(@PathVariable("id") final Long id,
                                 @Validated(EditGroup.class) @ModelAttribute("publishForm") final EditProductForm form,
                                 final BindingResult errors,
                                 final RedirectAttributes redirectAttrs) {
        if (errors.hasErrors()) {
            // Only re-load the product for the form re-render (the happy path does not need it: the
            // service already has the entity it updates, and updateProduct no longer takes the status).
            final Product product = productService.getProductForForm(id);
            return editView(product, id, form);
        }

        productService.updateProduct(
                id,
                form.getTitle().trim(),
                form.getDescription().trim(),
                form.getLocationId(),
                form.getCondition(),
                form.getSize(),
                form.getBrand() == null ? "" : form.getBrand().trim(),
                form.getGender(),
                form.getCategory(),
                form.getPaymentPreference(),
                form.getExistingImageOrder(),
                form.getImageBytes(),
                form.getPrice(),
                form.getSpecialPriceDtos(),
                form.getSelectedSpotIds(),
                form.getNewSpotDtos()
        );

        redirectAttrs.addFlashAttribute("editSuccess", true);
        return new ModelAndView("redirect:/my-listings");
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    @PostMapping("/products/{id}/status")
    public ModelAndView updateStatus(@PathVariable("id") final Long id,
                                     @Valid @ModelAttribute("updateProductStatusForm") final UpdateProductStatusForm form,
                                     final BindingResult errors,
                                     final RedirectAttributes redirectAttrs) {
        if (errors.hasErrors()) {
            return new ModelAndView("redirect:/my-listings");
        }
        final ProductStatus status = form.getStatus();
        productService.updateStatus(id, status);
        switch (status) {
            case ACTIVE:  redirectAttrs.addFlashAttribute("statusActivated", true); break;
            case PAUSED:  redirectAttrs.addFlashAttribute("statusPaused",    true); break;
            case DELETED: redirectAttrs.addFlashAttribute("statusDeleted",   true); break;
            default:      redirectAttrs.addFlashAttribute("editSuccess",     true); break;
        }
        return new ModelAndView("redirect:/my-listings");
    }

    private ModelAndView editView(final Product product, final Long productId, final EditProductForm form) {
        final ModelAndView mav = new ModelAndView("edit/editProduct");
        mav.addObject("publishForm", form);
        mav.addObject("publication", product);
        mav.addObject("productId", productId);
        addUserPickupSpots(mav, product.getProviderId());
        formOptionsHelper.addFormOptions(mav);
        mav.addObject("publishFormConfigJson",
                formOptionsHelper.buildPublishFormConfigJson(false, false));
        mav.addObject("imageIdsJson", formOptionsHelper.buildImageIdsJson(product.getImageIds()));
        mav.addObject("descriptionMaxLength", PublishProductForm.DESCRIPTION_MAX_LENGTH);
        return mav;
    }
}
