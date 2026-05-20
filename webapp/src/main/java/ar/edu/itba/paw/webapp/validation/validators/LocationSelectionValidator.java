package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.form.RequestLocationForm;
import ar.edu.itba.paw.webapp.validation.annotations.ValidLocationSelection;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class LocationSelectionValidator implements ConstraintValidator<ValidLocationSelection, PublishProductForm> {

    @Override
    public boolean isValid(final PublishProductForm form, final ConstraintValidatorContext ctx) {
        if (form == null) return true;
        if (form.getLocationId() != null) return true;

        final RequestLocationForm req = form.getRequestLocation();
        if (req != null && !isBlank(req.getName()) && !isBlank(req.getCountryRegion())) {
            return true;
        }

        ctx.disableDefaultConstraintViolation();
        ctx.buildConstraintViolationWithTemplate(ctx.getDefaultConstraintMessageTemplate())
                .addPropertyNode("locationId")
                .addConstraintViolation();
        return false;
    }

    private static boolean isBlank(final String s) {
        return s == null || s.trim().isEmpty();
    }
}
