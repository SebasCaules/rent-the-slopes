package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.ProductDeliverySpot;
import ar.edu.itba.paw.persistence.ProductDeliverySpotDao;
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
public class ProductDeliverySpotServiceImpl implements ProductDeliverySpotService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductDeliverySpotServiceImpl.class);

    private final ProductDeliverySpotDao deliverySpotDao;

    @Autowired
    public ProductDeliverySpotServiceImpl(final ProductDeliverySpotDao deliverySpotDao) {
        this.deliverySpotDao = deliverySpotDao;
    }

    @Override
    @Transactional
    public List<ProductDeliverySpot> syncDeliverySpots(final Long productId, final List<String> desiredDescriptions) {
        final Set<String> desired = normalize(desiredDescriptions);

        final List<ProductDeliverySpot> currentActives = deliverySpotDao.findActiveByProductId(productId);
        final Set<String> currentDescs = currentActives.stream()
                .map(ProductDeliverySpot::getDescription)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        int deactivated = 0;
        for (final ProductDeliverySpot spot : currentActives) {
            if (!desired.contains(spot.getDescription())) {
                deliverySpotDao.deactivate(spot.getId());
                deactivated++;
            }
        }

        int created = 0;
        for (final String description : desired) {
            if (!currentDescs.contains(description)) {
                deliverySpotDao.create(productId, description);
                created++;
            }
        }

        LOGGER.info("Delivery spots synced productId={} created={} deactivated={}",
                productId, created, deactivated);
        return deliverySpotDao.findActiveByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductDeliverySpot> findActiveByProductId(final Long productId) {
        return deliverySpotDao.findActiveByProductId(productId);
    }

    // Trim, drop blanks; preserve insertion order. Deduplication (incl. case-insensitive for UX)
    // already happened in the form validator, so the service does not re-validate duplicates.
    private Set<String> normalize(final List<String> descriptions) {
        if (descriptions == null) {
            return new LinkedHashSet<>();
        }
        final Set<String> result = new LinkedHashSet<>();
        for (final String raw : descriptions) {
            if (raw == null) {
                continue;
            }
            final String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }
}
