package ar.edu.itba.paw.services.exceptions;

public class InvalidFilterException extends RuntimeException {
    public InvalidFilterException(final String message) {
        super(message);
    }
}
