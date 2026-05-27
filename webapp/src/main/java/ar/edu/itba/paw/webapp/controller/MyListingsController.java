package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

@Controller
public class MyListingsController {

    private final ProductService productService;
    private final ReportService reportService;

    @Autowired
    public MyListingsController(final ProductService productService, final ReportService reportService) {
        this.productService = productService;
        this.reportService = reportService;
    }

    @RequestMapping(value = "/my-listings", method = RequestMethod.GET)
    public ModelAndView myListings(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        final Page<Product> page = productService.getProductsByProvider(loggedUser.getId(), pageNumber);
        final List<Product> publications = page.getContent();
        final long reportsAwaitingCount = reportService.countReportsAwaitingProviderResponse(loggedUser.getId());
        final ModelAndView mav = new ModelAndView("my-listings/products");
        mav.addObject("page", page);
        mav.addObject("publications", publications);
        mav.addObject("reportsAwaitingCount", reportsAwaitingCount);
        return mav;
    }
}
