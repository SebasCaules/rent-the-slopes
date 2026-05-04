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

    static <E extends Enum<E> & HasSlug> java.util.Optional<E> tryFromSlug(final String slug, final E[] values) {
        if (slug == null) return java.util.Optional.empty();
        for (final E value : values) {
            if (value.getSlug().equalsIgnoreCase(slug)) {
                return java.util.Optional.of(value);
            }
        }
        return java.util.Optional.empty();
    }
}