package ar.edu.itba.paw.models.enums;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum RentStatus implements HasSlug, HasMessageCode {
    PENDING("pending", RentDashboardCategory.ACTIVE),
    APPROVED("approved", RentDashboardCategory.ACTIVE),
    REJECTED("rejected", RentDashboardCategory.REJECTED),
    CANCELLED("cancelled", RentDashboardCategory.REJECTED),
    PAYMENT_PENDING("payment-pending", RentDashboardCategory.ACTIVE),
    PAYMENT_ACCEPTED("payment-accepted", RentDashboardCategory.FINISHED),
    PAYMENT_CANCELLED("payment-cancelled", RentDashboardCategory.REJECTED),
    PAYMENT_EXPIRED("payment-expired", RentDashboardCategory.EXPIRED),
    EXPIRED("expired", RentDashboardCategory.EXPIRED),
    PAYMENT_ACCEPTANCE_EXPIRED("payment-acceptance-expired", RentDashboardCategory.EXPIRED),
    RETURN_PENDING("return-pending", RentDashboardCategory.ACTIVE),
    RETURNED("returned", RentDashboardCategory.FINISHED),
    RETURN_LATE("return-late", RentDashboardCategory.EXPIRED);

    private final String slug;
    private final RentDashboardCategory dashboardCategory;

    RentStatus(final String slug, final RentDashboardCategory dashboardCategory) {
        this.slug = slug;
        this.dashboardCategory = dashboardCategory;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public String getMessageCode() {
        return "enum.rent-status." + slug;
    }

    public static RentStatus fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "rent status");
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
