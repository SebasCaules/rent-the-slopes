package ar.edu.itba.paw.services.dashboard;

import ar.edu.itba.paw.models.enums.RentStatus;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public enum DashboardGroup {
    ACTIVE("activas", EnumSet.of(
            RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING)),
    HISTORY("historial", EnumSet.of(
            RentStatus.PAYMENT_ACCEPTED,
            RentStatus.EXPIRED, RentStatus.PAYMENT_EXPIRED, RentStatus.PAYMENT_ACCEPTANCE_EXPIRED,
            RentStatus.REJECTED, RentStatus.CANCELLED, RentStatus.PAYMENT_CANCELLED));

    private final String slug;
    private final Set<RentStatus> statuses;

    DashboardGroup(final String slug, final Set<RentStatus> statuses) {
        this.slug = slug;
        this.statuses = statuses;
    }

    public String getSlug() {
        return slug;
    }

    public Set<RentStatus> getStatuses() {
        return statuses;
    }

    public long countFrom(final Map<RentStatus, Long> statusCounts) {
        long total = 0L;
        for (final RentStatus status : statuses) {
            total += statusCounts.getOrDefault(status, 0L);
        }
        return total;
    }

    public static DashboardGroup defaultGroup() {
        return ACTIVE;
    }

    public static Optional<DashboardGroup> fromSlug(final String slug) {
        if (slug == null) return Optional.empty();
        return Arrays.stream(values()).filter(g -> g.slug.equals(slug)).findFirst();
    }
}
