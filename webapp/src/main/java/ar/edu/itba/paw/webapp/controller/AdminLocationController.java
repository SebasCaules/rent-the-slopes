package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.LocationStatus;
import ar.edu.itba.paw.services.LocationService;
import ar.edu.itba.paw.webapp.form.ApproveLocationForm;
import ar.edu.itba.paw.webapp.form.CreateLocationForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.util.List;

@Controller
@RequestMapping("/admin/locations")
public class AdminLocationController {

    private final LocationService locationService;

    @Autowired
    public AdminLocationController(final LocationService locationService) {
        this.locationService = locationService;
    }

    @RequestMapping(method = RequestMethod.GET)
    public ModelAndView listPending(@ModelAttribute("createLocationForm") final CreateLocationForm createForm,
                                    @ModelAttribute("approveLocationForm") final ApproveLocationForm approveForm) {
        final List<Location> pendingLocations = locationService.findByStatus(LocationStatus.PENDING);
        final ModelAndView mav = new ModelAndView("admin/locations");
        mav.addObject("pendingLocations", pendingLocations);
        mav.addObject("createLocationForm", createForm);
        mav.addObject("approveLocationForm", approveForm);
        return mav;
    }

    @RequestMapping(value = "/{id}/approve", method = RequestMethod.POST)
    public ModelAndView approve(@PathVariable("id") final Long locationId,
                                @Valid @ModelAttribute("approveLocationForm") final ApproveLocationForm approveForm,
                                final BindingResult approveErrors,
                                @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                final RedirectAttributes redirectAttrs) {
        if (approveErrors.hasErrors()) {
            final List<Location> pendingLocations = locationService.findByStatus(LocationStatus.PENDING);
            final ModelAndView mav = new ModelAndView("admin/locations");
            mav.addObject("pendingLocations", pendingLocations);
            mav.addObject("approveErrorLocationId", locationId);
            return mav;
        }
        locationService.approve(locationId, loggedUser.getId(), approveForm.getSlug().trim());
        redirectAttrs.addFlashAttribute("locationApproved", true);
        return new ModelAndView("redirect:/admin/locations");
    }

    @RequestMapping(value = "/{id}/reject", method = RequestMethod.POST)
    public ModelAndView reject(@PathVariable("id") final Long locationId,
                               @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                               final RedirectAttributes redirectAttrs) {
        locationService.reject(locationId, loggedUser.getId());
        redirectAttrs.addFlashAttribute("locationRejected", true);
        return new ModelAndView("redirect:/admin/locations");
    }

    @RequestMapping(value = "/create", method = RequestMethod.POST)
    public ModelAndView create(@Valid @ModelAttribute("createLocationForm") final CreateLocationForm form,
                               final BindingResult errors,
                               final RedirectAttributes redirectAttrs) {
        if (errors.hasErrors()) {
            final List<Location> pendingLocations = locationService.findByStatus(LocationStatus.PENDING);
            final ModelAndView mav = new ModelAndView("admin/locations");
            mav.addObject("pendingLocations", pendingLocations);
            mav.addObject("createLocationForm", form);
            return mav;
        }
        locationService.createByAdmin(form.getName().trim(), form.getCountryRegion().trim(), form.getSlug().trim());
        redirectAttrs.addFlashAttribute("locationCreated", true);
        return new ModelAndView("redirect:/admin/locations");
    }
}
