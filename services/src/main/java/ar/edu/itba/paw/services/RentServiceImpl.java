package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RentServiceImpl implements RentService{

    private static final Logger LOGGER = LoggerFactory.getLogger(RentServiceImpl.class);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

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
        final List<PriceSegment> segments = computeSegments(productId, startDate, endDate);

        BigDecimal total = BigDecimal.ZERO;
        Currency currency = null;
        for (final PriceSegment seg : segments) {
            final long days = ChronoUnit.DAYS.between(seg.from, seg.to) + 1;
            total = total.add(seg.amount.multiply(BigDecimal.valueOf(days)));
            if (currency == null) {
                currency = seg.currency;
            }
        }
        if (currency == null) {
            final Price fallback = priceService.findCurrentByProductId(productId).orElse(null);
            currency = fallback != null ? fallback.getCurrency() : Currency.ARS;
            if (segments.isEmpty()) {
                total = fallback != null
                        ? fallback.getAmount().multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(startDate, endDate) + 1))
                        : BigDecimal.ZERO;
            }
        }

        final Block block = blockService.createBlock(startDate, endDate, productId);
        return rentDao.createRent(productId, block.getId(), renterId, total, currency);
    }

    private List<PriceSegment> computeSegments(final Long productId, final LocalDate startDate, final LocalDate endDate) {
        final List<Price> prices = priceService.findOverlappingPrices(productId, startDate, endDate);

        final TreeSet<LocalDate> bpSet = new TreeSet<>();
        bpSet.add(startDate);
        bpSet.add(endDate.plusDays(1));
        for (final Price p : prices) {
            if (p.getPriceFrom().isAfter(startDate) && !p.getPriceFrom().isAfter(endDate)) {
                bpSet.add(p.getPriceFrom());
            }
            final LocalDate next = p.getPriceTo().plusDays(1);
            if (next.isAfter(startDate) && !next.isAfter(endDate.plusDays(1))) {
                bpSet.add(next);
            }
        }

        final List<LocalDate> breakpoints = new ArrayList<>(bpSet);
        final List<PriceSegment> segments = new ArrayList<>();
        for (int i = 0; i < breakpoints.size() - 1; i++) {
            final LocalDate segFrom = breakpoints.get(i);
            final LocalDate segTo = breakpoints.get(i + 1).minusDays(1);
            final Price eff = prices.stream()
                    .filter(p -> !segFrom.isBefore(p.getPriceFrom()) && !segFrom.isAfter(p.getPriceTo()))
                    .max(Comparator.comparing(Price::isSpecial).thenComparing(Price::getInsertedAt))
                    .orElse(null);
            if (eff == null) continue;
            if (!segments.isEmpty()) {
                final PriceSegment last = segments.get(segments.size() - 1);
                if (last.priceId.equals(eff.getId())) {
                    segments.set(segments.size() - 1, new PriceSegment(last.from, segTo, eff.getId(), eff.getAmount(), eff.getCurrency()));
                    continue;
                }
            }
            segments.add(new PriceSegment(segFrom, segTo, eff.getId(), eff.getAmount(), eff.getCurrency()));
        }
        return segments;
    }

    private static final class PriceSegment {
        final LocalDate from;
        final LocalDate to;
        final Long priceId;
        final BigDecimal amount;
        final Currency currency;

        PriceSegment(final LocalDate from, final LocalDate to, final Long priceId,
                     final BigDecimal amount, final Currency currency) {
            this.from = from;
            this.to = to;
            this.priceId = priceId;
            this.amount = amount;
            this.currency = currency;
        }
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

    private static final int DASHBOARD_PAGE_SIZE = 12;

    @Override
    @Transactional(readOnly = true)
    public Page<RentData> getRenterRents(final Long renterId, final Set<RentStatus> filter, final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        final Page<Rent> rentPage = rentDao.getRentsAsRenter(renterId, filter, page, DASHBOARD_PAGE_SIZE);
        final List<RentData> data = hydrateRentData(rentPage.getContent(),
                rent -> rent.getProduct() != null ? rent.getProduct().getProviderId() : null);
        return new Page<>(data, rentPage.getPageNumber(), rentPage.getPageSize(), rentPage.getTotalCount());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RentData> getProviderRents(final Long providerId, final Set<RentStatus> filter, final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        final Page<Rent> rentPage = rentDao.getRentsAsProvider(providerId, filter, page, DASHBOARD_PAGE_SIZE);
        final List<RentData> data = hydrateRentData(rentPage.getContent(), Rent::getRenterId);
        return new Page<>(data, rentPage.getPageNumber(), rentPage.getPageSize(), rentPage.getTotalCount());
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
        final Map<Long, User> usersById = userService.findByIds(userIds).stream()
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
        final Product product = rent.getProduct();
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
                rent.getTotalPrice(),
                rent.getCurrency());
    }

    // --- View / orchestration helpers ---

    @Override
    @Transactional(readOnly = true)
    public RentEmailPayload buildEmailPayload(final Long rentId) {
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

        final BigDecimal rentTotal = rent.getTotalPrice() != null ? rent.getTotalPrice() : BigDecimal.ZERO;
        final String pricePerDay = totalDays > 1
                ? rentTotal.divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP).toPlainString()
                : rentTotal.toPlainString();
        final String totalPrice  = rentTotal.toPlainString();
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
        final Product product = rent.getProduct();
        final boolean isProvider = product != null && product.getProviderId().equals(viewerUserId);

        final User renter = userService.findById(rent.getRenterId()).orElse(null);
        // Always load provider to expose availability/cbu/email when needed.
        final User provider = product != null
                ? userService.findById(product.getProviderId()).orElse(null)
                : null;

        final Block block = rent.getBlock();
        final long totalDays = block != null
                ? Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()))
                : 0;
        final String dateFrom = block != null ? block.getBlockFrom().format(DATE_FMT) : null;
        final String dateTo   = block != null ? block.getBlockTo().format(DATE_FMT)   : null;

        final BigDecimal rentTotal = rent.getTotalPrice();
        final String totalPrice = rentTotal != null ? rentTotal.toPlainString() : null;
        boolean hasMultiplePricePeriods = false;
        String pricePerDay = null;
        if (rentTotal != null && totalDays > 0 && block != null) {
            final Long productId = product != null ? product.getId() : null;
            if (productId != null) {
                final List<PriceSegment> segments = computeSegments(productId, block.getBlockFrom(), block.getBlockTo());
                hasMultiplePricePeriods = segments.size() > 1;
            }
            if (!hasMultiplePricePeriods) {
                pricePerDay = rentTotal.divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP).toPlainString();
            }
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
                product != null ? product.getCurrentPrice() : null,
                dateFrom, dateTo, totalDays,
                pricePerDay, totalPrice,
                hasMultiplePricePeriods,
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
