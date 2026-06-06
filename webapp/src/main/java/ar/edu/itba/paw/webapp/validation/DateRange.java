package ar.edu.itba.paw.webapp.validation;

import java.time.LocalDate;

public interface DateRange {
    LocalDate getRangeFrom();
    LocalDate getRangeTo();
    String getRangeErrorField();

    /**
     * Whether a single-day range (rangeFrom == rangeTo) is acceptable. Defaults to {@code false}
     * (the range must span at least two distinct days). Forms that filter over a closed,
     * inclusive interval (e.g. the admin reports date filter) override this to {@code true}.
     */
    default boolean allowsSameDay() {
        return false;
    }
}
