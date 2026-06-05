package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.NewPickupSpotFormEntry;
import ar.edu.itba.paw.webapp.validation.annotations.ValidNewPickupSpotEntries;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.time.LocalTime;
import java.util.List;

public class ValidNewPickupSpotEntriesValidator
        implements ConstraintValidator<ValidNewPickupSpotEntries, List<NewPickupSpotFormEntry>> {

    @Override
    public boolean isValid(final List<NewPickupSpotFormEntry> entries, final ConstraintValidatorContext context) {
        if (entries == null || entries.isEmpty()) {
            return true;
        }
        for (final NewPickupSpotFormEntry entry : entries) {
            if (entry == null || entry.isEmpty()) {
                continue;   // a fully blank row is ignored on submit
            }
            // A non-empty row must be complete: description present and an ordered time range.
            if (!entry.isComplete()) {
                return false;
            }
            final LocalTime from = entry.getAvailabilityFrom();
            final LocalTime to = entry.getAvailabilityTo();
            if (!from.isBefore(to)) {
                return false;
            }
        }
        return true;
    }
}
