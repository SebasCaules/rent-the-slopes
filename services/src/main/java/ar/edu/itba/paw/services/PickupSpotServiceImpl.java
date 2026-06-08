package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.persistence.PickupSpotDao;
import ar.edu.itba.paw.services.exceptions.DuplicatePickupSpotException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.PickupSpotInUseException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;

@Service
public class PickupSpotServiceImpl implements PickupSpotService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PickupSpotServiceImpl.class);

    private final PickupSpotDao pickupSpotDao;
    // @Lazy breaks the bean cycle PickupSpotService <-> ProductPickupSpotService (the latter injects this
    // one to validate the owner's catalog; this one injects it to guard/cascade removeSpot).
    private final ProductPickupSpotService productPickupSpotService;

    @Autowired
    public PickupSpotServiceImpl(final PickupSpotDao pickupSpotDao,
                                 @Lazy final ProductPickupSpotService productPickupSpotService) {
        this.pickupSpotDao = pickupSpotDao;
        this.productPickupSpotService = productPickupSpotService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PickupSpot> findActiveByUserId(final Long userId) {
        return pickupSpotDao.findActiveByUserId(userId);
    }

    @Override
    @Transactional
    public PickupSpot addSpot(final Long userId, final String description,
                              final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        // Authoritative catalog uniqueness (F-57): reject a description that already exists among the
        // user's ACTIVE spots (normalized: trimmed, case-insensitive). Covers both the profile flow and
        // inline spots created while publishing/editing. Re-creating a soft-deleted spot stays allowed
        // (only active spots are compared). The stored description is trimmed in a single place here.
        final String normalized = description == null ? "" : description.trim();
        final boolean duplicate = pickupSpotDao.findActiveByUserId(userId).stream()
                .anyMatch(s -> s.getDescription() != null
                        && s.getDescription().trim().equalsIgnoreCase(normalized));
        if (duplicate) {
            LOGGER.warn("Pickup spot add rejected userId={} reason=duplicate-description", userId);
            throw new DuplicatePickupSpotException("Active pickup spot with the same description already exists");
        }
        final PickupSpot spot = pickupSpotDao.create(userId, normalized, availabilityFrom, availabilityTo);
        LOGGER.info("Pickup spot added userId={} spotId={}", userId, spot.getId());
        return spot;
    }

    @Override
    @Transactional
    public void updateSpot(final Long userId, final Long spotId, final String description,
                           final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        requireOwnedBy(userId, spotId);
        pickupSpotDao.update(spotId, description, availabilityFrom, availabilityTo);
        LOGGER.info("Pickup spot updated userId={} spotId={}", userId, spotId);
    }

    @Override
    @Transactional
    public void removeSpot(final Long userId, final Long spotId) {
        requireOwnedBy(userId, spotId);
        final long offeringOnly = productPickupSpotService.countProductsOfferingOnlySpot(spotId);
        if (offeringOnly > 0) {
            LOGGER.warn("Pickup spot removal rejected userId={} spotId={} reason=in-use products={}",
                    userId, spotId, offeringOnly);
            throw new PickupSpotInUseException("Pickup spot is the only spot of " + offeringOnly + " product(s)");
        }
        productPickupSpotService.deactivateOfferingsForSpot(spotId);
        pickupSpotDao.deactivate(spotId);
        LOGGER.info("Pickup spot removed userId={} spotId={}", userId, spotId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean userHasAnySpot(final Long userId) {
        return !pickupSpotDao.findActiveByUserId(userId).isEmpty();
    }

    private void requireOwnedBy(final Long userId, final Long spotId) {
        final PickupSpot spot = pickupSpotDao.findById(spotId)
                .orElseThrow(() -> new ResourceNotFoundException("Pickup spot not found: " + spotId));
        if (!spot.getUserId().equals(userId)) {
            LOGGER.warn("Pickup spot ownership violation userId={} spotId={} ownerId={}",
                    userId, spotId, spot.getUserId());
            throw new ForbiddenException("Pickup spot does not belong to user");
        }
    }
}
