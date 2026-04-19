package ar.edu.itba.paw.models.enums;

public enum Location implements HasDisplayName {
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

    public String getSlug() {
        return slug;
    }

    public static Location fromSlug(String slug) {
        for (Location location : values()) {
            if (location.slug.equalsIgnoreCase(slug)) {
                return location;
            }
        }
        throw new IllegalArgumentException("Invalid location slug: " + slug);
    }

    public String getDisplayName() {
        return displayName;
    }
}
