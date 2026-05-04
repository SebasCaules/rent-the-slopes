package ar.edu.itba.paw.services;

public interface PasswordResetService {

    void requestReset(String email);

    void validateToken(String token);

    void resetPassword(String token, String newPassword);
}
