package ar.edu.itba.paw.services.exceptions;

/**
 * Thrown when an operation requires a publication to offer at least one active pickup spot but it offers
 * none — e.g. trying to rent it, or to reactivate it while still spot-less. Subclass of
 * {@link ConflictException}, so it maps to HTTP 409; GlobalExceptionHandler renders a dedicated message.
 */
public class MissingPickupSpotException extends ConflictException {
    public MissingPickupSpotException(final String message) {
        super(message);
    }
}
