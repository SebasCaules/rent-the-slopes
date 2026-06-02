package ar.edu.itba.paw.models;

import java.time.LocalTime;
import java.util.Objects;

/**
 * Immutable time range with both ends present (e.g. a resolved effective availability window).
 * Absence of a range is represented by an empty {@link java.util.Optional}, not by a null instance.
 */
public class TimeRange {

    private final LocalTime from;
    private final LocalTime to;

    public TimeRange(final LocalTime from, final LocalTime to) {
        this.from = from;
        this.to = to;
    }

    public LocalTime getFrom() { return from; }
    public LocalTime getTo()   { return to; }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TimeRange)) {
            return false;
        }
        final TimeRange other = (TimeRange) o;
        return Objects.equals(from, other.from) && Objects.equals(to, other.to);
    }

    @Override
    public int hashCode() {
        return Objects.hash(from, to);
    }
}
