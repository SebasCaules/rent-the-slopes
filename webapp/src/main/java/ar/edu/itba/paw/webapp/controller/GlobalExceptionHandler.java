package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.InvalidRentStateException;
import ar.edu.itba.paw.services.RentNotFoundException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.ModelAndView;

import java.util.logging.Level;
import java.util.logging.Logger;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = Logger.getLogger(GlobalExceptionHandler.class.getName());

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handle404(final ResourceNotFoundException ex) {
        return new ModelAndView("error/404");
    }

    @ExceptionHandler(RentNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleRentNotFound(final RentNotFoundException ex) {
        return new ModelAndView("error/404");
    }

    @ExceptionHandler(ForbiddenException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ModelAndView handle403(final ForbiddenException ex) {
        return new ModelAndView("error/403");
    }

    @ExceptionHandler(InvalidRentStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleInvalidRentState(final InvalidRentStateException ex) {
        return new ModelAndView("error/400");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleTypeMismatch(final MethodArgumentTypeMismatchException ex) {
        return new ModelAndView("error/404");
    }

    @ExceptionHandler({MaxUploadSizeExceededException.class, MultipartException.class})
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ModelAndView handleFileTooLarge(final Exception ex) {
        return new ModelAndView("error/413");
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ModelAndView handle500(final Exception ex) {
        LOGGER.log(Level.SEVERE, "Unhandled exception", ex);
        return new ModelAndView("error/500");
    }
}