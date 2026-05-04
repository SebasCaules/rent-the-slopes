package ar.edu.itba.paw.models.enums;

public enum IdentityChoice {
    EXISTING("EXISTING"),
    NEW("NEW");

    private final String value;

    IdentityChoice(final String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static IdentityChoice fromValue(final String value) {
        for (final IdentityChoice choice : values()) {
            if (choice.value.equals(value)) {
                return choice;
            }
        }
        throw new IllegalArgumentException("Unknown IdentityChoice value: " + value);
    }
}
