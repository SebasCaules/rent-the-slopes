package ar.edu.itba.paw.webapp.config;

import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.auth.AuthSupport;
import ar.edu.itba.paw.webapp.auth.LoginFailureHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.security.web.session.InvalidSessionStrategy;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.util.JavaScriptUtils;

import java.util.concurrent.TimeUnit;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@ComponentScan("ar.edu.itba.paw.webapp.auth")
public class WebAuthConfig {

    private final UserDetailsService userDetailsService;
    private final LocaleResolver localeResolver;
    private final LoginFailureHandler loginFailureHandler;
    private final String rememberMeKey;

    // Remember-me key must be long enough that brute-forcing the cookie HMAC is infeasible.
    // 32 chars ≈ 256 bits when ASCII; generate with `openssl rand -base64 48`.
    private static final int REMEMBERME_KEY_MIN_LENGTH = 32;

    private static final AuthenticationTrustResolver TRUST_RESOLVER = new AuthenticationTrustResolverImpl();

    @Autowired
    public WebAuthConfig(final UserDetailsService userDetailsService,
                         final LocaleResolver localeResolver,
                         final LoginFailureHandler loginFailureHandler,
                         @Value("${rememberme.key}") final String rememberMeKey) {
        this.userDetailsService = userDetailsService;
        this.localeResolver = localeResolver;
        this.loginFailureHandler = loginFailureHandler;
        if (rememberMeKey == null || rememberMeKey.length() < REMEMBERME_KEY_MIN_LENGTH) {
            throw new IllegalStateException(
                    "rememberme.key must be at least " + REMEMBERME_KEY_MIN_LENGTH
                            + " chars. Generate with: openssl rand -base64 48");
        }
        this.rememberMeKey = rememberMeKey;
    }

    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return web -> web.ignoring()
            .requestMatchers("/css/**", "/js/**", "/assets/**", "/favicon.ico");
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .sessionManagement(session -> session
                .invalidSessionStrategy(preserveDestinationInvalidSessionStrategy())
                .enableSessionUrlRewriting(false))
            .authorizeHttpRequests(auth -> auth
                // /images/** is permitAll at the URL layer because viewing a public image must
                // not require authentication. The per-resource ACL (image's `protected` flag +
                // image_access grants) is enforced inside ImageService.findViewableById, which
                // throws ResourceNotFoundException (404) or ForbiddenException (403) so the
                // controller stays pure orchestration and the decision lives in one place.
                .requestMatchers("/images/**").permitAll()
                .requestMatchers("/.well-known/**").permitAll()
                // Error pages
                .requestMatchers("/error/**").permitAll()
                // Auth endpoints (controller redirects authenticated users to /)
                .requestMatchers(HttpMethod.GET, "/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/login").permitAll()
                .requestMatchers("/register").permitAll()
                .requestMatchers("/forgot-password", "/reset-password").permitAll()
                .requestMatchers("/verify-email", "/verify-email/sent", "/verify-email/resend").permitAll()
                // Self-service account reactivation: a deactivated user cannot authenticate, so the
                // reactivate screen + POST must be reachable while anonymous.
                .requestMatchers("/account/reactivate").permitAll()
                // Public browsing
                .requestMatchers(HttpMethod.GET, "/", "/catalog/**", "/products/{id}").permitAll()
                // Admin-only area: must be matched BEFORE the catch-all to take effect.
                .requestMatchers("/admin/**").hasRole("ADMIN")
                // Everything else requires an authenticated user role.
                // ROLE_ADMIN is a superset of ROLE_USER: admins are promoted users
                // who keep their listings/rents/favorites and must access them too.
                .anyRequest().hasAnyRole("USER", "ADMIN")
            )
            .formLogin(form -> form
                .usernameParameter("email")
                .passwordParameter("password")
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .successHandler(replaceHistorySuccessHandler())
                .failureHandler(loginFailureHandler)
            )
            .rememberMe(remember -> remember
                .rememberMeParameter("rememberMe")
                .userDetailsService(userDetailsService)
                .key(rememberMeKey)
                .tokenValiditySeconds((int) TimeUnit.DAYS.toSeconds(30))
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login")
                // Drop the session and the remember-me token cookies on logout. Without this the
                // remember-me cookie survives logout; Spring re-validates the account on the next
                // request (so a disabled user can't ride it), but an explicit logout should not
                // leave a long-lived auth token in the browser.
                .deleteCookies("JSESSIONID", "remember-me")
            )
            .exceptionHandling(ex -> ex
                .accessDeniedPage("/error/403")
                .authenticationEntryPoint((request, response, authException) -> {
                    // Spring routes denials for authenticated users through accessDeniedHandler,
                    // so the entry point is reached only when the user is anonymous (or session
                    // expired). Use the trust resolver as the source of truth instead of inspecting
                    // SecurityContextHolder directly from inside a security bean.
                    final Authentication current = request.getUserPrincipal() instanceof Authentication
                            ? (Authentication) request.getUserPrincipal()
                            : null;
                    if (current != null && !TRUST_RESOLVER.isAnonymous(current)) {
                        response.sendRedirect(request.getContextPath() + "/error/403");
                    } else {
                        response.sendRedirect(request.getContextPath() + "/login");
                    }
                }))
            // Spring Security default es X-Frame-Options: DENY, lo cual rompe el
            // visor inline de PDF: Chrome renderiza PDFs adentro de un iframe
            // interno y se topa con "refused to connect". SAMEORIGIN sigue
            // bloqueando clickjacking desde dominios externos sin impedir que
            // /images/{id} se embeba desde la propia app.
            .headers(headers -> headers.frameOptions(fo -> fo.sameOrigin()))
            .csrf(AbstractHttpConfigurer::disable)
            .build();
    }

    // Custom success handler that returns a tiny HTML page doing
    // window.location.replace(target). That replaces /login in the browser
    // history with the destination URL, so Back no longer lands on /login.
    private AuthenticationSuccessHandler replaceHistorySuccessHandler() {
        final HttpSessionRequestCache cache = new HttpSessionRequestCache();
        return (request, response, authentication) -> {
            if (authentication != null && authentication.getPrincipal() instanceof AuthUser) {
                AuthSupport.applyPreferredLocale(
                        (AuthUser) authentication.getPrincipal(), localeResolver, request, response);
            }
            final String home = request.getContextPath() + "/";
            String target = home;
            // Explicit ?next= (carried by the email link through the login form's hidden field) wins
            // over the session SavedRequest: the email's intended destination is authoritative, and
            // it survives stale sessions / register detours where the SavedRequest does not.
            final String nextParam = AuthSupport.sanitizeInternalUrl(request.getParameter("next"), request);
            final SavedRequest saved = cache.getRequest(request, response);
            if (saved != null) {
                cache.removeRequest(request, response);
            }
            if (nextParam != null) {
                target = nextParam;
            } else if (saved != null) {
                final String sanitized = AuthSupport.sanitizeInternalUrl(saved.getRedirectUrl(), request);
                target = sanitized != null ? sanitized : home;
            }
            // Escape the target for embedding inside a single-quoted JS string literal in an inline
            // <script>. JavaScriptUtils.javaScriptEscape handles backslash, both quote styles, the
            // </script> breakout (it escapes '/' as '\/') and the U+2028/U+2029 line separators that
            // a hand-rolled replace() chain misses.
            final String escaped = JavaScriptUtils.javaScriptEscape(target);
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write(
                    "<!DOCTYPE html><html><body><script>" +
                    "window.location.replace('" + escaped + "');" +
                    "</script></body></html>"
            );
        };
    }

    // Replaces invalidSessionUrl("/login"): when a stale/expired session id arrives (e.g. an email
    // link opened hours later) we must NOT silently drop the link's ?next= destination. Start a fresh
    // session so the stale cookie is replaced (no redirect loop), then bounce to /login preserving the
    // original query string — that is where ?next= travels. Reflected back only onto our own /login;
    // GET /login sanitizes ?next= before using it (AuthSupport.sanitizeInternalPath).
    private InvalidSessionStrategy preserveDestinationInvalidSessionStrategy() {
        return (request, response) -> {
            request.getSession();
            final String ctx = request.getContextPath();
            final String query = request.getQueryString();
            final boolean toLogin = (ctx + "/login").equals(request.getRequestURI());
            if ("GET".equalsIgnoreCase(request.getMethod()) && toLogin && query != null && !query.isEmpty()) {
                response.sendRedirect(request.getRequestURI() + "?" + query);
            } else {
                response.sendRedirect(ctx + "/login");
            }
        };
    }

}