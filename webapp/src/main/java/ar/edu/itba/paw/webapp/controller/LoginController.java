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
                              @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (loggedUser != null) {
            return new ModelAndView("redirect:/");
        }
        return new ModelAndView("auth/login");
    }

    @GetMapping("/register")
    public ModelAndView registerForm(@ModelAttribute("registerForm") final RegisterForm form,
                                     @RequestParam(value = "email", required = false) final String emailParam,
                                     @RequestParam(value = "token", required = false) final String tokenParam,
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
        return showRegister(form, request);
    }

    @PostMapping("/register")
    public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                                 final BindingResult errors,
                                 final HttpServletRequest request,
                                 final HttpServletResponse response,
                                 final Locale locale) {
        if (errors.hasErrors()) {
            return showRegister(form, request);
        }

        final RegistrationOutcome outcome = userService.completeRegistration(
                form.getName(), form.getSurname(), form.getEmail(),
                form.getPassword(), form.getIdentityChoice(), form.getAdminInviteToken(),
                locale.toLanguageTag());

        if (outcome.requiresVerification()) {
            emailVerificationService.issueToken(outcome.getUser().getId());
            return new ModelAndView("redirect:/verify-email/sent?email=" +
                    URLEncoder.encode(outcome.getUser().getEmail(), StandardCharsets.UTF_8));
        }

        LOGGER.debug("Completed guest registration for user id={}", outcome.getUser().getId());
        AuthSupport.autoLogin(userDetailsService, outcome.getUser().getEmail(), request, response);
        return new ModelAndView("redirect:/");
    }

    ModelAndView showRegister(final RegisterForm form, final HttpServletRequest request) {
        if (form.getReturnUrl() == null || form.getReturnUrl().isEmpty()) {
            form.setReturnUrl(safeRefererPath(request.getHeader("Referer"), request));
        }
        final ModelAndView mav = new ModelAndView("auth/register");
        mav.addObject("identityChoiceExisting", IdentityChoice.EXISTING.getValue());
        mav.addObject("identityChoiceNew", IdentityChoice.NEW.getValue());
        return mav;
    }

    String safeRefererPath(final String referer, final HttpServletRequest request) {
        final String safe = AuthSupport.sanitizeInternalUrl(referer, request);
        return safe != null ? safe : request.getContextPath() + "/";
    }
}
