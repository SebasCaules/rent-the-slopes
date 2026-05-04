package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.IdentityChoice;
import ar.edu.itba.paw.services.EmailVerificationService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.exceptions.IdentityConflictException;
import ar.edu.itba.paw.webapp.form.ForgotPasswordForm;
import ar.edu.itba.paw.webapp.form.LoginForm;
import ar.edu.itba.paw.webapp.form.RegisterForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Controller
public class LoginController {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginController.class);

    private final UserService userService;
    private final EmailVerificationService emailVerificationService;
    private final UserDetailsService userDetailsService;

    @Autowired
    public LoginController(final UserService userService,
                           final EmailVerificationService emailVerificationService,
                           final UserDetailsService userDetailsService) {
        this.userService = userService;
        this.emailVerificationService = emailVerificationService;
        this.userDetailsService = userDetailsService;
    }

    @RequestMapping(value = "/login", method = RequestMethod.GET)
    public ModelAndView login(@ModelAttribute("loginForm") final LoginForm form,
                              @ModelAttribute("forgotPasswordForm") final ForgotPasswordForm forgotForm,
                              @ModelAttribute("loggedUser") final User loggedUser) {
        if (loggedUser != null) {
            return new ModelAndView("redirect:/");
        }
        return new ModelAndView("auth/login");
    }

    @RequestMapping(value = "/register", method = RequestMethod.GET)
    public ModelAndView registerForm(@ModelAttribute("registerForm") final RegisterForm form,
                                     final HttpServletRequest request,
                                     @ModelAttribute("loggedUser") final User loggedUser) {
        if (loggedUser != null) {
            return new ModelAndView("redirect:/");
        }
        return showRegister(form, request);
    }

    @RequestMapping(value = "/register", method = RequestMethod.POST)
    public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                                 final BindingResult errors,
                                 final HttpServletRequest request,
                                 final HttpServletResponse response,
                                 final Locale locale) {
        if (errors.hasErrors()) {
            return showRegister(form, request);
        }

        final User user = userService.registerOrLinkGuest(
                form.getName(), form.getSurname(), form.getEmail(),
                form.getPassword(), form.getIdentityChoice());

        if (!user.isVerified()) {
            LOGGER.debug("Registered new user id={} email={}", user.getId(), user.getEmail());
            userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
            try {
                emailVerificationService.issueToken(user.getId());
            } catch (final RuntimeException ex) {
                LOGGER.error("Verification token issuance failed userId={} — user can request resend", user.getId(), ex);
            }
            return new ModelAndView("redirect:/verify-email/sent?email=" +
                    URLEncoder.encode(user.getEmail(), StandardCharsets.UTF_8));
        }

        LOGGER.debug("Completed guest registration for user id={}", user.getId());
        AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);
        return new ModelAndView("redirect:/");
    }

    @ExceptionHandler(IdentityConflictException.class)
    public ModelAndView handleIdentityConflict(final IdentityConflictException ex,
                                               final HttpServletRequest request) {
        LOGGER.debug("Registration identity conflict: existing names=[{} {}] new names=[{} {}]",
                ex.getExistingName(), ex.getExistingSurname(), ex.getNewName(), ex.getNewSurname());
        final ModelAndView mav = showRegister(new RegisterForm(), request);
        mav.addObject("showIdentityModal", true);
        mav.addObject("existingName", ex.getExistingName());
        mav.addObject("existingSurname", ex.getExistingSurname());
        mav.addObject("newName", ex.getNewName());
        mav.addObject("newSurname", ex.getNewSurname());
        return mav;
    }

    private ModelAndView showRegister(final RegisterForm form, final HttpServletRequest request) {
        if (form.getReturnUrl() == null || form.getReturnUrl().isEmpty()) {
            form.setReturnUrl(safeRefererPath(request.getHeader("Referer"), request));
        }
        final ModelAndView mav = new ModelAndView("auth/register");
        mav.addObject("identityChoiceExisting", IdentityChoice.EXISTING.getValue());
        mav.addObject("identityChoiceNew", IdentityChoice.NEW.getValue());
        return mav;
    }

    private String safeRefererPath(final String referer, final HttpServletRequest request) {
        final String safe = AuthSupport.sanitizeInternalUrl(referer, request);
        return safe != null ? safe : request.getContextPath() + "/";
    }
}
