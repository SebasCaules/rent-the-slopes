package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.services.dto.RentEmailPayload;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RentServiceImpl implements RentService{

    private static final Logger LOGGER = LoggerFactory.getLogger(RentServiceImpl.class);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RentDao rentDao;
    private final BlockService blockService;
    private final PriceService priceService;
    private final UserService userService;
    private final ImageService imageService;
    private final EmailService emailService;

    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public RentServiceImpl(final RentDao rentDao, final BlockService blockService, final PriceService priceService,
                           final UserService userService, final ImageService imageService, final EmailService emailService) {
        this.rentDao = rentDao;
        this.blockService = blockService;
        this.priceService = priceService;
        this.userService = userService;
        this.imageService = imageService;
        this.emailService = emailService;
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #productId.toString(), #renterId.toString())")
    public Rent createRent(final LocalDate startDate, final LocalDate endDate, final Long productId, final Long renterId) {
        final Block block = blockService.createBlock(startDate, endDate, productId);
        final Long priceId = priceService.findByProductId(productId).stream()
                .filter(p -> !startDate.isBefore(p.getPriceFrom()) && !startDate.isAfter(p.getPriceTo()))
                .findFirst()
                .map(Price::getId)
                .orElse(null);
        final Rent rent = rentDao.createRent(productId, block.getId(), renterId, priceId);
        try {
            emailService.sendRentRequest(buildEmailPayload(rent.getId()));
        } catch (final RuntimeException e) {
            LOGGER.warn("Failed to send rent-request email for rent {}", rent.getId(), e);
        }
        return rent;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate) {
        return rentDao.hasConflictingRent(productId, startDate, endDate);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Rent> findById(final Long id) {
        return rentDao.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Rent> findOwnedByProvider(final Long rentId, final Long providerId) {
        return rentDao.findById(rentId)
                .filter(r -> r.getProduct() != null && providerId.equals(r.getProduct().getProviderId()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Rent> findOwnedByRenter(final Long rentId, final Long renterId) {
        return rentDao.findById(rentId)
                .filter(r -> renterId.equals(r.getRenterId()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Rent> findOwnedByParticipant(final Long rentId, final Long userId) {
        return rentDao.findById(rentId)
                .filter(r -> isParticipant(r, userId));
    }

    private static boolean isParticipant(final Rent r, final Long userId) {
        return userId.equals(r.getRenterId())
                || (r.getProduct() != null && userId.equals(r.getProduct().getProviderId()));
    }

    // --- Provider actions ---

    @Override
    @Transactional
    public Rent approveRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.APPROVED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Transactional
    public Rent rejectRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.REJECTED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Transactional
    public Rent acceptPayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_ACCEPTED);
        final Rent updated = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        try {
            emailService.sendPaymentAccepted(buildEmailPayload(rentId));
        } catch (final RuntimeException e) {
            LOGGER.warn("Failed to send payment-accepted email for rent {}", rentId, e);
        }
        return updated;
    }

    // --- Renter actions ---

    @Override
    @Transactional
    public Rent initiatePayment(final Long rentId, final byte[] paymentProofBytes) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        final Image image = imageService.createImage(paymentProofBytes);
        rentDao.updatePaymentImageId(rentId, image.getId());
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_PENDING);
        final Rent updated = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        try {
            emailService.sendPaymentInitiated(buildEmailPayload(rentId));
        } catch (final RuntimeException e) {
            LOGGER.warn("Failed to send payment-initiated email for rent {}", rentId, e);
        }
        return updated;
    }

    // --- Provider actions (routing) ---

    @Override
    @Transactional
    public Rent respondToRent(final Long rentId, final boolean accepted) {
        final Rent updated = accepted ? approveRent(rentId) : rejectRent(rentId);
        try {
            emailService.sendRentDecisionToRenter(accepted, buildEmailPayload(rentId));
        } catch (final RuntimeException e) {
            LOGGER.warn("Failed to send rent-decision email for rent {}", rentId, e);
        }
        return updated;
    }

    // --- Either participant ---

    @Override
    @Transactional
    public Rent cancelRent(final Long rentId, final Long userId) {
        final Rent rent = rentDao.findById(rentId)
                .filter(r -> isParticipant(r, userId))
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        final boolean cancelledByProvider = rent.getProduct() != null
                && userId.equals(rent.getProduct().getProviderId());
        rentDao.updateStatus(rentId, RentStatus.CANCELLED);
        final Rent updated = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        try {
            emailService.sendRentCancelled(cancelledByProvider, buildEmailPayload(rentId));
        } catch (final RuntimeException e) {
            LOGGER.warn("Failed to send rent-cancelled email for rent {}", rentId, e);
        }
        return updated;
    }

    @Override
    @Transactional
    public Rent cancelPayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_CANCELLED);
        final Rent updated = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        try {
            emailService.sendPaymentCancelled(buildEmailPayload(rentId));
        } catch (final RuntimeException e) {
            LOGGER.warn("Failed to send payment-cancelled email for rent {}", rentId, e);
        }
        return updated;
    }

    // --- System actions (no auth) ---

    @Override
    @Transactional
    public Rent expirePayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_EXPIRED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Transactional
    public Rent expireRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_ACCEPTED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.EXPIRED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    // TODO: implement automatic expiration via @Scheduled (daily cron)
    //   expireOverduePayments(LocalDate.now().plusDays(2))  → APPROVED/PAYMENT_PENDING → PAYMENT_EXPIRED
    //   expireCompletedRents(LocalDate.now())               → PAYMENT_ACCEPTED → EXPIRED

    @Override
    @Scheduled(cron = "0 0 8 * * *")
    public void sendUpcomingRentReminders() {
        final LocalDate target = LocalDate.now().plusDays(1);

        // Paso 1 — auto-expirar reservas no firmes (no llegaron a PAYMENT_ACCEPTED).
        final List<RentStatus> nonFinal = java.util.Arrays.asList(
                RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING);
        for (final Rent rent : rentDao.findRentsByStatusesAndBlockFrom(nonFinal, target)) {
            try {
                rentDao.updateStatus(rent.getId(), expiredStateFor(rent.getStatus()));
                emailService.sendRentExpired(buildEmailPayload(rent.getId()));
            } catch (final RuntimeException e) {
                LOGGER.warn("Failed to auto-expire rent {}", rent.getId(), e);
            }
        }

        // Paso 2 — recordatorio a las reservas firmes.
        for (final Rent rent : rentDao.findRentsByStatusAndBlockFrom(RentStatus.PAYMENT_ACCEPTED, target, false)) {
            try {
                emailService.sendRentReminder(buildEmailPayload(rent.getId()));
                rentDao.markReminderSent(rent.getId());
            } catch (final RuntimeException e) {
                LOGGER.warn("Failed to send 24h reminder for rent {}", rent.getId(), e);
            }
        }
    }

    private static RentStatus expiredStateFor(final RentStatus current) {
        switch (current) {
            case PENDING:
            case APPROVED:        return RentStatus.EXPIRED;
            case PAYMENT_PENDING: return RentStatus.PAYMENT_ACCEPTANCE_EXPIRED;
            default: throw new IllegalStateException("Unexpected non-final status: " + current);
        }
    }


    // --- Dashboard tabs ---

    @Override
    @Transactional(readOnly = true)
    public Map<RentStatus, Long> getStatusCountsAsRenter(final Long renterId) {
        return rentDao.countByStatusForRenter(renterId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<RentStatus, Long> getStatusCountsAsProvider(final Long providerId) {
        return rentDao.countByStatusForProvider(providerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Rent> getRenterRents(final Long renterId, final Set<RentStatus> filter) {
        return filterByStatus(rentDao.getRentsAsRenter(renterId), filter);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Rent> getProviderRents(final Long providerId, final Set<RentStatus> filter) {
        return filterByStatus(rentDao.getRentsAsProvider(providerId), filter);
    }

    private static List<Rent> filterByStatus(final List<Rent> rents, final Set<RentStatus> statuses) {
        if (statuses == null || statuses.isEmpty()) return rents;
        return rents.stream()
                .filter(r -> statuses.contains(r.getStatus()))
                .collect(Collectors.toList());
    }

    // --- Email payload builder ---

    @Transactional(readOnly = true)
    private RentEmailPayload buildEmailPayload(final Long rentId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        final Product product = java.util.Optional.ofNullable(rent.getProduct())
                .orElseThrow(() -> new ResourceNotFoundException("product missing for rent " + rentId));
        final User renter = userService.findById(rent.getRenterId())
                .orElseThrow(() -> new ResourceNotFoundException("renter missing for rent " + rentId));
        final User provider = userService.findById(product.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("provider missing for rent " + rentId));

        final Block block = rent.getBlock();
        final long totalDays = block != null
                ? Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()))
                : 1;
        final String dateFrom = block != null ? block.getBlockFrom().format(DATE_FMT) : "";
        final String dateTo   = block != null ? block.getBlockTo().format(DATE_FMT)   : "";

        final Price currentPrice = product.getCurrentPrice();
        final BigDecimal amount = currentPrice != null ? currentPrice.getAmount() : BigDecimal.ZERO;
        final String pricePerDay = amount.toPlainString();
        final String totalPrice  = amount.multiply(BigDecimal.valueOf(totalDays)).toPlainString();
        final String manageUrl   = baseUrl + "/rents/" + rentId;

        return new RentEmailPayload(
                rentId, product.getTitle(), dateFrom, dateTo, totalDays,
                pricePerDay, totalPrice, manageUrl, renter, provider,
                userLocale(renter), userLocale(provider));
    }

    private static Locale userLocale(final User user) {
        if (user == null) return Locale.forLanguageTag("es");
        final String lang = user.getPreferredLanguage();
        return (lang != null && !lang.isEmpty()) ? Locale.forLanguageTag(lang) : Locale.forLanguageTag("es");
    }
}
