package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice(assignableTypes = RentRequestController.class)
public class RentRequestControllerAdvice {

    private static final Logger LOGGER = LoggerFactory.getLogger(RentRequestControllerAdvice.class);

    @ExceptionHandler(InvalidRentStateException.class)
    public ModelAndView handleInvalidRentState(final InvalidRentStateException ex,
                                               final RedirectAttributes ra) {
        LOGGER.warn("Invalid rent state transition attempted: {}", ex.getMessage());
        ra.addFlashAttribute("rentStateError", true);
        return new ModelAndView("redirect:/dashboard/my-rents");
    }
}
