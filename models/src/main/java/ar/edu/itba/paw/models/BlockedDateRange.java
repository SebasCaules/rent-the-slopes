package ar.edu.itba.paw.models;

import java.time.LocalDate;

public final class BlockedDateRange {
    private final String from;
    private final String to;

    public BlockedDateRange(final LocalDate from, final LocalDate to) {
        // ISO format yyyy-MM-dd — contract with the calendar JS frontend.
        this.from = from != null ? from.toString() : null;
        this.to   = to   != null ? to.toString()   : null;
    }

    public String getFrom() { return from; }
    public String getTo()   { return to; }
}
