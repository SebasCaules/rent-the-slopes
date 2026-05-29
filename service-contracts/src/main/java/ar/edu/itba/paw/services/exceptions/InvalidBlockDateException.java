package ar.edu.itba.paw.services.exceptions;

import java.time.LocalDate;

/**
 * Thrown when a manual block is created with a start date that is not today or
 * in the future. Business rule violation rejected at the service layer.
 * Mapped to HTTP 400 by GlobalExceptionHandler.
 */
public class InvalidBlockDateException extends RuntimeException {
    public InvalidBlockDateException(final LocalDate blockFrom) {
        super("blockFrom must be today or in the future: " + blockFrom);
    }
}
