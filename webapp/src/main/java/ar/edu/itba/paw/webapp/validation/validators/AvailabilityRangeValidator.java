package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.UpdateAvailabilityForm;
import ar.edu.itba.paw.webapp.validation.annotations.AvailabilityRange;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.time.LocalTime;

public class AvailabilityRangeValidator implements ConstraintValidator<AvailabilityRange, UpdateAvailabilityForm> {

    @Override
    public boolean isValid(final UpdateAvailabilityForm form, final ConstraintValidatorContext context) {
        if (form == null) return true;
        final LocalTime from = form.toLocalTimeFrom();
        final LocalTime to = form.toLocalTimeTo();
        if (from == null || to == null) {
            return true;
        }
        if (from.isBefore(to)) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("hourTo")
                .addConstraintViolation();
        return false;
    }
}
