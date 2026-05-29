package ar.edu.itba.paw.services.exceptions;

/**
 * Thrown when a service method is invoked with a required parameter missing
 * (null or blank). Indicates a controller / caller-side validation gap.
 * Mapped to HTTP 400 by GlobalExceptionHandler.
 */
public class MissingRequiredFieldException extends RuntimeException {
    public MissingRequiredFieldException(final String field) {
        super("Required field missing: " + field);
    }
}
