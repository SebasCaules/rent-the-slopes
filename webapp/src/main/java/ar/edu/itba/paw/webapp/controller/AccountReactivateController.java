package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.ReactivateAccountForm;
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
        userService.selfReactivate(form.getEmail(), form.getPassword());
        ra.addFlashAttribute("reactivateSuccess", true);
        return new ModelAndView("redirect:/login");
    }
}
