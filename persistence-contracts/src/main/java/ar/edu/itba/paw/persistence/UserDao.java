package ar.edu.itba.paw.persistence;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

import ar.edu.itba.paw.models.User;

public interface UserDao {

    User createUser(String name, String surname, String email, String hashedPassword, Long profilePictureId);

    Optional<User> findByEmail(final String email);

    Optional<User> findById(final Long id);

    void updatePassword(final Long userId, final String hashedPassword);

    void updateProfile(final Long userId, final String name, final String surname, final String hashedPassword);

    void updateName(final Long userId, final String name);

    void updateSurname(final Long userId, final String surname);

    void updateAddress(final Long userId, final String address);

    void updateAvailability(final Long userId, final LocalTime availabilityTime);

    void updateProfilePicture(final Long userId, final Long profilePictureId);

    void markVerified(long userId);

    // --- Verification token ---
    void setVerificationToken(long userId, String token, LocalDateTime expiresAt, LocalDateTime issuedAt);

    Optional<User> findByVerificationToken(String token);

    Optional<LocalDateTime> findVerificationTokenIssuedAt(long userId);

    void clearVerificationToken(long userId);

    // --- Reset token ---
    void setResetToken(long userId, String token, LocalDateTime expiresAt);

    Optional<User> findByResetToken(String token);

    void clearResetToken(long userId);

    // --- Preferred language ---
    void updatePreferredLanguage(long userId, String bcp47Tag);

    // --- CBU ---
    void updateCbu(Long userId, String cbu);
}
