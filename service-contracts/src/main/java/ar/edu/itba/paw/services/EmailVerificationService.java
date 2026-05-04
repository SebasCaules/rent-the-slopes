package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

import java.util.Optional;

public interface EmailVerificationService {

    User issueToken(Long userId);

    User verifyByToken(String token);

    Optional<User> resendByEmail(String email);
}
