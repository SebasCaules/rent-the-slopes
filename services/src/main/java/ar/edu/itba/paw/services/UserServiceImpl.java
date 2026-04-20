package ar.edu.itba.paw.services;

import java.time.LocalTime;
import java.util.Optional;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.exception.InvalidUserException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ar.edu.itba.paw.persistence.ImageDao;
import ar.edu.itba.paw.persistence.UserDao;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class UserServiceImpl implements UserService {

    private final UserDao userDao;
    private final ImageDao imageDao;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UserServiceImpl(final UserDao userDao, final ImageDao imageDao, final PasswordEncoder passwordEncoder) {
        this.userDao = userDao;
        this.imageDao = imageDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public User createUser(final String name, final String surname, final String email, final String rawPassword, final Long profilePictureId) {
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        return userDao.createUser(name, surname, email, hashedPassword, profilePictureId);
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
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        userDao.updateProfile(userId, name, surname, hashedPassword);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean verifyPassword(final String email, final String rawPassword) {
        if (email == null || rawPassword == null) {
            return false;
        }
        return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
                .map(u -> u.getPassword() != null && passwordEncoder.matches(rawPassword, u.getPassword()))
                .orElse(false);
    }

    @Override
    @Transactional
    public void changePassword(final Long userId, final String newRawPassword) {
        userDao.updatePassword(userId, passwordEncoder.encode(newRawPassword));
    }

    @Override
    @Transactional
    public void updateName(final Long userId, final String name) {
        userDao.updateName(userId, requireTrimmedNotBlank(name, "name"));
    }

    @Override
    @Transactional
    public void updateSurname(final Long userId, final String surname) {
        userDao.updateSurname(userId, requireTrimmedNotBlank(surname, "surname"));
    }

    @Override
    @Transactional
    public void updateAddress(final Long userId, final String address) {
        final String normalized;
        if (address == null) {
            normalized = null;
        } else {
            final String trimmed = address.trim();
            normalized = trimmed.isEmpty() ? null : trimmed;
        }
        userDao.updateAddress(userId, normalized);
    }

    @Override
    @Transactional
    public void updateAvailability(final Long userId, final LocalTime availabilityTime) {
        userDao.updateAvailability(userId, availabilityTime);
    }

    @Override
    @Transactional
    public Long updateProfilePicture(final Long userId, final byte[] imageBytes) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new InvalidUserException("profile picture is required");
        }
        final Image image = imageDao.createImage(imageBytes);
        userDao.updateProfilePicture(userId, image.getId());
        return image.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean verifyPassword(final String email, final String rawPassword) {
        if (email == null || rawPassword == null) {
            return false;
        }
        return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
                .map(u -> u.getPassword() != null && passwordEncoder.matches(rawPassword, u.getPassword()))
                .orElse(false);
    }

    @Override
    @Transactional
    public void changePassword(final Long userId, final String newRawPassword) {
        userDao.updatePassword(userId, passwordEncoder.encode(newRawPassword));
    }

    @Override
    @Transactional
    public void updateName(final Long userId, final String name) {
        userDao.updateName(userId, requireTrimmedNotBlank(name, "name"));
    }

    @Override
    @Transactional
    public void updateSurname(final Long userId, final String surname) {
        userDao.updateSurname(userId, requireTrimmedNotBlank(surname, "surname"));
    }

    @Override
    @Transactional
    public void updateAddress(final Long userId, final String address) {
        final String normalized;
        if (address == null) {
            normalized = null;
        } else {
            final String trimmed = address.trim();
            normalized = trimmed.isEmpty() ? null : trimmed;
        }
        userDao.updateAddress(userId, normalized);
    }

    @Override
    @Transactional
    public void updateAvailability(final Long userId, final LocalTime availabilityTime) {
        userDao.updateAvailability(userId, availabilityTime);
    }

    @Override
    @Transactional
    public Long updateProfilePicture(final Long userId, final byte[] imageBytes) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new InvalidUserException("profile picture is required");
        }
        final Image image = imageDao.createImage(imageBytes);
        userDao.updateProfilePicture(userId, image.getId());
        return image.getId();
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
