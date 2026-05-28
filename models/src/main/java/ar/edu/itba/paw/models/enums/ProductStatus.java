package ar.edu.itba.paw.models.enums;

public enum ProductStatus implements HasDisplayName, HasSlug {
    ACTIVE("active", "Activo"),
    PAUSED("paused", "Pausado"),
    DELETED("deleted", "Eliminado"),
    PENDING_LOCATION("pending-location", "Esperando aprobación de localidad"),
    UNDER_REVIEW("under-review", "Bajo revisión");

    private final String slug;
    private final String displayName;

    ProductStatus(final String slug, final String displayName) {
        this.slug = slug;
        this.displayName = displayName;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static ProductStatus fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "product status");
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}
