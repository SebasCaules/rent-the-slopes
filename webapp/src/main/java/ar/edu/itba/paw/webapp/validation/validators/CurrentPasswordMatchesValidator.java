package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.validation.annotations.CurrentPasswordMatches;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

@Component
public class CurrentPasswordMatchesValidator implements ConstraintValidator<CurrentPasswordMatches, String> {

    @Autowired
    private UserService userService;

    @Override
    public boolean isValid(final String raw, final ConstraintValidatorContext context) {
        if (raw == null || raw.isEmpty()) {
            return true;
        }
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return false;
        }
        return userService.verifyPassword(auth.getName(), raw);
    }
}
