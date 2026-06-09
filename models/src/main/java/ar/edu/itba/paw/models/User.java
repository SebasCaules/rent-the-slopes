package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.DeactivationSource;
import ar.edu.itba.paw.models.enums.ProfileField;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.models.enums.UserRoleAttributeConverter;

import javax.persistence.Column;
import javax.persistence.Convert;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.JoinTable;
import javax.persistence.ManyToMany;
import javax.persistence.ManyToOne;
import javax.persistence.OneToOne;
import javax.persistence.Table;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "name", length = 255, nullable = false)
    private String name;

    @Column(name = "surname", length = 255, nullable = false)
    private String surname;

    @Column(name = "email", length = 255, nullable = false, unique = true)
    private String email;

    // Intentionally nullable: admin-invite stubs and host-created guest accounts are persisted
    // before their owner picks a password. The first real registration sets it. UserDetailsService
    // rejects login attempts on rows where password is null/empty.
    @Column(name = "password", length = 255)
    private String password;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_picture_id")
    private Image profilePicture;

    // Read-only FK value — avoids loading the Image entity (and its BLOB) just to build a URL.
    @Column(name = "profile_picture_id", insertable = false, updatable = false)
    private Long profilePictureId;

    @Column(name = "address", length = 200)
    private String address;

    @Column(name = "availability_from")
    private LocalTime availabilityFrom;

    @Column(name = "availability_to")
    private LocalTime availabilityTo;

    @Column(name = "verified", nullable = false)
    private boolean verified;

    @Column(name = "verification_token", length = 64)
    private String verificationToken;

    @Column(name = "verification_token_expiration")
    private LocalDateTime verificationTokenExpiration;

    @Column(name = "verification_token_issued_at")
    private LocalDateTime verificationTokenIssuedAt;

    @Column(name = "reset_token", length = 64)
    private String resetToken;

    @Column(name = "reset_token_expiration")
    private LocalDateTime resetTokenExpiration;

    @Column(name = "preferred_language", length = 10)
    private String preferredLanguage;

    @Column(name = "cbu", length = 64)
    private String cbu;

    @Convert(converter = UserRoleAttributeConverter.class)
    @Column(name = "role", length = 32, nullable = false)
    private UserRole role;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    // FK to the admin who deactivated this account. Mapped as an association (not a bare Long)
    // so Hibernate can navigate the relation and the DB keeps referential integrity. LAZY by
    // default — the deactivating admin is only loaded when explicitly accessed.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deactivated_by_user_id")
    private User deactivatedBy;

    @Column(name = "deactivation_reason", length = 500)
    private String deactivationReason;

    // NULL while the account is active. SELF — the user soft-deleted their own account
    // (recoverable via selfReactivate); ADMIN — administrative ban (only admins can reactivate).
    @Enumerated(EnumType.STRING)
    @Column(name = "deactivation_source", length = 20)
    private DeactivationSource deactivationSource;

    @Column(name = "invited_as_admin", nullable = false)
    private boolean invitedAsAdmin;

    @Column(name = "admin_invite_token", length = 128)
    private String adminInviteToken;

    @Column(name = "admin_invite_expires_at")
    private LocalDateTime adminInviteExpiresAt;

    // Lazy by default — accessing this collection from an @Async method (or any thread without
    // the Hibernate session that loaded the User) will throw LazyInitializationException.
    // If you need favorites in an async flow, fetch them in the calling thread (or eagerly
    // via JOIN FETCH in the DAO) and pass the resolved list as a method parameter.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_favorites",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "product_id")
    )
    private List<Product> favorites = new ArrayList<>();

    /* package */ User() {
        // Para Hibernate
    }

    private User(final Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.surname = b.surname;
        this.email = b.email;
        this.password = b.password;
        this.profilePicture = b.profilePicture;
        this.address = b.address;
        this.availabilityFrom = b.availabilityFrom;
        this.availabilityTo = b.availabilityTo;
        this.verified = b.verified;
        this.verificationToken = b.verificationToken;
        this.verificationTokenExpiration = b.verificationTokenExpiration;
        this.verificationTokenIssuedAt = b.verificationTokenIssuedAt;
        this.resetToken = b.resetToken;
        this.resetTokenExpiration = b.resetTokenExpiration;
        this.preferredLanguage = b.preferredLanguage;
        this.cbu = b.cbu;
        this.role = b.role;
        this.enabled = b.enabled;
        this.deactivatedAt = b.deactivatedAt;
        this.deactivatedBy = b.deactivatedBy;
        this.deactivationReason = b.deactivationReason;
        this.deactivationSource = b.deactivationSource;
        this.invitedAsAdmin = b.invitedAsAdmin;
        this.adminInviteToken = b.adminInviteToken;
        this.adminInviteExpiresAt = b.adminInviteExpiresAt;
    }

    private User(final Long id, final String name, final String surname, final String email,
                 final String password, final Image profilePicture) {
        this(builder().id(id).name(name).surname(surname).email(email).password(password)
                .profilePicture(profilePicture));
    }

    /**
     * Factory for callers that only need identity + credentials (typical post-registration shape).
     * Equivalent to {@code User.builder().id(...).name(...)...build()} but kept as a convenience.
     */
    public static User withCredentials(final Long id, final String name, final String surname,
                                       final String email, final String password,
                                       final Image profilePicture) {
        return new User(id, name, surname, email, password, profilePicture);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getSurname() { return surname; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public Image getProfilePicture() { return profilePicture; }
    public Long getProfilePictureId() { return profilePictureId; }
    public String getAddress() { return address; }
    public LocalTime getAvailabilityFrom() { return availabilityFrom; }
    public LocalTime getAvailabilityTo() { return availabilityTo; }
    public boolean isVerified() { return verified; }
    public String getVerificationToken() { return verificationToken; }
    public LocalDateTime getVerificationTokenExpiration() { return verificationTokenExpiration; }
    public LocalDateTime getVerificationTokenIssuedAt() { return verificationTokenIssuedAt; }
    public String getResetToken() { return resetToken; }
    public LocalDateTime getResetTokenExpiration() { return resetTokenExpiration; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public String getCbu() { return cbu; }
    public UserRole getRole() { return role; }
    public boolean isEnabled() { return enabled; }
    public LocalDateTime getDeactivatedAt() { return deactivatedAt; }
    public User getDeactivatedBy() { return deactivatedBy; }
    public Long getDeactivatedByUserId() { return deactivatedBy == null ? null : deactivatedBy.getId(); }
    public String getDeactivationReason() { return deactivationReason; }
    public DeactivationSource getDeactivationSource() { return deactivationSource; }
    public boolean isInvitedAsAdmin() { return invitedAsAdmin; }
    public String getAdminInviteToken() { return adminInviteToken; }
    public LocalDateTime getAdminInviteExpiresAt() { return adminInviteExpiresAt; }
    public List<Product> getFavorites() {
        return favorites == null ? Collections.emptyList() : Collections.unmodifiableList(favorites);
    }

    // ============ Domain mutations ============
    // Intention-revealing methods that set their cluster of fields together. Callers express the
    // operation (changePassword / verifyEmail / deactivate ...) instead of mutating field-by-field.
    // The entity uses Hibernate field access, so these replace the generic public setters: the
    // mutation surface stays semantically meaningful and confined to whole business operations.

    /** Sets the (already hashed) password. */
    public void changePassword(final String hashedPassword) {
        this.password = hashedPassword;
    }

    /** Updates the editable profile fields in one operation: name, surname and the (hashed) password. */
    public void updateProfile(final String name, final String surname, final String hashedPassword) {
        this.name = name;
        this.surname = surname;
        this.password = hashedPassword;
    }

    public void changeName(final String name) {
        this.name = name;
    }

    public void changeSurname(final String surname) {
        this.surname = surname;
    }

    public void changeAddress(final String address) {
        this.address = address;
    }

    /** Sets the pickup availability window (from/to). Either bound may be null when not provided. */
    public void changeAvailability(final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        this.availabilityFrom = availabilityFrom;
        this.availabilityTo = availabilityTo;
    }

    /**
     * Which of the three legacy profile fields (address, availability from/to) are still unset.
     * Pure, derived from this user's own columns — drives the onboarding wall's "missing" alert.
     */
    public List<ProfileField> missingProfileFields() {
        final List<ProfileField> missing = new ArrayList<>();
        if (address == null || address.isBlank()) {
            missing.add(ProfileField.ADDRESS);
        }
        if (availabilityFrom == null) {
            missing.add(ProfileField.AVAILABILITY_FROM);
        }
        if (availabilityTo == null) {
            missing.add(ProfileField.AVAILABILITY_TO);
        }
        return missing;
    }

    /**
     * "Partial profile" = exactly 1 or 2 of the three legacy fields are set (neither none nor all).
     * These users got no seed pickup spot in V48 and are forced through the onboarding wall.
     */
    public boolean hasPartialProfile() {
        final int missing = missingProfileFields().size();
        return missing == 1 || missing == 2;
    }

    /**
     * "Empty profile" = all three legacy fields are unset. Such users got no seed pickup spot in V48;
     * if they also have publications they are forced through the onboarding wall (see stage 09).
     */
    public boolean hasEmptyProfile() {
        return missingProfileFields().size() == ProfileField.values().length;
    }

    public void changeProfilePicture(final Image profilePicture) {
        this.profilePicture = profilePicture;
    }

    /** Sets the preferred-language BCP-47 tag used for outgoing mails / UI locale. */
    public void changePreferredLanguage(final String bcp47Tag) {
        this.preferredLanguage = bcp47Tag;
    }

    public void changeRole(final UserRole role) {
        this.role = role;
    }

    /** Sets the CBU used to credit rent payments to this provider. */
    public void changeCbu(final String cbu) {
        this.cbu = cbu;
    }

    /**
     * Marks the email as verified and clears the verification token cluster (token + expiration +
     * issued-at), since the token is single-use and no longer needed once the email is confirmed.
     */
    public void markEmailVerified() {
        this.verified = true;
        this.verificationToken = null;
        this.verificationTokenExpiration = null;
        this.verificationTokenIssuedAt = null;
    }

    /** Issues a fresh email-verification token with its expiration and issued-at timestamps. */
    public void assignVerificationToken(final String token, final LocalDateTime expiresAt,
                                        final LocalDateTime issuedAt) {
        this.verificationToken = token;
        this.verificationTokenExpiration = expiresAt;
        this.verificationTokenIssuedAt = issuedAt;
    }

    /** Clears the verification token cluster without flipping the verified flag (e.g. on expiry). */
    public void clearVerificationToken() {
        this.verificationToken = null;
        this.verificationTokenExpiration = null;
        this.verificationTokenIssuedAt = null;
    }

    /** Issues a fresh password-reset token with its expiration. */
    public void assignResetToken(final String token, final LocalDateTime expiresAt) {
        this.resetToken = token;
        this.resetTokenExpiration = expiresAt;
    }

    /** Clears the password-reset token cluster (token + expiration) once it is consumed or expired. */
    public void clearResetToken() {
        this.resetToken = null;
        this.resetTokenExpiration = null;
    }

    /**
     * Consumes the admin-invite stub: clears the single-use invite token and its expiration and drops
     * the invited-as-admin flag. Called once the invited user completes registration.
     */
    public void acceptAdminInvite() {
        this.adminInviteToken = null;
        this.adminInviteExpiresAt = null;
        this.invitedAsAdmin = false;
    }

    /**
     * Reissues the admin-invite token cluster (token + expiration) on a stub user. Used to refresh an
     * existing admin invite when the operator re-invites the same email — the new token invalidates the
     * previous one (a captured old link no longer resolves). {@code invitedAsAdmin} stays true: the row
     * is still a pending stub, only the token/expiration are refreshed.
     */
    public void reissueAdminInvite(final String token, final LocalDateTime expiresAt) {
        this.adminInviteToken = token;
        this.adminInviteExpiresAt = expiresAt;
    }

    /**
     * Soft-disables the account: records who deactivated it, why and when, and flips the enabled flag
     * off so Spring Security blocks login. {@code deactivatedBy} may be null for system-driven (self)
     * deactivations.
     */
    public void deactivate(final User deactivatedBy, final String reason, final LocalDateTime when,
                           final DeactivationSource source) {
        this.enabled = false;
        this.deactivatedBy = deactivatedBy;
        this.deactivationReason = reason;
        this.deactivatedAt = when;
        this.deactivationSource = source;
    }

    /** Re-enables the account and clears the deactivation metadata (who/why/when/source). */
    public void reactivate() {
        this.enabled = true;
        this.deactivatedBy = null;
        this.deactivationReason = null;
        this.deactivatedAt = null;
        this.deactivationSource = null;
    }

    // Identity is the database id. Two transient (pre-persist) Users with id==null would
    // compare as equal and hash to 0 — safe only because the app always persists before
    // placing users in Sets or Maps.
    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof User)) return false;
        final User other = (User) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "User{id=" + id + ", email=" + email + ", role=" + role + ", verified=" + verified + "}";
    }

    public static class Builder {
        private Long id;
        private String name;
        private String surname;
        private String email;
        private String password;
        private Image profilePicture;
        private String address;
        private LocalTime availabilityFrom;
        private LocalTime availabilityTo;
        private boolean verified;
        private String verificationToken;
        private LocalDateTime verificationTokenExpiration;
        private LocalDateTime verificationTokenIssuedAt;
        private String resetToken;
        private LocalDateTime resetTokenExpiration;
        private String preferredLanguage;
        private String cbu;
        private UserRole role = UserRole.USER;
        private boolean enabled = true;
        private LocalDateTime deactivatedAt;
        private User deactivatedBy;
        private String deactivationReason;
        private DeactivationSource deactivationSource;
        private boolean invitedAsAdmin;
        private String adminInviteToken;
        private LocalDateTime adminInviteExpiresAt;

        public Builder id(final Long v) { this.id = v; return this; }
        public Builder name(final String v) { this.name = v; return this; }
        public Builder surname(final String v) { this.surname = v; return this; }
        public Builder email(final String v) { this.email = v; return this; }
        public Builder password(final String v) { this.password = v; return this; }
        public Builder profilePicture(final Image v) { this.profilePicture = v; return this; }
        public Builder address(final String v) { this.address = v; return this; }
        public Builder availabilityFrom(final LocalTime v) { this.availabilityFrom = v; return this; }
        public Builder availabilityTo(final LocalTime v) { this.availabilityTo = v; return this; }
        public Builder verified(final boolean v) { this.verified = v; return this; }
        public Builder verificationToken(final String v) { this.verificationToken = v; return this; }
        public Builder verificationTokenExpiration(final LocalDateTime v) { this.verificationTokenExpiration = v; return this; }
        public Builder verificationTokenIssuedAt(final LocalDateTime v) { this.verificationTokenIssuedAt = v; return this; }
        public Builder resetToken(final String v) { this.resetToken = v; return this; }
        public Builder resetTokenExpiration(final LocalDateTime v) { this.resetTokenExpiration = v; return this; }
        public Builder preferredLanguage(final String v) { this.preferredLanguage = v; return this; }
        public Builder cbu(final String v) { this.cbu = v; return this; }
        public Builder role(final UserRole v) { this.role = v != null ? v : UserRole.USER; return this; }
        public Builder enabled(final boolean v) { this.enabled = v; return this; }
        public Builder deactivatedAt(final LocalDateTime v) { this.deactivatedAt = v; return this; }
        public Builder deactivatedBy(final User v) { this.deactivatedBy = v; return this; }
        public Builder deactivationReason(final String v) { this.deactivationReason = v; return this; }
        public Builder deactivationSource(final DeactivationSource v) { this.deactivationSource = v; return this; }
        public Builder invitedAsAdmin(final boolean v) { this.invitedAsAdmin = v; return this; }
        public Builder adminInviteToken(final String v) { this.adminInviteToken = v; return this; }
        public Builder adminInviteExpiresAt(final LocalDateTime v) { this.adminInviteExpiresAt = v; return this; }

        public User build() {
            return new User(this);
        }
    }
}
