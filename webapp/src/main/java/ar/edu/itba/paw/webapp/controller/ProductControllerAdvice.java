package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;

@ControllerAdvice(assignableTypes = ProductController.class)
public class ProductControllerAdvice {

    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleSelfProvider(final AccessDeniedException ex,
                                           final HttpServletRequest request,
                                           final RedirectAttributes ra) {
        ra.addFlashAttribute("selfProviderError", true);
        return new ModelAndView("redirect:/products/" + extractProductId(request.getRequestURI()));
    }

    @ExceptionHandler({ForbiddenException.class, AlreadyReviewedException.class, InvalidRentStateException.class})
    public ModelAndView handleReviewError(final Exception ex,
                                          final HttpServletRequest request,
                                          final RedirectAttributes ra) {
        ra.addFlashAttribute("reviewError", true);
        return new ModelAndView("redirect:/products/" + extractProductId(request.getRequestURI()));
    }

    private static String extractProductId(final String uri) {
        final String[] parts = uri.split("/");
        for (int i = 0; i < parts.length - 1; i++) {
            if ("products".equals(parts[i])) {
                return parts[i + 1];
            }
        }
        return "";
    }
}
