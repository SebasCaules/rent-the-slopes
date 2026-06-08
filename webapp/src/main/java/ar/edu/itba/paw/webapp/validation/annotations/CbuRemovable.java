package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.CbuRemovableValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint: the CBU may not be cleared while the provider has a product offering bank
 * transfer or an unsettled bank-transfer rent (the invariant that keeps a CBU present whenever bank
 * transfer is on offer). The violation binds to {@code cbu}. Changing the CBU to another value is allowed.
 */
@Documented
@Constraint(validatedBy = CbuRemovableValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface CbuRemovable {

    String message() default "{cbu.removeBlocked}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
