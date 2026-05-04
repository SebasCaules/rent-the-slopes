package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

public interface PasswordResetService {

    void requestReset(String email);

    void validateToken(String token);

    User resetPassword(String token, String newPassword);

    /** Admin-triggered: lookup the target user, log the audit, fire a reset email so the user
     *  can pick their own new password. Throws ResourceNotFoundException if the user does not exist. */
    void adminTriggerReset(Long actorUserId, Long targetUserId);
}
