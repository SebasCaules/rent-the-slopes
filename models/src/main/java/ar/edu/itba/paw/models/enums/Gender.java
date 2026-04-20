package ar.edu.itba.paw.models.enums;

public enum Gender implements HasDisplayName, HasSlug {
    MEN("men", "Hombres"),
    WOMEN("women", "Mujeres"),
    UNISEX("unisex", "Unisex");

    private final String slug;
    private final String displayName;

    Gender(final String slug, final String displayName) {
        this.slug = slug;
        this.displayName = displayName;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static Gender fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "gender");
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}
