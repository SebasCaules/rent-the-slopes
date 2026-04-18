package ar.edu.itba.paw.services;

public class RentNotFoundException extends RuntimeException {
    public RentNotFoundException(final Long rentId) {
        super("Rent not found: " + rentId);
    }
}