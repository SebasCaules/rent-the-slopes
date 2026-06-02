package ar.edu.itba.paw.webapp.form;

import java.time.LocalTime;

/**
 * Contract for forms carrying an optional availability time range, so the
 * {@code @ValidAvailabilityRange} validator stays decoupled from any specific form.
 */
public interface HasAvailabilityRange {
    LocalTime getAvailabilityFrom();
    LocalTime getAvailabilityTo();
}
