package ar.edu.itba.paw.services.exceptions;

/**
 * Thrown when a user tries to add a catalog pickup spot whose description already exists (normalized:
 * trimmed, case-insensitive) among their ACTIVE spots. Subclass of {@link ConflictException}, so it is
 * mapped to HTTP 409 by GlobalExceptionHandler without any extra wiring.
 */
public class DuplicatePickupSpotException extends ConflictException {
    public DuplicatePickupSpotException(final String message) {
        super(message);
    }
}
