package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.HasDeliverySpots;
import ar.edu.itba.paw.webapp.validation.annotations.UniqueDeliverySpots;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class UniqueDeliverySpotsValidator
        implements ConstraintValidator<UniqueDeliverySpots, HasDeliverySpots> {

    @Override
    public boolean isValid(final HasDeliverySpots form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final List<String> spots = form.getDeliverySpots();
        if (spots == null || spots.isEmpty()) {
            return true;
        }

        final Set<String> seen = new HashSet<>();
        for (final String raw : spots) {
            if (raw == null) {
                continue;   // @NotBlank on each element reports blanks separately
            }
            final String normalized = raw.trim().toLowerCase(Locale.ROOT);
            if (normalized.isEmpty()) {
                continue;
            }
            if (!seen.add(normalized)) {
                bindError(context);
                return false;
            }
        }
        return true;
    }

    private void bindError(final ConstraintValidatorContext context) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("deliverySpots")
                .addConstraintViolation();
    }
}
