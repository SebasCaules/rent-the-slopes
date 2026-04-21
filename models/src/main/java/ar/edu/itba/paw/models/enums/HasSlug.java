package ar.edu.itba.paw.models.enums;

public interface HasSlug {
    String getSlug();

    static <E extends Enum<E> & HasSlug> E fromSlug(final String slug, final E[] values, final String enumName) {
        for (final E value : values) {
            if (value.getSlug().equalsIgnoreCase(slug)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Invalid " + enumName + " slug: " + slug);
    }
}