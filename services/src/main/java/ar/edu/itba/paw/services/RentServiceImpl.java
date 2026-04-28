package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.BlockDao;
import ar.edu.itba.paw.persistence.PublicationDao;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.persistence.UserDao;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.services.dto.RentEmailPayload;
import ar.edu.itba.paw.services.dto.RentManageView;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RentServiceImpl implements RentService{

    private static final Logger LOGGER = LoggerFactory.getLogger(RentServiceImpl.class);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final RentDao rentDao;
    private final BlockDao blockDao;
    private final PublicationDao publicationDao;
    private final UserDao userDao;
    private final ImageService imageService;
    private final EmailService emailService;

    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public RentServiceImpl(final RentDao rentDao, final BlockDao blockDao, final PublicationDao publicationDao,
                           final UserDao userDao, final ImageService imageService, final EmailService emailService) {
        this.rentDao = rentDao;
        this.blockDao = blockDao;
        this.publicationDao = publicationDao;
        this.userDao = userDao;
        this.imageService = imageService;
        this.emailService = emailService;
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #productId.toString(), #renterId.toString())")
    public Rent createRent(final LocalDate startDate, final LocalDate endDate, final Long productId, final Long renterId) {
        final Block block = blockDao.createBlock(startDate, endDate, productId);
        final Long priceId = publicationDao.findByProductId(productId)
                .flatMap(pub -> pub.getPrices().stream()
                        .filter(p -> !startDate.isBefore(p.getPriceFrom()) && !startDate.isAfter(p.getPriceTo()))
                        .findFirst()
                        .map(Price::getId))
                .orElse(null);
        return rentDao.createRent(productId, block.getId(), renterId, priceId);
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
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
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
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    // --- Either participant ---

    @Override
    @Transactional
    public Rent cancelRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.CANCELLED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Transactional
    public Rent cancelPayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_CANCELLED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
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



    @Override
    @Transactional(readOnly = true)
    public List<Rent> getRentsAsRenter(final Long renterId) {
        return rentDao.getRentsAsRenter(renterId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Rent> getRentsAsProvider(final Long providerId) {
        return rentDao.getRentsAsProvider(providerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentData> getRentsAsRenterWithCounterparty(final Long renterId) {
        // Counterparty for a renter is the provider of the product.
        return hydrateRentData(rentDao.getRentsAsRenter(renterId),
                rent -> rent.getProduct() != null ? rent.getProduct().getProviderId() : null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentData> getRentsAsProviderWithCounterparty(final Long providerId) {
        // Counterparty for a provider is the renter of each rent.
        return hydrateRentData(rentDao.getRentsAsProvider(providerId), Rent::getRenterId);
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
    public List<RentData> getRenterRents(final Long renterId, final Set<RentStatus> filter) {
        return hydrateRentData(
                filterByStatus(rentDao.getRentsAsRenter(renterId), filter),
                rent -> rent.getProduct() != null ? rent.getProduct().getProviderId() : null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentData> getProviderRents(final Long providerId, final Set<RentStatus> filter) {
        return hydrateRentData(
                filterByStatus(rentDao.getRentsAsProvider(providerId), filter),
                Rent::getRenterId);
    }

    private static List<Rent> filterByStatus(final List<Rent> rents, final Set<RentStatus> statuses) {
        if (statuses == null || statuses.isEmpty()) return rents;
        return rents.stream()
                .filter(r -> statuses.contains(r.getStatus()))
                .collect(Collectors.toList());
    }

    /**
     * Maps a list of Rent into RentData hydrating the counterparty's full name.
     * Resolves all counterparty users in a SINGLE query (UserDao.findByIds with IN-list)
     * to avoid the N+1 that came from calling findById per rent.
     * Rents whose counterparty has been deleted are filtered out (no IllegalStateException).
     */
    private List<RentData> hydrateRentData(final List<Rent> rents,
                                           final Function<Rent, Long> counterpartyIdExtractor) {
        if (rents.isEmpty()) {
            return Collections.emptyList();
        }
        final Set<Long> userIds = rents.stream()
                .map(counterpartyIdExtractor)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        final Map<Long, User> usersById = userDao.findByIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a, HashMap::new));

        return rents.stream()
                .map(rent -> {
                    final Long otherId = counterpartyIdExtractor.apply(rent);
                    final User other = otherId != null ? usersById.get(otherId) : null;
                    if (other == null) {
                        // Counterparty user no longer exists (soft-deleted, etc.) — skip the rent
                        // rather than crashing the dashboard.
                        return null;
                    }
                    return toRentData(rent, other);
                })
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
    }

    private RentData toRentData(final Rent rent, final User counterparty) {
        final Publication product = rent.getProduct();
        final Price currentPrice = product != null ? product.getCurrentPrice() : null;
        final Currency currency = currentPrice != null ? currentPrice.getCurrency() : Currency.ARS;
        final BigDecimal totalPrice = computeTotalPrice(rent);
        return new RentData(
                rent.getId(),
                rent.getStatus(),
                product != null ? product.getId() : null,
                product != null ? product.getTitle() : null,
                product != null ? product.getImages() : Collections.emptyList(),
                product != null ? product.getLocation() : null,
                counterparty.getName() + " " + counterparty.getSurname(),
                rent.getBlock() != null ? rent.getBlock().getBlockFrom() : null,
                rent.getBlock() != null ? rent.getBlock().getBlockTo()   : null,
                totalPrice,
                currency);
    }

    private BigDecimal computeTotalPrice(final Rent rent) {
        if (rent.getPriceId() == null || rent.getProduct() == null || rent.getBlock() == null) {
            return null;
        }
        final Price price = rent.getProduct().getPrices().stream()
                .filter(p -> p.getId().equals(rent.getPriceId()))
                .findFirst()
                .orElse(null);
        if (price == null) return null;
        final long totalDays = ChronoUnit.DAYS.between(
                rent.getBlock().getBlockFrom(), rent.getBlock().getBlockTo());
        return price.getAmount().multiply(BigDecimal.valueOf(Math.max(1, totalDays)));
    }

    // --- View / orchestration helpers ---

    @Override
    @Transactional(readOnly = true)
    public RentEmailPayload buildEmailPayload(final Long rentId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        final Publication product = publicationDao.findByProductId(rent.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("product missing for rent " + rentId));
        final User renter = userDao.findById(rent.getRenterId())
                .orElseThrow(() -> new ResourceNotFoundException("renter missing for rent " + rentId));
        final User provider = userDao.findById(product.getProviderId())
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

    @Override
    @Transactional(readOnly = true)
    public RentManageView buildManageView(final Long rentId, final Long viewerUserId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        final Publication product = rent.getProduct() != null
                ? rent.getProduct()
                : publicationDao.findByProductId(rent.getProductId()).orElse(null);
        final boolean isProvider = product != null && product.getProviderId().equals(viewerUserId);

        final User renter = userDao.findById(rent.getRenterId()).orElse(null);
        // Always load provider to expose availability/cbu/email when needed.
        final User provider = product != null
                ? userDao.findById(product.getProviderId()).orElse(null)
                : null;

        final Block block = rent.getBlock();
        final long totalDays = block != null
                ? Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()))
                : 0;
        final String dateFrom = block != null ? block.getBlockFrom().format(DATE_FMT) : null;
        final String dateTo   = block != null ? block.getBlockTo().format(DATE_FMT)   : null;

        final Price currentPrice = product != null ? product.getCurrentPrice() : null;
        final String pricePerDay;
        final String totalPrice;
        if (currentPrice != null && totalDays > 0) {
            pricePerDay = currentPrice.getAmount().toPlainString();
            totalPrice  = currentPrice.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString();
        } else {
            pricePerDay = null;
            totalPrice  = null;
        }

        final String providerAvailability;
        if (provider != null && provider.getAvailabilityFrom() != null && provider.getAvailabilityTo() != null) {
            providerAvailability = provider.getAvailabilityFrom().format(TIME_FMT)
                    + " – " + provider.getAvailabilityTo().format(TIME_FMT);
        } else {
            providerAvailability = null;
        }

        final String renterFullName = renter != null
                ? trimToNull(safe(renter.getName()) + " " + safe(renter.getSurname()))
                : null;
        final String renterEmail = renter != null ? renter.getEmail() : null;
        final String providerFullName = provider != null
                ? trimToNull(safe(provider.getName()) + " " + safe(provider.getSurname()))
                : null;
        final String providerEmail = provider != null ? provider.getEmail() : null;
        final String providerAddress = provider != null ? provider.getAddress() : null;
        final String providerCbu = provider != null ? provider.getCbu() : null;

        final ProgressView progress = computeProgress(rent.getStatus());

        return new RentManageView(
                rent.getId(),
                rent.getStatus(),
                rent.getPaymentImageId(),
                isProvider,
                renterFullName,
                renterEmail,
                providerFullName,
                providerEmail,
                providerAddress,
                providerCbu,
                product,
                currentPrice,
                dateFrom, dateTo, totalDays,
                pricePerDay, totalPrice,
                providerAvailability,
                progress.nodes,
                progress.connectors);
    }

    private static String safe(final String s) { return s == null ? "" : s; }
    private static String trimToNull(final String s) {
        if (s == null) return null;
        final String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /**
     * Computes the 4-node + 3-connector progress visualization based on the rent status.
     * Node states: "active" | "done" | "error" | "future".
     * Connector states: "done" | "" (empty = not done).
     */
    private static ProgressView computeProgress(final RentStatus status) {
        // Defaults: all future, no connectors done.
        String n1 = "future", n2 = "future", n3 = "future", n4 = "future";
        String c1 = "",       c2 = "",       c3 = "";

        switch (status) {
            case PENDING:
                n1 = "active";
                break;
            case APPROVED:
                n1 = "done"; c1 = "done";
                n2 = "active";
                break;
            case PAYMENT_PENDING:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "active";
                break;
            case PAYMENT_ACCEPTED:
            case EXPIRED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "done";
                break;
            case REJECTED:
                n1 = "done"; c1 = "done";
                n2 = "error";
                break;
            case CANCELLED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "error";
                break;
            case PAYMENT_CANCELLED:
            case PAYMENT_EXPIRED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "error";
                break;
            default:
                break;
        }
        final ProgressView p = new ProgressView();
        p.nodes = java.util.Arrays.asList(n1, n2, n3, n4);
        p.connectors = java.util.Arrays.asList(c1, c2, c3);
        return p;
    }

    private static final class ProgressView {
        List<String> nodes;
        List<String> connectors;
    }

    private static Locale userLocale(final User user) {
        if (user == null) return Locale.forLanguageTag("es");
        final String lang = user.getPreferredLanguage();
        return (lang != null && !lang.isEmpty()) ? Locale.forLanguageTag(lang) : Locale.forLanguageTag("es");
    }
}
