package ar.edu.itba.paw.webapp.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Single entry point for reading the current {@link Authentication} from the security context.
 *
 * <p>Per {@code docs/security.md}, {@link SecurityContextHolder} usage is restricted to the
 * {@code webapp.auth} package and {@code CurrentUserAdvice}. Components elsewhere
 * (interceptors, validators, etc.) MUST depend on this facade instead of touching the holder
 * directly, so the layering rule has a single, testable choke point.
 *
 * <p>This is a {@code @Component} (infra/security bean), NOT a {@code @Service} —
 * {@code @Service} stereotype is reserved for business logic.
 */
@Component
public class AuthenticationFacade {

    /** Returns the current {@link Authentication}, or {@link Optional#empty()} if anonymous. */
    public Optional<Authentication> getAuthentication() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return Optional.empty();
        }
        return Optional.of(auth);
    }

    /**
     * Returns the {@link AuthUser} principal for the current request, or empty if the principal
     * is anonymous or not an {@code AuthUser} (e.g. {@code "anonymousUser"} string).
     */
    public Optional<AuthUser> getCurrentAuthUser() {
        return getAuthentication()
                .map(Authentication::getPrincipal)
                .filter(AuthUser.class::isInstance)
                .map(AuthUser.class::cast);
    }

    /**
     * Returns the domain user id of the currently authenticated user, or empty if there is none.
     */
    public Optional<Long> getCurrentUserId() {
        return getCurrentAuthUser().map(authUser -> authUser.getUser().getId());
    }

    /**
     * Returns the username (email) of the currently authenticated principal, or empty if the
     * request is anonymous.
     */
    public Optional<String> getCurrentUsername() {
        return getAuthentication()
                .filter(auth -> !"anonymousUser".equals(auth.getName()))
                .map(Authentication::getName);
    }
}
