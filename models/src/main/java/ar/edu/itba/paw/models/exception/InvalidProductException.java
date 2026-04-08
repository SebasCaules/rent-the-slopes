package ar.edu.itba.paw.models.exception;

public class InvalidProductException extends RuntimeException {

    public InvalidProductException(final String message) {
        super(message);
    }
}