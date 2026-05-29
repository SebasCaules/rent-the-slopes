package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.enums.IdentityChoice;
import ar.edu.itba.paw.services.exceptions.IdentityConflictException;
import ar.edu.itba.paw.webapp.auth.AuthSupport;
import ar.edu.itba.paw.webapp.form.RegisterForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

import javax.servlet.http.HttpServletRequest;

@ControllerAdvice(assignableTypes = LoginController.class)
public class LoginControllerAdvice {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginControllerAdvice.class);

    @ExceptionHandler(IdentityConflictException.class)
    public ModelAndView handleIdentityConflict(final IdentityConflictException ex,
                                               final HttpServletRequest request) {
        // PII (name/surname) MUST NOT be logged — docs/logging.md. Log only the event;
        // the email param identifies the request when needed.
        LOGGER.debug("Registration identity conflict for email={}", request.getParameter("email"));
        final RegisterForm form = new RegisterForm();
        final String safe = AuthSupport.sanitizeInternalUrl(request.getHeader("Referer"), request);
        form.setReturnUrl(safe != null ? safe : request.getContextPath() + "/");
        final ModelAndView mav = new ModelAndView("auth/register");
        mav.addObject("identityChoiceExisting", IdentityChoice.EXISTING.getValue());
        mav.addObject("identityChoiceNew", IdentityChoice.NEW.getValue());
        mav.addObject("registerForm", form);
        mav.addObject("showIdentityModal", true);
        mav.addObject("existingName", ex.getExistingName());
        mav.addObject("existingSurname", ex.getExistingSurname());
        mav.addObject("newName", ex.getNewName());
        mav.addObject("newSurname", ex.getNewSurname());
        return mav;
    }
}
