package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.webapp.validation.annotations.AdminSelectableResolution;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class AdminSelectableResolutionValidator
        implements ConstraintValidator<AdminSelectableResolution, ReportResolution> {

    @Override
    public boolean isValid(final ReportResolution value, final ConstraintValidatorContext context) {
        // null is a separate concern handled by @NotNull. An admin may only apply a resolution the
        // resolve form offers; auto-only resolutions (PROVIDER_DELETED_PRODUCT) are rejected.
        return value == null || value.isAdminSelectable();
    }
}
