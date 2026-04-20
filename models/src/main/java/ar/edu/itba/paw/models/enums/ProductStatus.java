package ar.edu.itba.paw.models.enums;

public enum ProductStatus implements HasDisplayName {
    ACTIVE("Activo"),
    PAUSED("Pausado"),
    DELETED("Eliminado");

    private final String displayName;

    ProductStatus(final String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
