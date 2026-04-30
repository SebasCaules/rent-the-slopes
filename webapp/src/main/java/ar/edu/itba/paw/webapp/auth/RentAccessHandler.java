package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RentAccessHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(RentAccessHandler.class);

    private final RentService rentService;
    private final PublicationService publicationService;

    @Autowired
    public RentAccessHandler(final RentService rentService, final PublicationService publicationService) {
        this.rentService = rentService;
        this.publicationService = publicationService;
    }

    /** Returns true if the authenticated user is the renter AND is not the owner of the product. */
    public boolean canCreateRent(final Authentication auth, final String productIdStr, final String renterIdStr) {
        final Long userId = resolveUserId(auth);
        if (userId == null) return false;
        if (renterIdStr == null || !renterIdStr.equals(userId.toString())) return false;
        try {
            final Publication publication = publicationService.getPublicationByProductId(Long.parseLong(productIdStr));
            return !publication.getProviderId().equals(userId);
        } catch (NumberFormatException | ResourceNotFoundException e) {
            LOGGER.warn("canCreateRent rejected: productId={}, reason={}", productIdStr, e.getMessage());
            return false;
        }
    }

    /** Returns true if the authenticated user is a participant (renter OR provider) of the rent. */
    public boolean canAccess(final Authentication auth, final String rentIdStr) {
        final Long userId = resolveUserId(auth);
        if (userId == null) return false;
        final Optional<Rent> rentOpt = resolveRent(rentIdStr);
        if (rentOpt.isEmpty()) return false;
        return isParticipant(rentOpt.get(), userId);
    }

    // --- private helpers ---

    private Long resolveUserId(final Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AuthUser)) {
            return null;
        }
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }

    private Optional<Rent> resolveRent(final String rentIdStr) {
        if (rentIdStr == null) return Optional.empty();
        try {
            return rentService.findById(Long.parseLong(rentIdStr));
        } catch (NumberFormatException e) {
            LOGGER.warn("Invalid rent id format: {}", rentIdStr);
            return Optional.empty();
        }
    }

    private boolean isParticipant(final Rent rent, final Long userId) {
        final boolean isRenter   = rent.getRenterId().equals(userId);
        final boolean isProvider = rent.getProduct() != null
                && rent.getProduct().getProviderId().equals(userId);
        return isRenter || isProvider;
    }
}
