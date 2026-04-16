package ar.edu.itba.paw.webapp.auth;

import org.springframework.security.core.AuthenticationException;

public class UserRequiresPasswordException extends AuthenticationException {

    private final String email;

    public UserRequiresPasswordException(final String email) {
        super("User requires password setup: " + email);
        this.email = email;
    }

    public String getEmail() {
        return email;
    }
}
