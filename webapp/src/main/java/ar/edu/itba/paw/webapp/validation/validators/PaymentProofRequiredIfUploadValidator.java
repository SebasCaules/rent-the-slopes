package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.webapp.form.PaymentProofProvider;
import ar.edu.itba.paw.webapp.validation.annotations.PaymentProofRequiredIfUpload;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class PaymentProofRequiredIfUploadValidator
        implements ConstraintValidator<PaymentProofRequiredIfUpload, PaymentProofProvider> {

    @Override
    public boolean isValid(final PaymentProofProvider form, final ConstraintValidatorContext context) {
        if (form == null) return true;
        final PaymentMethod method = form.getPaymentMethod();
        // A null method means the field-level @NotNull will already report the error; do not
        // also fail this constraint, otherwise the user sees a misleading "proof required" message.
        if (method == null || method == PaymentMethod.CASH) {
            return true;
        }
        // UPLOAD path: paymentProof must be present and non-empty.
        final MultipartFile file = form.getPaymentProof();
        if (file != null && !file.isEmpty()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("{validation.paymentProof.required}")
                .addPropertyNode("paymentProof")
                .addConstraintViolation();
        return false;
    }
}
