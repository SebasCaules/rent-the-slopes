package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.EditProductForm;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.util.PublicationFormOptionsHelper;
import ar.edu.itba.paw.webapp.validation.groups.EditGroup;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ReplicateProductController extends BaseProductFormController {

    @Autowired
    public ReplicateProductController(final ProductService productService,
                                      final PickupSpotService pickupSpotService,
                                      final PublicationFormOptionsHelper formOptionsHelper) {
        super(productService, pickupSpotService, formOptionsHelper);
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    @GetMapping("/products/{id}/replicate")
    public ModelAndView replicateForm(@PathVariable("id") final Long id,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        // Form prefill only needs image ids (buildFormFromProduct maps Image::getId), so use the
        // metadata-only read that skips loading the image BLOBs.
        final Product source = productService.getProductForForm(id);
        final EditProductForm form = buildFormFromProduct(source);
        form.setProviderHasCbu(hasCbu(loggedUser));
        return replicateView(source, id, form);
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    @PostMapping("/products/{id}/replicate")
    public ModelAndView submitReplicate(@PathVariable("id") final Long id,
                                        @Validated(EditGroup.class) @ModelAttribute("publishForm") final EditProductForm form,
                                        final BindingResult errors,
                                        final RedirectAttributes redirectAttrs) {
        if (errors.hasErrors()) {
            // Re-render only needs the source's image ids (the view links to /images/{id}), so load it
            // id-only — never fetch the source image BLOBs here. The happy path below never loads the
            // source aggregate at all (ownership was already verified by @PreAuthorize).
            final Product source = productService.getProductForForm(id);
            return replicateView(source, id, form);
        }

        final Product newProduct = productService.replicateProduct(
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
                form.getCurrency(),
                form.getSpecialPriceDtos(),
                form.getSelectedSpotIds(),
                form.getNewSpotDtos()
        );

        redirectAttrs.addFlashAttribute("publishSuccess", true);
        return new ModelAndView("redirect:/products/" + newProduct.getId());
    }

    private ModelAndView replicateView(final Product source, final Long sourceId, final EditProductForm form) {
        final ModelAndView mav = new ModelAndView("replicate/replicateProduct");
        mav.addObject("publishForm", form);
        mav.addObject("publication", source);
        mav.addObject("productId", sourceId);
        addUserPickupSpots(mav, source.getProviderId());
        formOptionsHelper.addFormOptions(mav);
        mav.addObject("publishFormConfigJson",
                formOptionsHelper.buildPublishFormConfigJson(false, false));
        mav.addObject("imageIdsJson", formOptionsHelper.buildImageIdsJson(source.getImageIds()));
        mav.addObject("descriptionMaxLength", PublishProductForm.DESCRIPTION_MAX_LENGTH);
        return mav;
    }
}
