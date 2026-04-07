package ar.edu.itba.paw.models.enums;

public enum Currency {
    USD("USD $"), ARS("ARS $"), EUR("EUR €");

    private final String displayName;

    Currency(String displayName) { this.displayName = displayName; }
    public String getDisplayName() { return displayName; }
}
