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
import org.springframework.ui.Model;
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

    // Method-level @ModelAttribute factories: invoked before every handler in this controller,
    // so all forms are pre-populated in the model and available for the rerender path without
    // having to re-list them as parameters on each POST handler.

    @ModelAttribute("changePasswordForm")
    public ChangePasswordForm changePasswordForm() {
        return new ChangePasswordForm();
    }

    @ModelAttribute("updateNameForm")
    public UpdateNameForm updateNameForm() {
        return new UpdateNameForm();
    }

    @ModelAttribute("updateSurnameForm")
    public UpdateSurnameForm updateSurnameForm() {
        return new UpdateSurnameForm();
    }

    @ModelAttribute("updateAddressForm")
    public UpdateAddressForm updateAddressForm() {
        return new UpdateAddressForm();
    }

    @ModelAttribute("updatePictureForm")
    public UpdateProfilePictureForm updatePictureForm() {
        return new UpdateProfilePictureForm();
    }

    @ModelAttribute("updateAvailabilityForm")
    public UpdateAvailabilityForm updateAvailabilityForm() {
        return new UpdateAvailabilityForm();
    }

    @ModelAttribute("updateCbuForm")
    public UpdateCbuForm updateCbuForm() {
        return new UpdateCbuForm();
    }

    @ModelAttribute("selfDeactivateForm")
    public SelfDeactivateForm selfDeactivateForm() {
        return new SelfDeactivateForm();
    }

    @RequestMapping(value = "/profile", method = RequestMethod.GET)
    public ModelAndView profile(@ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                @RequestParam(value = "intent", required = false) final String intent,
                                final Model model) {
        return renderProfileView(loggedUser, model, "publish".equals(intent));
    }

    @RequestMapping(value = "/profile/photo", method = RequestMethod.POST)
    public ModelAndView updatePhoto(@Valid @ModelAttribute("updatePictureForm") final UpdateProfilePictureForm form,
                                    final BindingResult errors,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    final Model model,
                                    final RedirectAttributes ra) throws IOException {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, model);
        }
        userService.updateProfilePicture(loggedUser.getId(), form.getPicture().getBytes());
        ra.addFlashAttribute("photoSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/password", method = RequestMethod.POST)
    public ModelAndView changePassword(@Valid @ModelAttribute("changePasswordForm") final ChangePasswordForm form,
                                       final BindingResult errors,
                                       @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                       final Model model,
                                       final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, model);
        }
        userService.changePassword(loggedUser.getId(), form.getNewPassword());
        ra.addFlashAttribute("passwordSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/name", method = RequestMethod.POST)
    public ModelAndView updateName(@Valid @ModelAttribute("updateNameForm") final UpdateNameForm form,
                                   final BindingResult errors,
                                   @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                   final Model model,
                                   final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, model);
        }
        userService.updateName(loggedUser.getId(), form.getName());
        ra.addFlashAttribute("nameSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/surname", method = RequestMethod.POST)
    public ModelAndView updateSurname(@Valid @ModelAttribute("updateSurnameForm") final UpdateSurnameForm form,
                                      final BindingResult errors,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final Model model,
                                      final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, model);
        }
        userService.updateSurname(loggedUser.getId(), form.getSurname());
        ra.addFlashAttribute("surnameSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/address", method = RequestMethod.POST)
    public ModelAndView updateAddress(@Valid @ModelAttribute("updateAddressForm") final UpdateAddressForm form,
                                      final BindingResult errors,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final Model model,
                                      final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, model);
        }
        userService.updateAddress(loggedUser.getId(), form.getAddress());
        ra.addFlashAttribute("addressSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/availability", method = RequestMethod.POST)
    public ModelAndView updateAvailability(@Valid @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm form,
                                           final BindingResult errors,
                                           @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                           final Model model,
                                           final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, model);
        }
        userService.updateAvailability(loggedUser.getId(), form.toLocalTimeFrom(), form.toLocalTimeTo());
        ra.addFlashAttribute("availabilitySuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/cbu", method = RequestMethod.POST)
    public ModelAndView updateCbu(@Valid @ModelAttribute("updateCbuForm") final UpdateCbuForm form,
                                  final BindingResult errors,
                                  @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                  final Model model,
                                  final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, model);
        }
        userService.updateCbu(loggedUser.getId(), form.getCbu());
        ra.addFlashAttribute("cbuSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/deactivate", method = RequestMethod.POST)
    public ModelAndView deactivateAccount(@Valid @ModelAttribute("selfDeactivateForm") final SelfDeactivateForm form,
                                          final BindingResult errors,
                                          @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                          final Model model) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, model);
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

    private ModelAndView renderProfileView(final User loggedUser, final Model model) {
        return renderProfileView(loggedUser, model, false);
    }

    private ModelAndView renderProfileView(final User loggedUser, final Model model, final boolean publishIntent) {
        // The forms come from the @ModelAttribute factories above (or from the current request,
        // which Spring carries forward in the model). We just pre-populate them with the user's
        // current values when the user hasn't typed anything.
        final ModelAndView mav = new ModelAndView("profile/index");
        final UpdateNameForm nameForm = (UpdateNameForm) model.asMap().get("updateNameForm");
        final UpdateSurnameForm surnameForm = (UpdateSurnameForm) model.asMap().get("updateSurnameForm");
        final UpdateAddressForm addressForm = (UpdateAddressForm) model.asMap().get("updateAddressForm");
        final UpdateAvailabilityForm availabilityForm = (UpdateAvailabilityForm) model.asMap().get("updateAvailabilityForm");
        final UpdateCbuForm cbuForm = (UpdateCbuForm) model.asMap().get("updateCbuForm");

        if (nameForm != null && nameForm.getName() == null) {
            nameForm.setName(loggedUser.getName());
        }
        if (surnameForm != null && surnameForm.getSurname() == null) {
            surnameForm.setSurname(loggedUser.getSurname());
        }
        if (addressForm != null && addressForm.getAddress() == null) {
            addressForm.setAddress(loggedUser.getAddress());
        }
        if (availabilityForm != null && availabilityForm.isUntouched()) {
            availabilityForm.populateDefaultsFor(loggedUser.getAvailabilityFrom(), loggedUser.getAvailabilityTo());
        }
        if (cbuForm != null && cbuForm.getCbu() == null) {
            cbuForm.setCbu(loggedUser.getCbu());
        }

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
