package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.ValidAvailabilityRangeValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint for an optional availability range: both ends null (no override)
 * or both set with {@code from < to} are valid; exactly one end set is invalid.
 */
@Documented
@Constraint(validatedBy = ValidAvailabilityRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidAvailabilityRange {

    String message() default "{product.availability.incomplete}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
