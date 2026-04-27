package ar.edu.itba.paw.services.dashboard;

import ar.edu.itba.paw.models.enums.RentStatus;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public enum DashboardFilter {
    PENDING("pending",                   DashboardGroup.ACTIVE,  EnumSet.of(RentStatus.PENDING)),
    APPROVED("approved",                 DashboardGroup.ACTIVE,  EnumSet.of(RentStatus.APPROVED)),
    PAYMENT_PENDING("payment-pending",   DashboardGroup.ACTIVE,  EnumSet.of(RentStatus.PAYMENT_PENDING)),
    COMPLETED("payment-accepted",        DashboardGroup.HISTORY, EnumSet.of(RentStatus.PAYMENT_ACCEPTED)),
    EXPIRED("expired",                   DashboardGroup.HISTORY, EnumSet.of(
            RentStatus.EXPIRED, RentStatus.PAYMENT_EXPIRED, RentStatus.PAYMENT_ACCEPTANCE_EXPIRED)),
    REJECTED("rejected",                 DashboardGroup.HISTORY, EnumSet.of(RentStatus.REJECTED)),
    CANCELLED("cancelled",               DashboardGroup.HISTORY, EnumSet.of(RentStatus.CANCELLED)),
    PAYMENT_CANCELLED("payment-cancelled", DashboardGroup.HISTORY, EnumSet.of(RentStatus.PAYMENT_CANCELLED));

    private final String slug;
    private final DashboardGroup group;
    private final Set<RentStatus> statuses;

    DashboardFilter(final String slug, final DashboardGroup group, final Set<RentStatus> statuses) {
        this.slug = slug;
        this.group = group;
        this.statuses = statuses;
    }

    public String getSlug() { return slug; }
    public DashboardGroup getGroup() { return group; }
    public Set<RentStatus> getStatuses() { return statuses; }

    public static Optional<DashboardFilter> fromSlug(final String slug) {
        if (slug == null || slug.isEmpty()) return Optional.empty();
        return Arrays.stream(values()).filter(f -> f.slug.equals(slug)).findFirst();
    }

    public static List<DashboardFilter> forGroup(final DashboardGroup group) {
        return Arrays.stream(values())
                .filter(f -> f.group == group)
                .collect(Collectors.toList());
    }
}
