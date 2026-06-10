package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.exceptions.ConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

// @Order ensures this advice is consulted before GlobalExceptionHandler, which also declares
// a (global) @ExceptionHandler(ConflictException.class). Without it, Spring's advice resolution
// picks whichever bean was registered first by component scan (non-deterministic), and
// GlobalExceptionHandler's generic 409 page can shadow this controller-specific redirect.
@ControllerAdvice(assignableTypes = MyListingsReportsController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReportControllerAdvice {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReportControllerAdvice.class);

    @ExceptionHandler(ConflictException.class)
    public ModelAndView handleConflictException(final ConflictException ex,
                                                final HttpServletRequest request,
                                                final RedirectAttributes ra) {
        // reportId is always present: this advice only intercepts MyListingsReportsController,
        // and ConflictException is only thrown by respondToAdmin, called from POST /{reportId}/respond.
        @SuppressWarnings("unchecked")
        final Map<String, String> uriVariables = (Map<String, String>) request.getAttribute(
                HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        final Long reportId = Long.parseLong(uriVariables.get("reportId"));
        LOGGER.warn("Provider response rejected reportId={} reason={}", reportId, ex.getMessage());

        ra.addFlashAttribute("respondConflict", true);
        return new ModelAndView("redirect:/my-listings/reports/" + reportId);
    }
}
