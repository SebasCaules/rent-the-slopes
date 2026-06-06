package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.validation.annotations.PastOrPresentDate;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.time.LocalDate;

public class PastOrPresentDateValidator implements ConstraintValidator<PastOrPresentDate, LocalDate> {

    @Override
    public boolean isValid(final LocalDate value, final ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }

        return !value.isAfter(LocalDate.now());
    }
}
