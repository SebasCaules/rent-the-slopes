package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.enums.RentDashboardCategory;

public enum RentFilterTab {
    ACTIVAS("activas",     RentDashboardCategory.ACTIVE),
    FINALIZADAS("finalizadas", RentDashboardCategory.FINISHED),
    CADUCADAS("caducadas", RentDashboardCategory.EXPIRED),
    RECHAZADAS("rechazadas", RentDashboardCategory.REJECTED);

    private final String slug;
    private final RentDashboardCategory category;

    RentFilterTab(final String slug, final RentDashboardCategory category) {
        this.slug = slug;
        this.category = category;
    }

    public String getSlug() {
        return slug;
    }

    public RentDashboardCategory getCategory() {
        return category;
    }

    public static RentFilterTab fromSlugOrDefault(final String slug) {
        if (slug == null || slug.isEmpty()) return ACTIVAS;
        for (final RentFilterTab t : values()) {
            if (t.slug.equals(slug)) return t;
        }
        return ACTIVAS;
    }
}
