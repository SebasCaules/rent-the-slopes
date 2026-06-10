package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.webapp.auth.AuthSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

// @Order ensures this scoped advice is consulted before the global GlobalExceptionHandler, which
// also declares @ExceptionHandler(InvalidRentStateException.class). Without it the two tie at
// LOWEST_PRECEDENCE and the (non-deterministic) component-scan order lets GlobalExceptionHandler's
// generic error/400 page shadow this dashboard redirect. Same pattern as ReportControllerAdvice.
@ControllerAdvice(assignableTypes = RentRequestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RentRequestControllerAdvice {

    private static final Logger LOGGER = LoggerFactory.getLogger(RentRequestControllerAdvice.class);

    private static final String RENTER_DASHBOARD = "redirect:/dashboard/my-rents";
    private static final String PROVIDER_DASHBOARD = "redirect:/dashboard/my-products-rents";

    private final RentService rentService;

    @Autowired
    public RentRequestControllerAdvice(final RentService rentService) {
        this.rentService = rentService;
    }

    @ExceptionHandler(InvalidRentStateException.class)
    public ModelAndView handleInvalidRentState(final InvalidRentStateException ex,
                                               final HttpServletRequest request,
                                               final Authentication auth,
                                               final RedirectAttributes ra) {
        LOGGER.warn("Invalid rent state transition attempted: {}", ex.getMessage());
        ra.addFlashAttribute("rentStateError", true);
        // Route to the dashboard matching the caller's role on this rent: the same exception is raised
        // by both renter and provider actions, so send each user back to the screen they came from.
        // Default to the renter dashboard when the role can't be resolved (anonymous / missing rentId).
        return new ModelAndView(resolveDashboard(request, auth));
    }

    private String resolveDashboard(final HttpServletRequest request, final Authentication auth) {
        final Long userId = AuthSupport.resolveUserId(auth);
        final Long rentId = extractRentId(request);
        if (userId != null && rentId != null && rentService.isProvider(rentId, userId)) {
            return PROVIDER_DASHBOARD;
        }
        return RENTER_DASHBOARD;
    }

    @SuppressWarnings("unchecked")
    private static Long extractRentId(final HttpServletRequest request) {
        final Map<String, String> vars = (Map<String, String>)
                request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (vars == null || !vars.containsKey("rentId")) {
            return null;
        }
        try {
            return Long.valueOf(vars.get("rentId"));
        } catch (final NumberFormatException e) {
            return null;
        }
    }
}
