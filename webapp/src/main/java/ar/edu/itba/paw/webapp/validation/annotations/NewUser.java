package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.NewUserValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = NewUserValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface NewUser {

    String message() default "{validation.register.email.alreadyUsed}";

    /** Form property holding the email to check for uniqueness. */
    String email() default "email";

    /** Form property holding the admin-invite token. When present and non-blank the registration is
     *  an admin-invite acceptance (validated server-side against the token), so the uniqueness check
     *  is skipped — otherwise the invited email would be rejected as "already used". */
    String adminInviteToken() default "adminInviteToken";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}