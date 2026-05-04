package ar.edu.itba.paw.services.exceptions;

public class InvalidPasswordResetTokenException extends RuntimeException {
    public InvalidPasswordResetTokenException() {
        super("Password reset token is invalid or expired");
    }
}
