package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;
import java.util.Set;

@Controller
public class MyListingsController {

    private final ProductService productService;
    private final ReportService reportService;
    private final RentService rentService;

    @Autowired
    public MyListingsController(final ProductService productService, final ReportService reportService,
                                final RentService rentService) {
        this.productService = productService;
        this.reportService = reportService;
        this.rentService = rentService;
    }

    @GetMapping("/my-listings")
    public ModelAndView myListings(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {

        // Service clamps the page number. Two independent services: products (main listing) and
        // reports (pending-response badge). They are orthogonal concerns; no MyListingsService
        // wrapper is warranted.
        final Page<Product> page = productService.getProductsByProvider(loggedUser.getId(), pageNumber);
        final List<Product> publications = page.getContent();
        final long reportsAwaitingCount = reportService.countReportsAwaitingProviderResponse(loggedUser.getId());

        // "Stale" alert: products in the current page that have no non-cancelled rent activity in the
        // last 30 days. Computed on the displayed page only — keeps the query scoped. The service
        // applies the domain rule (only ACTIVE publications are candidates); the controller just
        // hands it the page content.
        final Set<Long> staleProductIds = rentService.findStaleProductIds(publications);

        final ModelAndView mav = new ModelAndView("my-listings/products");
        mav.addObject("page", page);
        mav.addObject("publications", publications);
        mav.addObject("reportsAwaitingCount", reportsAwaitingCount);
        mav.addObject("staleProductIds",       staleProductIds);
        mav.addObject("staleCount",            (long) staleProductIds.size());
        return mav;
    }
}
