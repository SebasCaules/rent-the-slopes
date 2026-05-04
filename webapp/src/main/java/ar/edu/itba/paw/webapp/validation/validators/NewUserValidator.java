package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.validation.annotations.NewUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

@Component
public class NewUserValidator implements ConstraintValidator<NewUser, String> {

    @Autowired
    private UserService userService;

    @Override
    public boolean isValid(final String email, final ConstraintValidatorContext context) {
        return userService.findByEmail(email)
                .map(user -> user.getPassword() == null || user.getPassword().isEmpty())
                .orElse(true);
    }
}
