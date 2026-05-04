package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class MyListingsController {

    private final ProductService productService;
    private final PriceService priceService;

    @Autowired
    public MyListingsController(final ProductService productService,
                                final PriceService priceService) {
        this.productService = productService;
        this.priceService = priceService;
    }

    @RequestMapping(value = "/my-listings", method = RequestMethod.GET)
    public ModelAndView myListings(
            @ModelAttribute("loggedUser") final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        final Page<Product> page = productService.getProductsByProvider(loggedUser.getId(), pageNumber);

        final List<Product> publications = page.getContent();
        final Map<Long, Price> currentPrices = publications.stream()
                .collect(Collectors.toMap(Product::getId,
                        p -> priceService.getEffectivePriceAt(p, LocalDate.now())));
        final ModelAndView mav = new ModelAndView("my-listings/products");
        mav.addObject("page", page);
        mav.addObject("publications", publications);
        mav.addObject("currentPrices", currentPrices);
        return mav;
    }
}
