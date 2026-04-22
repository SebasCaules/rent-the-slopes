package ar.edu.itba.paw.models;

public class RegistrationResult {

    public enum Status { CREATED, COMPLETED_GUEST, IDENTITY_CONFLICT }

    private final Status status;
    private final User user;
    private final String existingName;
    private final String existingSurname;
    private final String newName;
    private final String newSurname;

    private RegistrationResult(final Status status, final User user,
                               final String existingName, final String existingSurname,
                               final String newName, final String newSurname) {
        this.status = status;
        this.user = user;
        this.existingName = existingName;
        this.existingSurname = existingSurname;
        this.newName = newName;
        this.newSurname = newSurname;
    }

    public static RegistrationResult created(final User user) {
        return new RegistrationResult(Status.CREATED, user, null, null, null, null);
    }

    public static RegistrationResult completedGuest(final User user) {
        return new RegistrationResult(Status.COMPLETED_GUEST, user, null, null, null, null);
    }

    public static RegistrationResult identityConflict(final String existingName, final String existingSurname,
                                                      final String newName, final String newSurname) {
        return new RegistrationResult(Status.IDENTITY_CONFLICT, null, existingName, existingSurname, newName, newSurname);
    }

    public Status getStatus() { return status; }
    public User getUser() { return user; }
    public String getExistingName() { return existingName; }
    public String getExistingSurname() { return existingSurname; }
    public String getNewName() { return newName; }
    public String getNewSurname() { return newSurname; }
}