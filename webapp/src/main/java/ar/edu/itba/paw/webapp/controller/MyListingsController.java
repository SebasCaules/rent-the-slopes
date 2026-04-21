package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PublicationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

@Controller
public class MyListingsController {

    private final PublicationService publicationService;

    @Autowired
    public MyListingsController(final PublicationService publicationService) {
        this.publicationService = publicationService;
    }

    @RequestMapping(value = "/my-listings", method = RequestMethod.GET)
    public ModelAndView myListings(@ModelAttribute("loggedUser") final User loggedUser) {
        final List<Publication> publications = publicationService.getPublicationsByProvider(loggedUser.getId());

        final ModelAndView mav = new ModelAndView("my-listings/products");
        mav.addObject("publications", publications);
        return mav;
    }
}
