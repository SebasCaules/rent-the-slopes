package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.services.RentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class RentAccessHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(RentAccessHandler.class);

    private final RentService rentService;
    private final ProductAccessHandler productAccessHandler;

    @Autowired
    public RentAccessHandler(final RentService rentService,
                             final ProductAccessHandler productAccessHandler) {
        this.rentService = rentService;
        this.productAccessHandler = productAccessHandler;
    }

    /** Returns true if the authenticated user is not the owner of the product. */
    public boolean canCreateRent(final Authentication auth, final String productIdStr) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null) return false;
        return !productAccessHandler.isOwner(auth, productIdStr);
    }

    /** Returns true if the authenticated user is the provider of the rent's product. */
    public boolean canAccessAsProvider(final Authentication auth, final String rentIdStr) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null) return false;
        return rentService.isProvider(parseRentId(rentIdStr), userId);
    }

    /** Returns true if the authenticated user is the renter of the rent. */
    public boolean canAccessAsRenter(final Authentication auth, final String rentIdStr) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null) return false;
        return rentService.isRenter(parseRentId(rentIdStr), userId);
    }

    /** Returns true if the authenticated user is a participant (renter OR provider) of the rent. */
    public boolean canAccessAsParticipant(final Authentication auth, final String rentIdStr) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null) return false;
        return rentService.isParticipant(parseRentId(rentIdStr), userId);
    }

    private Long parseRentId(final String rentIdStr) {
        if (rentIdStr == null) return null;
        try {
            return Long.parseLong(rentIdStr);
        } catch (final NumberFormatException e) {
            LOGGER.warn("Invalid rent id format: {}", rentIdStr);
            return null;
        }
    }
}
