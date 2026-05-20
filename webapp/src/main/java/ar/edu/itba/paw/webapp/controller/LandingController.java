package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.LocationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class LandingController {

    private final LocationService locationService;

    @Autowired
    public LandingController(final LocationService locationService) {
        this.locationService = locationService;
    }

    @RequestMapping(value="/", method= RequestMethod.GET)
    public ModelAndView landing() {
        final ModelAndView mav = new ModelAndView("landing/landing");
        mav.addObject("activeLocations", locationService.findAllActive());
        return mav;
    }

}
