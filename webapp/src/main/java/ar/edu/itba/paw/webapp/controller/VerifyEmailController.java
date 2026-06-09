package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.EmailVerificationService;
import ar.edu.itba.paw.webapp.auth.AuthSupport;
import ar.edu.itba.paw.webapp.form.ResendVerifyEmailForm;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Controller
public class VerifyEmailController {

    private static final Logger LOGGER = LoggerFactory.getLogger(VerifyEmailController.class);

    private final EmailVerificationService verificationService;
    private final UserDetailsService userDetailsService;

    @Autowired
    public VerifyEmailController(final EmailVerificationService verificationService,
                                 final UserDetailsService userDetailsService) {
        this.verificationService = verificationService;
        this.userDetailsService = userDetailsService;
    }

    @GetMapping("/verify-email/sent")
    public ModelAndView sentLanding(@RequestParam(value = "email", required = false) final String email) {
        final ModelAndView mav = new ModelAndView("auth/verify-email-sent");
        mav.addObject("email", email);
        return mav;
    }

    @GetMapping("/verify-email")
    public ModelAndView verify(@RequestParam(value = "token", required = false) final String token,
                               final HttpServletRequest request,
                               final HttpServletResponse response,
                               final RedirectAttributes ra) {
        final User user = verificationService.verifyByToken(token);
        LOGGER.debug("Email verified for user id={}", user.getId());
        // H-05: the email is now verified, but a disabled account (e.g. deactivated before verifying)
        // must not get a session. autoLogin returns false in that case → send them to /login instead of
        // a logged-in landing. The success flash still shows: the verification itself did succeed.
        final boolean loggedIn = AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);
        ra.addFlashAttribute("verifySuccess", true);
        return new ModelAndView("redirect:" + (loggedIn ? "/" : "/login"));
    }

    @PostMapping("/verify-email/resend")
    public ModelAndView resend(@Valid @ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form,
                               final BindingResult errors,
                               final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("auth/verify-email-sent");
            mav.addAllObjects(errors.getModel());
            return mav;
        }
        final String email = form.getEmail() == null ? "" : form.getEmail().trim();
        verificationService.resendByEmail(email);
        ra.addFlashAttribute("resendSent", true);
        return new ModelAndView("redirect:/verify-email/sent?email=" +
                URLEncoder.encode(email, StandardCharsets.UTF_8));
    }

}
