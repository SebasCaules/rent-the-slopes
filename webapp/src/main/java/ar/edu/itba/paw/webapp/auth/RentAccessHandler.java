package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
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
    private final UserService userService;
    private final ProductAccessHandler productAccessHandler;

    @Autowired
    public RentAccessHandler(final RentService rentService,
                             final UserService userService,
                             final ProductAccessHandler productAccessHandler) {
        this.rentService = rentService;
        this.userService = userService;
        this.productAccessHandler = productAccessHandler;
    }

    /** Returns true if the authenticated user is not the owner of the product. */
    public boolean canCreateRent(final Authentication auth, final Long productId) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null) return false;
        
        // Validate that the user exists and is active
        final Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty() || !userOpt.get().isEnabled()) {
            LOGGER.warn("canCreateRent rejected: user does not exist or is not active userId={}", userId);
            return false;
        }
        
        if (productAccessHandler.isOwner(auth, productId)) {
            LOGGER.warn("canCreateRent rejected: provider attempted to rent own product productId={} userId={}", productId, userId);
            return false;
        }
        return true;
    }

    /** Returns true if the authenticated user is the provider of the rent's product. */
    public boolean canAccessAsProvider(final Authentication auth, final Long rentId) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null) return false;
        if (!rentService.isProvider(rentId, userId)) {
            LOGGER.warn("canAccessAsProvider rejected rentId={} userId={}", rentId, userId);
            return false;
        }
        return true;
    }

    /** Returns true if the authenticated user is the renter of the rent. */
    public boolean canAccessAsRenter(final Authentication auth, final Long rentId) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null) return false;
        if (!rentService.isRenter(rentId, userId)) {
            LOGGER.warn("canAccessAsRenter rejected rentId={} userId={}", rentId, userId);
            return false;
        }
        return true;
    }

    /** Returns true if the authenticated user is a participant (renter OR provider) of the rent. */
    public boolean canAccessAsParticipant(final Authentication auth, final Long rentId) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null) return false;
        if (!rentService.isParticipant(rentId, userId)) {
            LOGGER.warn("canAccessAsParticipant rejected rentId={} userId={}", rentId, userId);
            return false;
        }
        return true;
    }
}
