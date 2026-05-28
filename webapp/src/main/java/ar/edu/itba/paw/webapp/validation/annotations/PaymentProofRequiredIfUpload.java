package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.PaymentProofRequiredIfUploadValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint for {@code InitiatePaymentForm}: requires a non-empty
 * {@code paymentProof} only when {@code paymentMethod == UPLOAD}. When the renter
 * picks {@code CASH} (escape hatch for the no-CBU case), the file is not required.
 */
@Documented
@Constraint(validatedBy = PaymentProofRequiredIfUploadValidator.class)
@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface PaymentProofRequiredIfUpload {

    String message() default "{validation.paymentProof.required}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
