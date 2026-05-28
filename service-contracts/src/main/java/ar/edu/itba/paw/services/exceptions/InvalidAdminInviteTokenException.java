package ar.edu.itba.paw.services.exceptions;

/** Thrown when an admin invite token does not exist, is expired, or has already been consumed (#20). */
public class InvalidAdminInviteTokenException extends RuntimeException {
    public InvalidAdminInviteTokenException() {
        super("Admin invite token is invalid or expired");
    }
}
