package ar.edu.itba.paw.models.enums;

public enum Gender implements HasSlug, HasMessageCode {
    MEN("men"),
    WOMEN("women"),
    UNISEX("unisex");

    private final String slug;

    Gender(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    @Override
    public String getMessageCode() {
        return "enum.gender." + slug;
    }

    public static Gender fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "gender");
    }

    public static java.util.Optional<Gender> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }
}
