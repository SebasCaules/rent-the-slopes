package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
public class MyListingsController {

    //ProductService: para buscar los productos/publicaciones del usuario
    //PriceService: para obtener el precio actual de cada producto
    private final ProductService productService;
    private final PriceService priceService;

    @Autowired
    public MyListingsController(final ProductService productService, final PriceService priceService) {
        this.productService = productService;
        this.priceService = priceService;
    }

    //Este método se ejecuta cuando se hace un GET a /my-listings.
    @RequestMapping(value = "/my-listings", method = RequestMethod.GET)
    public ModelAndView myListings(@AuthenticationPrincipal final AuthUser authUser) {
        final List<Product> products = productService.findByProvider(authUser.getUserId());

        final Map<Long, Price> pricesByProductId = new LinkedHashMap<>();
        for (final Product product : products) {
            final Optional<Price> price = priceService.getCurrentPrice(product.getId());
            price.ifPresent(p -> pricesByProductId.put(product.getId(), p));
        }

        final ModelAndView mav = new ModelAndView("my-listings/index");
        mav.addObject("products", products);
        mav.addObject("pricesByProductId", pricesByProductId);
        return mav;
    }
}
