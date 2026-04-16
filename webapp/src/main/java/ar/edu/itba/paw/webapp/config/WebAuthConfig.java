package ar.edu.itba.paw.webapp.config;

import ar.edu.itba.paw.webapp.auth.PawUserDetailsService;
import ar.edu.itba.paw.webapp.auth.UserRequiresPasswordException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

@Configuration
@EnableWebSecurity
@ComponentScan("ar.edu.itba.paw.webapp.auth")
public class WebAuthConfig {

    private final PawUserDetailsService userDetailsService;
    private final String rememberMeKey;

    @Autowired
    public WebAuthConfig(final PawUserDetailsService userDetailsService,
                         @Value("${rememberme.key}") final String rememberMeKey) {
        this.userDetailsService = userDetailsService;
        this.rememberMeKey = rememberMeKey;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .sessionManagement(session -> session
                .invalidSessionUrl("/login"))
            .authorizeHttpRequests(auth -> auth
                // Static resources
                .requestMatchers("/css/**", "/js/**", "/assets/**", "/images/**", "/favicon.ico").permitAll()
                // Error pages
                .requestMatchers("/error/**").permitAll()
                // Auth endpoints
                .requestMatchers(HttpMethod.GET, "/login").anonymous()
                .requestMatchers(HttpMethod.POST, "/login").permitAll()
                .requestMatchers("/register", "/setup-password").anonymous()
                // Public browsing
                .requestMatchers(HttpMethod.GET, "/", "/catalog/**", "/products/**").permitAll()
                // Rent manage (accessed via email link)
                .requestMatchers("/rent/manage", "/rent/respond").permitAll()
                .requestMatchers("/rent/sent").permitAll()
                // Everything else requires ROLE_USER
                .anyRequest().hasRole("USER")
            )
            .formLogin(form -> form
                .usernameParameter("email")
                .passwordParameter("password")
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .defaultSuccessUrl("/", false)
                .failureHandler(authenticationFailureHandler())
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
                .accessDeniedPage("/error/403"))
            .csrf(csrf -> csrf.disable())
            .build();
    }

    @Bean
    public AuthenticationFailureHandler authenticationFailureHandler() {
        return (HttpServletRequest request, HttpServletResponse response,
                org.springframework.security.core.AuthenticationException exception) -> {
            if (exception instanceof UserRequiresPasswordException) {
                final String email = ((UserRequiresPasswordException) exception).getEmail();
                response.sendRedirect(request.getContextPath() + "/setup-password?email="
                        + URLEncoder.encode(email, StandardCharsets.UTF_8));
            } else {
                new SimpleUrlAuthenticationFailureHandler("/login?error=true")
                        .onAuthenticationFailure(request, response, exception);
            }
        };
    }

}
