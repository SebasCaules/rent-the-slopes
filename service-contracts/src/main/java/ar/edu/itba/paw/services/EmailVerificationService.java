package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

public interface EmailVerificationService {

    void issueToken(long userId);

    User verifyByToken(String token);

    void resendByEmail(String email);
}
