package ar.edu.itba.paw.services.exceptions;

import ar.edu.itba.paw.models.enums.RentStatus;

/**
 * Thrown when rent-related code reaches a switch branch that should be
 * unreachable given the documented state machine. Signals a programming
 * invariant violation, not user input. Mapped to HTTP 500 by
 * GlobalExceptionHandler.
 */
public class UnexpectedRentStateException extends RuntimeException {
    public UnexpectedRentStateException(final RentStatus current) {
        super("Unexpected non-final rent status: " + current);
    }
}
