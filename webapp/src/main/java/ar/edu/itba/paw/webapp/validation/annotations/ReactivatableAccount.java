package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.ReactivatableAccountValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint for the self-reactivation form: the email + password must identify a
 * SELF-deactivated account. Renders inline form errors (credentials / not-self) instead of letting
 * the service throw a 403/409 page. The service still re-checks defensively (PAW critical-rule
 * pattern: validator + service guard).
 */
@Documented
@Constraint(validatedBy = ReactivatableAccountValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ReactivatableAccount {

    String message() default "{validation.account.reactivate.credentials}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
