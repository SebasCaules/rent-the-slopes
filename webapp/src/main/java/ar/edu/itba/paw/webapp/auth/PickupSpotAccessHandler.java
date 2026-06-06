package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.services.PickupSpotService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Declarative ownership check for a user's pickup-spot catalog entries, backing the {@code @PreAuthorize}
 * on the profile edit/delete endpoints. Answers an ownership <em>question</em> (the spot belongs to the
 * authenticated user's active catalog); the authorization <em>decision</em> stays in the controller's
 * {@code @PreAuthorize} (see {@code docs/security.md}).
 */
@Component
public class PickupSpotAccessHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(PickupSpotAccessHandler.class);

    private final PickupSpotService pickupSpotService;

    @Autowired
    public PickupSpotAccessHandler(final PickupSpotService pickupSpotService) {
        this.pickupSpotService = pickupSpotService;
    }

    /** True if the spot is in the authenticated user's active catalog. */
    public boolean isOwner(final Authentication auth, final Long spotId) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null || spotId == null) {
            return false;
        }
        final boolean owned = pickupSpotService.findActiveByUserId(userId).stream()
                .anyMatch(spot -> spot.getId().equals(spotId));
        if (!owned) {
            LOGGER.warn("pickupSpot isOwner rejected spotId={} userId={}", spotId, userId);
        }
        return owned;
    }
}
