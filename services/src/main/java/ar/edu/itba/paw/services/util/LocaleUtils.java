package ar.edu.itba.paw.services.util;

import java.util.Locale;

/**
 * Single source of truth for resolving a user's preferred-language tag into a {@link Locale}.
 *
 * <p>Replaces the {@code parseLocale} / {@code resolveLocale} / {@code userLocale} helpers that were
 * duplicated across seven {@code *ServiceImpl} classes, each hardcoding the {@code "es"} fallback.
 * Emails must be sent in the recipient's preferred language; when that is absent we fall back to the
 * application default locale (Spanish, matching the default {@code messages.properties} bundle).</p>
 */
public final class LocaleUtils {

    /**
     * Application default locale, used when a user has no preferred language set.
     * Matches the default (no-suffix) {@code messages.properties} bundle, which is Spanish.
     */
    public static final Locale DEFAULT_LOCALE = Locale.forLanguageTag("es");

    private LocaleUtils() {
        // utility class — not instantiable
    }

    /**
     * Resolves a BCP 47 language tag (e.g. the value of {@code User.getPreferredLanguage()}) into a
     * {@link Locale}, falling back to {@link #DEFAULT_LOCALE} when the tag is missing.
     *
     * @param tag the preferred-language tag; may be {@code null} or blank
     * @return the matching {@link Locale}, never {@code null}
     */
    public static Locale fromLanguageTag(final String tag) {
        if (tag == null || tag.trim().isEmpty()) {
            return DEFAULT_LOCALE;
        }
        return Locale.forLanguageTag(tag);
    }

    /**
     * Returns the given locale, or {@link #DEFAULT_LOCALE} when it is {@code null}. For callers that
     * already hold a resolved {@link Locale} (e.g. an email payload's recipient locale) and only need
     * the missing-value fallback.
     *
     * @param locale the locale to use; may be {@code null}
     * @return {@code locale} when non-null, otherwise {@link #DEFAULT_LOCALE}; never {@code null}
     */
    public static Locale orDefault(final Locale locale) {
        return locale != null ? locale : DEFAULT_LOCALE;
    }
}
