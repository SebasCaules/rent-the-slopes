package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.PasswordResetService;
import ar.edu.itba.paw.webapp.form.ForgotPasswordForm;
import ar.edu.itba.paw.webapp.form.LoginForm;
import ar.edu.itba.paw.webapp.form.ResetPasswordForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

@Controller
public class PasswordResetController {

    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetController.class);

    private final PasswordResetService passwordResetService;

    @Autowired
    public PasswordResetController(final PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    @RequestMapping(value = "/forgot-password", method = RequestMethod.POST)
    public ModelAndView forgot(@Valid @ModelAttribute("forgotPasswordForm") final ForgotPasswordForm form,
                               final BindingResult errors,
                               final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("auth/login");
            mav.addObject("loginForm", new LoginForm());
            mav.addObject("openForgotModal", true);
            return mav;
        }
        LOGGER.debug("Password reset requested for email={}", form.getEmail());
        passwordResetService.requestReset(form.getEmail());
        ra.addFlashAttribute("forgotSent", true);
        return new ModelAndView("redirect:/login");
    }

    @RequestMapping(value = "/reset-password", method = RequestMethod.GET)
    public ModelAndView resetForm(@RequestParam("token") final String token,
                                  @ModelAttribute("resetPasswordForm") final ResetPasswordForm form) {
        if (!passwordResetService.isTokenValid(token)) {
            LOGGER.warn("Reset password page accessed with invalid or expired token");
            return new ModelAndView("auth/reset-password-invalid");
        }
        form.setToken(token);
        return new ModelAndView("auth/reset-password");
    }

    @RequestMapping(value = "/reset-password", method = RequestMethod.POST)
    public ModelAndView reset(@Valid @ModelAttribute("resetPasswordForm") final ResetPasswordForm form,
                              final BindingResult errors,
                              final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return new ModelAndView("auth/reset-password");
        }
        if (!passwordResetService.resetPassword(form.getToken(), form.getPassword())) {
            LOGGER.warn("Reset password submission rejected: invalid or expired token");
            return new ModelAndView("auth/reset-password-invalid");
        }
        ra.addFlashAttribute("resetSuccess", true);
        return new ModelAndView("redirect:/login");
    }
}
