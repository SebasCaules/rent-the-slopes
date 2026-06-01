package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.models.enums.UserRoleAttributeConverter;

import javax.persistence.Column;
import javax.persistence.Convert;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.JoinTable;
import javax.persistence.ManyToMany;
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

    @Column(name = "deactivated_by_user_id")
    private Long deactivatedByUserId;

    @Column(name = "deactivation_reason", length = 500)
    private String deactivationReason;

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
        this.deactivatedByUserId = b.deactivatedByUserId;
        this.deactivationReason = b.deactivationReason;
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
    public Long getDeactivatedByUserId() { return deactivatedByUserId; }
    public String getDeactivationReason() { return deactivationReason; }
    public boolean isInvitedAsAdmin() { return invitedAsAdmin; }
    public String getAdminInviteToken() { return adminInviteToken; }
    public LocalDateTime getAdminInviteExpiresAt() { return adminInviteExpiresAt; }
    public List<Product> getFavorites() {
        return favorites == null ? Collections.emptyList() : Collections.unmodifiableList(favorites);
    }

    public void setName(final String name) { this.name = name; }
    public void setSurname(final String surname) { this.surname = surname; }
    public void setPassword(final String password) { this.password = password; }
    public void setAddress(final String address) { this.address = address; }
    public void setAvailabilityFrom(final LocalTime availabilityFrom) { this.availabilityFrom = availabilityFrom; }
    public void setAvailabilityTo(final LocalTime availabilityTo) { this.availabilityTo = availabilityTo; }
    public void setProfilePicture(final Image profilePicture) { this.profilePicture = profilePicture; }
    public void setPreferredLanguage(final String preferredLanguage) { this.preferredLanguage = preferredLanguage; }
    public void setCbu(final String cbu) { this.cbu = cbu; }
    public void setRole(final UserRole role) { this.role = role; }
    public void markAsVerified() {
        this.verified = true;
        this.verificationToken = null;
        this.verificationTokenExpiration = null;
        this.verificationTokenIssuedAt = null;
    }

    public void issueVerificationToken(final String token, final LocalDateTime exp, final LocalDateTime issuedAt) {
        this.verificationToken = token;
        this.verificationTokenExpiration = exp;
        this.verificationTokenIssuedAt = issuedAt;
    }

    public void clearVerificationToken() {
        this.verificationToken = null;
        this.verificationTokenExpiration = null;
        this.verificationTokenIssuedAt = null;
    }
    public void issueResetToken(final String token, final LocalDateTime exp) {
        this.resetToken = token;
        this.resetTokenExpiration = exp;
    }

    public void clearPasswordResetToken() {
        this.resetToken = null;
        this.resetTokenExpiration = null;
    }
    public void applyDeactivationState(final boolean enabled, final Long byUserId,
                                       final LocalDateTime at, final String reason) {
        this.enabled = enabled;
        this.deactivatedAt = at;
        this.deactivatedByUserId = byUserId;
        this.deactivationReason = reason;
    }

    public void deactivate(final Long byUserId, final LocalDateTime at, final String reason) {
        applyDeactivationState(false, byUserId, at, reason);
    }

    public void reactivate() {
        applyDeactivationState(true, null, null, null);
    }
    public void consumeAdminInvite() {
        this.invitedAsAdmin = false;
        this.adminInviteToken = null;
        this.adminInviteExpiresAt = null;
    }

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
        private Long deactivatedByUserId;
        private String deactivationReason;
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
        public Builder deactivatedByUserId(final Long v) { this.deactivatedByUserId = v; return this; }
        public Builder deactivationReason(final String v) { this.deactivationReason = v; return this; }
        public Builder invitedAsAdmin(final boolean v) { this.invitedAsAdmin = v; return this; }
        public Builder adminInviteToken(final String v) { this.adminInviteToken = v; return this; }
        public Builder adminInviteExpiresAt(final LocalDateTime v) { this.adminInviteExpiresAt = v; return this; }

        public User build() {
            return new User(this);
        }
    }
}
