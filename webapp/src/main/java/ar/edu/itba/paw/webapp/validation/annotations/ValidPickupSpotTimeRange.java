package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.ValidPickupSpotTimeRangeValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint for a pickup-spot time range: both ends are mandatory ({@code @NotNull}
 * reports a missing end), and when both are present the range must be ordered ({@code from < to}).
 * The error is bound to the {@code availabilityFrom} field.
 */
@Documented
@Constraint(validatedBy = ValidPickupSpotTimeRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPickupSpotTimeRange {

    String message() default "{pickupSpot.timeRange.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
