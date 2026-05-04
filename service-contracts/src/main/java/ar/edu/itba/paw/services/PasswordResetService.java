package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

public interface PasswordResetService {

    void requestReset(String email);

    void validateToken(String token);

    User resetPassword(String token, String newPassword);
}
