package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.UniqueDeliverySpotsValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint: a form's delivery spots must not contain duplicates (compared
 * trimmed and case-insensitive). This is the single guarantee against two equal active
 * delivery spots for a product — there is no UNIQUE constraint in the DB (insert-always
 * soft-delete strategy), and the submitted list is the product's full active set.
 */
@Documented
@Constraint(validatedBy = UniqueDeliverySpotsValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface UniqueDeliverySpots {

    String message() default "{product.deliverySpots.duplicate}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
