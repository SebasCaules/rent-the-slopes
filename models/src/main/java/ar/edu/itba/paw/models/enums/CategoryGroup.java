package ar.edu.itba.paw.models.enums;

public enum CategoryGroup implements HasDisplayName, HasSlug {
    CLOTHING("clothing", "Ropa"),
    EQUIPMENT("equipment", "Equipo"),
    FOOTWEAR("footwear", "Calzado"),
    ACCESSORIES("accessories", "Accesorios");

    private final String slug;
    private final String displayName;

    CategoryGroup(final String slug, final String displayName) {
        this.slug = slug;
        this.displayName = displayName;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static CategoryGroup fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "category group");
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}