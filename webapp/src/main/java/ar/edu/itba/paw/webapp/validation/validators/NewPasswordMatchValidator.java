package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.validation.annotations.NewPasswordMatch;
import ar.edu.itba.paw.webapp.validation.interfaces.NewPasswordsMatching;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class NewPasswordMatchValidator implements ConstraintValidator<NewPasswordMatch, NewPasswordsMatching> {

    @Override
    public boolean isValid(final NewPasswordsMatching form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }

        if (form.getNewPassword() == null || form.getConfirmPassword() == null) {
            return true;
        }

        if (form.getNewPassword().equals(form.getConfirmPassword())) {
            return true;
        }

        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("confirmPassword")
                .addConstraintViolation();
        return false;
    }
}
