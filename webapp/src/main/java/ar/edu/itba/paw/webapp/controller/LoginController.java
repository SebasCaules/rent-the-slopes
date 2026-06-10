package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.RegistrationOutcome;
import ar.edu.itba.paw.models.enums.IdentityChoice;
import ar.edu.itba.paw.services.EmailVerificationService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthSupport;
import ar.edu.itba.paw.webapp.form.ForgotPasswordForm;
import ar.edu.itba.paw.webapp.form.LoginForm;
import ar.edu.itba.paw.webapp.form.RegisterForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

    @GetMapping("/login")
    public ModelAndView login(@ModelAttribute("loginForm") final LoginForm form,
                              @ModelAttribute("forgotPasswordForm") final ForgotPasswordForm forgotForm,
                              @RequestParam(value = "next", required = false) final String next,
                              final HttpServletRequest request,
                              @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        // ?next= carries an email link's protected destination through login (stateless). Sanitized to a
        // safe context-relative path; redirect: re-adds the context path. Already-logged-in users skip the
        // form and go straight to the destination (one invisible hop).
        final String safeNext = AuthSupport.sanitizeInternalPath(next, request);
        if (loggedUser != null) {
            return new ModelAndView("redirect:" + (safeNext != null ? safeNext : "/"));
        }
        final ModelAndView mav = new ModelAndView("auth/login");
        mav.addObject("next", safeNext);
        return mav;
    }

    @GetMapping("/register")
    public ModelAndView registerForm(@ModelAttribute("registerForm") final RegisterForm form,
                                     @RequestParam(value = "email", required = false) final String emailParam,
                                     @RequestParam(value = "token", required = false) final String tokenParam,
                                     @RequestParam(value = "next", required = false) final String next,
                                     final HttpServletRequest request,
                                     @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (loggedUser != null) {
            return new ModelAndView("redirect:/");
        }
        // Admin-invite link lands here as /register?email=...&token=... so the invitee just fills
        // the form once. The token is carried in a hidden field through to the POST (#20).
        if (emailParam != null && !emailParam.isEmpty() && (form.getEmail() == null || form.getEmail().isEmpty())) {
            form.setEmail(emailParam);
        }
        if (tokenParam != null && !tokenParam.isEmpty() && (form.getAdminInviteToken() == null || form.getAdminInviteToken().isEmpty())) {
            form.setAdminInviteToken(tokenParam);
        }
        return showRegister(form, AuthSupport.sanitizeInternalPath(next, request));
    }

    @PostMapping("/register")
    public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                                 final BindingResult errors,
                                 @RequestParam(value = "next", required = false) final String next,
                                 final HttpServletRequest request,
                                 final HttpServletResponse response,
                                 final Locale locale) {
        final String safeNext = AuthSupport.sanitizeInternalPath(next, request);
        if (errors.hasErrors()) {
            return showRegister(form, safeNext);
        }

        final RegistrationOutcome outcome = userService.completeRegistration(
                form.getName(), form.getSurname(), form.getEmail(),
                form.getPassword(), form.getIdentityChoice(), form.getAdminInviteToken(),
                locale.toLanguageTag());

        if (outcome.requiresVerification()) {
            emailVerificationService.issueToken(outcome.getUser().getId());
            // The destination cannot survive the email-verification round-trip, so it is dropped here;
            // a brand-new guest has no protected email links yet, making this combination irrelevant.
            return new ModelAndView("redirect:/verify-email/sent?email=" +
                    URLEncoder.encode(outcome.getUser().getEmail(), StandardCharsets.UTF_8));
        }

        LOGGER.debug("Completed guest registration for user id={}", outcome.getUser().getId());
        // H-05: a freshly completed registration is enabled, so autoLogin normally succeeds; the false
        // branch is defense in depth (never land a disabled account as logged in).
        final boolean loggedIn = AuthSupport.autoLogin(userDetailsService, outcome.getUser().getEmail(), request, response);
        final String destination = loggedIn ? (safeNext != null ? safeNext : "/") : "/login";
        return new ModelAndView("redirect:" + destination);
    }

    ModelAndView showRegister(final RegisterForm form, final String next) {
        final ModelAndView mav = new ModelAndView("auth/register");
        mav.addObject("identityChoiceExisting", IdentityChoice.EXISTING.getValue());
        mav.addObject("identityChoiceNew", IdentityChoice.NEW.getValue());
        mav.addObject("next", next);
        return mav;
    }
}
