package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.ReviewImagesValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Validates optional review photos: count (≤ {@link #maxFiles}), file size (≤ {@link #maxSizeMb} MB)
 * and MIME type (PNG/JPEG only).
 *
 * <p><b>Note:</b> each validated file is treated as a new upload that will produce a distinct
 * {@code image_id}. Re-using an existing {@code Image} entity by reference
 * (e.g. via {@code em.getReference(Image.class, id)}) is not supported here and would risk
 * violating the {@code UNIQUE(review_id, image_id)} constraint on the {@code review_images} table.
 */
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
