package ar.edu.itba.paw.models.enums;

public enum CategoryGroup implements HasDisplayName {
    CLOTHING("Ropa"),
    EQUIPMENT("Equipo"),
    FOOTWEAR("Calzado"),
    ACCESSORIES("Accesorios");

    private final String displayName;

    CategoryGroup(final String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}