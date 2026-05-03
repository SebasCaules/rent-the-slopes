package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.EditProductForm;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.validation.annotations.NoSpecialMatchingDefault;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class NoSpecialMatchingDefaultValidator
        implements ConstraintValidator<NoSpecialMatchingDefault, EditProductForm> {

    @Override
    public boolean isValid(final EditProductForm form, final ConstraintValidatorContext context) {
        if (form == null || form.getPrice() == null || form.getSpecialPrices() == null) {
            return true;
        }
        final boolean hasConflict = form.getSpecialPrices().stream()
                .filter(sp -> sp.getAmount() != null)
                .anyMatch(sp -> sp.getAmount().compareTo(form.getPrice()) == 0);
        if (hasConflict) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("specialPrices")
                    .addConstraintViolation();
            return false;
        }
        return true;
    }
}
