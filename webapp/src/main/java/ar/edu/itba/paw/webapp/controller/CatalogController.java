package ar.edu.itba.paw.webapp.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import ar.edu.itba.paw.models.enums.Location;

@Controller
public class CatalogController {

    @RequestMapping(value = "/catalog/{locationSlug}", method = RequestMethod.GET)
    public ModelAndView catalogByLocation(@PathVariable("locationSlug") final String locationSlug) {
         Location location = Location.fromSlug(locationSlug);

        ModelAndView mav = new ModelAndView("catalog");
        mav.addObject("location", location.getDisplayName());
        return mav;
    }
}
