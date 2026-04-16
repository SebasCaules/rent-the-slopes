package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

import java.util.Optional;

public interface UserService {
    User createUser(final String name, final String surname, final String email, final String rawPassword, final Long profilePictureId);
    Optional<User> findByEmail(final String email);
    Optional<User> findById(final Long id);
    void updatePassword(final Long userId, final String rawPassword);
    void completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword);
}
