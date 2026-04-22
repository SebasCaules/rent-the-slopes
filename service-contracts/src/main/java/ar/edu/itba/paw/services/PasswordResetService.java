package ar.edu.itba.paw.services;

public interface PasswordResetService {

    void requestReset(String email);

    boolean isTokenValid(String token);

    boolean resetPassword(String token, String newPassword);
}
