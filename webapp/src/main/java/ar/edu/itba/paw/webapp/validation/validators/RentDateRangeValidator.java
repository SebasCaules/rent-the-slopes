package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.RentForm;
import ar.edu.itba.paw.webapp.validation.annotations.ValidRentDateRange;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class RentDateRangeValidator implements ConstraintValidator<ValidRentDateRange, RentForm> {

    @Override
    public boolean isValid(final RentForm form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }

        if (form.getStartDate() == null || form.getEndDate() == null) {
            return true;
        }

        if (form.getStartDate().isBefore(form.getEndDate())) {
            return true;
        }

        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("endDate")
                .addConstraintViolation();
        return false;
    }
}
