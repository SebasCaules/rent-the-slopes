package ar.edu.itba.paw.services.exceptions;

public class InvalidEmailException extends RuntimeException {

    public InvalidEmailException(final String message) {
        super(message);
    }
}
