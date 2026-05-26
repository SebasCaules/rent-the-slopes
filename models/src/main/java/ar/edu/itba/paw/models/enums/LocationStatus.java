package ar.edu.itba.paw.models.enums;

public enum LocationStatus implements HasDisplayName {
    ACTIVE("Activa"),
    PENDING("Pendiente de aprobación"),
    REJECTED("Rechazada");

    private final String displayName;

    LocationStatus(final String displayName) {
        this.displayName = displayName;
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}
