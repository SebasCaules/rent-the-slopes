package ar.edu.itba.paw.services.exceptions;

/**
 * Thrown when a request cannot be completed because the target resource is in
 * an incompatible state (e.g. user is already deactivated, report is already resolved).
 * Mapped to HTTP 409 by GlobalExceptionHandler.
 */
public class ConflictException extends RuntimeException {
    public ConflictException(final String message) {
        super(message);
    }
}
