package ar.edu.itba.paw.models.enums;

public enum Gender {
    MEN("Hombres"),
    WOMEN("Mujeres"),
    UNISEX("Unisex");

    private final String displayName;

    Gender(final String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
