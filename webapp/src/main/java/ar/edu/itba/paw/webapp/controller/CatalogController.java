package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

@Controller
public class CatalogController {

    private final PublicationService publicationService;

    @Autowired
    public CatalogController(final PublicationService publicationService) {
        this.publicationService = publicationService;
    }

    @RequestMapping(value = "/catalog/{locationSlug}", method = RequestMethod.GET)
    public ModelAndView catalogByLocation(@PathVariable("locationSlug") final String locationSlug) {
        final Location location;
        try {
            location = Location.fromSlug(locationSlug);
        } catch (IllegalArgumentException e) {
            throw new ResourceNotFoundException("Location not found: " + locationSlug);
        }

        final List<Publication> publications = publicationService.findByLocation(location);

        final ModelAndView mav = new ModelAndView("catalog/catalog");
        mav.addObject("location", location);
        mav.addObject("publications", publications);
        return mav;
    }
}
