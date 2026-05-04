package ar.edu.itba.paw.models.enums;

public enum Currency implements HasDisplayName, HasSlug {
    USD("usd", "USD $", "US$"),
    ARS("ars", "ARS $", "AR$"),
    EUR("eur", "EUR €", "EUR€");

    private final String slug;
    private final String displayName;
    private final String symbol;

    Currency(final String slug, final String displayName, final String symbol) {
        this.slug = slug;
        this.displayName = displayName;
        this.symbol = symbol;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static Currency fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "currency");
    }

    public static java.util.Optional<Currency> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }

    public String getSymbol() {
        return symbol;
    }
}
