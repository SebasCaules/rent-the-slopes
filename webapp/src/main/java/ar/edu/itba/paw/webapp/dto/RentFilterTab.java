package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.enums.RentStatus;

import java.util.EnumSet;
import java.util.Set;

public enum RentFilterTab {
    ACTIVAS("activas",     EnumSet.of(RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING)),
    FINALIZADAS("finalizadas", EnumSet.of(RentStatus.PAYMENT_ACCEPTED)),
    CADUCADAS("caducadas", EnumSet.of(RentStatus.EXPIRED, RentStatus.PAYMENT_EXPIRED, RentStatus.PAYMENT_ACCEPTANCE_EXPIRED)),
    RECHAZADAS("rechazadas", EnumSet.of(RentStatus.REJECTED, RentStatus.CANCELLED, RentStatus.PAYMENT_CANCELLED));

    private final String slug;
    private final Set<RentStatus> statuses;

    RentFilterTab(final String slug, final Set<RentStatus> statuses) {
        this.slug = slug;
        this.statuses = statuses;
    }

    public String getSlug() {
        return slug;
    }

    public Set<RentStatus> getStatuses() {
        return statuses;
    }

    public static RentFilterTab fromSlugOrDefault(final String slug) {
        if (slug == null || slug.isEmpty()) return ACTIVAS;
        for (final RentFilterTab t : values()) {
            if (t.slug.equals(slug)) return t;
        }
        return ACTIVAS;
    }
}
