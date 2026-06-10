package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.DeactivationSource;
import ar.edu.itba.paw.services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Distinguishes the three reasons a {@link DisabledException} can be raised at login so the login
 * page can show the right message:
 * <ul>
 *   <li>account not verified yet → {@code ?error=unverified}</li>
 *   <li>self-deactivated ({@link DeactivationSource#SELF}) → {@code ?error=deactivated} (recoverable)</li>
 *   <li>administrative ban ({@link DeactivationSource#ADMIN}) → {@code ?error=banned}</li>
 * </ul>
 * Any other authentication failure falls back to {@code ?error=true}.
 *
 * <p>{@code AuthUser.isEnabled()} collapses "not verified" and "not enabled" into a single
 * {@code DisabledException}, so the concrete reason is resolved here with a lightweight lookup by
 * the submitted email. This lives in the {@code webapp.auth} package (a {@code @Component}, infra
 * stereotype) — controllers never see this logic.
 */
@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private final UserService userService;
    private final SimpleUrlAuthenticationFailureHandler delegate = new SimpleUrlAuthenticationFailureHandler();

    @Autowired
    public LoginFailureHandler(final UserService userService) {
        this.userService = userService;
    }

    @Override
    public void onAuthenticationFailure(final HttpServletRequest request,
                                        final HttpServletResponse response,
                                        final AuthenticationException exception)
            throws IOException, ServletException {
        delegate.setDefaultFailureUrl(resolveFailureUrl(request, exception));
        delegate.onAuthenticationFailure(request, response, exception);
    }

    private String resolveFailureUrl(final HttpServletRequest request,
                                     final AuthenticationException exception) {
        // Carry the email link's ?next= destination across a failed attempt so a wrong-password retry
        // still lands the user where the email intended (the hidden field is in the submitted POST).
        final String base = resolveBaseFailureUrl(request, exception);
        final String safeNext = AuthSupport.sanitizeInternalPath(request.getParameter("next"), request);
        return safeNext == null ? base : base + "&next=" + URLEncoder.encode(safeNext, StandardCharsets.UTF_8);
    }

    private String resolveBaseFailureUrl(final HttpServletRequest request,
                                         final AuthenticationException exception) {
        if (!(exception instanceof DisabledException)) {
            return "/login?error=true";
        }
        final String email = request.getParameter("email");
        if (email == null || email.isBlank()) {
            return "/login?error=true";
        }
        final Optional<User> maybeUser = userService.findByEmail(email);
        if (maybeUser.isEmpty()) {
            // Defensive: a DisabledException implies the account exists, so this is practically
            // unreachable. If it ever fires (e.g. the row vanished mid-request), fall back to the
            // generic error rather than leak that the email maps to no account (docs/security.md).
            return "/login?error=true";
        }
        final User user = maybeUser.get();
        if (!user.isVerified()) {
            return "/login?error=unverified";
        }
        // Verified but disabled → distinguish self soft-delete from an admin ban.
        if (user.getDeactivationSource() == DeactivationSource.SELF) {
            return "/login?error=deactivated";
        }
        return "/login?error=banned";
    }
}
