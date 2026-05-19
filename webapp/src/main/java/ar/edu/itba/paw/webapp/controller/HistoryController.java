package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductView;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductViewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class HistoryController {

    private final ProductViewService productViewService;
    private final PriceService priceService;

    @Autowired
    public HistoryController(final ProductViewService productViewService,
                             final PriceService priceService) {
        this.productViewService = productViewService;
        this.priceService = priceService;
    }

    @RequestMapping(value = "/my-history", method = RequestMethod.GET)
    public ModelAndView myHistory(
            @ModelAttribute("loggedUser") final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        final Page<ProductView> page = productViewService.getViewHistory(loggedUser.getId(), pageNumber);
        final List<Long> productIds = page.getContent().stream()
                .map(pv -> pv.getProduct().getId())
                .collect(Collectors.toList());
        final ModelAndView mav = new ModelAndView("history/list");
        mav.addObject("page", page);
        mav.addObject("views", page.getContent());
        mav.addObject("currentPrices", priceService.getEffectivePricesMap(productIds, LocalDate.now()));
        return mav;
    }
}
