package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

/** Outcome of {@link UserService#completeRegistration}. Drives the post-registration flow in the controller. */
public class RegistrationOutcome {

    private final User user;
    private final boolean requiresVerification;

    public RegistrationOutcome(final User user, final boolean requiresVerification) {
        this.user = user;
        this.requiresVerification = requiresVerification;
    }

    public User getUser() {
        return user;
    }

    /**
     * Whether the user must verify their email before logging in.
     * When true, the controller should issue a verification token and redirect to the sent-email landing page.
     * When false, the user can be auto-logged-in immediately.
     */
    public boolean requiresVerification() {
        return requiresVerification;
    }
}
