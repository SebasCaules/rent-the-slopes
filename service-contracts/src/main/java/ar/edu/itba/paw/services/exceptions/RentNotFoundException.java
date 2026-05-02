package ar.edu.itba.paw.services.exceptions;

public class RentNotFoundException extends RuntimeException {
    public RentNotFoundException(final Long rentId) {
        super("Rent not found: " + rentId);
    }
}
