package ar.edu.itba.paw.models.enums;

public enum IdentityChoice implements HasMessageCode {
    EXISTING("EXISTING"),
    NEW("NEW");

    private final String value;

    IdentityChoice(final String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    @Override
    public String getMessageCode() {
        return "enum.identity-choice." + name().toLowerCase();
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
