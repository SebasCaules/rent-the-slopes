package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.AtLeastOnePickupSpotValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint on a publish/edit form: the product must offer at least one pickup spot,
 * counting both spots selected from the catalog and complete spots added inline. A plain
 * {@code @NotEmpty} on the selection list is not enough, because the user may instead add a brand-new
 * spot inline. The error is bound to the {@code selectedSpotIds} field.
 */
@Documented
@Constraint(validatedBy = AtLeastOnePickupSpotValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface AtLeastOnePickupSpot {

    String message() default "{product.pickupSpots.atLeastOne}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
