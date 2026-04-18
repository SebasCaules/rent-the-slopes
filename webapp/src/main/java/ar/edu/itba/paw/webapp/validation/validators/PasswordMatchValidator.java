package ar.edu.itba.paw.webapp.validation.validators;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

import ar.edu.itba.paw.webapp.form.RegisterForm;
import ar.edu.itba.paw.webapp.validation.annotations.PasswordMatch;

public class PasswordMatchValidator implements ConstraintValidator<PasswordMatch, RegisterForm> {

    @Override
    public boolean isValid(final RegisterForm form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }

        if (form.getPassword() == null || form.getConfirmPassword() == null) {
            return true;
        }

        final boolean passwordsMatch = form.getPassword().equals(form.getConfirmPassword());
        if (passwordsMatch) {
            return true;
        }

        context.disableDefaultConstraintViolation(); //evita que el mensaje de error se asocie a la clase en general (form)
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate()) // usa el mismo mensaje que definimos en la anotación
                .addPropertyNode("confirmPassword") // para q aparezca en este campo
                .addConstraintViolation();
        return false;
    }
}