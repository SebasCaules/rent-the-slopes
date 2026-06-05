package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.HasPickupSpotSelection;
import ar.edu.itba.paw.webapp.form.NewPickupSpotFormEntry;
import ar.edu.itba.paw.webapp.validation.annotations.AtLeastOnePickupSpot;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.List;

public class AtLeastOnePickupSpotValidator
        implements ConstraintValidator<AtLeastOnePickupSpot, HasPickupSpotSelection> {

    @Override
    public boolean isValid(final HasPickupSpotSelection form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }

        final List<Long> selected = form.getSelectedSpotIds();
        if (selected != null && selected.stream().anyMatch(id -> id != null)) {
            return true;
        }

        final List<NewPickupSpotFormEntry> newSpots = form.getNewSpots();
        if (newSpots != null && newSpots.stream().anyMatch(e -> e != null && e.isComplete())) {
            return true;
        }

        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("selectedSpotIds")
                .addConstraintViolation();
        return false;
    }
}
