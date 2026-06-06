package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.persistence.ProductPickupSpotDao;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProductPickupSpotServiceImpl implements ProductPickupSpotService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductPickupSpotServiceImpl.class);

    private final ProductPickupSpotDao productPickupSpotDao;
    private final PickupSpotService pickupSpotService;

    @Autowired
    public ProductPickupSpotServiceImpl(final ProductPickupSpotDao productPickupSpotDao,
                                        final PickupSpotService pickupSpotService) {
        this.productPickupSpotDao = productPickupSpotDao;
        this.pickupSpotService = pickupSpotService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PickupSpot> findOfferedByProductId(final Long productId) {
        return productPickupSpotDao.findActiveSpotsByProductId(productId);
    }

    @Override
    @Transactional
    public List<PickupSpot> syncOfferedSpots(final Long productId, final Long ownerUserId,
                                             final List<Long> desiredSpotIds) {
        // Desired set, deduplicated, validated against the owner's ACTIVE catalog: ids that don't belong
        // there (foreign or inactive) are rejected, not silently dropped.
        final Set<Long> desired = new LinkedHashSet<>(desiredSpotIds != null ? desiredSpotIds : List.of());
        final Set<Long> allowed = pickupSpotService.findActiveByUserId(ownerUserId).stream()
                .map(PickupSpot::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        for (final Long id : desired) {
            if (!allowed.contains(id)) {
                LOGGER.warn("Offered spot rejected productId={} spotId={} reason=not-in-owner-catalog ownerId={}",
                        productId, id, ownerUserId);
                throw new ResourceNotFoundException("Pickup spot not in owner catalog: " + id);
            }
        }

        final Set<Long> active = new LinkedHashSet<>(productPickupSpotDao.findActiveSpotIdsByProductId(productId));
        final Set<Long> existing = new LinkedHashSet<>(productPickupSpotDao.findAllSpotIdsByProductId(productId));

        int deactivated = 0;
        for (final Long id : active) {
            if (!desired.contains(id)) {
                productPickupSpotDao.setActive(productId, id, false);
                deactivated++;
            }
        }

        int reactivated = 0;
        int inserted = 0;
        for (final Long id : desired) {
            if (active.contains(id)) {
                continue;   // already offered, nothing to do
            }
            if (existing.contains(id)) {
                productPickupSpotDao.setActive(productId, id, true);   // reuse the inactive row
                reactivated++;
            } else {
                productPickupSpotDao.insert(productId, id);
                inserted++;
            }
        }

        LOGGER.info("Offered spots synced productId={} inserted={} reactivated={} deactivated={}",
                productId, inserted, reactivated, deactivated);
        return productPickupSpotDao.findActiveSpotsByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countProductsOfferingOnlySpot(final Long spotId) {
        return productPickupSpotDao.countProductsOfferingOnlySpot(spotId);
    }

    @Override
    @Transactional
    public void deactivateOfferingsForSpot(final Long spotId) {
        productPickupSpotDao.deactivateAllForSpot(spotId);
    }
}
