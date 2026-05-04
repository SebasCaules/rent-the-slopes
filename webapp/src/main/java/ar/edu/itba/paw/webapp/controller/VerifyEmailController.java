package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.EmailVerificationService;
import ar.edu.itba.paw.services.exceptions.InvalidVerificationTokenException;
import ar.edu.itba.paw.webapp.form.ResendVerifyEmailForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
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

    @RequestMapping(value = "/verify-email/sent", method = RequestMethod.GET)
    public ModelAndView sentLanding(@RequestParam(value = "email", required = false) final String email) {
        final ModelAndView mav = new ModelAndView("auth/verify-email-sent");
        mav.addObject("email", email);
        return mav;
    }

    @RequestMapping(value = "/verify-email", method = RequestMethod.GET)
    public ModelAndView verify(@RequestParam(value = "token", required = false) final String token,
                               final HttpServletRequest request,
                               final HttpServletResponse response,
                               final RedirectAttributes ra) {
        final User user = verificationService.verifyByToken(token);
        LOGGER.debug("Email verified for user id={}", user.getId());
        AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);
        ra.addFlashAttribute("verifySuccess", true);
        return new ModelAndView("redirect:/");
    }

    @RequestMapping(value = "/verify-email/resend", method = RequestMethod.POST)
    public ModelAndView resend(@ModelAttribute("resendVerifyEmailForm") final ResendVerifyEmailForm form,
                               final RedirectAttributes ra) {
        final String email = form.getEmail() == null ? "" : form.getEmail().trim();
        LOGGER.debug("Verification resend requested for email={}", email);
        verificationService.resendByEmail(email);
        ra.addFlashAttribute("resendSent", true);
        return new ModelAndView("redirect:/verify-email/sent?email=" +
                URLEncoder.encode(email, StandardCharsets.UTF_8));
    }

    @ExceptionHandler(InvalidVerificationTokenException.class)
    public ModelAndView handleInvalidToken(final InvalidVerificationTokenException ex) {
        LOGGER.warn("Email verification attempted with invalid or expired token");
        return new ModelAndView("auth/verify-email-invalid");
    }
}
