package ar.edu.itba.paw.models.exception;

public class InvalidSizeForCategoryException extends RuntimeException {

    public InvalidSizeForCategoryException(final String message) {
        super(message);
    }
}