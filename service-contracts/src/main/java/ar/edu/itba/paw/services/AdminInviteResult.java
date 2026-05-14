package ar.edu.itba.paw.services;

/** Outcome of {@link UserService#inviteAdmin(Long, String)}. Drives the flash message in the controller. */
public enum AdminInviteResult {
    /** The email already belonged to an admin — no action taken. */
    ALREADY_ADMIN,
    /** The email belonged to a regular user, who was promoted to admin. */
    PROMOTED,
    /** The email did not exist; a stub admin user was created and an invite email was sent. */
    INVITED
}
