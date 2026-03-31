package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

import java.util.Optional;
import java.util.UUID;

public interface UserService {
    public User createUser(final String name, final String surname, final String username, final String email, final String password, final UUID ProfilePictureId);
    public Optional<User> findByEmail(final String email);
    public Optional<User> findById(final UUID id);
}
