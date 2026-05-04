package ar.edu.itba.paw.models.enums;

public enum Condition implements HasDisplayName, HasSlug {
    NEW("new", "Nuevo"),
    LIKE_NEW("like-new", "Como nuevo"),
    GOOD("good", "Bueno"),
    FAIR("fair", "Regular");

    private final String slug;
    private final String displayName;

    Condition(final String slug, final String displayName) {
        this.slug = slug;
        this.displayName = displayName;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static Condition fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "condition");
    }

    public static java.util.Optional<Condition> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}
