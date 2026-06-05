package ar.edu.itba.paw.services.dto;

import java.time.LocalTime;

/**
 * Carrier for a pickup spot created inline while publishing/editing a product (a brand-new catalog
 * entry, not one selected from the existing catalog). Plain immutable data — no logic, no webapp deps.
 */
public class NewPickupSpotDto {

    private final String description;
    private final LocalTime availabilityFrom;
    private final LocalTime availabilityTo;

    public NewPickupSpotDto(final String description,
                            final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        this.description = description;
        this.availabilityFrom = availabilityFrom;
        this.availabilityTo = availabilityTo;
    }

    public String getDescription()         { return description; }
    public LocalTime getAvailabilityFrom() { return availabilityFrom; }
    public LocalTime getAvailabilityTo()   { return availabilityTo; }
}
