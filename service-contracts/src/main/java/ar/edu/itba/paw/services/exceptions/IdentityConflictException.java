package ar.edu.itba.paw.services.exceptions;

public class IdentityConflictException extends RuntimeException {

    private final String existingName;
    private final String existingSurname;
    private final String newName;
    private final String newSurname;

    public IdentityConflictException(final String existingName, final String existingSurname,
                                     final String newName, final String newSurname) {
        super("Registration identity conflict for guest account");
        this.existingName = existingName;
        this.existingSurname = existingSurname;
        this.newName = newName;
        this.newSurname = newSurname;
    }

    public String getExistingName() { return existingName; }
    public String getExistingSurname() { return existingSurname; }
    public String getNewName() { return newName; }
    public String getNewSurname() { return newSurname; }
}
