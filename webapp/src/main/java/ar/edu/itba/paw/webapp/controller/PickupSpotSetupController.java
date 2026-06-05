package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.webapp.form.PickupSpotForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;

/**
 * Onboarding wall screen: a "partial profile" user (see {@link User#hasPartialProfile()}) without a
 * pickup spot is forced here by {@code PickupSpotOnboardingInterceptor} until they create their first
 * spot. Creating it makes the wall predicate false, so the user is released to the app.
 */
@Controller
public class PickupSpotSetupController {

    private final PickupSpotService pickupSpotService;

    @Autowired
    public PickupSpotSetupController(final PickupSpotService pickupSpotService) {
        this.pickupSpotService = pickupSpotService;
    }

    @ModelAttribute("pickupSpotForm")
    public PickupSpotForm pickupSpotForm() {
        return new PickupSpotForm();
    }

    @RequestMapping(value = "/profile/pickup-spots/setup", method = RequestMethod.GET)
    public ModelAndView setup(@ModelAttribute("pickupSpotForm") final PickupSpotForm form,
                              @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (!requiresOnboarding(loggedUser)) {
            return new ModelAndView("redirect:/");
        }
        // Pre-fill from whatever legacy columns the user already had.
        if (form.getDescription() == null) {
            form.setDescription(loggedUser.getAddress());
        }
        if (form.getAvailabilityFrom() == null) {
            form.setAvailabilityFrom(loggedUser.getAvailabilityFrom());
        }
        if (form.getAvailabilityTo() == null) {
            form.setAvailabilityTo(loggedUser.getAvailabilityTo());
        }
        return setupView(loggedUser);
    }

    @RequestMapping(value = "/profile/pickup-spots/setup", method = RequestMethod.POST)
    public ModelAndView submit(@Valid @ModelAttribute("pickupSpotForm") final PickupSpotForm form,
                               final BindingResult errors,
                               @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                               final RedirectAttributes ra) {
        if (!requiresOnboarding(loggedUser)) {
            return new ModelAndView("redirect:/");
        }
        if (errors.hasErrors()) {
            return setupView(loggedUser);
        }
        pickupSpotService.addSpot(loggedUser.getId(), form.getDescription().trim(),
                form.getAvailabilityFrom(), form.getAvailabilityTo());
        ra.addFlashAttribute("pickupSpotAdded", true);
        return new ModelAndView("redirect:/");
    }

    private boolean requiresOnboarding(final User user) {
        return user != null && user.hasPartialProfile() && !pickupSpotService.userHasAnySpot(user.getId());
    }

    private ModelAndView setupView(final User loggedUser) {
        final ModelAndView mav = new ModelAndView("profile/pickup-spot-setup");
        mav.addObject("missingFields", loggedUser.missingProfileFields());
        return mav;
    }
}
