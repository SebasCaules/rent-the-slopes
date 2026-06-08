package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.validation.CbuClearable;
import ar.edu.itba.paw.webapp.validation.annotations.CbuRemovable;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

/**
 * Rejects clearing the CBU (empty value) while the provider still has a bank-transfer obligation
 * (a product offering bank transfer or an unsettled bank-transfer rent). The violation is bound to the
 * {@code cbu} field. A non-empty CBU is always valid here (the format check is a separate constraint).
 */
public class CbuRemovableValidator implements ConstraintValidator<CbuRemovable, CbuClearable> {

    private static final String CBU_FIELD = "cbu";

    @Override
    public boolean isValid(final CbuClearable form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final String cbu = form.getCbu();
        final boolean clearing = cbu == null || cbu.trim().isEmpty();
        if (!clearing || !form.isBankTransferObligation()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode(CBU_FIELD)
                .addConstraintViolation();
        return false;
    }
}
