package ar.edu.itba.paw.services.exceptions;

public class VerificationCooldownException extends RuntimeException {
    public VerificationCooldownException() {
        super("Verification code requested too recently");
    }
}
