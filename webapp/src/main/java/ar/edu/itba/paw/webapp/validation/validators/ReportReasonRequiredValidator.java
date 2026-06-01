package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.webapp.validation.annotations.ReportReasonRequired;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class ReportReasonRequiredValidator implements ConstraintValidator<ReportReasonRequired, ReportReason> {

    @Override
    public boolean isValid(final ReportReason value, final ConstraintValidatorContext context) {
        // A null reason means the empty placeholder option was submitted: reject it.
        return value != null;
    }
}
