package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.DeactivationSource;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.validation.annotations.ReactivatableAccount;
import ar.edu.itba.paw.webapp.validation.interfaces.EmailAndPasswordHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.Optional;

@Component
public class ReactivatableAccountValidator
        implements ConstraintValidator<ReactivatableAccount, EmailAndPasswordHolder> {

    private final UserService userService;

    @Autowired
    public ReactivatableAccountValidator(final UserService userService) {
        this.userService = userService;
    }

    @Override
    public boolean isValid(final EmailAndPasswordHolder form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final String email = form.getEmail();
        final String password = form.getPassword();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return true; // @NotBlank handles missing fields
        }

        // Credentials first: never reveal account state to someone who doesn't know the password.
        // Single DB lookup — findByEmailAndPassword returns the user only when the password matches
        // (empty for unknown email OR wrong password, so both map to the same "credentials" error).
        final Optional<User> maybeUser = userService.findByEmailAndPassword(email, password);
        if (maybeUser.isEmpty()) {
            return bindError(context, "password", "{validation.account.reactivate.credentials}");
        }

        // Correct credentials but the account is not self-recoverable (already active or admin ban).
        final User user = maybeUser.get();
        if (user.isEnabled() || user.getDeactivationSource() != DeactivationSource.SELF) {
            return bindError(context, "email", "{validation.account.reactivate.notSelf}");
        }
        return true;
    }

    private boolean bindError(final ConstraintValidatorContext context, final String field,
                              final String template) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(template)
                .addPropertyNode(field)
                .addConstraintViolation();
        return false;
    }
}
