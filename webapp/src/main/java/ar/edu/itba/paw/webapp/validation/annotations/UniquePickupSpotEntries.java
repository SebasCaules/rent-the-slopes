package ar.edu.itba.paw.webapp.validation.annotations;

import ar.edu.itba.paw.webapp.validation.validators.UniquePickupSpotEntriesValidator;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint on a {@link ar.edu.itba.paw.webapp.form.HasPickupSpotSelection} form: no two
 * complete inline new pickup spots may share the same description (normalized: trimmed, case-insensitive).
 * Decoupled from the concrete form via the contract, so it covers publish and edit alike. The error is
 * bound to {@code newSpots}.
 *
 * <p>Catalog-level uniqueness (an inline spot or a profile-added spot duplicating one of the owner's
 * existing ACTIVE spots) is enforced authoritatively in {@code PickupSpotServiceImpl.addSpot}, which owns
 * the {@code userId}; that path throws {@code DuplicatePickupSpotException} (409). This validator only
 * covers the within-form case so the common "typed the same thing twice" mistake gets a field error.
 */
@Documented
@Constraint(validatedBy = UniquePickupSpotEntriesValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface UniquePickupSpotEntries {

    String message() default "{product.pickupSpots.newSpot.duplicate}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
