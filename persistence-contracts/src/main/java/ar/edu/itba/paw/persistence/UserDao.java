package ar.edu.itba.paw.persistence;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.DeactivationSource;
import ar.edu.itba.paw.models.enums.UserRole;

public interface UserDao { // Sebas

    User createUser(String name, String surname, String email, String hashedPassword);

    /** Creates a stub user invited to become ADMIN. Persisted with {@code role=USER} and the
     *  invite token + expiration; promotion to ADMIN happens only when the invitee accepts the
     *  invitation via the token, NOT when they hit the public register form (#20 security fix). */
    User createInvitedAdmin(String email, String inviteToken, LocalDateTime expiresAt);

    /** Look up the pending admin-invite stub by its token; only returns if the token is still within its expiration window. */
    Optional<User> findByAdminInviteToken(String token);

    /** Refreshes the admin-invite token + expiration on an existing stub user (re-invite of the same
     *  email). The new token invalidates the previous one. Returns the updated user, or {@code null}
     *  if no user has that id. */
    User refreshAdminInvite(Long userId, String inviteToken, LocalDateTime expiresAt);

    /** Clear the admin invite token + expiration after the invite has been consumed (single-use). */
    User consumeAdminInvite(Long userId);

    Optional<User> findByEmail(final String email);

    Optional<User> findById(final Long id);

    /** True iff a user with the given id exists. Lightweight existence check (SELECT 1) that avoids
     *  loading the full entity when callers only need to assert presence. */
    boolean existsById(final Long id);

    /** Batch lookup. Returns the users whose ids are in the given collection. Avoids N+1 in
     *  callers that need to map a list of foreign keys to user data. */
    List<User> findByIds(final Collection<Long> ids);

    /** Bulk-fetches the profile picture id for each given user. Returns userId → pictureId only
     *  for users that have a profile picture; users without a picture are absent from the map. */
    Map<Long, Long> findProfilePictureIdsByUserIds(final Collection<Long> userIds);

    /** Paginated search by email/name/surname (LIKE, case-insensitive). A null/blank query lists everyone. */
    Page<User> searchPaginated(String query, int pageNumber, int pageSize);

    User updatePassword(final Long userId, final String hashedPassword);

    void updateProfile(final Long userId, final String name, final String surname, final String hashedPassword);

    User updateName(final Long userId, final String name);

    User updateSurname(final Long userId, final String surname);

    User updateAddress(final Long userId, final String address);

    User updateAvailability(final Long userId, final LocalTime availabilityFrom, final LocalTime availabilityTo);

    User updateProfilePicture(final Long userId, final Image profilePicture);

    User markVerified(Long userId);

    // --- Verification token ---
    User setVerificationToken(Long userId, String token, LocalDateTime expiresAt, LocalDateTime issuedAt);

    Optional<User> findByVerificationToken(String token);

    Optional<LocalDateTime> findVerificationTokenIssuedAt(Long userId);

    void clearVerificationToken(Long userId);

    // --- Reset token ---
    User setResetToken(Long userId, String token, LocalDateTime expiresAt);

    Optional<User> findByResetToken(String token);

    User clearResetToken(Long userId);

    // --- Preferred language ---
    User updatePreferredLanguage(Long userId, String bcp47Tag);

    // --- CBU ---
    User updateCbu(Long userId, String cbu);

    // --- Role (single role per user, stored in users.role) ---
    void updateRole(Long userId, UserRole role);

    /** Returns the ids of all users with the given role, ordered by id ASC. */
    List<Long> findIdsByRole(UserRole role);

    /** Returns enabled users with the given role, ordered by id ASC. */
    List<User> findEnabledByRole(UserRole role);

    /** Returns enabled users with the given role excluding {@code excludeUserId}, ordered by id ASC. */
    List<User> findEnabledByRoleExcept(UserRole role, Long excludeUserId);

    // --- Deactivation ---
    /**
     * Toggles the deactivation state of a user. When {@code enabled == false}, all metadata fields
     * (timestamp, acting user, reason and source) are recorded; when {@code enabled == true} the
     * metadata is cleared. {@code deactivationSource} is {@code SELF} for self-service soft delete
     * and {@code ADMIN} for administrative deactivation; ignored on reactivation.
     */
    User updateDeactivation(Long userId, boolean enabled, LocalDateTime deactivatedAt,
                            Long deactivatedByUserId, String deactivationReason,
                            DeactivationSource deactivationSource);
}
