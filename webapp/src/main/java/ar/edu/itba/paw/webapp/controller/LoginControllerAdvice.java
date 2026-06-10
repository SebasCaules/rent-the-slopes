package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.enums.IdentityChoice;
import ar.edu.itba.paw.services.exceptions.IdentityConflictException;
import ar.edu.itba.paw.webapp.form.RegisterForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

import javax.servlet.http.HttpServletRequest;

// @Order ensures this scoped advice is consulted before the global GlobalExceptionHandler, whose
// catch-all @ExceptionHandler(RuntimeException.class) would otherwise shadow this handler (they tie
// at LOWEST_PRECEDENCE and component-scan order is non-deterministic), turning the identity-conflict
// re-render into a generic error/500. Same pattern as ReportControllerAdvice.
@ControllerAdvice(assignableTypes = LoginController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LoginControllerAdvice {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginControllerAdvice.class);

    @ExceptionHandler(IdentityConflictException.class)
    public ModelAndView handleIdentityConflict(final IdentityConflictException ex,
                                               final HttpServletRequest request) {
        // PII (name/surname) MUST NOT be logged — docs/logging.md. Log only the event;
        // the email param identifies the request when needed.
        LOGGER.debug("Registration identity conflict for email={}", request.getParameter("email"));
        final RegisterForm form = new RegisterForm();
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
