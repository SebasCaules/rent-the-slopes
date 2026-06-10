package ar.edu.itba.paw.models.enums;

public enum Currency implements HasSlug, HasMessageCode {
    USD("usd"),
    ARS("ars"),
    EUR("eur");

    private final String slug;

    Currency(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    @Override
    public String getMessageCode() {
        return "enum.currency." + slug;
    }

    public static Currency fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "currency");
    }

    public static java.util.Optional<Currency> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }
}
