package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.webapp.form.EditProductForm;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.util.PublicationFormOptionsHelper;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;
import java.util.stream.Collectors;

public abstract class BaseProductFormController {

    protected final ProductService productService;
    protected final PickupSpotService pickupSpotService;
    protected final PublicationFormOptionsHelper formOptionsHelper;

    protected BaseProductFormController(final ProductService productService,
                                        final PickupSpotService pickupSpotService,
                                        final PublicationFormOptionsHelper formOptionsHelper) {
        this.productService = productService;
        this.pickupSpotService = pickupSpotService;
        this.formOptionsHelper = formOptionsHelper;
    }

    // providerHasCbu is server-supplied context for @ValidProductPaymentMethods, never user input.
    // Disallow binding it from the request so a crafted payload cannot claim the provider has a CBU.
    @InitBinder("publishForm")
    public void initPublishFormBinder(final WebDataBinder binder) {
        binder.setDisallowedFields("providerHasCbu");
    }

    // Factory so the form (used as the binding/validation target on POST) carries providerHasCbu, read by
    // @ValidProductPaymentMethods. Edit and replicate both bind an EditProductForm under "publishForm".
    @ModelAttribute("publishForm")
    public EditProductForm publishForm(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final EditProductForm form = new EditProductForm();
        form.setProviderHasCbu(hasCbu(loggedUser));
        return form;
    }

    protected static boolean hasCbu(final User user) {
        return user != null && user.getCbu() != null && !user.getCbu().trim().isEmpty();
    }

    protected EditProductForm buildFormFromProduct(final Product product) {
        final Price defaultPrice = product.getDefaultPrice();
        if (defaultPrice == null) {
            throw new IllegalStateException("Product " + product.getId() + " has no default price");
        }
        final EditProductForm form = new EditProductForm();
        form.setTitle(product.getTitle());
        form.setDescription(product.getDescription());
        form.setLocationId(product.getLocation().getId());
        form.setCondition(product.getCondition());
        form.setSize(product.getSize());
        form.setBrand(product.getBrand());
        form.setGender(product.getGender());
        form.setCategory(product.getCategory());
        form.setPrice(defaultPrice.getAmount());
        form.setCurrency(defaultPrice.getCurrency());
        final PaymentPreference preference = product.getPaymentPreference();
        if (preference != null) {
            form.setAcceptsCash(preference.acceptsCash());
            form.setAcceptsBankTransfer(preference.acceptsBankTransfer());
        }
        form.setExistingImageOrder(
                product.getImageIds().stream().collect(Collectors.toList())
        );
        // Pre-select the spots the product currently offers (all belong to the owner's catalog).
        form.setSelectedSpotIds(
                product.getPickupSpots().stream()
                        .map(PickupSpot::getId)
                        .collect(Collectors.toList())
        );
        final List<PublishProductForm.SpecialPrice> specials = productService
                .getActiveSpecialDtos(product)
                .stream()
                .map(PublishProductForm.SpecialPrice::new)
                .collect(Collectors.toList());
        form.setSpecialPrices(specials);
        return form;
    }

    /** Adds the owner's active pickup-spot catalog so the form can render the selection checkboxes. */
    protected void addUserPickupSpots(final ModelAndView mav, final Long ownerUserId) {
        mav.addObject("userPickupSpots", pickupSpotService.findActiveByUserId(ownerUserId));
    }
}
