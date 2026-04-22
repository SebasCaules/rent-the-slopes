package ar.edu.itba.paw.models;

import java.time.LocalDateTime;
import java.time.LocalTime;

public class User {

    private final Long id;
    private final String name;
    private final String surname;
    private final String email;
    private final String password;
    private final Long profilePictureId;
    private final String address;
    private final LocalTime availabilityTime;
    private final boolean verified;
    private final String verificationToken;
    private final LocalDateTime verificationTokenExpiration;
    private final LocalDateTime verificationTokenIssuedAt;
    private final String resetToken;
    private final LocalDateTime resetTokenExpiration;
    private final String preferredLanguage;
    private final String cbu;

    public User(Long id, String name, String surname, String email, String password,
                Long profilePictureId, String address, LocalTime availabilityTime,
                boolean verified, String verificationToken, LocalDateTime verificationTokenExpiration,
                LocalDateTime verificationTokenIssuedAt, String resetToken,
                LocalDateTime resetTokenExpiration, String preferredLanguage, String cbu) {
        this.id = id;
        this.name = name;
        this.surname = surname;
        this.email = email;
        this.password = password;
        this.profilePictureId = profilePictureId;
        this.address = address;
        this.availabilityTime = availabilityTime;
        this.verified = verified;
        this.verificationToken = verificationToken;
        this.verificationTokenExpiration = verificationTokenExpiration;
        this.verificationTokenIssuedAt = verificationTokenIssuedAt;
        this.resetToken = resetToken;
        this.resetTokenExpiration = resetTokenExpiration;
        this.preferredLanguage = preferredLanguage;
        this.cbu = cbu;
    }

    public User(Long id, String name, String surname, String email, String password,
                Long profilePictureId, String address, LocalTime availabilityTime,
                boolean verified, String verificationToken, LocalDateTime verificationTokenExpiration,
                LocalDateTime verificationTokenIssuedAt, String resetToken,
                LocalDateTime resetTokenExpiration, String preferredLanguage) {
        this(id, name, surname, email, password, profilePictureId, address, availabilityTime,
                verified, verificationToken, verificationTokenExpiration, verificationTokenIssuedAt,
                resetToken, resetTokenExpiration, preferredLanguage, null);
    }

    public User(Long id, String name, String surname, String email, String password,
                Long profilePictureId, String address, LocalTime availabilityTime, boolean verified) {
        this(id, name, surname, email, password, profilePictureId, address, availabilityTime,
                verified, null, null, null, null, null, null);
    }

    public User(Long id, String name, String surname, String email, String password,
                Long profilePictureId, String address, LocalTime availabilityTime) {
        this(id, name, surname, email, password, profilePictureId, address, availabilityTime, false);
    }

    public User(Long id, String name, String surname, String email, String password, Long profilePictureId) {
        this(id, name, surname, email, password, profilePictureId, null, null, false);
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getSurname() { return surname; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public Long getProfilePictureId() { return profilePictureId; }
    public String getAddress() { return address; }
    public LocalTime getAvailabilityTime() { return availabilityTime; }
    public boolean isVerified() { return verified; }
    public String getVerificationToken() { return verificationToken; }
    public LocalDateTime getVerificationTokenExpiration() { return verificationTokenExpiration; }
    public LocalDateTime getVerificationTokenIssuedAt() { return verificationTokenIssuedAt; }
    public String getResetToken() { return resetToken; }
    public LocalDateTime getResetTokenExpiration() { return resetTokenExpiration; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public String getCbu() { return cbu; }

    public boolean hasValidVerificationToken() {
        return verificationToken != null
                && verificationTokenExpiration != null
                && LocalDateTime.now().isBefore(verificationTokenExpiration);
    }

    public boolean hasValidResetToken() {
        return resetToken != null
                && resetTokenExpiration != null
                && LocalDateTime.now().isBefore(resetTokenExpiration);
    }
}
