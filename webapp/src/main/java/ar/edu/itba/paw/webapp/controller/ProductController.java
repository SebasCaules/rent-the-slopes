package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.PriceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import java.util.Optional;

@Controller
public class ProductController {

    private final ProductService productService;
    private final PriceService priceService;

    @Autowired
    public ProductController(final ProductService productService,
                             final PriceService priceService) {
        this.productService = productService;
        this.priceService = priceService;
    }

    @RequestMapping(value = "/products/{id}", method = RequestMethod.GET)
    public ModelAndView productDetail(@PathVariable("id") final Long id) {

        final Product product = productService.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        final Price price = priceService.getCurrentPrice(id)
                .orElseThrow(() -> new RuntimeException("Price not found"));

        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("product", product);
        mav.addObject("price", price);

        return mav;
    }
}
