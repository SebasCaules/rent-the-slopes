package ar.edu.itba.paw.webapp.auth;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.support.RequestContextUtils;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.Locale;

public final class AuthSupport {

    private AuthSupport() {}

    /** Returns the domain user id for the authenticated principal, or null for anonymous/non-AuthUser principals. */
    public static Long resolveUserId(final Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AuthUser)) {
            return null;
        }
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }

    public static void applyPreferredLocale(final UserDetails userDetails,
                                            final LocaleResolver resolver,
                                            final HttpServletRequest request,
                                            final HttpServletResponse response) {
        if (resolver == null || !(userDetails instanceof AuthUser)) {
            return;
        }
        final String preferred = ((AuthUser) userDetails).getUser().getPreferredLanguage();
        if (preferred == null || preferred.isEmpty()) {
            return;
        }
        resolver.setLocale(request, response, Locale.forLanguageTag(preferred));
    }

    /**
     * Establishes a session for {@code email} without going through the form-login flow (used right
     * after email verification / guest-registration completion). Returns {@code true} when the session
     * was established, {@code false} when it was refused.
     *
     * <p>H-05: this bypasses the {@code AuthenticationProvider}, so it must replicate the provider's
     * account-status gate — it never logs in a disabled account (e.g. verifying the email of an account
     * that was deactivated before verification). Callers that get {@code false} must NOT treat the user
     * as logged in (redirect to {@code /login} instead of a logged-in landing).
     */
    public static boolean autoLogin(final UserDetailsService userDetailsService,
                                    final String email,
                                    final HttpServletRequest request,
                                    final HttpServletResponse response) {
        final UserDetails userDetails = userDetailsService.loadUserByUsername(email);
        if (!userDetails.isEnabled()) {
            return false;
        }
        final Authentication auth = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities());
        final SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);

        // Rotate the session id to prevent session fixation, but only if a session already
        // exists — changeSessionId() throws IllegalStateException otherwise (e.g. when the
        // email-verification link is opened in a fresh browser with no JSESSIONID).
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        request.getSession().setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

        applyPreferredLocale(userDetails, RequestContextUtils.getLocaleResolver(request), request, response);
        return true;
    }

    /**
     * Validates {@code url} as a safe internal redirect target and returns it as a full
     * context-absolute path ({@code contextPath + path}), or {@code null} when it is unsafe
     * (external host, protocol-relative, an auth endpoint, etc.). Used by the login success handler
     * for {@code window.location.replace}, which needs the context-absolute form.
     */
    public static String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
        final String relative = sanitizeInternalPath(url, request);
        return relative == null ? null : request.getContextPath() + relative;
    }

    /**
     * Same validation as {@link #sanitizeInternalUrl} but returns the path <em>relative</em> to the
     * context (always starting with {@code "/"}, never including the context path), or {@code null}
     * when unsafe. Used where Spring's {@code redirect:} prefix re-adds the context path itself
     * (controllers) and for the value re-posted via the login form's hidden {@code next} field.
     */
    public static String sanitizeInternalPath(final String url, final HttpServletRequest request) {
        if (url == null || url.isEmpty()) return null;
        final String contextPath = request.getContextPath();
        String path;
        if (url.startsWith("/") && !url.startsWith("//")) {
            path = url;
        } else if (url.startsWith("//")) {
            return null;
        } else {
            try {
                final URI uri = URI.create(url);
                final String host = uri.getHost();
                if (host != null && !host.equalsIgnoreCase(request.getServerName())) return null;
                path = uri.getRawPath() == null ? "" : uri.getRawPath();
                if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        if (path.isEmpty()) return null;
        final String withoutCtx = contextPath.isEmpty() || !path.startsWith(contextPath)
                ? path : path.substring(contextPath.length());
        if (withoutCtx.startsWith("/login") || withoutCtx.startsWith("/register") ||
            withoutCtx.startsWith("/logout") || withoutCtx.startsWith("/account/reactivate") ||
            withoutCtx.startsWith("/verify-email") || withoutCtx.startsWith("/forgot-password") ||
            withoutCtx.startsWith("/reset-password")) return null;
        if (withoutCtx.startsWith("/.well-known/")) return null;
        return withoutCtx;
    }
}
