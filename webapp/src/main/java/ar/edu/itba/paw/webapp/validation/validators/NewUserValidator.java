package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.validation.annotations.NewUser;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.Optional;

/**
 * Class-level so it can read both the email and the admin-invite token off the form. When a token is
 * present, the registration is an admin-invite acceptance which is validated server-side against the
 * token ({@code UserServiceImpl#registerOrLinkGuest}); the invited email legitimately already exists
 * as a stub, so the uniqueness check is skipped. The violation is bound back to the {@code email}
 * field so {@code <form:errors path="email"/>} renders it.
 */
@Component
public class NewUserValidator implements ConstraintValidator<NewUser, Object> {

    @Autowired
    private UserService userService;

    private String emailField;
    private String adminInviteTokenField;

    @Override
    public void initialize(final NewUser annotation) {
        this.emailField = annotation.email();
        this.adminInviteTokenField = annotation.adminInviteToken();
    }

    @Override
    public boolean isValid(final Object target, final ConstraintValidatorContext context) {
        if (target == null) {
            return true;
        }
        final BeanWrapperImpl wrapper = new BeanWrapperImpl(target);
        final Object emailValue = wrapper.getPropertyValue(emailField);
        final String email = emailValue == null ? null : emailValue.toString();
        if (email == null || email.isBlank()) {
            return true; // @NotBlank / @Email handle missing or malformed fields.
        }

        final Object tokenValue = wrapper.getPropertyValue(adminInviteTokenField);
        final String token = tokenValue == null ? null : tokenValue.toString();
        if (token != null && !token.isBlank()) {
            // Admin-invite acceptance: the token (not this email) identifies the account, and the
            // service validates it. Skip uniqueness so the invited email is not rejected here.
            return true;
        }

        final Optional<User> maybe = userService.findByEmail(email);
        if (maybe.isEmpty()) {
            return true;
        }
        final User user = maybe.get();
        final boolean hasNoPassword = user.getPassword() == null || user.getPassword().isEmpty();
        if (!hasNoPassword) {
            // Real registered account → default "email already used" message, bound to the email field.
            return reject(context, "{validation.register.email.alreadyUsed}");
        }
        // The email belongs to a stub (no password yet). An admin-invite stub must NOT be claimed via
        // the public register form with no token: tell the user their invite is waiting in their inbox.
        if (user.isInvitedAsAdmin()) {
            return reject(context, "{validation.register.email.adminInvitePending}");
        }
        // Guest stub (host-created without password): allow linear registration (link-existing-guest flow).
        return true;
    }

    private boolean reject(final ConstraintValidatorContext context, final String messageTemplate) {
        context.disableDefaultConstraintViolation();
        // Field-level node so <form:errors path="email"/> renders the message next to the input.
        context.buildConstraintViolationWithTemplate(messageTemplate)
                .addPropertyNode(emailField)
                .addConstraintViolation();
        return false;
    }
}
