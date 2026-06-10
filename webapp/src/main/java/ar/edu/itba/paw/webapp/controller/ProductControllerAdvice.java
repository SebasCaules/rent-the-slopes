package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

// @Order ensures this scoped advice is consulted before the global GlobalExceptionHandler, which
// also declares overlapping @ExceptionHandlers (AccessDeniedException, ForbiddenException,
// InvalidRentStateException, NoPriceForRentRangeException). Spring resolves the first applicable
// advice bean by order; without it, advices tied at LOWEST_PRECEDENCE fall back to (non-deterministic)
// component-scan registration order and GlobalExceptionHandler's generic error pages can shadow these
// controller-specific redirects. Same pattern as ReportControllerAdvice.
@ControllerAdvice(assignableTypes = ProductController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ProductControllerAdvice {

    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleSelfProvider(final AccessDeniedException ex,
                                           final HttpServletRequest request,
                                           final RedirectAttributes ra) {
        ra.addFlashAttribute("selfProviderError", true);
        return new ModelAndView("redirect:/products/" + extractProductId(request));
    }

    @ExceptionHandler({ForbiddenException.class, InvalidRentStateException.class})
    public ModelAndView handleReviewError(final Exception ex,
                                          final HttpServletRequest request,
                                          final RedirectAttributes ra) {
        ra.addFlashAttribute("reviewError", true);
        return new ModelAndView("redirect:/products/" + extractProductId(request));
    }

    @ExceptionHandler(NoPriceForRentRangeException.class)
    @ResponseBody
    public ResponseEntity<?> handleNoPriceForRentRange() {
        return ResponseEntity.unprocessableEntity().build();
    }

    @SuppressWarnings("unchecked")
    private static String extractProductId(final HttpServletRequest request) {
        final Map<String, String> vars = (Map<String, String>)
                request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return (vars != null && vars.containsKey("id")) ? vars.get("id") : "";
    }
}
