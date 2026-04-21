package ar.edu.itba.paw.models.enums;

public enum Condition implements HasDisplayName {
     NEW("Nuevo"),
    LIKE_NEW("Como nuevo"),
    GOOD("Bueno"),
    FAIR("Regular");

    private final String displayName;

    Condition(final String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
