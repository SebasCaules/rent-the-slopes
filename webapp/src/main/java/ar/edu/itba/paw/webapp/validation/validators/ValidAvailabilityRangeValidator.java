package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.HasAvailabilityRange;
import ar.edu.itba.paw.webapp.validation.annotations.ValidAvailabilityRange;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.time.LocalTime;

public class ValidAvailabilityRangeValidator
        implements ConstraintValidator<ValidAvailabilityRange, HasAvailabilityRange> {

    @Override
    public boolean isValid(final HasAvailabilityRange form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final LocalTime from = form.getAvailabilityFrom();
        final LocalTime to = form.getAvailabilityTo();

        // Both null (no override) or both set => valid; exactly one set => invalid.
        if ((from == null) == (to == null)) {
            // When both are set, the range must be ordered.
            if (from != null && !from.isBefore(to)) {
                bindError(context);
                return false;
            }
            return true;
        }
        bindError(context);
        return false;
    }

    private void bindError(final ConstraintValidatorContext context) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("availabilityFrom")
                .addConstraintViolation();
    }
}
