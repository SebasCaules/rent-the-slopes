package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.ChangePasswordForm;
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
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.io.IOException;

@Controller
public class ProfileController {

    private final UserService userService;

    @Autowired
    public ProfileController(final UserService userService) {
        this.userService = userService;
    }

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

    @RequestMapping(value = "/profile", method = RequestMethod.GET)
    public ModelAndView profile(@ModelAttribute("loggedUser") final User loggedUser,
                                @ModelAttribute("updateNameForm") final UpdateNameForm nameForm,
                                @ModelAttribute("updateSurnameForm") final UpdateSurnameForm surnameForm,
                                @ModelAttribute("updateAddressForm") final UpdateAddressForm addressForm,
                                @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm availabilityForm,
                                @ModelAttribute("updateCbuForm") final UpdateCbuForm cbuForm) {
        return renderProfileView(loggedUser, nameForm, surnameForm, addressForm, availabilityForm, cbuForm);
    }

    @RequestMapping(value = "/profile/photo", method = RequestMethod.POST)
    public ModelAndView updatePhoto(@Valid @ModelAttribute("updatePictureForm") final UpdateProfilePictureForm form,
                                    final BindingResult errors,
                                    @ModelAttribute("loggedUser") final User loggedUser,
                                    @ModelAttribute("updateNameForm") final UpdateNameForm nameForm,
                                    @ModelAttribute("updateSurnameForm") final UpdateSurnameForm surnameForm,
                                    @ModelAttribute("updateAddressForm") final UpdateAddressForm addressForm,
                                    @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm availabilityForm,
                                    @ModelAttribute("updateCbuForm") final UpdateCbuForm cbuForm,
                                    final RedirectAttributes ra) throws IOException {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, nameForm, surnameForm, addressForm, availabilityForm, cbuForm);
        }
        userService.updateProfilePicture(loggedUser.getId(), form.getPicture().getBytes());
        ra.addFlashAttribute("photoSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/password", method = RequestMethod.POST)
    public ModelAndView changePassword(@Valid @ModelAttribute("changePasswordForm") final ChangePasswordForm form,
                                       final BindingResult errors,
                                       @ModelAttribute("loggedUser") final User loggedUser,
                                       @ModelAttribute("updateNameForm") final UpdateNameForm nameForm,
                                       @ModelAttribute("updateSurnameForm") final UpdateSurnameForm surnameForm,
                                       @ModelAttribute("updateAddressForm") final UpdateAddressForm addressForm,
                                       @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm availabilityForm,
                                       @ModelAttribute("updateCbuForm") final UpdateCbuForm cbuForm,
                                       final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, nameForm, surnameForm, addressForm, availabilityForm, cbuForm);
        }
        userService.changePassword(loggedUser.getId(), form.getNewPassword());
        ra.addFlashAttribute("passwordSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/name", method = RequestMethod.POST)
    public ModelAndView updateName(@Valid @ModelAttribute("updateNameForm") final UpdateNameForm form,
                                   final BindingResult errors,
                                   @ModelAttribute("loggedUser") final User loggedUser,
                                   @ModelAttribute("updateSurnameForm") final UpdateSurnameForm surnameForm,
                                   @ModelAttribute("updateAddressForm") final UpdateAddressForm addressForm,
                                   @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm availabilityForm,
                                   @ModelAttribute("updateCbuForm") final UpdateCbuForm cbuForm,
                                   final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, form, surnameForm, addressForm, availabilityForm, cbuForm);
        }
        userService.updateName(loggedUser.getId(), form.getName());
        ra.addFlashAttribute("nameSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/surname", method = RequestMethod.POST)
    public ModelAndView updateSurname(@Valid @ModelAttribute("updateSurnameForm") final UpdateSurnameForm form,
                                      final BindingResult errors,
                                      @ModelAttribute("loggedUser") final User loggedUser,
                                      @ModelAttribute("updateNameForm") final UpdateNameForm nameForm,
                                      @ModelAttribute("updateAddressForm") final UpdateAddressForm addressForm,
                                      @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm availabilityForm,
                                      @ModelAttribute("updateCbuForm") final UpdateCbuForm cbuForm,
                                      final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, nameForm, form, addressForm, availabilityForm, cbuForm);
        }
        userService.updateSurname(loggedUser.getId(), form.getSurname());
        ra.addFlashAttribute("surnameSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/address", method = RequestMethod.POST)
    public ModelAndView updateAddress(@Valid @ModelAttribute("updateAddressForm") final UpdateAddressForm form,
                                      final BindingResult errors,
                                      @ModelAttribute("loggedUser") final User loggedUser,
                                      @ModelAttribute("updateNameForm") final UpdateNameForm nameForm,
                                      @ModelAttribute("updateSurnameForm") final UpdateSurnameForm surnameForm,
                                      @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm availabilityForm,
                                      @ModelAttribute("updateCbuForm") final UpdateCbuForm cbuForm,
                                      final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, nameForm, surnameForm, form, availabilityForm, cbuForm);
        }
        userService.updateAddress(loggedUser.getId(), form.getAddress());
        ra.addFlashAttribute("addressSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/availability", method = RequestMethod.POST)
    public ModelAndView updateAvailability(@Valid @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm form,
                                           final BindingResult errors,
                                           @ModelAttribute("loggedUser") final User loggedUser,
                                           @ModelAttribute("updateNameForm") final UpdateNameForm nameForm,
                                           @ModelAttribute("updateSurnameForm") final UpdateSurnameForm surnameForm,
                                           @ModelAttribute("updateAddressForm") final UpdateAddressForm addressForm,
                                           @ModelAttribute("updateCbuForm") final UpdateCbuForm cbuForm,
                                           final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, nameForm, surnameForm, addressForm, form, cbuForm);
        }
        userService.updateAvailability(loggedUser.getId(), form.toLocalTime());
        ra.addFlashAttribute("availabilitySuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    @RequestMapping(value = "/profile/cbu", method = RequestMethod.POST)
    public ModelAndView updateCbu(@Valid @ModelAttribute("updateCbuForm") final UpdateCbuForm form,
                                  final BindingResult errors,
                                  @ModelAttribute("loggedUser") final User loggedUser,
                                  @ModelAttribute("updateNameForm") final UpdateNameForm nameForm,
                                  @ModelAttribute("updateSurnameForm") final UpdateSurnameForm surnameForm,
                                  @ModelAttribute("updateAddressForm") final UpdateAddressForm addressForm,
                                  @ModelAttribute("updateAvailabilityForm") final UpdateAvailabilityForm availabilityForm,
                                  final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return renderProfileView(loggedUser, nameForm, surnameForm, addressForm, availabilityForm, form);
        }
        userService.updateCbu(loggedUser.getId(), form.getCbu());
        ra.addFlashAttribute("cbuSuccess", true);
        return new ModelAndView("redirect:/profile");
    }

    private ModelAndView renderProfileView(final User loggedUser,
                                           final UpdateNameForm nameForm,
                                           final UpdateSurnameForm surnameForm,
                                           final UpdateAddressForm addressForm,
                                           final UpdateAvailabilityForm availabilityForm,
                                           final UpdateCbuForm cbuForm) {
        final ModelAndView mav = new ModelAndView("profile/index");
        if (nameForm.getName() == null) {
            nameForm.setName(loggedUser.getName());
        }
        if (surnameForm.getSurname() == null) {
            surnameForm.setSurname(loggedUser.getSurname());
        }
        if (addressForm.getAddress() == null) {
            addressForm.setAddress(loggedUser.getAddress());
        }
        if (availabilityForm.getHour() == null && availabilityForm.getMinute() == null && availabilityForm.getPeriod() == null) {
            final UpdateAvailabilityForm prepopulated = UpdateAvailabilityForm.fromLocalTime(loggedUser.getAvailabilityTime());
            availabilityForm.setHour(prepopulated.getHour() != null ? prepopulated.getHour() : 9);
            availabilityForm.setMinute(prepopulated.getMinute() != null ? prepopulated.getMinute() : 0);
            availabilityForm.setPeriod(prepopulated.getPeriod() != null ? prepopulated.getPeriod() : "AM");
        }
        if (cbuForm.getCbu() == null) {
            cbuForm.setCbu(loggedUser.getCbu());
        }
        return mav;
    }
}
