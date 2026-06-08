package ar.edu.itba.paw.webapp.interceptor;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.auth.AuthenticationFacade;
import ar.edu.itba.paw.webapp.onboarding.PickupSpotOnboardingPolicy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;

/**
 * Hard onboarding wall for users who must create their first pickup spot before continuing (see
 * {@link PickupSpotOnboardingPolicy}: partial profile, or empty profile with publications). Until they
 * do, every request is redirected to the setup screen. This is a profile-completion rule, not an
 * authentication/authorization one, so it lives as an MVC interceptor on top of an untouched ACL
 * ({@code WebAuthConfig}). Reads the principal via {@link AuthenticationFacade} (never the holder
 * directly, per {@code docs/security.md}).
 */
@Component
public class PickupSpotOnboardingInterceptor implements HandlerInterceptor {

    static final String SETUP_PATH = "/profile/pickup-spots/setup";

    // Paths reachable while pending onboarding: the setup screen itself, logout, static assets and
    // errors. Kept aligned with the permitAll() matchers in WebAuthConfig.
    private static final String[] ALLOWLIST_PREFIXES = {
            SETUP_PATH, "/logout", "/css/", "/js/", "/assets/", "/images/",
            "/error/", "/.well-known/"
    };

    private final PickupSpotOnboardingPolicy onboardingPolicy;
    private final AuthenticationFacade authenticationFacade;
    private final UserService userService;

    @Autowired
    public PickupSpotOnboardingInterceptor(final PickupSpotOnboardingPolicy onboardingPolicy,
                                           final AuthenticationFacade authenticationFacade,
                                           final UserService userService) {
        this.onboardingPolicy = onboardingPolicy;
        this.authenticationFacade = authenticationFacade;
        this.userService = userService;
    }

    @Override
    public boolean preHandle(final HttpServletRequest request,
                             final HttpServletResponse response,
                             final Object handler) throws IOException {
        final Optional<AuthUser> authUserOpt = authenticationFacade.getCurrentAuthUser();
        if (authUserOpt.isEmpty()) {
            return true;   // anonymous — no wall
        }

        final String path = pathWithinApp(request);
        if (isAllowlisted(path) || "/favicon.ico".equals(path)) {
            return true;   // let the user reach the setup screen, log out, load assets, etc.
        }

        // A-05: evaluate the wall against a freshly loaded User (live profile + spots), not the AuthUser
        // snapshot frozen at login — mirrors CurrentUserAdvice as the single source of truth.
        final AuthUser authUser = authUserOpt.get();
        final User user = userService.findById(authUser.getUserId()).orElse(authUser.getUser());

        // S-02: the wall is a provider profile-completion rule, never an admin one. An admin (promoted
        // from a half-set-up account, or an invite stub that also has publications) must keep reaching
        // /admin/** instead of being redirected to the setup screen.
        if (user.getRole() == UserRole.ADMIN) {
            return true;
        }

        if (!onboardingPolicy.requiresOnboarding(user)) {
            return true;
        }

        response.sendRedirect(request.getContextPath() + SETUP_PATH);
        return false;
    }

    private static String pathWithinApp(final HttpServletRequest request) {
        final String uri = request.getRequestURI();
        final String ctx = request.getContextPath();
        return ctx != null && !ctx.isEmpty() && uri.startsWith(ctx) ? uri.substring(ctx.length()) : uri;
    }

    private static boolean isAllowlisted(final String path) {
        for (final String prefix : ALLOWLIST_PREFIXES) {
            if (path.equals(prefix) || path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
