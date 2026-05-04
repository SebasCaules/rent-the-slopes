package ar.edu.itba.paw.models.enums;

public enum OrderDirection implements HasSlug {
    ASC("asc"),
    DESC("desc");

    private final String slug;

    OrderDirection(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static OrderDirection fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "direction");
    }

    public static java.util.Optional<OrderDirection> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }
}
