package ar.edu.itba.paw.models.enums;

import java.util.EnumSet;
import java.util.Set;

public enum RentStatus implements HasDisplayName, HasSlug {
    PENDING("pending", "Pendiente"), //
    APPROVED("approved", "Aprobado"), 
    REJECTED("rejected", "Rechazado"),
    CANCELLED("cancelled", "Cancelado"), //
    PAYMENT_PENDING("payment-pending", "Pago pendiente"), //
    PAYMENT_ACCEPTED("payment-accepted", "Pago aceptado"), //
    PAYMENT_CANCELLED("payment-cancelled", "Pago rechazado"),
    PAYMENT_EXPIRED("payment-expired", "Pago expirado"),
    EXPIRED("expired", "Expirado"),
    PAYMENT_ACCEPTANCE_EXPIRED("payment-acceptance-expired", "Aceptación de pago caducada");

    private static final Set<RentStatus> REJECTED_STATES =
            EnumSet.of(REJECTED, CANCELLED, PAYMENT_CANCELLED);
    private static final Set<RentStatus> EXPIRED_STATES =
            EnumSet.of(EXPIRED, PAYMENT_EXPIRED, PAYMENT_ACCEPTANCE_EXPIRED);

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

    public boolean isRejected() {
        return REJECTED_STATES.contains(this);
    }

    public boolean isExpired() {
        return EXPIRED_STATES.contains(this);
    }

    public boolean isCompleted() {
        return this == PAYMENT_ACCEPTED;
    }

    public boolean isFinal() {
        return isCompleted() || isRejected() || isExpired();
    }
}
