package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidPasswordResetTokenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.util.LocaleUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
    private final String baseUrl;

    @Autowired
    public PasswordResetServiceImpl(final UserService userService,
                                    final EmailService emailService,
                                    @Value("${app.base-url}") final String baseUrl) {
        this.userService = userService;
        this.emailService = emailService;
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
        // R3 guard: a disabled account must not receive reset links. Mirror the unknown-email path
        // (silent Optional.empty + INFO log) so anti-enumeration is preserved, and do not even issue
        // the token (closes the vector where a captured link is used after a later reactivation).
        if (!user.isEnabled()) {
            LOGGER.info("Password reset requested for disabled account (suppressed) userId={}", user.getId());
            return Optional.empty();
        }
        final String token = UUID.randomUUID().toString();
        userService.setResetToken(user.getId(), token, LocalDateTime.now().plusHours(TOKEN_TTL_HOURS));
        // DB write completes before triggering async email send
        final String url = buildResetUrl(token);
        final Locale locale = LocaleUtils.fromLanguageTag(user.getPreferredLanguage());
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
        userService.updatePassword(u.getId(), newPassword);
        final User updated = userService.clearResetToken(u.getId());
        LOGGER.info("Password reset completed for user id={}", u.getId());
        return updated;
    }

    @Override
    @Transactional
    public User adminTriggerReset(final Long actorUserId, final Long targetUserId) {
        if (actorUserId.equals(targetUserId)) {
            throw new ForbiddenException("Admins cannot reset their own password via the admin panel");
        }
        final User target = userService.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
        LOGGER.info("Admin action actor={} action=TRIGGER_PASSWORD_RESET target={}",
                actorUserId, targetUserId);
        // R3 guard: disabled accounts do not receive reset links (same policy as self-triggered reset).
        if (!target.isEnabled()) {
            LOGGER.info("Admin password reset suppressed: target account is disabled targetUserId={}", targetUserId);
            return target;
        }
        // Issue the token and send the admin-specific email (makes it clear to the user that an
        // admin triggered this, not themselves, so they know to contact support if unexpected).
        final String token = UUID.randomUUID().toString();
        userService.setResetToken(target.getId(), token, LocalDateTime.now().plusHours(TOKEN_TTL_HOURS));
        final String url = buildResetUrl(token);
        final Locale locale = LocaleUtils.fromLanguageTag(target.getPreferredLanguage());
        emailService.sendAdminPasswordResetLink(target.getEmail(), target.getName(), url, locale);
        return target;
    }

    private String buildResetUrl(final String token) {
        final String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + "/reset-password?token=" + token;
    }
}
