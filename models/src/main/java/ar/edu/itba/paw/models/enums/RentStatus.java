package ar.edu.itba.paw.models.enums;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public enum RentStatus implements HasSlug, HasMessageCode {
    PENDING("pending", RentDashboardCategory.ACTIVE),
    APPROVED("approved", RentDashboardCategory.ACTIVE),
    REJECTED("rejected", RentDashboardCategory.REJECTED),
    CANCELLED("cancelled", RentDashboardCategory.REJECTED),
    PAYMENT_PENDING("payment-pending", RentDashboardCategory.ACTIVE),
    PAYMENT_ACCEPTED("payment-accepted", RentDashboardCategory.FINISHED),
    PAYMENT_CANCELLED("payment-cancelled", RentDashboardCategory.REJECTED),
    EXPIRED("expired", RentDashboardCategory.EXPIRED),
    PAYMENT_ACCEPTANCE_EXPIRED("payment-acceptance-expired", RentDashboardCategory.EXPIRED),
    RETURN_PENDING("return-pending", RentDashboardCategory.ACTIVE),
    RETURNED("returned", RentDashboardCategory.FINISHED),
    RETURN_LATE("return-late", RentDashboardCategory.EXPIRED);

    // SSOT: a rent in one of these statuses still HOLDS its block's dates — they cannot be re-booked
    // nor manually paused. The released/terminal statuses (REJECTED, CANCELLED, EXPIRED,
    // PAYMENT_CANCELLED, PAYMENT_ACCEPTANCE_EXPIRED) free the dates and are intentionally excluded.
    // This single set is shared by the availability calendar (what it paints as taken) and the overlap
    // checks (createRent double-booking + manual pause), so the front-end shows exactly what the
    // back-end rejects: a dead rent never produces a phantom conflict.
    private static final Set<RentStatus> OCCUPYING_DATE_STATUSES = Collections.unmodifiableSet(EnumSet.of(
            PENDING, APPROVED, PAYMENT_PENDING, PAYMENT_ACCEPTED, RETURN_PENDING, RETURNED, RETURN_LATE));

    public static Set<RentStatus> occupyingDateStatuses() {
        return OCCUPYING_DATE_STATUSES;
    }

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

    @Override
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
