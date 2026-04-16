package ar.edu.itba.paw.persistence;

import java.util.Optional;

import ar.edu.itba.paw.models.User;

public interface UserDao {

    public User createUser(String name, String surname, String email, String password, Long profilePictureId);

    Optional<User> findByEmail(final String email);

    Optional<User> findById(final Long id);

    void updatePassword(final Long userId, final String password);

    void updateProfile(final Long userId, final String name, final String surname, final String password);
}
