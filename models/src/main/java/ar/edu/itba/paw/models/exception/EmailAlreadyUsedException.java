package ar.edu.itba.paw.models.exception;

public class EmailAlreadyUsedException extends RuntimeException {
    public static final String MESSAGE_KEY = "validation.register.email.alreadyUsed";
    public EmailAlreadyUsedException() {
        super(MESSAGE_KEY);
    }
}
