package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.ValidPickupSpotTimeRange;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.time.LocalTime;

/**
 * Form for adding/editing a pickup spot in the user's catalog (My Profile). A spot is a free-text
 * description plus a mandatory time range. The {@code from < to} rule is enforced by the class-level
 * {@code @ValidPickupSpotTimeRange}; both ends are mandatory (a catalog spot always has a schedule).
 */
@ValidPickupSpotTimeRange
public class PickupSpotForm implements HasTimeRange {

    public static final int DESCRIPTION_MAX_LENGTH = 200;

    @NotBlank
    @Size(max = DESCRIPTION_MAX_LENGTH)
    private String description;

    @NotNull
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime availabilityFrom;

    @NotNull
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime availabilityTo;

    public String getDescription() { return description; }
    public void setDescription(final String description) { this.description = description; }

    @Override
    public LocalTime getAvailabilityFrom() { return availabilityFrom; }
    public void setAvailabilityFrom(final LocalTime availabilityFrom) { this.availabilityFrom = availabilityFrom; }

    @Override
    public LocalTime getAvailabilityTo() { return availabilityTo; }
    public void setAvailabilityTo(final LocalTime availabilityTo) { this.availabilityTo = availabilityTo; }
}
