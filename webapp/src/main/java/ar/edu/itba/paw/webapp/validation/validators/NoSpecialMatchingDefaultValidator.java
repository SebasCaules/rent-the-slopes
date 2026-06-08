package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.HasSpecialPriceList;
import ar.edu.itba.paw.webapp.validation.annotations.NoSpecialMatchingDefault;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class NoSpecialMatchingDefaultValidator
        implements ConstraintValidator<NoSpecialMatchingDefault, HasSpecialPriceList> {

    @Override
    public boolean isValid(final HasSpecialPriceList form, final ConstraintValidatorContext context) {
        if (form == null || form.getPrice() == null || form.getSpecialPriceEntries() == null) {
            return true;
        }
        final boolean hasConflict = form.getSpecialPriceEntries().stream()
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
