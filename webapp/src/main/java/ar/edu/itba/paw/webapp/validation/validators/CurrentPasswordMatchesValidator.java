package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthenticationFacade;
import ar.edu.itba.paw.webapp.validation.annotations.CurrentPasswordMatches;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.Optional;

@Component
public class CurrentPasswordMatchesValidator implements ConstraintValidator<CurrentPasswordMatches, String> {

    @Autowired
    private UserService userService;

    @Autowired
    private AuthenticationFacade authenticationFacade;

    @Override
    public boolean isValid(final String raw, final ConstraintValidatorContext context) {
        if (raw == null || raw.isEmpty()) {
            return true;
        }
        final Optional<String> usernameOpt = authenticationFacade.getCurrentUsername();
        if (usernameOpt.isEmpty()) {
            return false;
        }
        return userService.verifyPassword(usernameOpt.get(), raw);
    }
}
