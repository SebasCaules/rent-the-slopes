package ar.edu.itba.paw.models.enums;

public enum Location implements HasDisplayName, HasSlug {
    BARILOCHE("bariloche", "Bariloche"),
    SAN_MARTIN("san-martin", "San Martín de los Andes"),
    MENDOZA("mendoza", "Mendoza"),
    USHUAIA("ushuaia", "Ushuaia");

    private final String slug;
    private final String displayName;

    Location(final String slug, final String displayName) {
        this.slug = slug;
        this.displayName = displayName;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static Location fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "location");
    }

    public static java.util.Optional<Location> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}
