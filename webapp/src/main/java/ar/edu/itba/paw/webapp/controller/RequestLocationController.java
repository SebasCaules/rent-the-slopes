package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.LocationService;
import ar.edu.itba.paw.webapp.form.RequestLocationForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;

@Controller
public class RequestLocationController {

    private final LocationService locationService;

    @Autowired
    public RequestLocationController(final LocationService locationService) {
        this.locationService = locationService;
    }

    @RequestMapping(value = "/locations/request", method = RequestMethod.GET)
    public ModelAndView requestLocationForm(
            @ModelAttribute("requestLocationForm") final RequestLocationForm form) {
        return new ModelAndView("location/requestLocation");
    }

    @RequestMapping(value = "/locations/request", method = RequestMethod.POST)
    public ModelAndView submitLocationRequest(
            @Valid @ModelAttribute("requestLocationForm") final RequestLocationForm form,
            final BindingResult errors,
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
            final RedirectAttributes redirectAttrs) {
        if (errors.hasErrors()) {
            return new ModelAndView("location/requestLocation");
        }
        locationService.requestLocation(form.getCityName(), form.getCountryRegion(), loggedUser.getId());
        redirectAttrs.addFlashAttribute("locationRequested", true);
        return new ModelAndView("redirect:/locations/request");
    }
}
