package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductStatisticsService;
import ar.edu.itba.paw.services.dto.ProductStatistics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import java.time.Month;

@Controller
public class ProductStatisticsController {

    private final ProductStatisticsService productStatisticsService;

    @Autowired
    public ProductStatisticsController(final ProductStatisticsService productStatisticsService) {
        this.productStatisticsService = productStatisticsService;
    }

    @RequestMapping(value = "/products/{id}/stats", method = RequestMethod.GET)
    public ModelAndView productStats(
            @PathVariable("id") final Long id,
            @ModelAttribute("loggedUser") final User loggedUser) {

        final ProductStatistics stats = productStatisticsService.getStatistics(id, loggedUser.getId());
        final ModelAndView mav = new ModelAndView("statistics/product");
        mav.addObject("stats", stats);
        mav.addObject("months", Month.values());
        return mav;
    }
}
