package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

@Controller
public class MyListingsController {

    private final ProductService productService;

    @Autowired
    public MyListingsController(final ProductService productService) {
        this.productService = productService;
    }

    @RequestMapping(value = "/my-listings", method = RequestMethod.GET)
    public ModelAndView myListings(@ModelAttribute("loggedUser") final User loggedUser) {
        final List<Product> publications = productService.getProductsByProvider(loggedUser.getId());

        final ModelAndView mav = new ModelAndView("my-listings/products");
        mav.addObject("publications", publications);
        return mav;
    }
}
