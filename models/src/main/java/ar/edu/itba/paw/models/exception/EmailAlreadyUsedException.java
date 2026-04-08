package ar.edu.itba.paw.models.exception;

public class EmailAlreadyUsedException extends RuntimeException {
    private final static String MESSAGE = "Email already exists";
    public EmailAlreadyUsedException() {
        super(MESSAGE);
    }
}
