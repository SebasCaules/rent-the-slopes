package ar.edu.itba.paw.models.enums;

public enum ProductStatus implements HasSlug, HasMessageCode {
    ACTIVE("active"),
    PAUSED("paused"),
    DELETED("deleted"),
    PENDING_LOCATION("pending-location"),
    UNDER_REVIEW("under-review");

    private final String slug;

    ProductStatus(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public String getMessageCode() {
        return "enum.status." + slug;
    }

    public static ProductStatus fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "product status");
    }
}
