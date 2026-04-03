package ar.edu.itba.paw.models;

public class User {

    private final Long id;
    private final String name;
    private final String surname;
    private final String username;
    private final String email;
    private final String password;
    private final Long profilePictureId;

    public User(Long id, String name, String surname, String username, String email, String password, Long profilePictureId) {
        this.id = id;
        this.name = name;
        this.surname = surname;
        this.username = username;
        this.email = email;
        this.password = password;
        this.profilePictureId = profilePictureId;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getSurname() { return surname; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public Long getProfilePictureId() { return profilePictureId; }
}
