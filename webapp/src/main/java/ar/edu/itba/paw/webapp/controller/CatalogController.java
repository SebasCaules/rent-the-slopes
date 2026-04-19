package ar.edu.itba.paw.webapp.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;

@Controller
public class CatalogController {

    private final ProductService productService;
    private final PriceService priceService;

    @Autowired
    public CatalogController(final ProductService productService, final PriceService priceService) {
        this.productService = productService;
        this.priceService = priceService;
    }

    @RequestMapping(value = "/catalog/{locationSlug}", method = RequestMethod.GET)
    public ModelAndView catalogByLocation(@PathVariable("locationSlug") final String locationSlug) {
        final Location location;
        try {
            location = Location.fromSlug(locationSlug);
        } catch (IllegalArgumentException e) {
            throw new ResourceNotFoundException("Location not found: " + locationSlug);
        }

        final List<Product> products = productService.findByLocation(location);
        final Map<Long, Price> pricesByProductId = new LinkedHashMap<>();

        for (final Product product : products) {
            final Price price = priceService.getCurrentPrice(product.getId())
                    .orElseThrow(() -> new IllegalStateException("Current price not found for product " + product.getId()));
            pricesByProductId.put(product.getId(), price);
        }

        ModelAndView mav = new ModelAndView("catalog/catalog");
        mav.addObject("location", location);
        mav.addObject("products", products);
        mav.addObject("pricesByProductId", pricesByProductId);
        return mav;
    }
}
