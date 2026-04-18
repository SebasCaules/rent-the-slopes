package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.webapp.validation.annotations.ValidCategory;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class ValidCategoryValidator implements ConstraintValidator<ValidCategory, String> {

    @Override
    public boolean isValid(final String value, final ConstraintValidatorContext context) {
        if (value == null || value.trim().isEmpty()) {
            return true;
        }

        try {
            Category.valueOf(value.trim());
            return true;
        } catch (final IllegalArgumentException ex) {
            return false;
        }
    }
}