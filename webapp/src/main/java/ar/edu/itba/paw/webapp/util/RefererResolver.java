package ar.edu.itba.paw.webapp.util;

import javax.servlet.http.HttpServletRequest;
import java.net.URI;

/**
 * Same-origin validation for HTTP Referer headers used in POST-then-redirect flows.
 * Extracts the safe return path from the Referer, stripping the context path so that
 * Spring's "redirect:" prefix does not duplicate it.
 *
 * Validates host, port (defaulting to 80/443 when absent from the URI) and that the
 * path starts with "/". Returns {@code fallback} for any invalid or cross-origin value.
 */
public final class RefererResolver {

    private RefererResolver() {}

    public static String resolve(final String referer,
                                 final HttpServletRequest request,
                                 final String fallback) {
        if (referer == null) {
            return fallback;
        }
        try {
            final URI uri = URI.create(referer);
            if (uri.getHost() != null) {
                if (!uri.getHost().equalsIgnoreCase(request.getServerName())) {
                    return fallback;
                }
                final int refererPort = uri.getPort() != -1 ? uri.getPort() : defaultPortFor(uri.getScheme());
                if (refererPort != request.getServerPort()) {
                    return fallback;
                }
            }
            String path = uri.getPath();
            if (path == null || !path.startsWith("/")) {
                return fallback;
            }
            // Strip context path: Spring's "redirect:" prepends it automatically, so leaving the
            // full path here would duplicate it (e.g. /paw-2026a-10/paw-2026a-10/...).
            final String contextPath = request.getContextPath();
            if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
                path = path.substring(contextPath.length());
                if (path.isEmpty()) {
                    path = "/";
                }
            }
            return path + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
        } catch (final IllegalArgumentException e) {
            return fallback;
        }
    }

    private static int defaultPortFor(final String scheme) {
        if ("https".equalsIgnoreCase(scheme)) {
            return 443;
        }
        return 80;
    }
}
