package ar.edu.itba.paw.webapp.onboarding;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.services.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Single source of truth for "does this user have to create their first pickup spot before continuing?".
 * Shared by {@code PickupSpotOnboardingInterceptor} (the hard wall) and {@code PickupSpotSetupController}
 * (the screen guard) so the predicate can't diverge.
 *
 * <p>Walls a user without any catalog spot when either:
 * <ul>
 *   <li>their profile is <b>partial</b> (1-2 of the 3 legacy fields — stage 07), or</li>
 *   <li>their profile is <b>empty</b> (0 fields) <b>and</b> they have publications (stage 09) — those
 *       publications were migrated offering zero spots and must be fixed.</li>
 * </ul>
 * A complete-profile user got a seed spot and never reaches here; an empty-profile pure renter (no
 * publications) is not walled. This is a {@code @Component} (flow policy), not a {@code @Service}.
 */
@Component
public class PickupSpotOnboardingPolicy {

    private final PickupSpotService pickupSpotService;
    private final ProductService productService;

    @Autowired
    public PickupSpotOnboardingPolicy(final PickupSpotService pickupSpotService,
                                      final ProductService productService) {
        this.pickupSpotService = pickupSpotService;
        this.productService = productService;
    }

    public boolean requiresOnboarding(final User user) {
        if (user == null) {
            return false;
        }
        // Complete profile (3 fields) → has seed spot → never walled. Skip without any query.
        if (!user.hasPartialProfile() && !user.hasEmptyProfile()) {
            return false;
        }
        // Already has a catalog spot → done.
        if (pickupSpotService.userHasAnySpot(user.getId())) {
            return false;
        }
        // Partial profile without a spot → wall (stage 07).
        if (user.hasPartialProfile()) {
            return true;
        }
        // Empty profile without a spot → wall only if they have publications to fix (stage 09).
        return productService.userHasAnyProduct(user.getId());
    }
}
