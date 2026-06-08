package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.validation.ProductPaymentSelection;
import ar.edu.itba.paw.webapp.validation.annotations.ValidProductPaymentMethods;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

/**
 * Enforces the per-product payment-method rules:
 * <ul>
 *   <li>at least one method (cash or bank transfer) must be selected — bound to {@code acceptsCash};</li>
 *   <li>if bank transfer is selected, the provider must have a CBU — bound to {@code acceptsBankTransfer}.</li>
 * </ul>
 */
public class ProductPaymentMethodsValidator
        implements ConstraintValidator<ValidProductPaymentMethods, ProductPaymentSelection> {

    private static final String CASH_FIELD = "acceptsCash";
    private static final String BANK_TRANSFER_FIELD = "acceptsBankTransfer";

    @Override
    public boolean isValid(final ProductPaymentSelection form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        boolean valid = true;

        if (!form.isAcceptsCash() && !form.isAcceptsBankTransfer()) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("{product.payment.required}")
                    .addPropertyNode(CASH_FIELD)
                    .addConstraintViolation();
            valid = false;
        }

        if (form.isAcceptsBankTransfer() && !form.isProviderHasCbu()) {
            if (valid) {
                context.disableDefaultConstraintViolation();
            }
            context.buildConstraintViolationWithTemplate("{product.payment.cbuRequired}")
                    .addPropertyNode(BANK_TRANSFER_FIELD)
                    .addConstraintViolation();
            valid = false;
        }

        return valid;
    }
}
