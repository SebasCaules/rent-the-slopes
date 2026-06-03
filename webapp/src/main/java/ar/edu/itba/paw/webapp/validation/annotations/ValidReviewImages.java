package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.ReviewImagesValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = ReviewImagesValidator.class)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidReviewImages {

    String message() default "{validation.reviewForm.reviewImages}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    int maxFiles() default 5;

    long maxSizeMb() default 10;
}
