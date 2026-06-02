package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductDeliverySpot;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.EditProductForm;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.util.PublicationFormOptionsHelper;

import java.util.List;
import java.util.stream.Collectors;

public abstract class BaseProductFormController {

    protected final ProductService productService;
    protected final PublicationFormOptionsHelper formOptionsHelper;

    protected BaseProductFormController(final ProductService productService,
                                        final PublicationFormOptionsHelper formOptionsHelper) {
        this.productService = productService;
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
        form.setAvailabilityFrom(product.getAvailabilityFrom());
        form.setAvailabilityTo(product.getAvailabilityTo());
        form.setDeliverySpots(
                product.getDeliverySpots().stream()
                        .map(ProductDeliverySpot::getDescription)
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
}
