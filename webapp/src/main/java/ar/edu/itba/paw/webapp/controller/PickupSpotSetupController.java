package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.PickupSpotForm;
import ar.edu.itba.paw.webapp.onboarding.PickupSpotOnboardingPolicy;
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
 * Onboarding wall screen: a user who must create their first pickup spot (see
 * {@link PickupSpotOnboardingPolicy} — partial profile, or empty profile with publications) is forced
 * here by {@code PickupSpotOnboardingInterceptor}. Creating the spot makes the predicate false, so the
 * user is released. For an empty-profile user with publications, the spot is also offered on those
 * publications ({@link ProductService#createFirstPickupSpotWithBackfill}) to restore the "≥1 spot"
 * invariant.
 */
@Controller
public class PickupSpotSetupController {

    private final ProductService productService;
    private final PickupSpotOnboardingPolicy onboardingPolicy;

    @Autowired
    public PickupSpotSetupController(final ProductService productService,
                                     final PickupSpotOnboardingPolicy onboardingPolicy) {
        this.productService = productService;
        this.onboardingPolicy = onboardingPolicy;
    }

    @ModelAttribute("pickupSpotForm")
    public PickupSpotForm pickupSpotForm() {
        return new PickupSpotForm();
    }

    @RequestMapping(value = "/profile/pickup-spots/setup", method = RequestMethod.GET)
    public ModelAndView setup(@ModelAttribute("pickupSpotForm") final PickupSpotForm form,
                              @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (!onboardingPolicy.requiresOnboarding(loggedUser)) {
            return new ModelAndView("redirect:/");
        }
        // Pre-fill from whatever legacy columns the user already had (empty profile → all blank).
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
        if (!onboardingPolicy.requiresOnboarding(loggedUser)) {
            return new ModelAndView("redirect:/");
        }
        if (errors.hasErrors()) {
            return setupView(loggedUser);
        }
        // Create the first spot AND backfill it onto the user's spot-less publications (stage 09).
        productService.createFirstPickupSpotWithBackfill(loggedUser.getId(), form.getDescription().trim(),
                form.getAvailabilityFrom(), form.getAvailabilityTo());
        ra.addFlashAttribute("pickupSpotAdded", true);
        return new ModelAndView("redirect:/");
    }

    private ModelAndView setupView(final User loggedUser) {
        final ModelAndView mav = new ModelAndView("profile/pickup-spot-setup");
        mav.addObject("missingFields", loggedUser.missingProfileFields());
        return mav;
    }
}
