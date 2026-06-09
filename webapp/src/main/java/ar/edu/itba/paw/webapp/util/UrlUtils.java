package ar.edu.itba.paw.webapp.util;

import org.springframework.util.MultiValueMap;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.UriComponentsBuilder;

public final class UrlUtils {

    private UrlUtils() {}

    /**
     * Returns a redirect that strips every empty-string param from the URL, or {@code null} when
     * no cleanup is needed (all values are already non-empty or absent).
     *
     * <p>Controllers receive the full param map via
     * {@code @RequestParam MultiValueMap<String, String> allParams}. All non-empty values
     * (including multi-value params) are preserved verbatim; params whose every value is
     * {@code ""} are dropped entirely.
     */
    public static ModelAndView redirectIfEmptyParams(final String path,
                                                     final MultiValueMap<String, String> allParams) {
        final boolean hasEmpty = allParams.values().stream()
                .flatMap(java.util.List::stream)
                .anyMatch(String::isEmpty);
        if (!hasEmpty) return null;
        final UriComponentsBuilder uri = UriComponentsBuilder.fromPath(path);
        allParams.forEach((name, values) -> {
            final String[] nonEmpty = values.stream()
                    .filter(v -> !v.isEmpty())
                    .toArray(String[]::new);
            if (nonEmpty.length > 0) uri.queryParam(name, (Object[]) nonEmpty);
        });
        return new ModelAndView("redirect:" + uri.build().encode().toUriString());
    }
}
