package ar.edu.itba.paw.webapp.form;

import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.Size;
import java.time.LocalTime;

/**
 * A single brand-new pickup spot typed inline on the publish/edit form (description + time range).
 * An entry is either "empty" (all three blank — ignored on submit) or "complete" (description plus
 * both times, with {@code from < to}). The per-entry rule is enforced by {@code @ValidNewPickupSpotEntries}
 * on the containing list; {@code @NotNull} is intentionally NOT used here so empty rows can be skipped.
 */
public class NewPickupSpotFormEntry {

    @Size(max = PickupSpotForm.DESCRIPTION_MAX_LENGTH)
    private String description;

    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime availabilityFrom;

    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime availabilityTo;

    public boolean isEmpty() {
        return (description == null || description.isBlank())
                && availabilityFrom == null
                && availabilityTo == null;
    }

    public boolean isComplete() {
        return description != null && !description.isBlank()
                && availabilityFrom != null
                && availabilityTo != null;
    }

    public String getDescription() { return description; }
    public void setDescription(final String description) { this.description = description; }

    public LocalTime getAvailabilityFrom() { return availabilityFrom; }
    public void setAvailabilityFrom(final LocalTime availabilityFrom) { this.availabilityFrom = availabilityFrom; }

    public LocalTime getAvailabilityTo() { return availabilityTo; }
    public void setAvailabilityTo(final LocalTime availabilityTo) { this.availabilityTo = availabilityTo; }
}
