package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.NonOverlappingPauseValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint: the requested pause range must not overlap a rent that still occupies the
 * product's dates, nor an existing manual pause. The error is bound to the {@code pauseTo} field so it
 * renders next to the calendar. The owning service re-checks the same rule inside its transaction as
 * defense-in-depth against a TOCTOU race.
 */
@Documented
@Constraint(validatedBy = NonOverlappingPauseValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface NonOverlappingPause {

    String message() default "{validation.pause.overlaps}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
