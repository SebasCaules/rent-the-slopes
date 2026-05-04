package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

import java.util.Optional;

public interface PasswordResetService {

    Optional<User> requestReset(String email);

    User validateToken(String token);

    User resetPassword(String token, String newPassword);

    /** Admin-triggered: lookup the target user, log the audit, fire a reset email so the user
     *  can pick their own new password. Throws ResourceNotFoundException if the user does not exist. */
    User adminTriggerReset(Long actorUserId, Long targetUserId);
}
