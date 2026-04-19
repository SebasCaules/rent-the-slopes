package ar.edu.itba.paw.services;

import java.util.Optional;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.exception.InvalidUserException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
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
    public User createUser(final String name, final String surname, final String email, final String rawPassword, final Long profilePictureId) {
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        return userDao.createUser(name, surname, email, hashedPassword, profilePictureId);
    }

    @Override
    public Optional<User> findByEmail(final String email) {
        return userDao.findByEmail(email);
    }

    @Override
    public Optional<User> findById(final Long id) {
        return userDao.findById(id);
    }

    @Override
    public void updatePassword(final Long userId, final String rawPassword) {
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        userDao.updatePassword(userId, hashedPassword);
    }

    @Override
    public void completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword) {
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        userDao.updateProfile(userId, name, surname, hashedPassword);
    }
}
