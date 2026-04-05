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

@Controller
public class CatalogController {

    private final ProductService productService;

    @Autowired
    public CatalogController(final ProductService productService) {
        this.productService = productService;
    }

    @RequestMapping(value = "/catalog/{locationSlug}", method = RequestMethod.GET)
    public ModelAndView catalogByLocation(@PathVariable("locationSlug") final String locationSlug) {
        final Location location = Location.fromSlug(locationSlug);

        final List<Product> products = productService.findByLocation(location);

        ModelAndView mav = new ModelAndView("catalog");
        mav.addObject("location", location);
        return mav;
    }
}
