package ar.edu.itba.paw.services;

public interface PasswordResetService {

    void requestReset(String email);

    void validateToken(String token);

    void resetPassword(String token, String newPassword);

    /** Admin-triggered: lookup the target user, log the audit, fire a reset email so the user
     *  can pick their own new password. Throws ResourceNotFoundException if the user does not exist. */
    void adminTriggerReset(long actorUserId, long targetUserId);
}
