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

    // PRICE requires no date range; TOTAL_PRICE requires one. All other sorts are always available.
    public boolean isApplicableWithDateRange(final boolean hasDateRange) {
        if (this == TOTAL_PRICE) return hasDateRange;
        if (this == PRICE)       return !hasDateRange;
        return true;
    }

    @Override
    public String getMessageCode() {
        return "enum.order-by." + slug;
    }
}
