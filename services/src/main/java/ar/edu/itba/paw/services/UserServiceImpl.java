package ar.edu.itba.paw.services;

import java.util.Optional;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.exception.InvalidUserException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ar.edu.itba.paw.persistence.UserDao;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class UserServiceImpl implements UserService {

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UserServiceImpl(final UserDao userDao, final PasswordEncoder passwordEncoder) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public User createUser(final String name, final String surname, final String email, final String rawPassword, final Long profilePictureId) {
        final String normalizedName = requireTrimmedNotBlank(name, "name");
        final String normalizedSurname = requireTrimmedNotBlank(surname, "surname");
        final String normalizedEmail = normalizeEmail(email);
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        return userDao.createUser(normalizedName, normalizedSurname, normalizedEmail, hashedPassword, profilePictureId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByEmail(final String email) {
        if (email == null) {
            return Optional.empty();
        }
        return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findById(final Long id) {
        return userDao.findById(id);
    }

    @Override
    @Transactional
    public void updatePassword(final Long userId, final String rawPassword) {
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        userDao.updatePassword(userId, hashedPassword);
    }

    @Override
    @Transactional
    public void completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword) {
        final String normalizedName = requireTrimmedNotBlank(name, "name");
        final String normalizedSurname = requireTrimmedNotBlank(surname, "surname");
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        userDao.updateProfile(userId, normalizedName, normalizedSurname, hashedPassword);
    }

    private String requireTrimmedNotBlank(final String raw, final String field) {
        if (raw == null) {
            throw new InvalidUserException(field + " is required");
        }
        final String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidUserException(field + " is required");
        }
        return trimmed;
    }

    private String normalizeEmail(final String email) {
        final String trimmed = requireTrimmedNotBlank(email, "email");
        return trimmed.toLowerCase(java.util.Locale.ROOT);
    }
}
