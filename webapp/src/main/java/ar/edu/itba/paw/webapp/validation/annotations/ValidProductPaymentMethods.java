package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.ProductPaymentMethodsValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint for a publish/edit product form: at least one payment method must be selected,
 * and when bank transfer is selected the provider must have a CBU configured. The two violations bind to
 * {@code acceptsCash} and {@code acceptsBankTransfer} respectively so they render next to the checkboxes.
 */
@Documented
@Constraint(validatedBy = ProductPaymentMethodsValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidProductPaymentMethods {

    String message() default "{product.payment.required}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
