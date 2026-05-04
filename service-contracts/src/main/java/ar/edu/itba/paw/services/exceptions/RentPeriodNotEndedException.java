package ar.edu.itba.paw.services.exceptions;

public class RentPeriodNotEndedException extends RuntimeException {
    public RentPeriodNotEndedException() {
        super("The rent period has not ended yet");
    }
}
