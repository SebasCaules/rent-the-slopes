package ar.edu.itba.paw.models.enums;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum RentStatus implements HasDisplayName, HasSlug {
    PENDING("pending", "Pendiente", RentDashboardCategory.ACTIVE),
    APPROVED("approved", "Aprobado", RentDashboardCategory.ACTIVE),
    REJECTED("rejected", "Rechazado", RentDashboardCategory.REJECTED),
    CANCELLED("cancelled", "Cancelado", RentDashboardCategory.REJECTED),
    PAYMENT_PENDING("payment-pending", "Pago pendiente", RentDashboardCategory.ACTIVE),
    PAYMENT_ACCEPTED("payment-accepted", "Pago aceptado", RentDashboardCategory.FINISHED),
    PAYMENT_CANCELLED("payment-cancelled", "Pago rechazado", RentDashboardCategory.REJECTED),
    PAYMENT_EXPIRED("payment-expired", "Pago expirado", RentDashboardCategory.EXPIRED),
    EXPIRED("expired", "Expirado", RentDashboardCategory.EXPIRED),
    PAYMENT_ACCEPTANCE_EXPIRED("payment-acceptance-expired", "Aceptación de pago caducada", RentDashboardCategory.EXPIRED),
    RETURN_PENDING("return-pending", "Devolución pendiente", RentDashboardCategory.ACTIVE),
    RETURNED("returned",             "Devuelto",             RentDashboardCategory.FINISHED),
    RETURN_LATE("return-late",       "Devolución tardía",    RentDashboardCategory.EXPIRED);

    private final String slug;
    private final String displayName;
    private final RentDashboardCategory dashboardCategory;

    RentStatus(final String slug, final String displayName, final RentDashboardCategory dashboardCategory) {
        this.slug = slug;
        this.displayName = displayName;
        this.dashboardCategory = dashboardCategory;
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

    public RentDashboardCategory getDashboardCategory() {
        return dashboardCategory;
    }

    public static List<RentStatus> valuesForDashboardCategory(final RentDashboardCategory dashboardCategory) {
        return Arrays.stream(values())
                .filter(status -> status.dashboardCategory == dashboardCategory)
                .collect(Collectors.toList());
    }

    public boolean isRejected() {
        return dashboardCategory == RentDashboardCategory.REJECTED;
    }

    public boolean isExpired() {
        return dashboardCategory == RentDashboardCategory.EXPIRED;
    }

    public boolean isCompleted() {
        return dashboardCategory == RentDashboardCategory.FINISHED;
    }

    public boolean isFinal() {
        return dashboardCategory != RentDashboardCategory.ACTIVE;
    }
}
