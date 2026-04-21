package ar.edu.itba.paw.models.enums;

public enum RentStatus implements HasDisplayName, HasSlug {
    PENDING("pending", "Pendiente"),
    APPROVED("approved", "Aprobado"),
    REJECTED("rejected", "Rechazado"),
    CANCELLED("cancelled", "Cancelado"),
    PAYMENT_PENDING("payment-pending", "Pago pendiente"),
    PAYMENT_ACCEPTED("payment-accepted", "Pago aceptado"),
    PAYMENT_CANCELLED("payment-cancelled", "Pago cancelado"),
    PAYMENT_EXPIRED("payment-expired", "Pago expirado"),
    EXPIRED("expired", "Expirado");

    private final String slug;
    private final String displayName;

    RentStatus(final String slug, final String displayName) {
        this.slug = slug;
        this.displayName = displayName;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static RentStatus fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "rent status");
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}