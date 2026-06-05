package ar.edu.itba.paw.webapp.util;

import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;

/**
 * Presentation-layer date/time formatting, exposed to JSP/JSTL as EL functions
 * (see {@code WEB-INF/paw-functions.tld}, prefix {@code pawfn}). Lives in
 * {@code webapp} on purpose: formatting is a view concern, the domain models keep
 * the raw temporal getters ({@code LocalDate}/{@code LocalDateTime}) as the source
 * of truth. Accepts {@link TemporalAccessor} so a single function name serves both
 * {@code LocalDate} and {@code LocalDateTime} (EL functions cannot be overloaded).
 */
public final class DisplayFormat {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private DisplayFormat() {
        // utility class — not instantiable
    }

    public static String fmtDateTime(final TemporalAccessor value) {
        return value != null ? DATETIME.format(value) : "";
    }

    public static String fmtDate(final TemporalAccessor value) {
        return value != null ? DATE.format(value) : "";
    }
}
