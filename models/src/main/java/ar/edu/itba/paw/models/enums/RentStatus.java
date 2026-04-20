package ar.edu.itba.paw.models.enums;

public enum RentStatus implements HasDisplayName {
    PENDING("Pendiente"),
    APPROVED("Aprobado"),
    REJECTED("Rechazado"),
    CANCELLED("Cancelado"),
    PAYMENT_PENDING("Pago pendiente"),
    PAYMENT_ACCEPTED("Pago aceptado"),
    PAYMENT_CANCELLED("Pago cancelado"),
    PAYMENT_EXPIRED("Pago expirado"),
    EXPIRED("Expirado");

    private final String displayName;

    RentStatus(final String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}