package ar.edu.itba.paw.models;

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

    public User(Long id, String name, String surname, String email, String password, Long profilePictureId,
                String address, LocalTime availabilityTime) {
        this.id = id;
        this.name = name;
        this.surname = surname;
        this.email = email;
        this.password = password;
        this.profilePictureId = profilePictureId;
        this.address = address;
        this.availabilityTime = availabilityTime;
    }

    public User(Long id, String name, String surname, String email, String password, Long profilePictureId) {
        this(id, name, surname, email, password, profilePictureId, null, null);
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getSurname() { return surname; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public Long getProfilePictureId() { return profilePictureId; }
    public String getAddress() { return address; }
    public LocalTime getAvailabilityTime() { return availabilityTime; }
}
