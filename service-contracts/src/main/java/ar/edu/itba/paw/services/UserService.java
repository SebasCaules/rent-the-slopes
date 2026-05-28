package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.PublishPrerequisite;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface UserService {
    User createUser(final String name, final String surname, final String email, final String rawPassword);
    Optional<User> findByEmail(final String email);
    Optional<User> findById(final Long id);
    List<User> findByIds(Collection<Long> ids);
    Map<Long, User> findAsMapByIds(Collection<Long> ids);

    /** Bulk-fetches the profile picture id for each given user. Returns userId → pictureId only
     *  for users that have a profile picture; users without one are absent. Used to render
     *  avatars in admin lists without N+1 lazy loads of the User → Image relationship. */
    Map<Long, Long> findProfilePictureIdsByUserIds(Collection<Long> userIds);
    Page<User> searchPaginated(String query, int pageNumber);
    User updatePassword(final Long userId, final String rawPassword);
    void completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword);

    /** {@code adminInviteToken} is non-null only when the registration is the acceptance of an
     *  admin invite (#20). The service validates the token, completes registration, promotes the
     *  stub to ADMIN, and consumes the token in a single transaction. */
    User registerOrLinkGuest(String name, String surname, String email, String rawPassword,
                             String identityChoice, String adminInviteToken);

    boolean verifyPassword(final String email, final String rawPassword);

    User changePassword(final Long userId, final String newRawPassword);

    User updateName(final Long userId, final String name);

    User updateSurname(final Long userId, final String surname);

    User updateAddress(final Long userId, final String address);

    User updateAvailability(final Long userId, final LocalTime availabilityFrom, final LocalTime availabilityTo);

    Long updateProfilePicture(final Long userId, final byte[] imageBytes);

    User updatePreferredLanguage(Long userId, String bcp47Tag);

    User updateCbu(Long userId, String cbu);

    /** Returns the publishing prerequisites the user has not yet completed (address, availability window,
     *  CBU). Empty set means the user is ready to publish. Drives the publish-gate UX in the webapp. */
    Set<PublishPrerequisite> getMissingPublishPrerequisites(User user);

    // Verification token operations (delegated to UserDao to keep single ownership of users table)
    User setVerificationToken(Long userId, String token, LocalDateTime expiresAt, LocalDateTime issuedAt);
    Optional<LocalDateTime> findVerificationTokenIssuedAt(Long userId);
    Optional<User> findByVerificationToken(String token);
    User markVerified(Long userId);

    // Password reset token operations
    User setResetToken(Long userId, String token, LocalDateTime expiresAt);
    Optional<User> findByResetToken(String token);
    User clearResetToken(Long userId);

    // --- Role operations (single role per user, stored in users.role) ---

    /** Promotes targetUserId to admin. actorUserId identifies who performed the action (for audit logs).
     *  Use 0 for system-initiated promotions (e.g. AdminBootstrap).
     *  Returns true if it was newly promoted, false if already admin. */
    boolean promoteToAdmin(Long actorUserId, Long targetUserId);

    /** Removes ROLE_ADMIN from targetUserId. Returns true if removed, false if the user wasn't admin.
     *  Throws ForbiddenException if the actor tries to demote themselves or if doing so would
     *  leave the system without admins. */
    boolean demoteFromAdmin(Long actingUserId, Long targetUserId);

    boolean isAdmin(Long userId);

    List<Long> findAdminUserIds();

    /** Returns enabled admin users. */
    List<User> findAdmins();

    /** Returns enabled admin users excluding the user with id {@code excludeUserId}. If {@code excludeUserId}
     *  is null, behaves like {@link #findAdmins()}. */
    List<User> findAdminsExcept(Long excludeUserId);

    // --- Deactivation (admin-only) ---

    /** Deactivates the target user. Sets enabled=false, persists timestamp + actor + reason.
     *  Throws ForbiddenException if actor tries to deactivate themselves.
     *  Throws ConflictException if the target user is already deactivated.
     *  Returns the updated User. */
    User deactivateUser(Long actorAdminId, Long targetUserId, String reason);

    /** Re-enables a previously deactivated user. Throws ConflictException if user is already enabled.
     *  Returns the updated User. */
    User reactivateUser(Long actorAdminId, Long targetUserId);

    /** Invites a user as admin by email. If the email already maps to a user, promotes them (idempotent
     *  if they are already admin). If the email is unknown, creates a stub admin user with no password
     *  and sends an invite mail (in {@code inviteLocale}) with a link to complete registration.
     *
     *  {@code inviteLocale} is the locale chosen for the invitation email when a brand-new stub user is
     *  created (since the invitee has no {@code preferredLanguage} yet). Pass the current request locale. */
    AdminInviteResult inviteAdmin(Long actorUserId, String email, java.util.Locale inviteLocale);

    /** Completes the registration of an admin-invite stub user (created via {@link #inviteAdmin}).
     *  Validates the token, fills name/surname/password, marks verified, promotes to ADMIN,
     *  and consumes the token (single-use). Throws InvalidAdminInviteTokenException if the token
     *  is unknown or expired. Returns the fully-promoted User so callers can autologin (#20). */
}
