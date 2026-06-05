package ar.edu.itba.paw.services.exceptions;

/**
 * Thrown when a user tries to remove a pickup spot from their catalog that is the ONLY active spot
 * offered by some active product — removing it would leave that publication with zero spots, breaking
 * the "≥1 pickup spot" invariant. Mapped to HTTP 409 by GlobalExceptionHandler; the profile flow
 * translates it into a flash error.
 */
public class PickupSpotInUseException extends RuntimeException {
    public PickupSpotInUseException(final String message) {
        super(message);
    }
}
