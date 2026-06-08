package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.HasSpecialPriceList;
import ar.edu.itba.paw.webapp.form.SpecialPriceEntry;
import ar.edu.itba.paw.webapp.validation.annotations.NoOverlappingSpecialPrices;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.time.LocalDate;
import java.util.List;

public class NoOverlappingSpecialPricesValidator
        implements ConstraintValidator<NoOverlappingSpecialPrices, HasSpecialPriceList> {

    @Override
    public boolean isValid(final HasSpecialPriceList form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final List<? extends SpecialPriceEntry> specials = form.getSpecialPriceEntries();
        if (specials == null || specials.size() < 2) {
            return true;
        }

        for (int i = 0; i < specials.size(); i++) {
            final LocalDate fromA = specials.get(i).getPriceFrom();
            final LocalDate toA   = specials.get(i).getPriceTo();
            if (fromA == null || toA == null) continue;

            for (int j = i + 1; j < specials.size(); j++) {
                final LocalDate fromB = specials.get(j).getPriceFrom();
                final LocalDate toB   = specials.get(j).getPriceTo();
                if (fromB == null || toB == null) continue;

                if (!fromA.isAfter(toB) && !fromB.isAfter(toA)) {
                    context.disableDefaultConstraintViolation();
                    context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                            .addPropertyNode("specialPrices")
                            .addConstraintViolation();
                    return false;
                }
            }
        }
        return true;
    }
}
