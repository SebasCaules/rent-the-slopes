package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

import java.util.Optional;

public interface UserService {
    public User createUser(final String email, final String password, final String username);
    public Optional<User> findByEmail(final String email);
    public Optional<User> findById(final Long id);
}
