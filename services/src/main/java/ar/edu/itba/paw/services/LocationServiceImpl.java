package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.LocationStatus;
import ar.edu.itba.paw.persistence.LocationDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class LocationServiceImpl implements LocationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocationServiceImpl.class);

    private final LocationDao    locationDao;
    private final ProductService productService;
    private final EmailService   emailService;
    private final UserService    userService;

    @Autowired
    public LocationServiceImpl(final LocationDao locationDao,
                               final ProductService productService,
                               final EmailService emailService,
                               final UserService userService) {
        this.locationDao    = locationDao;
        this.productService = productService;
        this.emailService   = emailService;
        this.userService    = userService;
    }

    @Override
    @Transactional
    public Location requestLocation(final String name, final String countryRegion, final Long requesterId) {
        final User requester = userService.findById(requesterId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + requesterId));
        final Location location = new Location(name, countryRegion, requester);
        final Location saved = locationDao.create(location);
        LOGGER.info("Location requested locationId={} name='{}' requesterId={}", saved.getId(), name, requesterId);
        return saved;
    }

    @Override
    @Transactional
    public Location createByAdmin(final String name, final String countryRegion, final String slug) {
        final Location location = new Location(name, countryRegion, slug);
        final Location saved = locationDao.create(location);
        LOGGER.info("Location created by admin locationId={} name='{}' slug='{}'", saved.getId(), name, slug);
        return saved;
    }

    @Override
    @Transactional
    public Location approve(final Long locationId, final Long adminId, final String slug) {
        final Location location = locationDao.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Location not found: " + locationId));
        if (location.getStatus() != LocationStatus.PENDING) {
            LOGGER.warn("Approve rejected: location {} is not PENDING (status={})", locationId, location.getStatus());
            throw new ForbiddenException("Location is not in PENDING state");
        }
        locationDao.updateStatus(locationId, LocationStatus.ACTIVE);
        locationDao.updateSlug(locationId, slug);
        location.setStatus(LocationStatus.ACTIVE);
        location.setSlug(slug);
        final int activated = productService.activatePendingForLocation(locationId);
        LOGGER.info("Location approved locationId={} name='{}' adminId={} slug='{}' productsActivated={}",
                locationId, location.getName(), adminId, slug, activated);

        final User requester = location.getRequester();
        if (requester != null) {
            final Locale locale = parseLocale(requester.getPreferredLanguage());
            emailService.sendLocationApproved(requester.getId(), location.getName(), locale);
        }
        return location;
    }

    @Override
    @Transactional
    public Location reject(final Long locationId, final Long adminId) {
        final Location location = locationDao.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Location not found: " + locationId));
        if (location.getStatus() != LocationStatus.PENDING) {
            LOGGER.warn("Reject rejected: location {} is not PENDING (status={})", locationId, location.getStatus());
            throw new ForbiddenException("Location is not in PENDING state");
        }
        locationDao.updateStatus(locationId, LocationStatus.REJECTED);
        location.setStatus(LocationStatus.REJECTED);
        LOGGER.info("Location rejected locationId={} name='{}' adminId={}",
                locationId, location.getName(), adminId);

        final User requester = location.getRequester();
        if (requester != null) {
            final Locale locale = parseLocale(requester.getPreferredLanguage());
            emailService.sendLocationRejected(requester.getId(), location.getName(), locale);
        }
        return location;
    }

    private static final java.util.Set<Long> FEATURED_IDS = new java.util.HashSet<>(
            java.util.Arrays.asList(1L, 2L, 3L, 4L));

    @Override
    @Transactional(readOnly = true)
    public List<Location> findAllActive() {
        return locationDao.findByStatus(LocationStatus.ACTIVE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Location> findFeatured() {
        return locationDao.findByStatus(LocationStatus.ACTIVE).stream()
                .filter(l -> FEATURED_IDS.contains(l.getId()))
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Location> findByStatus(final LocationStatus status) {
        return locationDao.findByStatus(status);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPendingLocations() {
        return locationDao.existsByStatus(LocationStatus.PENDING);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Location> findById(final Long locationId) {
        return locationDao.findById(locationId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Location> findBySlug(final String slug) {
        return locationDao.findBySlug(slug);
    }

    private static Locale parseLocale(final String tag) {
        if (tag == null || tag.trim().isEmpty()) {
            return Locale.forLanguageTag("es");
        }
        return Locale.forLanguageTag(tag);
    }
}
