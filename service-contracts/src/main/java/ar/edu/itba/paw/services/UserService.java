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

    /** H-55: single-pass credential check — one DB lookup that returns the user iff the raw password
     *  matches (vs findByEmail + verifyPassword, which each hit the DB). Empty when the email is
     *  unknown OR the password is wrong; callers must not distinguish the two (anti-enumeration). */
    Optional<User> findByEmailAndPassword(final String email, final String rawPassword);

    Optional<User> findById(final Long id);

    List<User> findByIds(Collection<Long> ids);
    Map<Long, User> findAsMapByIds(Collection<Long> ids);

    /** Bulk-fetches the profile picture id for each given user. Returns userId → pictureId only
     *  for users that have a profile picture; users without one are absent. Used to render
     *  avatars in admin lists without N+1 lazy loads of the User → Image relationship. */
    Map<Long, Long> findProfilePictureIdsByUserIds(Collection<Long> userIds);
    Page<User> searchPaginated(String query, int pageNumber);
    User updatePassword(final Long userId, final String rawPassword);
    /** Completes a guest account's registration: hashes the raw password and stores name/surname/password.
     *  Returns the updated User so callers (and tests) can assert the observable result. */
    User completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword);

    /** {@code adminInviteToken} is non-null only when the registration is the acceptance of an
     *  admin invite (#20). The service validates the token, completes registration, promotes the
     *  stub to ADMIN, and consumes the token in a single transaction. */
    User registerOrLinkGuest(String name, String surname, String email, String rawPassword,
                             String identityChoice, String adminInviteToken);

    /**
     * Complete a user registration and return the appropriate outcome.
     * Handles setting preferred language and issuing verification tokens if needed.
     */
    RegistrationOutcome completeRegistration(String name, String surname, String email, String rawPassword,
                                            String identityChoice, String adminInviteToken, String preferredLanguage);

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
     *  Throws ConflictException (409) if the actor tries to demote themselves or if doing so would
     *  leave the system without admins — both are state conflicts, not authorization failures. */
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

    // --- Self-service deactivation (PAW20-219) ---

    /**
     * Self-service soft delete: the user deactivates their own account. Sets enabled=false,
     * deactivation_source=SELF, deactivated_at=now and deactivated_by=self. The account can be
     * recovered via {@link #selfReactivate}.
     *
     * @param hasActiveRents whether the user still has rents in flight (as renter or provider);
     *        supplied by the caller (which already queries it) so this service keeps no RentService
     *        dependency — the rule itself (reject when true) is still enforced here
     * @throws ResourceNotFoundException if the user does not exist
     * @throws ConflictException if the user is already deactivated, or if {@code hasActiveRents}
     *         is true — they must resolve those first (rule C1)
     */
    User selfDeactivate(Long userId, String reason, boolean hasActiveRents);

    /**
     * Recovers a self-deactivated account by re-authenticating with the user's email + password.
     * Only accounts with {@code deactivation_source == SELF} are recoverable this way; an admin
     * ban requires admin intervention.
     *
     * @throws ResourceNotFoundException if the email does not map to any user
     * @throws ConflictException if the account is already enabled
     * @throws ForbiddenException if the password is wrong or the deactivation was administrative
     */
    User selfReactivate(String email, String rawPassword);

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
