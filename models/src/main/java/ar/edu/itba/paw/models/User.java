package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.UserRole;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

public class User {

    private final Long id;
    private final String name;
    private final String surname;
    private final String email;
    private final String password;
    private final Long profilePictureId;
    private final String address;
    private final LocalTime availabilityFrom;
    private final LocalTime availabilityTo;
    private final boolean verified;
    private final String verificationToken;
    private final LocalDateTime verificationTokenExpiration;
    private final LocalDateTime verificationTokenIssuedAt;
    private final String resetToken;
    private final LocalDateTime resetTokenExpiration;
    private final String preferredLanguage;
    private final String cbu;
    private final UserRole role;

    private User(final Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.surname = b.surname;
        this.email = b.email;
        this.password = b.password;
        this.profilePictureId = b.profilePictureId;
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
    }

    private User(final Long id, final String name, final String surname, final String email,
                 final String password, final Long profilePictureId) {
        this(builder().id(id).name(name).surname(surname).email(email).password(password)
                .profilePictureId(profilePictureId));
    }

    /**
     * Factory for callers that only need identity + credentials (typical post-registration shape).
     * Equivalent to {@code User.builder().id(...).name(...)...build()} but kept as a convenience.
     */
    public static User withCredentials(final Long id, final String name, final String surname,
                                       final String email, final String password,
                                       final Long profilePictureId) {
        return new User(id, name, surname, email, password, profilePictureId);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getSurname() { return surname; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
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
        private Long profilePictureId;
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

        public Builder id(final Long v) { this.id = v; return this; }
        public Builder name(final String v) { this.name = v; return this; }
        public Builder surname(final String v) { this.surname = v; return this; }
        public Builder email(final String v) { this.email = v; return this; }
        public Builder password(final String v) { this.password = v; return this; }
        public Builder profilePictureId(final Long v) { this.profilePictureId = v; return this; }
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

        public User build() {
            return new User(this);
        }
    }
}
