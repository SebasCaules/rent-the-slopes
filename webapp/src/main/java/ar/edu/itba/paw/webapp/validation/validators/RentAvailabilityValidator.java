package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.webapp.form.RentForm;
import ar.edu.itba.paw.webapp.validation.annotations.ValidRentAvailability;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

@Component
public class RentAvailabilityValidator implements ConstraintValidator<ValidRentAvailability, RentForm> {

    @Autowired
    private RentService rentService;

    @Override
    public boolean isValid(final RentForm form, final ConstraintValidatorContext context) {
        if (form == null || form.getProductId() == null || form.getStartDate() == null || form.getEndDate() == null) {
            return true;
        }

        if (!rentService.hasConflictingRent(form.getProductId(), form.getStartDate(), form.getEndDate())) {
            return true;
        }

        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("endDate")
                .addConstraintViolation();
        return false;
    }
}