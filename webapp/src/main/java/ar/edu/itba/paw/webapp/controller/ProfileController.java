package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.PublishPrerequisite;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.exceptions.PickupSpotInUseException;
import ar.edu.itba.paw.webapp.form.ChangePasswordForm;
import ar.edu.itba.paw.webapp.form.PickupSpotForm;
import ar.edu.itba.paw.webapp.form.SelfDeactivateForm;
import ar.edu.itba.paw.webapp.form.UpdateCbuForm;
import ar.edu.itba.paw.webapp.form.UpdateNameForm;
import ar.edu.itba.paw.webapp.form.UpdateProfilePictureForm;
import ar.edu.itba.paw.webapp.form.UpdateSurnameForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.io.IOException;
import java.util.Set;

@Controller
public class ProfileController {

    private final UserService userService;
    private final RentService rentService;
    private final PickupSpotService pickupSpotService;
    private final ProductService productService;

    @Autowired
    public ProfileController(final UserService userService, final RentService rentService,
                             final PickupSpotService pickupSpotService,
                             final ProductService productService) {
        this.userService = userService;
        this.rentService = rentService;
        this.pickupSpotService = pickupSpotService;
        this.productService = productService;
    }

    // bankTransferObligation is server-supplied context for @CbuRemovable, never user input.
    @InitBinder("updateCbuForm")
    public void initUpdateCbuFormBinder(final WebDataBinder binder) {
        binder.setDisallowedFields("bankTransferObligation");
    }

    // Method-level @ModelAttribute factories: invoked before every handler in this controller.
    // Pre-populate editable fields with the user's current values so the form shows the right
    // defaults on GET. Spring skips a factory when the same attribute name is already in the
    // model (e.g. from request binding on a POST), so error re-renders keep the submitted values.

    @ModelAttribute("changePasswordForm")
    public ChangePasswordForm changePasswordForm() {
        return new ChangePasswordForm();
    }

    @ModelAttribute("updateNameForm")
    public UpdateNameForm updateNameForm(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final UpdateNameForm form = new UpdateNameForm();
        if (loggedUser != null && loggedUser.getName() != null) {
            form.setName(loggedUser.getName());
        }
        return form;
    }

    @ModelAttribute("updateSurnameForm")
    public UpdateSurnameForm updateSurnameForm(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final UpdateSurnameForm form = new UpdateSurnameForm();
        if (loggedUser != null && loggedUser.getSurname() != null) {
            form.setSurname(loggedUser.getSurname());
        }
        return form;
    }

    @ModelAttribute("updatePictureForm")
    public UpdateProfilePictureForm updatePictureForm() {
        return new UpdateProfilePictureForm();
    }

    @ModelAttribute("pickupSpotForm")
    public PickupSpotForm pickupSpotForm() {
        return new PickupSpotForm();
    }

    @ModelAttribute("pickupSpotEditForm")
    public PickupSpotForm pickupSpotEditForm() {
        return new PickupSpotForm();
    }

    @ModelAttribute("updateCbuForm")
    public UpdateCbuForm updateCbuForm(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final UpdateCbuForm form = new UpdateCbuForm();
        if (loggedUser != null) {
            form.setCbu(loggedUser.getCbu());
            // The CBU can't be removed while a product offers bank transfer or an unsettled
            // bank-transfer rent still needs it. The controller only supplies the fact; @CbuRemovable
            // owns the rule.
            form.setBankTransferObligation(
                    productService.providerOffersBankTransfer(loggedUser.getId())
                            || rentService.providerHasUnsettledBankTransferRent(loggedUser.getId()));
        }
        return form;
    }

    @ModelAttribute("selfDeactivateForm")
    public SelfDeactivateForm selfDeactivateForm() {
        return new SelfDeactivateForm();
    }

    @RequestMapping(value = "/profile", method = RequestMethod.GET)
    public ModelAndView profile(@ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                @RequestParam(value = "intent", required = false) final String intent) {
        return renderProfileView(loggedUser, "publish".equals(intent));
    }

