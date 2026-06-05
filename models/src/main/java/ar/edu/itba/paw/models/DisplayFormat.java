package ar.edu.itba.paw.models;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class DisplayFormat {

    public static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private DisplayFormat() {
    }

    public static String fmtDateTime(final LocalDateTime v) {
        return v != null ? v.format(DATETIME) : "";
    }

    public static String fmtDate(final LocalDateTime v) {
        return v != null ? v.format(DATE) : "";
    }

    public static String fmtDate(final LocalDate v) {
        return v != null ? v.format(DATE) : "";
    }
}
