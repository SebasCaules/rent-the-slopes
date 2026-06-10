package ar.edu.itba.paw.models.enums;

public enum Condition implements HasSlug, HasMessageCode {
    NEW("new"),
    LIKE_NEW("like-new"),
    GOOD("good"),
    FAIR("fair");

    private final String slug;

    Condition(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    @Override
    public String getMessageCode() {
        return "enum.condition." + slug;
    }

    public static Condition fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "condition");
    }

    public static java.util.Optional<Condition> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }
}
