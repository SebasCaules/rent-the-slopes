package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.HasTimeRange;
import ar.edu.itba.paw.webapp.validation.annotations.ValidPickupSpotTimeRange;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.time.LocalTime;

public class ValidPickupSpotTimeRangeValidator
        implements ConstraintValidator<ValidPickupSpotTimeRange, HasTimeRange> {

    @Override
    public boolean isValid(final HasTimeRange form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final LocalTime from = form.getAvailabilityFrom();
        final LocalTime to = form.getAvailabilityTo();

        // A missing end is reported by @NotNull on the field; this constraint only orders the range.
        if (from == null || to == null) {
            return true;
        }
        if (!from.isBefore(to)) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("availabilityFrom")
                    .addConstraintViolation();
            return false;
        }
        return true;
    }
}
