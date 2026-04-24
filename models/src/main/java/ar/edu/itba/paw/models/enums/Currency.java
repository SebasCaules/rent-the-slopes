package ar.edu.itba.paw.models.enums;

public enum Currency implements HasDisplayName, HasSlug {
    USD("usd", "USD $"), ARS("ars", "ARS $"), EUR("eur", "EUR €");

    private final String slug;
    private final String displayName;

    Currency(final String slug, final String displayName) {
        this.slug = slug;
        this.displayName = displayName;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static Currency fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "currency");
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }

    public String getSymbol() {
        return displayName.substring(displayName.lastIndexOf(' ') + 1);
    }
}
