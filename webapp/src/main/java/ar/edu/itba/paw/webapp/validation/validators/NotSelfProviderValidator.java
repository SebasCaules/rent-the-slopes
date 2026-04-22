package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.form.RentForm;
import ar.edu.itba.paw.webapp.validation.annotations.NotSelfProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class NotSelfProviderValidator implements ConstraintValidator<NotSelfProvider, RentForm> {

    @Autowired
    private PublicationService publicationService;

    @Override
    public boolean isValid(final RentForm form, final ConstraintValidatorContext context) {
        if (form == null || form.getProductId() == null) {
            return true;
        }

        final Long userId = resolveCurrentUserId();
        if (userId == null) {
            return true;
        }

        final Publication publication;
        try {
            publication = publicationService.getPublicationByProductId(form.getProductId());
        } catch (ResourceNotFoundException e) {
            return true;
        }

        if (!publication.getProviderId().equals(userId)) {
            return true;
        }

        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("productId")
                .addConstraintViolation();
        return false;
    }

    private Long resolveCurrentUserId() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AuthUser)) {
            return null;
        }
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }
}
