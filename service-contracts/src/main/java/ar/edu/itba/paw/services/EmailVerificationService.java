package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

public interface EmailVerificationService {

    void issueToken(Long userId);

    User verifyByToken(String token);

    void resendByEmail(String email);
}
