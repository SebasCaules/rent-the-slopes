package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RentAccessHandler {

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

    /** Returns true if the authenticated user is the provider of the rent. */
    public boolean isProvider(final Authentication auth, final String rentIdStr) {
        final Long userId = resolveUserId(auth);
        if (userId == null) return false;
        final Optional<Rent> rentOpt = resolveRent(rentIdStr);
        if (rentOpt.isEmpty()) return false;
        final Rent rent = rentOpt.get();
        return rent.getProduct() != null && rent.getProduct().getProviderId().equals(userId);
    }

    /** Returns true if the authenticated user is the renter of the rent. */
    public boolean isRenter(final Authentication auth, final String rentIdStr) {
        final Long userId = resolveUserId(auth);
        if (userId == null) return false;
        final Optional<Rent> rentOpt = resolveRent(rentIdStr);
        if (rentOpt.isEmpty()) return false;
        return rentOpt.get().getRenterId().equals(userId);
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
