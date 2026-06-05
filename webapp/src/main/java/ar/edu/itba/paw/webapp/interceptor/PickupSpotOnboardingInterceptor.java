package ar.edu.itba.paw.webapp.interceptor;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.auth.AuthenticationFacade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;

/**
 * Hard onboarding wall for users left in a "partial profile" state by migration V48 (1 or 2 of the
 * three legacy fields set, so they got no seed pickup spot). Until they create their first pickup
 * spot, every request is redirected to the setup screen. This is a profile-completion rule, not an
 * authentication/authorization one, so it lives as an MVC interceptor on top of an untouched ACL
 * ({@code WebAuthConfig}). Reads the principal via {@link AuthenticationFacade} (never the holder
 * directly, per {@code docs/security.md}).
 */
@Component
public class PickupSpotOnboardingInterceptor implements HandlerInterceptor {

    static final String SETUP_PATH = "/profile/pickup-spots/setup";

    // Paths reachable while "partial": the setup screen itself, logout, static assets and errors.
    // Kept aligned with the permitAll() matchers in WebAuthConfig.
    private static final String[] ALLOWLIST_PREFIXES = {
            SETUP_PATH, "/logout", "/css/", "/js/", "/assets/", "/images/",
            "/error/", "/.well-known/"
    };

    private final PickupSpotService pickupSpotService;
    private final AuthenticationFacade authenticationFacade;

    @Autowired
    public PickupSpotOnboardingInterceptor(final PickupSpotService pickupSpotService,
                                           final AuthenticationFacade authenticationFacade) {
        this.pickupSpotService = pickupSpotService;
        this.authenticationFacade = authenticationFacade;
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

        final User user = authUserOpt.get().getUser();
        if (!requiresOnboarding(user)) {
            return true;
        }

        response.sendRedirect(request.getContextPath() + SETUP_PATH);
        return false;
    }

    private boolean requiresOnboarding(final User user) {
        return user.hasPartialProfile() && !pickupSpotService.userHasAnySpot(user.getId());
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
