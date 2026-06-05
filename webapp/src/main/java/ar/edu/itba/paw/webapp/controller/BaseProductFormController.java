package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.EditProductForm;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.util.PublicationFormOptionsHelper;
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
        form.setExistingImageOrder(
                product.getImages().stream().map(Image::getId).collect(Collectors.toList())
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
