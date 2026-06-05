package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.webapp.validation.PriceRangeBounds;
import ar.edu.itba.paw.webapp.validation.annotations.ValidPriceRange;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.math.BigDecimal;

/**
 * Rejects a per-currency price range whose minimum exceeds its maximum. A currency with a null bound
 * (no min or no max) is never in conflict. The violation is bound to that currency's {@code maxPrice.<slug>}
 * input so the message renders next to the offending field.
 */
public class PriceRangeValidator implements ConstraintValidator<ValidPriceRange, PriceRangeBounds> {

    private static final String MAX_FIELD = "maxPrice";

    @Override
    public boolean isValid(final PriceRangeBounds form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        boolean valid = true;
        for (final Currency currency : Currency.values()) {
            final BigDecimal min = form.getMin(currency);
            final BigDecimal max = form.getMax(currency);
            if (min == null || max == null || min.compareTo(max) <= 0) {
                continue;
            }
            if (valid) {
                context.disableDefaultConstraintViolation();
            }
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode(MAX_FIELD)
                    .addPropertyNode(currency.getSlug())
                    .addConstraintViolation();
            valid = false;
        }
        return valid;
    }
}
