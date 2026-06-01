package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductView;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.ProductViewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;
import java.util.stream.Collectors;

@Controller
public class HistoryController {

    private final ProductViewService productViewService;
    private final ProductService productService;

    @Autowired
    public HistoryController(final ProductViewService productViewService,
                             final ProductService productService) {
        this.productViewService = productViewService;
        this.productService = productService;
    }

    @GetMapping("/my-history")
    public ModelAndView myHistory(
            @ModelAttribute("loggedUser") final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        // GET query-param validation lives in the controller (not @Valid): clamp an out-of-range page
        // to a valid one instead of rendering an empty page or 500ing. page < 1 -> 1; page > last -> last.
        Page<ProductView> page = productViewService.getViewHistory(loggedUser.getId(), pageNumber);
        if (pageNumber > page.getTotalPages()) {
            page = productViewService.getViewHistory(loggedUser.getId(), page.getTotalPages());
        }

        final List<Long> productIds = page.getContent().stream()
                .map(pv -> pv.getProduct().getId())
                .collect(Collectors.toList());

        final ModelAndView mav = new ModelAndView("history/list");
        mav.addObject("page", page);
        mav.addObject("views", page.getContent());
        // "Effective price today" is a domain decision resolved by the service, not the controller.
        mav.addObject("currentPrices", productService.getCurrentEffectivePrices(productIds));
        return mav;
    }
}
