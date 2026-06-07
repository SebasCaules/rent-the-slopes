package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.exceptions.InvalidVerificationTokenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.exceptions.VerificationCooldownException;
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
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailVerificationServiceImpl.class);

    private static final int TOKEN_TTL_HOURS = 24;
    private static final int RESEND_COOLDOWN_SECONDS = 60;

    private final UserService userService;
    private final EmailService emailService;
    private final String baseUrl;

    @Autowired
    public EmailVerificationServiceImpl(final UserService userService,
                                        final EmailService emailService,
                                        @Value("${app.base-url}") final String baseUrl) {
        this.userService = userService;
        this.emailService = emailService;
        this.baseUrl = baseUrl;
    }

    @Override
    @Transactional
    public User issueToken(final Long userId) {
        // No enabled guard here: this runs right after registration with a freshly-created user
        // (enabled=true by default). The abuse vector — resending to a disabled account — goes through
        // resendByEmail, which carries the R3 guard.
        final User user = userService.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        userService.findVerificationTokenIssuedAt(userId).ifPresent(issuedAt -> {
            if (issuedAt != null && issuedAt.isAfter(LocalDateTime.now().minusSeconds(RESEND_COOLDOWN_SECONDS))) {
                LOGGER.info("Verification token cooldown active for user id={}", userId);
                throw new VerificationCooldownException();
            }
        });

        final String token = UUID.randomUUID().toString();
        final LocalDateTime now = LocalDateTime.now();
        userService.setVerificationToken(userId, token, now.plusHours(TOKEN_TTL_HOURS), now);

        // DB writes complete before triggering async email send
        final String verifyUrl = buildVerifyUrl(token);
        final Locale locale = LocaleUtils.fromLanguageTag(user.getPreferredLanguage());
        emailService.sendEmailVerification(user.getEmail(), user.getName(), verifyUrl, locale, TOKEN_TTL_HOURS);
        LOGGER.info("Verification token issued for user id={} ttlHours={}", userId, TOKEN_TTL_HOURS);
        return user;
    }

    @Override
    @Transactional
    public User verifyByToken(final String token) {
        if (token == null || token.isEmpty()) {
            LOGGER.warn("Email verification attempted without token");
            throw new InvalidVerificationTokenException();
        }
        final Optional<User> opt = userService.findByVerificationToken(token)
                .filter(u -> u.getVerificationTokenExpiration() != null
                          && LocalDateTime.now().isBefore(u.getVerificationTokenExpiration()));
        if (opt.isEmpty()) {
            LOGGER.warn("Email verification failed: invalid or expired token");
            throw new InvalidVerificationTokenException();
        }
        final User u = opt.get();
        final User verified = userService.markVerified(u.getId());
        LOGGER.info("Email verified for user id={}", verified.getId());
        return verified;
    }

    @Override
    @Transactional
    public Optional<User> resendByEmail(final String email) {
        if (email == null) {
            LOGGER.info("Verification resend ignored: email is null");
            return Optional.empty();
        }
        final String trimmedEmail = email.trim().toLowerCase(Locale.ROOT);
        final Optional<User> userOpt = userService.findByEmail(trimmedEmail);
        if (userOpt.isEmpty()) {
            LOGGER.info("Verification resend ignored: not eligible");
            return Optional.empty();
        }
        final User user = userOpt.get();
        if (user.isVerified() || !user.isEnabled()) {
            LOGGER.info("Verification resend ignored: not eligible");
            return Optional.empty();
        }
        try {
            issueToken(user.getId());
            return Optional.of(user);
        } catch (VerificationCooldownException e) {
            // Cooldown: return silently — caller sees the same neutral flash to prevent
            // user-enumeration via timing/response differences. The log keeps the id (server-side
            // only, not exposed to the caller) so cooldown hits stay auditable.
            LOGGER.info("Verification resend cooldown hit for user id={}", user.getId());
            return Optional.empty();
        }
    }

    private String buildVerifyUrl(final String token) {
        final String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + "/verify-email?token=" + token;
    }
}
