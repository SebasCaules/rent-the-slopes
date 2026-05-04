package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserService {
    User createUser(final String name, final String surname, final String email, final String rawPassword, final Long profilePictureId);
    Optional<User> findByEmail(final String email);
    Optional<User> findById(final Long id);
    List<User> findByIds(Collection<Long> ids);
    Page<User> searchPaginated(String query, int pageNumber);
    void updatePassword(final Long userId, final String rawPassword);
    void completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword);

    User registerOrLinkGuest(String name, String surname, String email, String rawPassword, String identityChoice);

    boolean verifyPassword(final String email, final String rawPassword);

    User changePassword(final Long userId, final String newRawPassword);

    User updateName(final Long userId, final String name);

    User updateSurname(final Long userId, final String surname);

    User updateAddress(final Long userId, final String address);

    User updateAvailability(final Long userId, final LocalTime availabilityFrom, final LocalTime availabilityTo);

    Long updateProfilePicture(final Long userId, final byte[] imageBytes);

    void updatePreferredLanguage(long userId, String bcp47Tag);

    void updateCbu(Long userId, String cbu);

    // Verification token operations (delegated to UserDao to keep single ownership of users table)
    void setVerificationToken(long userId, String token, LocalDateTime expiresAt, LocalDateTime issuedAt);
    Optional<LocalDateTime> findVerificationTokenIssuedAt(long userId);
    Optional<User> findByVerificationToken(String token);
    void markVerified(long userId);

    // Password reset token operations
    void setResetToken(long userId, String token, LocalDateTime expiresAt);
    Optional<User> findByResetToken(String token);
    void clearResetToken(long userId);

    // --- Role operations (single role per user, stored in users.role) ---

    /** Promotes targetUserId to admin. actorUserId identifies who performed the action (for audit logs).
     *  Use 0 for system-initiated promotions (e.g. AdminBootstrap).
     *  Returns true if it was newly promoted, false if already admin. */
    boolean promoteToAdmin(long actorUserId, long targetUserId);

    /** Removes ROLE_ADMIN from targetUserId. Returns true if removed, false if the user wasn't admin.
     *  Throws ForbiddenException if the actor tries to demote themselves or if doing so would
     *  leave the system without admins. */
    boolean demoteFromAdmin(long actingUserId, long targetUserId);

    boolean isAdmin(long userId);

    List<Long> findAdminUserIds();
}
