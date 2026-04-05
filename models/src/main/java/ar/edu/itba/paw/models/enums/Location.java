package ar.edu.itba.paw.models.enums;

public enum Location {
    BARILOCHE("bariloche"),
    SAN_MARTIN("san-martin"),
    MENDOZA("mendoza"),
    USHUAIA("ushuaia");

    private final String slug;

    Location(String slug) {
        this.slug = slug;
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
        switch (this) {
            case BARILOCHE: return "Bariloche";
            case SAN_MARTIN: return "San Martín de los Andes";
            case MENDOZA: return "Mendoza";
            case USHUAIA: return "Ushuaia";
            default: throw new IllegalArgumentException("Unknown location: " + this);
        }
    }
}
