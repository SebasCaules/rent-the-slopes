package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.webapp.validation.annotations.ProviderSettableStatus;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class ProviderSettableStatusValidator
        implements ConstraintValidator<ProviderSettableStatus, ProductStatus> {

    @Override
    public boolean isValid(final ProductStatus value, final ConstraintValidatorContext context) {
        // null is a separate concern handled by @NotNull. A provider may only move the publication to
        // one of the statuses the UI offers (ACTIVE/PAUSED/DELETED); system/admin states are rejected.
        return value == null || value.isProviderSettable();
    }
}
