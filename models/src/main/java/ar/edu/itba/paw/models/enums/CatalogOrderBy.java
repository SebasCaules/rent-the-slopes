package ar.edu.itba.paw.models.enums;

public enum CatalogOrderBy implements HasSlug, HasMessageCode {
    TITLE("title"),
    CONDITION("condition"),
    PRICE("price"),
    TOTAL_PRICE("total-price"),
    RATING("rating");

    private final String slug;

    CatalogOrderBy(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static CatalogOrderBy fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "orderBy");
    }

    public static java.util.Optional<CatalogOrderBy> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    @Override
    public String getMessageCode() {
        return "enum.order-by." + slug;
    }
}
