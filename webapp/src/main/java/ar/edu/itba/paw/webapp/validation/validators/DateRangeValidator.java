package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.annotations.ValidDateRange;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class DateRangeValidator implements ConstraintValidator<ValidDateRange, DateRange> {

    @Override
    public boolean isValid(final DateRange form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        if (form.getRangeFrom() == null || form.getRangeTo() == null) {
            return true;
        }
        if (form.getRangeFrom().isBefore(form.getRangeTo())) {
            return true;
        }
        if (form.allowsSameDay() && form.getRangeFrom().isEqual(form.getRangeTo())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode(form.getRangeErrorField())
                .addConstraintViolation();
        return false;
    }
}
