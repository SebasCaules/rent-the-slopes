package ar.edu.itba.paw.webapp.config;

import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.auth.RentAccessHandler;
import ar.edu.itba.paw.webapp.auth.AuthSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.ExceptionMappingAuthenticationFailureHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.web.servlet.LocaleResolver;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Configuration
@EnableWebSecurity
@ComponentScan("ar.edu.itba.paw.webapp.auth")
public class WebAuthConfig {

    private final UserDetailsService userDetailsService;
    private final RentAccessHandler rentAccessHandler;
    private final LocaleResolver localeResolver;
    private final String rememberMeKey;

    // Remember-me key must be long enough that brute-forcing the cookie HMAC is infeasible.
    // 32 chars ≈ 256 bits when ASCII; generate with `openssl rand -base64 48`.
    private static final int REMEMBERME_KEY_MIN_LENGTH = 32;

    private static final AuthenticationTrustResolver TRUST_RESOLVER = new AuthenticationTrustResolverImpl();

    @Autowired
    public WebAuthConfig(final UserDetailsService userDetailsService,
                         final RentAccessHandler rentAccessHandler,
                         final LocaleResolver localeResolver,
                         @Value("${rememberme.key}") final String rememberMeKey) {
        this.userDetailsService = userDetailsService;
        this.rentAccessHandler = rentAccessHandler;
        this.localeResolver = localeResolver;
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
                .invalidSessionUrl("/login")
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
                // Public browsing
                .requestMatchers(HttpMethod.GET, "/", "/catalog/**", "/products/{id}").permitAll()
                // Rent creation — authenticated user who is NOT the product owner
                .requestMatchers(HttpMethod.POST, "/products/{id}/rent")
                    .access((supplier, ctx) -> new AuthorizationDecision(
                        rentAccessHandler.canCreateRent(supplier.get(), ctx.getVariables().get("id"))))
                // Rent actions — provider only (approve/reject/respond, accept payment, confirm return)
                .requestMatchers(HttpMethod.POST,
                        "/rents/{rentId}/respond",
                        "/rents/{rentId}/accept-payment",
                        "/rents/{rentId}/confirm-return")
                    .access((supplier, ctx) -> new AuthorizationDecision(
                        rentAccessHandler.canAccessAsProvider(supplier.get(), ctx.getVariables().get("rentId"))))
                // Rent actions — renter only (initiate payment, initiate return)
                .requestMatchers(HttpMethod.POST,
                        "/rents/{rentId}/initiate-payment",
                        "/rents/{rentId}/initiate-return",
                        "/rents/{rentId}/review")
                    .access((supplier, ctx) -> new AuthorizationDecision(
                        rentAccessHandler.canAccessAsRenter(supplier.get(), ctx.getVariables().get("rentId"))))
                // Rent detail and the remaining actions — any participant (renter or provider)
                .requestMatchers("/rents/{rentId}", "/rents/{rentId}/**")
                    .access((supplier, ctx) -> new AuthorizationDecision(
                        rentAccessHandler.canAccessAsParticipant(supplier.get(), ctx.getVariables().get("rentId"))))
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
                .failureHandler(loginFailureHandler())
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
            final SavedRequest saved = cache.getRequest(request, response);
            final String home = request.getContextPath() + "/";
            String target = home;
            if (saved != null) {
                final String raw = saved.getRedirectUrl();
                cache.removeRequest(request, response);
                final String sanitized = AuthSupport.sanitizeInternalUrl(raw, request);
                target = sanitized != null ? sanitized : home;
            }
            final String escaped = target
                    .replace("\\", "\\\\")
                    .replace("'", "\\'")
                    .replace("<", "\\u003c");
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write(
                    "<!DOCTYPE html><html><body><script>" +
                    "window.location.replace('" + escaped + "');" +
                    "</script></body></html>"
            );
        };
    }

    private AuthenticationFailureHandler loginFailureHandler() {
        final Map<String, String> mappings = new HashMap<>();
        mappings.put(DisabledException.class.getName(), "/login?error=unverified");
        final ExceptionMappingAuthenticationFailureHandler handler = new ExceptionMappingAuthenticationFailureHandler();
        handler.setExceptionMappings(mappings);
        handler.setDefaultFailureUrl("/login?error=true");
        return handler;
    }

}