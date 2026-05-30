package ar.edu.itba.paw.models.enums;

public enum Currency implements HasSlug, HasMessageCode {
    USD("usd", "US$"),
    ARS("ars", "AR$"),
    EUR("eur", "EUR€");

    private final String slug;
    private final String symbol;

    Currency(final String slug, final String symbol) {
        this.slug = slug;
        this.symbol = symbol;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public String getMessageCode() {
        return "enum.currency." + slug;
    }

    public static Currency fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "currency");
    }

    public static java.util.Optional<Currency> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    public String getSymbol() {
        return symbol;
    }
}
