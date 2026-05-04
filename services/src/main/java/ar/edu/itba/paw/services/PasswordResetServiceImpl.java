package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.exceptions.InvalidPasswordResetTokenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetServiceImpl.class);

    private static final int TOKEN_TTL_HOURS = 1;

    private final UserService userService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final String baseUrl;

    @Autowired
    public PasswordResetServiceImpl(final UserService userService,
                                    final EmailService emailService,
                                    final PasswordEncoder passwordEncoder,
                                    @Value("${app.base-url}") final String baseUrl) {
        this.userService = userService;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.baseUrl = baseUrl;
    }

    @Override
    @Transactional
    public Optional<User> requestReset(final String email) {
        if (email == null) {
            return Optional.empty();
        }
        final String normalized = email.trim().toLowerCase(Locale.ROOT);
        final Optional<User> userOpt = userService.findByEmail(normalized);
        if (userOpt.isEmpty()) {
            // Do not log the email to avoid user-enumeration via logs.
            LOGGER.info("Password reset requested for unknown email (suppressed)");
            return Optional.empty();
        }
        final User user = userOpt.get();
        final String token = UUID.randomUUID().toString();
        userService.setResetToken(user.getId(), token, LocalDateTime.now().plusHours(TOKEN_TTL_HOURS));
        // DB write completes before triggering async email send
        final String url = buildResetUrl(token);
        final Locale locale = resolveLocale(user);
        emailService.sendPasswordResetLink(user.getEmail(), user.getName(), url, locale);
        LOGGER.info("Password reset token issued for user id={} ttlHours={}", user.getId(), TOKEN_TTL_HOURS);
        return Optional.of(user);
    }

    @Override
    @Transactional(readOnly = true)
    public User validateToken(final String token) {
        return userService.findByResetToken(token)
                .filter(u -> u.getResetTokenExpiration() != null && LocalDateTime.now().isBefore(u.getResetTokenExpiration()))
                .orElseThrow(InvalidPasswordResetTokenException::new);
    }

    @Override
    @Transactional
    public User resetPassword(final String token, final String newPassword) {
        final Optional<User> opt = userService.findByResetToken(token)
                .filter(u -> u.getResetTokenExpiration() != null && LocalDateTime.now().isBefore(u.getResetTokenExpiration()));
        if (opt.isEmpty()) {
            LOGGER.warn("Password reset attempted with invalid or expired token");
            throw new InvalidPasswordResetTokenException();
        }
        final User u = opt.get();
        userService.updatePassword(u.getId(), passwordEncoder.encode(newPassword));
        final User updated = userService.clearResetToken(u.getId());
        LOGGER.info("Password reset completed for user id={}", u.getId());
        return updated;
    }

    @Override
    @Transactional
    public User adminTriggerReset(final Long actorUserId, final Long targetUserId) {
        final User target = userService.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
        LOGGER.info("Admin action actor={} action=TRIGGER_PASSWORD_RESET target={}",
                actorUserId, targetUserId);
        // Reuse the same reset flow the user would trigger via "Forgot password".
        // The user picks their own new password — admin never sees or sets it.
        requestReset(target.getEmail());
        return target;
    }

    private Locale resolveLocale(final User user) {
        if (user.getPreferredLanguage() == null || user.getPreferredLanguage().isEmpty()) {
            return Locale.forLanguageTag("es");
        }
        return Locale.forLanguageTag(user.getPreferredLanguage());
    }

    private String buildResetUrl(final String token) {
        final String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + "/reset-password?token=" + token;
    }
}