    @RequestMapping(value = "/profile/photo", method = RequestMethod.POST)
    public ModelAndView updatePhoto(@Valid @ModelAttribute("updatePictureForm") final UpdateProfilePictureForm form,
                                    final BindingResult errors,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    final RedirectAttributes ra) throws IOException {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser);
        }
        userService.updateProfilePicture(loggedUser.getId(), form.getPicture().getBytes());
        ra.addFlashAttribute("photoSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/password", method = RequestMethod.POST)
    public ModelAndView changePassword(@Valid @ModelAttribute("changePasswordForm") final ChangePasswordForm form,
                                       final BindingResult errors,
                                       @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                       final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser);
        }
        userService.changePassword(loggedUser.getId(), form.getNewPassword());
        ra.addFlashAttribute("passwordSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/name", method = RequestMethod.POST)
    public ModelAndView updateName(@Valid @ModelAttribute("updateNameForm") final UpdateNameForm form,
                                   final BindingResult errors,
                                   @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                   final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser);
        }
        userService.updateName(loggedUser.getId(), form.getName());
        ra.addFlashAttribute("nameSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/surname", method = RequestMethod.POST)
    public ModelAndView updateSurname(@Valid @ModelAttribute("updateSurnameForm") final UpdateSurnameForm form,
                                      final BindingResult errors,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser);
        }
        userService.updateSurname(loggedUser.getId(), form.getSurname());
        ra.addFlashAttribute("surnameSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    // --- Pickup-spot catalog (replaces the old Address + Availability sections) ----------------

    @RequestMapping(value = "/profile/pickup-spots", method = RequestMethod.POST)
    public ModelAndView addPickupSpot(@Valid @ModelAttribute("pickupSpotForm") final PickupSpotForm form,
                                      final BindingResult errors,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            final ModelAndView mav = renderProfileView(loggedUser);
            mav.addObject("pickupSpotAddError", true);
            return mav;
        }
        pickupSpotService.addSpot(loggedUser.getId(), form.getDescription().trim(),
                form.getAvailabilityFrom(), form.getAvailabilityTo());
        ra.addFlashAttribute("pickupSpotAdded", true);
        return new ModelAndView("redirect:/profile");
    }

    @PreAuthorize("@pickupSpotAccessHandler.isOwner(authentication, #id)")
    @RequestMapping(value = "/profile/pickup-spots/{id}/edit", method = RequestMethod.POST)
    public ModelAndView editPickupSpot(@PathVariable("id") final Long id,
                                       @Valid @ModelAttribute("pickupSpotEditForm") final PickupSpotForm form,
                                       final BindingResult errors,
                                       @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                       final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            // The edit UI is a per-spot plain form (one shared model attribute can't pre-fill N spots),
            // so field-level errors can't round-trip; surface a flash instead. The time-wheel already
            // enforces from < to, so in practice only a blank description can land here.
            ra.addFlashAttribute("pickupSpotEditError", true);
            return new ModelAndView("redirect:/profile");
        }
        pickupSpotService.updateSpot(loggedUser.getId(), id, form.getDescription().trim(),
                form.getAvailabilityFrom(), form.getAvailabilityTo());
        ra.addFlashAttribute("pickupSpotUpdated", true);
        return new ModelAndView("redirect:/profile");
    }

    @PreAuthorize("@pickupSpotAccessHandler.isOwner(authentication, #id)")
    @RequestMapping(value = "/profile/pickup-spots/{id}/delete", method = RequestMethod.POST)
    public ModelAndView deletePickupSpot(@PathVariable("id") final Long id,
                                         @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                         final RedirectAttributes ra) {
        // The service rejects removing a product's only spot (PickupSpotInUseException) to protect the
        // "≥1 spot" invariant. The profile flow surfaces it as a flash error instead of a 409 page
        // (mirroring AccountReactivateController wrapping ConflictException).
        try {
            pickupSpotService.removeSpot(loggedUser.getId(), id);
            ra.addFlashAttribute("pickupSpotRemoved", true);
        } catch (final PickupSpotInUseException e) {
            ra.addFlashAttribute("pickupSpotInUse", true);
        }
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/cbu", method = RequestMethod.POST)
    public ModelAndView updateCbu(@Valid @ModelAttribute("updateCbuForm") final UpdateCbuForm form,
                                  final BindingResult errors,
                                  @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                  final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser);
        }
        userService.updateCbu(loggedUser.getId(), form.getCbu());
        ra.addFlashAttribute("cbuSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/deactivate", method = RequestMethod.POST)
    public ModelAndView deactivateAccount(@Valid @ModelAttribute("selfDeactivateForm") final SelfDeactivateForm form,
                                          final BindingResult errors,
                                          @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser);
        }
        // The service enforces the business rules (already disabled, active rents — rule C1) and
        // throws ConflictException, mapped to the right status by GlobalExceptionHandler. The
        // controller only supplies the active-rents fact (already queried for the danger-zone view),
        // keeping UserService free of a RentService dependency (no bean cycle / no @Lazy).
        final boolean hasActiveRents = rentService.hasActiveRents(loggedUser.getId());
        userService.selfDeactivate(loggedUser.getId(), form.getReason(), hasActiveRents);
        // Hand the session teardown to Spring Security's /logout; it redirects to /login afterwards.
        return new ModelAndView("redirect:/logout");
    }

    private ModelAndView renderProfileView(final User loggedUser) {
        return renderProfileView(loggedUser, false);
    }

    private ModelAndView renderProfileView(final User loggedUser, final boolean publishIntent) {
        // Forms are already pre-populated by the @ModelAttribute factories above; no manual
        // seeding needed here. Only add view-specific computed attributes.
        final ModelAndView mav = new ModelAndView("profile/index");
        final Set<PublishPrerequisite> missingPublish = userService.getMissingPublishPrerequisites(loggedUser);
        mav.addObject("missingPublishPickupSpots", missingPublish.contains(PublishPrerequisite.PICKUP_SPOTS));
        // CBU is no longer a publish prerequisite (payment methods are chosen per-product), so the CBU
        // section in the profile is a plain optional field — no "needs attention to publish" flag.
        mav.addObject("publishIntent", publishIntent && !missingPublish.isEmpty());
        mav.addObject("pickupSpots", pickupSpotService.findActiveByUserId(loggedUser.getId()));
        // Danger zone: the C1 rule (no soft delete while obligations are open) lives in the service.
        // The view only renders the boolean — it does not decide the rule.
        mav.addObject("hasActiveRents", rentService.hasActiveRents(loggedUser.getId()));
        return mav;
    }
}
