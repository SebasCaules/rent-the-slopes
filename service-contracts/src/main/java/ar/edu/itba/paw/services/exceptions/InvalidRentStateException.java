package ar.edu.itba.paw.services.exceptions;

import ar.edu.itba.paw.models.enums.RentStatus;

public class InvalidRentStateException extends RuntimeException {
    public InvalidRentStateException(final RentStatus currentStatus) {
        super("Rent cannot be modified in state: " + currentStatus);
    }
}
