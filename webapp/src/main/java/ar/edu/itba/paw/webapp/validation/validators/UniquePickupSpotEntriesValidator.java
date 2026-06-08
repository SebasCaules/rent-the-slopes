package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.HasPickupSpotSelection;
import ar.edu.itba.paw.webapp.form.NewPickupSpotFormEntry;
import ar.edu.itba.paw.webapp.validation.annotations.UniquePickupSpotEntries;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class UniquePickupSpotEntriesValidator
        implements ConstraintValidator<UniquePickupSpotEntries, HasPickupSpotSelection> {

    @Override
    public boolean isValid(final HasPickupSpotSelection form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final List<NewPickupSpotFormEntry> newSpots = form.getNewSpots();
        if (newSpots == null) {
            return true;
        }
        final Set<String> seen = new HashSet<>();
        for (final NewPickupSpotFormEntry entry : newSpots) {
            if (entry == null || !entry.isComplete()) {
                continue;   // empty/half-filled rows are handled by @ValidNewPickupSpotEntries
            }
            final String key = entry.getDescription().trim().toLowerCase(Locale.ROOT);
            if (!seen.add(key)) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                        .addPropertyNode("newSpots")
                        .addConstraintViolation();
                return false;
            }
        }
        return true;
    }
}
