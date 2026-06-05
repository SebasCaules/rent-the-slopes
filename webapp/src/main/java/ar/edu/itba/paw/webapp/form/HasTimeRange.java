package ar.edu.itba.paw.webapp.form;

import java.time.LocalTime;

/**
 * Contract for forms carrying a pickup-spot time range, so the
 * {@code @ValidPickupSpotTimeRange} validator stays decoupled from any specific form.
 * Both ends are mandatory for a catalog spot, so the cross-field rule reduces to {@code from < to}.
 */
public interface HasTimeRange {
    LocalTime getAvailabilityFrom();
    LocalTime getAvailabilityTo();
}
