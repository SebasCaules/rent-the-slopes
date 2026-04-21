package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.validation.annotations.PasswordsMatch;
import org.springframework.beans.BeanWrapperImpl;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class PasswordsMatchValidator implements ConstraintValidator<PasswordsMatch, Object> {

    private String passwordField;
    private String confirmField;

    @Override
    public void initialize(final PasswordsMatch annotation) {
        this.passwordField = annotation.password();
        this.confirmField = annotation.confirmPassword();
    }

    @Override
    public boolean isValid(final Object target, final ConstraintValidatorContext context) {
        if (target == null) {
            return true;
        }
        final BeanWrapperImpl wrapper = new BeanWrapperImpl(target);
        final Object password = wrapper.getPropertyValue(passwordField);
        final Object confirm = wrapper.getPropertyValue(confirmField);
        if (password == null || confirm == null) {
            return true;
        }
        if (password.equals(confirm)) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode(confirmField)
                .addConstraintViolation();
        return false;
    }
}
