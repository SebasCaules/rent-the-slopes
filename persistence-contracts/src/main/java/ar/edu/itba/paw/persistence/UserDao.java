package ar.edu.itba.paw.persistence;

import java.util.Optional;
import java.util.UUID;

import ar.edu.itba.paw.models.User;

public interface UserDao {

    public User createUser(String name, String surname, String username, String email, String password, UUID profilePictureId);

    Optional<User> findByEmail(final String email);

    Optional<User> findById(final UUID id);
}
