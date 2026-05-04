package ar.edu.itba.paw.services.exceptions;

public class InvalidVerificationTokenException extends RuntimeException {
    public InvalidVerificationTokenException() {
        super("Email verification token is invalid or expired");
    }
}
