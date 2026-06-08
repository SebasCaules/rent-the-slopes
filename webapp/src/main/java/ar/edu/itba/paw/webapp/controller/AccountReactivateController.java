package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.webapp.form.ReactivateAccountForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;

/**
 * Self-service account reactivation (PAW20-219). Reachable while anonymous (a deactivated user
 * cannot authenticate). The {@link ReactivateAccountForm} carries the credential check; on success
 * the account is re-enabled and the user is sent to the login page with a flash message.
 */
@Controller
public class AccountReactivateController {

    private static final Logger LOGGER = LoggerFactory.getLogger(AccountReactivateController.class);

    private final UserService userService;

    @Autowired
    public AccountReactivateController(final UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/account/reactivate")
    public ModelAndView reactivateForm(@ModelAttribute("reactivateAccountForm") final ReactivateAccountForm form,
                                       @RequestParam(value = "email", required = false) final String email) {
        if (email != null && form.getEmail() == null) {
            form.setEmail(email);
        }
        return new ModelAndView("auth/reactivate-account");
    }

    @PostMapping("/account/reactivate")
    public ModelAndView reactivate(@Valid @ModelAttribute("reactivateAccountForm") final ReactivateAccountForm form,
                                   final BindingResult errors,
                                   final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return new ModelAndView("auth/reactivate-account");
        }
        try {
            userService.selfReactivate(form.getEmail(), form.getPassword());
        } catch (final ConflictException ex) {
            // Race: the validator passed but the account state changed between validation and the
            // service call (e.g. already enabled). Bind to the password field (same as the validator's
            // credentials error) so it renders inline; generic message — do not reveal whether the
            // account exists (anti-enumeration).
            LOGGER.warn("Reactivation race: account state changed mid-request ({})", ex.getMessage());
            errors.rejectValue("password", "validation.account.reactivate.credentials");
            return new ModelAndView("auth/reactivate-account");
        } catch (final ForbiddenException ex) {
            // Race: the deactivation source flipped from SELF to ADMIN between validation and the
            // service call, or the credentials no longer match. Same generic inline error.
            LOGGER.warn("Reactivation forbidden: {}", ex.getMessage());
            errors.rejectValue("password", "validation.account.reactivate.credentials");
            return new ModelAndView("auth/reactivate-account");
        } catch (final ResourceNotFoundException ex) {
            // TOCTOU: the account was hard-removed between validation and the service call. Surfacing a
            // 404 here would both break the anonymous flow and leak that the email was/wasn't a real
            // account. Bind the same generic credentials error (anti-enumeration) instead.
            LOGGER.warn("Reactivation race: account no longer exists mid-request ({})", ex.getMessage());
            errors.rejectValue("password", "validation.account.reactivate.credentials");
            return new ModelAndView("auth/reactivate-account");
        }
        ra.addFlashAttribute("reactivateSuccess", true);
        return new ModelAndView("redirect:/login");
    }
}
