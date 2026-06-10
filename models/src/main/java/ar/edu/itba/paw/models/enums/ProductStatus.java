package ar.edu.itba.paw.models.enums;

public enum ProductStatus implements HasSlug, HasMessageCode {
    ACTIVE("active"),
    PAUSED("paused"),
    DELETED("deleted"),
    PENDING_LOCATION("pending-location"),
    UNDER_REVIEW("under-review"),
    // System-managed pause for a publication that offers zero active pickup spots: it cannot be rented,
    // so it is hidden from the catalog until the provider sets up a pickup spot (then it auto-reactivates
    // to ACTIVE). Distinct from PAUSED so a provider's manual pause is never auto-reactivated.
    PAUSED_NO_PICKUP_SPOT("paused-no-pickup-spot");

    private final String slug;

    ProductStatus(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    @Override
    public String getMessageCode() {
        return "enum.status." + slug;
    }

    // The only statuses a provider may set on their own publication via POST /products/{id}/status.
    // The rest (PENDING_LOCATION, UNDER_REVIEW, PAUSED_NO_PICKUP_SPOT) are system/admin-managed and must
    // never be reachable from a client form. Single source of truth shared by the form validator
    // (@ProviderSettableStatus) and the service guard (ProductServiceImpl.updateStatus).
    public boolean isProviderSettable() {
        return this == ACTIVE || this == PAUSED || this == DELETED;
    }

    public static ProductStatus fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "product status");
    }
}
