package ar.edu.itba.paw.persistence;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.UserRole;

public interface UserDao { // Sebas

    User createUser(String name, String surname, String email, String hashedPassword);

    /** Creates a stub user invited as ADMIN by email only. No password, no name/surname, not verified.
     *  The invitee completes registration later via the public register form. */
    User createInvitedAdmin(String email);

    Optional<User> findByEmail(final String email);

    Optional<User> findById(final Long id);

    /** Batch lookup. Returns the users whose ids are in the given collection. Avoids N+1 in
     *  callers that need to map a list of foreign keys to user data. */
    List<User> findByIds(final Collection<Long> ids);

    /** Paginated search by email/name/surname (LIKE, case-insensitive). A null/blank query lists everyone. */
    Page<User> searchPaginated(String query, int pageNumber, int pageSize);

    void updatePassword(final Long userId, final String hashedPassword);

    void updateProfile(final Long userId, final String name, final String surname, final String hashedPassword);

    void updateName(final Long userId, final String name);

    void updateSurname(final Long userId, final String surname);

    void updateAddress(final Long userId, final String address);

    void updateAvailability(final Long userId, final LocalTime availabilityFrom, final LocalTime availabilityTo);

    void updateProfilePicture(final Long userId, final Image profilePicture);

    void markVerified(Long userId);

    // --- Verification token ---
    void setVerificationToken(Long userId, String token, LocalDateTime expiresAt, LocalDateTime issuedAt);

    Optional<User> findByVerificationToken(String token);

    Optional<LocalDateTime> findVerificationTokenIssuedAt(Long userId);

    void clearVerificationToken(Long userId);

    // --- Reset token ---
    void setResetToken(Long userId, String token, LocalDateTime expiresAt);

    Optional<User> findByResetToken(String token);

    void clearResetToken(Long userId);

    // --- Preferred language ---
    void updatePreferredLanguage(Long userId, String bcp47Tag);

    // --- CBU ---
    void updateCbu(Long userId, String cbu);

    // --- Role (single role per user, stored in users.role) ---
    void updateRole(Long userId, UserRole role);

    /** Returns the ids of all users with the given role, ordered by id ASC. */
    List<Long> findIdsByRole(UserRole role);
}
