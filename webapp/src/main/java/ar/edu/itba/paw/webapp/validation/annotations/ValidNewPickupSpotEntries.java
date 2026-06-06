package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.ValidNewPickupSpotEntriesValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Field-level constraint on the inline "new pickup spots" list: every entry is either fully empty
 * (all three blank — skipped on submit) or complete (non-blank description plus an ordered
 * {@code from < to} time range). A half-filled row is invalid.
 */
@Documented
@Constraint(validatedBy = ValidNewPickupSpotEntriesValidator.class)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidNewPickupSpotEntries {

    String message() default "{product.pickupSpots.newSpot.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
