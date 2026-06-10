package ar.edu.itba.paw.services;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;
import ar.edu.itba.paw.models.enums.DeactivationSource;
import ar.edu.itba.paw.models.enums.IdentityChoice;
import ar.edu.itba.paw.models.enums.PublishPrerequisite;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.IdentityConflictException;
import ar.edu.itba.paw.services.exceptions.InvalidAdminInviteTokenException;
import ar.edu.itba.paw.services.exceptions.InvalidUserException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.util.LocaleUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ar.edu.itba.paw.persistence.UserDao;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class UserServiceImpl implements UserService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserServiceImpl.class);

    private static final int USERS_SEARCH_PAGE_SIZE = 20;
    private static final int ADMIN_INVITE_TTL_DAYS = 7;

    private final UserDao userDao;
    private final ImageService imageService;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AdminActionService adminActionService;
    private final PickupSpotService pickupSpotService;
    private final String baseUrl;

    @Autowired
    public UserServiceImpl(final UserDao userDao, final ImageService imageService,
                           final PasswordEncoder passwordEncoder, final EmailService emailService,
                           final AdminActionService adminActionService,
                           final PickupSpotService pickupSpotService,
                           @Value("${app.base-url}") final String baseUrl) {
        this.userDao = userDao;
        this.imageService = imageService;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.adminActionService = adminActionService;
        this.pickupSpotService = pickupSpotService;
        this.baseUrl = baseUrl;
    }

    @Override
    @Transactional
    public User createUser(final String name, final String surname, final String email, final String rawPassword) {
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        // Default role ROLE_USER is set by UserJpaDao.createUser (and the SQL DEFAULT).
        final User created = userDao.createUser(name, surname, email, hashedPassword);
        LOGGER.info("User created id={} email={}", created.getId(), created.getEmail());
        return created;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<User> searchPaginated(final String query, final int pageNumber) {
        // Forward the raw page number; the DAO clamps both bounds via Pagination.clamp.
        return userDao.searchPaginated(query, pageNumber, USERS_SEARCH_PAGE_SIZE);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByEmail(final String email) {
        if (email == null) {
            return Optional.empty();
        }
        return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findById(final Long id) {
        return userDao.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> findByIds(final Collection<Long> ids) {
        return userDao.findByIds(ids);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, User> findAsMapByIds(final Collection<Long> ids) {
        return userDao.findByIds(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> findProfilePictureIdsByUserIds(final Collection<Long> userIds) {
        return userDao.findProfilePictureIdsByUserIds(userIds);
    }

    @Override
    @Transactional
    public User updatePassword(final Long userId, final String rawPassword) {
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        final User user = requireFound(userDao.updatePassword(userId, hashedPassword), userId);
        LOGGER.info("Password updated for user id={}", userId);
        return user;
    }

    @Override
    @Transactional
    public User completeGuestRegistration(final Long userId, final String name, final String surname, final String rawPassword) {
        final String hashedPassword = passwordEncoder.encode(rawPassword);
        final User user = userDao.updateProfile(userId, name, surname, hashedPassword);
        LOGGER.info("Guest registration completed for user id={}", userId);
        return user;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean verifyPassword(final String email, final String rawPassword) {
        if (email == null || rawPassword == null) {
            return false;
        }
        return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
                .map(u -> u.getPassword() != null && passwordEncoder.matches(rawPassword, u.getPassword()))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByEmailAndPassword(final String email, final String rawPassword) {
        // H-55: one lookup; return the user only when the password matches (empty otherwise). Lets the
        // reactivation validator replace findByEmail + verifyPassword (two DB hits) with a single call.
        if (email == null || rawPassword == null) {
            return Optional.empty();
        }
        return userDao.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
                .filter(u -> u.getPassword() != null && passwordEncoder.matches(rawPassword, u.getPassword()));
    }

    @Override
    @Transactional
    public User changePassword(final Long userId, final String newRawPassword) {
        final User user = requireFound(userDao.updatePassword(userId, passwordEncoder.encode(newRawPassword)), userId);
        LOGGER.info("Password changed for user id={}", userId);
        return user;
    }

    @Override
    @Transactional
    public User updateName(final Long userId, final String name) {
        final User user = requireFound(userDao.updateName(userId, requireTrimmedNotBlank(name, "name")), userId);
        LOGGER.info("Profile name updated for user id={}", userId);
        return user;
    }

    @Override
    @Transactional
    public User updateSurname(final Long userId, final String surname) {
        final User user = requireFound(userDao.updateSurname(userId, requireTrimmedNotBlank(surname, "surname")), userId);
        LOGGER.info("Profile surname updated for user id={}", userId);
        return user;
    }

    @Override
    @Transactional
    public User updateAddress(final Long userId, final String address) {
        final String normalized = normalizeNullable(address);
        final User user = requireFound(userDao.updateAddress(userId, normalized), userId);
        LOGGER.info("Address updated for user id={} cleared={}", userId, normalized == null);
        return user;
    }

    @Override
    @Transactional
    public User updateAvailability(final Long userId, final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        final User user = requireFound(userDao.updateAvailability(userId, availabilityFrom, availabilityTo), userId);
        LOGGER.info("Availability updated for user id={}", userId);
        return user;
    }

    @Override
    @Transactional
    public Long updateProfilePicture(final Long userId, final byte[] imageBytes) {
        if (imageBytes == null || imageBytes.length == 0) {
            LOGGER.warn("Profile picture rejected for user id={}: empty payload", userId);
            throw new InvalidUserException("profile picture is required");
        }
        final Image image = imageService.createImage(imageBytes);
        userDao.updateProfilePicture(userId, image);
        LOGGER.info("Profile picture updated for user id={} imageId={}", userId, image.getId());
        return image.getId();
    }

    @Override
    @Transactional
    public User updatePreferredLanguage(final Long userId, final String bcp47Tag) {
        final User user = requireFound(userDao.updatePreferredLanguage(userId, bcp47Tag), userId);
        LOGGER.info("Preferred language updated for user id={} lang={}", userId, bcp47Tag);
        return user;
    }

    @Override
    @Transactional
    public User updateCbu(final Long userId, final String cbu) {
        final String normalized = normalizeNullable(cbu);
        final User user = requireFound(userDao.updateCbu(userId, normalized), userId);
        LOGGER.info("CBU updated for user id={} cleared={}", userId, normalized == null);
        return user;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<PublishPrerequisite> getMissingPublishPrerequisites(final User user) {
        if (user == null) {
            return EnumSet.allOf(PublishPrerequisite.class);
        }
        final Set<PublishPrerequisite> missing = EnumSet.noneOf(PublishPrerequisite.class);
        if (!pickupSpotService.userHasAnySpot(user.getId())) {
            missing.add(PublishPrerequisite.PICKUP_SPOTS);
        }
        // CBU is no longer a publish prerequisite: payment methods are chosen per-product, and a CBU is
        // only required when a product offers bank transfer (enforced by the publish/edit form validator).
        return missing;
    }

    @Override
    @Transactional
    public User registerOrLinkGuest(final String name, final String surname, final String email,
                                    final String rawPassword, final String identityChoice,
                                    final String adminInviteToken) {
        final String trimmedName = name == null ? "" : name.trim();
        final String trimmedSurname = surname == null ? "" : surname.trim();

        // Admin-invite acceptance is token-authoritative: the account to promote is the one bound
        // to the (single-use) token, never the email field. The email travels publicly in the
        // invite link, so it is not a secret and must not decide the outcome — resolving by token
        // closes the bug where editing the email registered a plain user and dropped the invite.
        if (adminInviteToken != null && !adminInviteToken.isEmpty()) {
            return acceptAdminInviteByToken(adminInviteToken, trimmedName, trimmedSurname, rawPassword);
        }

        final Optional<User> existing = findByEmail(email);
        if (existing.isEmpty()) {
            return createUser(trimmedName, trimmedSurname, email, rawPassword);
        }

        final User user = existing.get();
        if (user.isInvitedAsAdmin()) {
            // An admin-invite stub can only be claimed through the invite link (which carries the
            // token). Reaching here means the invited email was submitted with no token — reject.
            // The @NewUser validator normally catches this first with a friendlier inline message;
            // this is defense in depth.
            LOGGER.warn("Admin-invite stub email submitted without token userId={}", user.getId());
            throw new InvalidAdminInviteTokenException();
        }
        return linkExistingGuest(user, trimmedName, trimmedSurname, rawPassword, identityChoice);
    }

    /**
     * Completes registration for an admin-invite stub resolved by its single-use token: copies the
     * user's name/password, marks the account verified, promotes to ADMIN and consumes the invite.
     * The token is the only secret (the email is public in the invite link), so it alone identifies
     * the account — the submitted email is irrelevant. An unknown, already-consumed or expired token
     * is a hard reject.
     */
    private User acceptAdminInviteByToken(final String adminInviteToken, final String trimmedName,
                                          final String trimmedSurname, final String rawPassword) {
        final User user = userDao.findByAdminInviteToken(adminInviteToken)
                .orElseThrow(InvalidAdminInviteTokenException::new);
        if (!user.isInvitedAsAdmin()
                || user.getAdminInviteExpiresAt() == null
                || !user.getAdminInviteExpiresAt().isAfter(LocalDateTime.now())) {
            LOGGER.warn("Rejected admin-invite registration userId={} (token consumed or expired)", user.getId());
            throw new InvalidAdminInviteTokenException();
        }
        completeGuestRegistration(user.getId(), trimmedName, trimmedSurname, rawPassword);
        userDao.markVerified(user.getId());
        userDao.updateRole(user.getId(), UserRole.ADMIN);
        userDao.consumeAdminInvite(user.getId());
        final User promoted = userDao.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("user " + user.getId() + " not found"));
        LOGGER.info("Admin invite accepted via token userId={}", promoted.getId());
        return promoted;
    }

    /**
     * Links an existing guest account (previously created by a host to invite a renter) to a real
     * registration. If the submitted name differs from the stored one, the form must include an
     * explicit identity choice; otherwise the registration is rejected.
     */
    private User linkExistingGuest(final User user, final String trimmedName, final String trimmedSurname,
                                   final String rawPassword, final String identityChoice) {
        final boolean nameDiffers = !trimmedName.equals(user.getName()) || !trimmedSurname.equals(user.getSurname());

        if (nameDiffers && (identityChoice == null || identityChoice.isEmpty())) {
            LOGGER.info("Guest registration identity conflict for user id={}", user.getId());
            throw new IdentityConflictException(user.getName(), user.getSurname(), trimmedName, trimmedSurname);
        }

        final String finalName;
        final String finalSurname;
        if (!nameDiffers || IdentityChoice.EXISTING.getValue().equals(identityChoice)) {
            finalName = user.getName();
            finalSurname = user.getSurname();
        } else {
            finalName = trimmedName;
            finalSurname = trimmedSurname;
        }

        completeGuestRegistration(user.getId(), finalName, finalSurname, rawPassword);
        final User completed = requireFound(userDao.markVerified(user.getId()), user.getId());
        LOGGER.info("Guest user linked and verified id={} email={}", completed.getId(), completed.getEmail());
        return completed;
    }

    @Override
    @Transactional
    public User setVerificationToken(final Long userId, final String token,
                                     final LocalDateTime expiresAt, final LocalDateTime issuedAt) {
        return requireFound(userDao.setVerificationToken(userId, token, expiresAt, issuedAt), userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LocalDateTime> findVerificationTokenIssuedAt(final Long userId) {
        return userDao.findVerificationTokenIssuedAt(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByVerificationToken(final String token) {
        return userDao.findByVerificationToken(token);
    }

    @Override
    @Transactional
    public User markVerified(final Long userId) {
        return requireFound(userDao.markVerified(userId), userId);
    }

    @Override
    @Transactional
    public User setResetToken(final Long userId, final String token, final LocalDateTime expiresAt) {
        return requireFound(userDao.setResetToken(userId, token, expiresAt), userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByResetToken(final String token) {
        return userDao.findByResetToken(token);
    }

    @Override
    @Transactional
    public User clearResetToken(final Long userId) {
        return requireFound(userDao.clearResetToken(userId), userId);
    }

    @Override
    @Transactional
    public boolean promoteToAdmin(final Long actorUserId, final Long targetUserId) {
        final User user = userDao.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
        // R5 guard (M-PROMO1): never promote a disabled account. Defense in depth — catches the direct
        // POST /admin/users/{id}/promote endpoint; inviteAdmin already guards earlier with a friendlier flow.
        if (!user.isEnabled()) {
            LOGGER.warn("Admin action rejected actor={} action=PROMOTE target={} reason=user-disabled",
                    actorUserId, targetUserId);
            throw new ConflictException("Cannot promote a disabled user");
        }
        if (user.getRole() == UserRole.ADMIN) {
            return false;
        }
        userDao.updateRole(targetUserId, UserRole.ADMIN);
        LOGGER.info("Admin action actor={} action=PROMOTE target={}", actorUserId, targetUserId);
        if (actorUserId != null && actorUserId > 0L) {
            adminActionService.log(actorUserId, AdminActionType.USER_PROMOTED,
                    AdminActionTargetType.USER, targetUserId, null);
        }
        emailService.sendAdminPromoted(user.getId(), LocaleUtils.fromLanguageTag(user.getPreferredLanguage()));
        return true;
    }

    @Override
    @Transactional
    public boolean demoteFromAdmin(final Long actingUserId, final Long targetUserId) {
        if (actingUserId.equals(targetUserId)) {
            LOGGER.warn("Admin action rejected actor={} action=DEMOTE target={} reason=self-demote", actingUserId, targetUserId);
            // Not an authorization failure (the actor IS an admin) but a state-rule conflict → 409, not 403.
            throw new ConflictException("Admins cannot demote themselves");
        }
        final List<Long> currentAdmins = userDao.findIdsByRole(UserRole.ADMIN);
        if (currentAdmins.size() <= 1 && currentAdmins.contains(targetUserId)) {
            LOGGER.warn("Admin action rejected actor={} action=DEMOTE target={} reason=last-admin", actingUserId, targetUserId);
            // Leaving the system with zero admins is a state conflict, not an authorization failure → 409.
            throw new ConflictException("Cannot remove the last admin");
        }
        if (!currentAdmins.contains(targetUserId)) {
            return false;
        }
        userDao.updateRole(targetUserId, UserRole.USER);
        LOGGER.info("Admin action actor={} action=DEMOTE target={}", actingUserId, targetUserId);
        adminActionService.log(actingUserId, AdminActionType.USER_DEMOTED,
                AdminActionTargetType.USER, targetUserId, null);
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAdmin(final Long userId) {
        return userDao.findById(userId)
                .map(u -> u.getRole() == UserRole.ADMIN)
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findAdminUserIds() {
        return userDao.findIdsByRole(UserRole.ADMIN);
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> findAdmins() {
        return userDao.findEnabledByRole(UserRole.ADMIN);
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> findAdminsExcept(final Long excludeUserId) {
        return userDao.findEnabledByRoleExcept(UserRole.ADMIN, excludeUserId);
    }

    @Override
    @Transactional
    public User deactivateUser(final Long actorAdminId, final Long targetUserId, final String reason) {
        if (actorAdminId == null || targetUserId == null) {
            throw new InvalidUserException("actorAdminId and targetUserId are required");
        }
        if (actorAdminId.equals(targetUserId)) {
            LOGGER.warn("Admin action rejected actor={} action=DEACTIVATE target={} reason=self-deactivate",
                    actorAdminId, targetUserId);
            throw new ForbiddenException("Admins cannot deactivate themselves");
        }
        final User target = userDao.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
        if (!target.isEnabled()) {
            LOGGER.warn("Admin action rejected actor={} action=DEACTIVATE target={} reason=already-deactivated",
                    actorAdminId, targetUserId);
            throw new ConflictException("User " + targetUserId + " is already deactivated");
        }
        final String normalizedReason = normalizeNullable(reason);
        final User updated = userDao.updateDeactivation(
                targetUserId, false, LocalDateTime.now(), actorAdminId, normalizedReason,
                DeactivationSource.ADMIN);
        final int reasonLength = normalizedReason == null ? 0 : normalizedReason.length();
        LOGGER.info("User deactivated targetUserId={} byAdminId={} reasonLength={}",
                targetUserId, actorAdminId, reasonLength);
        adminActionService.log(actorAdminId, AdminActionType.USER_DEACTIVATED,
                AdminActionTargetType.USER, targetUserId, normalizedReason);
        emailService.sendAccountDeactivatedByAdmin(
                target.getEmail(), target.getName(), normalizedReason,
                LocaleUtils.fromLanguageTag(target.getPreferredLanguage()));
        return requireFound(updated, targetUserId);
    }

    @Override
    @Transactional
    public User reactivateUser(final Long actorAdminId, final Long targetUserId) {
        if (actorAdminId == null || targetUserId == null) {
            throw new InvalidUserException("actorAdminId and targetUserId are required");
        }
        final User target = userDao.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
        if (target.isEnabled()) {
            LOGGER.warn("Admin action rejected actor={} action=REACTIVATE target={} reason=already-enabled",
                    actorAdminId, targetUserId);
            throw new ConflictException("User " + targetUserId + " is already enabled");
        }
        final User updated = userDao.updateDeactivation(targetUserId, true, null, null, null, null);
        LOGGER.info("User reactivated targetUserId={} byAdminId={}", targetUserId, actorAdminId);
        adminActionService.log(actorAdminId, AdminActionType.USER_REACTIVATED,
                AdminActionTargetType.USER, targetUserId, null);
        emailService.sendAccountReactivatedByAdmin(
                target.getEmail(), target.getName(),
                LocaleUtils.fromLanguageTag(target.getPreferredLanguage()));
        return requireFound(updated, targetUserId);
    }

    @Override
    @Transactional
    public User selfDeactivate(final Long userId, final String reason, final boolean hasActiveRents) {
        if (userId == null) {
            throw new InvalidUserException("userId is required");
        }
        final User user = userDao.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("user " + userId + " not found"));
        if (!user.isEnabled()) {
            LOGGER.warn("Self-deactivation rejected userId={} reason=already-deactivated", userId);
            throw new ConflictException("User " + userId + " is already deactivated");
        }
        // C1: do not allow soft delete while the user has obligations to a counterparty.
        // The caller supplies the fact (no RentService dependency here -> no bean cycle / no @Lazy).
        if (hasActiveRents) {
            LOGGER.warn("Self-deactivation rejected userId={} reason=active-rents", userId);
            throw new ConflictException("Resolve your active rents before deactivating your account");
        }
        final String normalizedReason = normalizeNullable(reason);
        final User updated = userDao.updateDeactivation(
                userId, false, LocalDateTime.now(), userId, normalizedReason,
                DeactivationSource.SELF);
        final int reasonLength = normalizedReason == null ? 0 : normalizedReason.length();
        LOGGER.info("User self-deactivated userId={} reasonLength={}", userId, reasonLength);
        return requireFound(updated, userId);
    }

    @Override
    @Transactional
    public User selfReactivate(final String email, final String rawPassword) {
        if (email == null || email.isBlank()) {
            throw new InvalidUserException("email is required");
        }
        final String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        final User user = userDao.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("user " + normalizedEmail + " not found"));
        if (user.isEnabled()) {
            LOGGER.warn("Self-reactivation rejected userId={} reason=already-enabled", user.getId());
            throw new ConflictException("Account is already enabled");
        }
        if (user.getDeactivationSource() != DeactivationSource.SELF) {
            LOGGER.warn("Self-reactivation rejected userId={} reason=not-self-deactivated source={}",
                    user.getId(), user.getDeactivationSource());
            throw new ForbiddenException("Invalid credentials");
        }
        if (user.getPassword() == null
                || rawPassword == null
                || !passwordEncoder.matches(rawPassword, user.getPassword())) {
            LOGGER.warn("Self-reactivation rejected userId={} reason=invalid-credentials", user.getId());
            throw new ForbiddenException("Invalid credentials");
        }
        final User updated = userDao.updateDeactivation(user.getId(), true, null, null, null, null);
        LOGGER.info("User self-reactivated userId={}", user.getId());
        return requireFound(updated, user.getId());
    }

    @Override
    @Transactional
    public AdminInviteResult inviteAdmin(final Long actorUserId, final String email, final Locale inviteLocale) {
        if (email == null) {
            throw new InvalidUserException("email is required");
        }
        final String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.isEmpty()) {
            throw new InvalidUserException("email is required");
        }
        final Optional<User> existing = userDao.findByEmail(normalizedEmail);
        if (existing.isPresent()) {
            final User user = existing.get();
            // R5 guard (A-INV2): never invite a disabled account to admin. The mail would reach a banned
            // user who cannot log in and the audit log entry would be misleading.
            if (!user.isEnabled()) {
                LOGGER.warn("Admin invite rejected actor={} target={} reason=user-disabled",
                        actorUserId, user.getId());
                throw new ConflictException("Cannot invite a disabled user as admin");
            }
            if (user.getRole() == UserRole.ADMIN) {
                LOGGER.info("Admin invite no-op (already admin) actor={} target={}", actorUserId, user.getId());
                return AdminInviteResult.ALREADY_ADMIN;
            }
            // Stub re-invite (B-INV4): if this is a previously invited stub (no password yet), reissue the
            // token + resend the mail instead of promoting through promoteToAdmin (which would corrupt the
            // stub by setting role=ADMIN while invitedAsAdmin/adminInviteToken were still set).
            if (user.isInvitedAsAdmin() && (user.getPassword() == null || user.getPassword().isEmpty())) {
                return reissueAdminInviteForStub(actorUserId, user, inviteLocale);
            }
            promoteToAdmin(actorUserId, user.getId());
            LOGGER.info("Admin invite promoted existing user actor={} target={}", actorUserId, user.getId());
            return AdminInviteResult.PROMOTED;
        }
        final String token = java.util.UUID.randomUUID().toString();
        final LocalDateTime expiresAt = LocalDateTime.now().plusDays(ADMIN_INVITE_TTL_DAYS);
        final User invited = userDao.createInvitedAdmin(normalizedEmail, token, expiresAt);
        final String acceptUrl = buildAdminInviteUrl(token, normalizedEmail);
        final Locale resolvedLocale = inviteLocale != null ? inviteLocale : LocaleUtils.DEFAULT_LOCALE;
        emailService.sendAdminInvite(normalizedEmail, acceptUrl, resolvedLocale);
        LOGGER.info("Admin invite created stub user actor={} invitedId={} expiresAt={}",
                actorUserId, invited.getId(), expiresAt);
        return AdminInviteResult.INVITED;
    }

    // Re-invite of an existing admin-invite stub (B-INV4): issue a fresh token (invalidating the old
    // one, per D4), extend the expiration and resend the invite mail. Does NOT promote the stub — it is
    // still a pending invite without a password.
    private AdminInviteResult reissueAdminInviteForStub(final Long actorUserId, final User stub,
                                                        final Locale inviteLocale) {
        final String token = java.util.UUID.randomUUID().toString();
        final LocalDateTime expiresAt = LocalDateTime.now().plusDays(ADMIN_INVITE_TTL_DAYS);
        final User refreshed = userDao.refreshAdminInvite(stub.getId(), token, expiresAt);
        final String acceptUrl = buildAdminInviteUrl(token, refreshed.getEmail());
        final Locale resolvedLocale = inviteLocale != null ? inviteLocale : LocaleUtils.DEFAULT_LOCALE;
        emailService.sendAdminInvite(refreshed.getEmail(), acceptUrl, resolvedLocale);
        LOGGER.info("Admin invite reissued actor={} stubUserId={} expiresAt={}",
                actorUserId, refreshed.getId(), expiresAt);
        return AdminInviteResult.INVITED;
    }

    private String buildAdminInviteUrl(final String token, final String email) {
        final String base = (baseUrl == null || baseUrl.isEmpty()) ? "" :
                (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl);
        return base + "/register?email="
                + java.net.URLEncoder.encode(email, java.nio.charset.StandardCharsets.UTF_8)
                + "&token=" + java.net.URLEncoder.encode(token, java.nio.charset.StandardCharsets.UTF_8);
    }

    private String requireTrimmedNotBlank(final String raw, final String field) {
        if (raw == null) {
            throw new InvalidUserException(field + " is required");
        }
        final String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidUserException(field + " is required");
        }
        return trimmed;
    }

    private static String normalizeNullable(final String value) {
        if (value == null) return null;
        final String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Override
    @Transactional
    public RegistrationOutcome completeRegistration(final String name, final String surname, final String email,
                                                   final String rawPassword, final String identityChoice,
                                                   final String adminInviteToken, final String preferredLanguage) {
        final User user = registerOrLinkGuest(name, surname, email, rawPassword, identityChoice, adminInviteToken);
        updatePreferredLanguage(user.getId(), preferredLanguage);
        return new RegistrationOutcome(user, !user.isVerified());
    }

    private static User requireFound(final User user, final Long userId) {
        if (user == null) throw new ResourceNotFoundException("user " + userId + " not found");
        return user;
    }
}
