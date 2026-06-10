package ar.edu.itba.paw.models.enums;

public enum CategoryGroup implements HasSlug, HasMessageCode {
    CLOTHING("clothing"),
    EQUIPMENT("equipment"),
    FOOTWEAR("footwear"),
    ACCESSORIES("accessories");

    private final String slug;

    CategoryGroup(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    @Override
    public String getMessageCode() {
        return "enum.category-group." + slug;
    }

    public static CategoryGroup fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "category group");
    }
}