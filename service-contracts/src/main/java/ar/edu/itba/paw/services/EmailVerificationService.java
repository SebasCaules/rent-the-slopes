package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

import java.util.Optional;

public interface EmailVerificationService {

    void issueToken(long userId);

    Optional<User> verifyByToken(String token);

    void resendByEmail(String email);
}
