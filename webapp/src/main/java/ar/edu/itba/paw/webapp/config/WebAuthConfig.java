package ar.edu.itba.paw.webapp.config;

import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.auth.RentAccessHandler;
import ar.edu.itba.paw.webapp.controller.AuthSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
@EnableMethodSecurity
@ComponentScan("ar.edu.itba.paw.webapp.auth")
public class WebAuthConfig {

    private final UserDetailsService userDetailsService;
    private final RentAccessHandler rentAccessHandler;
    private final LocaleResolver localeResolver;
    private final String rememberMeKey;

    @Autowired
    public WebAuthConfig(final UserDetailsService userDetailsService,
                         final RentAccessHandler rentAccessHandler,
                         final LocaleResolver localeResolver,
                         @Value("${rememberme.key}") final String rememberMeKey) {
        this.userDetailsService = userDetailsService;
        this.rentAccessHandler = rentAccessHandler;
        this.localeResolver = localeResolver;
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
                // Static resources and browser noise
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
                .requestMatchers(HttpMethod.GET, "/", "/catalog/**", "/products/**").permitAll()
                // Renter confirmation page (public; no sensitive data)
                .requestMatchers("/rent/sent").permitAll()
                // Rent detail and actions — any participant (renter or provider); role enforcement is in the service layer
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
                    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                        response.sendRedirect(request.getContextPath() + "/error/403");
                    } else {
                        response.sendRedirect(request.getContextPath() + "/login");
                    }
                }))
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