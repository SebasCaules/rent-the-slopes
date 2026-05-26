package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.User;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

public class AuthUser extends org.springframework.security.core.userdetails.User {

    private final User user;

    public AuthUser(final User user, final Collection<? extends GrantedAuthority> authorities) {
        // enabled = user must be both verified AND not deactivated by an admin.
        // Spring evaluates `enabled` against UserDetails.isEnabled() in DaoAuthenticationProvider —
        // a false value triggers DisabledException at login time.
        super(user.getEmail(), user.getPassword(), user.isVerified() && user.isEnabled(),
                true, true, true, authorities);
        this.user = user;
    }

    public User getUser() {
        return user;
    }

    public Long getUserId() {
        return user.getId();
    }
}
