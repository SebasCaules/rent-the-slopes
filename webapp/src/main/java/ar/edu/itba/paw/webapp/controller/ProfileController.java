package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.PublishPrerequisite;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.ChangePasswordForm;
import ar.edu.itba.paw.webapp.form.SelfDeactivateForm;
import ar.edu.itba.paw.webapp.form.UpdateAddressForm;
import ar.edu.itba.paw.webapp.form.UpdateAvailabilityForm;
import ar.edu.itba.paw.webapp.form.UpdateCbuForm;
import ar.edu.itba.paw.webapp.form.UpdateNameForm;
import ar.edu.itba.paw.webapp.form.UpdateProfilePictureForm;
import ar.edu.itba.paw.webapp.form.UpdateSurnameForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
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

    @Autowired
    public ProfileController(final UserService userService, final RentService rentService) {
        this.userService = userService;
        this.rentService = rentService;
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

    @ModelAttribute("updateAddressForm")
    public UpdateAddressForm updateAddressForm(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final UpdateAddressForm form = new UpdateAddressForm();
        if (loggedUser != null) {
            form.setAddress(loggedUser.getAddress());
        }
        return form;
    }

    @ModelAttribute("updatePictureForm")
    public UpdateProfilePictureForm updatePictureForm() {
        return new UpdateProfilePictureForm();
    }

    @ModelAttribute("updateAvailabilityForm")
    public UpdateAvailabilityForm updateAvailabilityForm(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final UpdateAvailabilityForm form = new UpdateAvailabilityForm();
        if (loggedUser != null) {
            form.populateDefaultsFor(loggedUser.getAvailabilityFrom(), loggedUser.getAvailabilityTo());
        }
        return form;
    }

    @ModelAttribute("updateCbuForm")
    public UpdateCbuForm updateCbuForm(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final UpdateCbuForm form = new UpdateCbuForm();
        if (loggedUser != null) {
            form.setCbu(loggedUser.getCbu());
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

    @RequestMapping(value = "/profile/address", method = RequestMethod.POST)
    public ModelAndView updateAddress(@Valid @ModelAttribute("updateAddressForm") final UpdateAddressForm form,
                                      final BindingResult errors,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser);
        }
        userService.updateAddress(loggedUser.getId(), form.getAddress());
        ra.addFlashAttribute("addressSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/availability", method = RequestMethod.POST)
    public ModelAndView updateAvailability(@Valid @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm form,
                                           final BindingResult errors,
                                           @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                           final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser);
        }
        userService.updateAvailability(loggedUser.getId(), form.toLocalTimeFrom(), form.toLocalTimeTo());
        ra.addFlashAttribute("availabilitySuccess", true);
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
        mav.addObject("missingPublishAddress", missingPublish.contains(PublishPrerequisite.ADDRESS));
        mav.addObject("missingPublishAvailability", missingPublish.contains(PublishPrerequisite.AVAILABILITY));
        mav.addObject("missingPublishCbu", missingPublish.contains(PublishPrerequisite.CBU));
        mav.addObject("publishIntent", publishIntent && !missingPublish.isEmpty());
        // Danger zone: the C1 rule (no soft delete while obligations are open) lives in the service.
        // The view only renders the boolean — it does not decide the rule.
        mav.addObject("hasActiveRents", rentService.hasActiveRents(loggedUser.getId()));
        return mav;
    }
}
