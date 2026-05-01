package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.persistence.UserDao;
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

    private final UserDao userDao;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final String baseUrl;

    @Autowired
    public PasswordResetServiceImpl(final UserDao userDao,
                                    final EmailService emailService,
                                    final PasswordEncoder passwordEncoder,
                                    @Value("${app.base-url}") final String baseUrl) {
        this.userDao = userDao;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.baseUrl = baseUrl;
    }

    @Override
    @Transactional
    public void requestReset(final String email) {
        if (email == null) {
            return;
        }
        final String normalized = email.trim().toLowerCase(Locale.ROOT);
        final Optional<User> userOpt = userDao.findByEmail(normalized);
        if (userOpt.isEmpty()) {
            LOGGER.info("Password reset requested for unknown email={}", normalized);
            return;
        }
        final User user = userOpt.get();
        final String token = UUID.randomUUID().toString();
        userDao.setResetToken(user.getId(), token, LocalDateTime.now().plusHours(TOKEN_TTL_HOURS));
        // DB write completes before triggering async email send
        final String url = buildResetUrl(token);
        final Locale locale = resolveLocale(user);
        emailService.sendPasswordResetLink(user.getEmail(), user.getName(), url, locale);
        LOGGER.info("Password reset token issued for user id={} ttlHours={}", user.getId(), TOKEN_TTL_HOURS);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTokenValid(final String token) {
        return userDao.findByResetToken(token)
                .map(User::hasValidResetToken)
                .orElse(false);
    }

    @Override
    @Transactional
    public boolean resetPassword(final String token, final String newPassword) {
        final Optional<User> opt = userDao.findByResetToken(token).filter(User::hasValidResetToken);
        if (opt.isEmpty()) {
            LOGGER.warn("Password reset attempted with invalid or expired token");
            return false;
        }
        final User u = opt.get();
        userDao.updatePassword(u.getId(), passwordEncoder.encode(newPassword));
        userDao.clearResetToken(u.getId());
        LOGGER.info("Password reset completed for user id={}", u.getId());
        return true;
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
