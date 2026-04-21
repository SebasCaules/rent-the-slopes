package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;

import java.time.LocalTime;
import java.util.Optional;

public interface UserService {
    User createUser(final String name, final String surname, final String email, final String rawPassword, final Long profilePictureId);
    Optional<User> findByEmail(final String email);
    Optional<User> findById(final Long id);
    void updatePassword(final Long userId, final String rawPassword);
    void completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword);

    boolean verifyPassword(final String email, final String rawPassword);

    void changePassword(final Long userId, final String newRawPassword);

    void updateName(final Long userId, final String name);

    void updateSurname(final Long userId, final String surname);

    void updateAddress(final Long userId, final String address);

    void updateAvailability(final Long userId, final LocalTime availabilityTime);

    Long updateProfilePicture(final Long userId, final byte[] imageBytes);
}
