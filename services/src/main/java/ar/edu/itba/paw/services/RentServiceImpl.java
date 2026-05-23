package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.FinishedDashboardRow;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.services.dto.RentEmailPayload;
import ar.edu.itba.paw.services.dto.RentPriceResult;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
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
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.time.YearMonth;
import java.util.function.Function;

@Service
public class RentServiceImpl implements RentService{

    private static final Logger LOGGER = LoggerFactory.getLogger(RentServiceImpl.class);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Set<RentStatus> CALENDAR_STATUSES = Collections.unmodifiableSet(
            EnumSet.of(RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING,
                    RentStatus.PAYMENT_ACCEPTED, RentStatus.RETURN_PENDING,
                    RentStatus.RETURNED, RentStatus.RETURN_LATE));

    private final RentDao rentDao;
    private final BlockService blockService;
    private final ProductService productService;
    private final UserService userService;
    private final ImageService imageService;
    private final EmailService emailService;

    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public RentServiceImpl(final RentDao rentDao, final BlockService blockService,
                           final ProductService productService, final UserService userService,
                           final ImageService imageService, final EmailService emailService) {
        this.rentDao = rentDao;
        this.blockService = blockService;
        this.productService = productService;
        this.userService = userService;
        this.imageService = imageService;
        this.emailService = emailService;
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #productId.toString(), #renterId.toString())")
    public Rent createRent(final LocalDate startDate, final LocalDate endDate, final Long productId, final Long renterId) {
        final RentPriceResult priceResult = productService.computeRentPrice(productId, startDate, endDate);

        final Block block = blockService.createBlock(startDate, endDate, productId);
        final Rent created = rentDao.createRent(productId, block.getId(), renterId,
                priceResult.getTotal(), priceResult.getCurrency());
        LOGGER.info("Rent created id={} productId={} renterId={} blockId={} total={} currency={}",
                created.getId(), productId, renterId, block.getId(),
                priceResult.getTotal(), priceResult.getCurrency());
        emailService.sendRentRequest(buildEmailPayload(created.getId()));
        return created;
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
                .filter(r -> renterId.equals(r.getRenter().getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Rent> findOwnedByParticipant(final Long rentId, final Long userId) {
        return rentDao.findById(rentId)
                .filter(r -> isParticipant(r, userId));
    }

    private static boolean isParticipant(final Rent r, final Long userId) {
        return userId.equals(r.getRenter().getId())
                || (r.getProduct() != null && userId.equals(r.getProduct().getProviderId()));
    }

    // --- Provider actions ---

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")
    public Rent approveRent(final Long rentId) {
        return transition(rentId, RentStatus.PENDING, RentStatus.APPROVED);
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")
    public Rent rejectRent(final Long rentId) {
        return transition(rentId, RentStatus.PENDING, RentStatus.REJECTED);
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")
    public Rent respondToRent(final Long rentId, final boolean accepted) {
        final Rent updated = accepted ? approveRent(rentId) : rejectRent(rentId);
        emailService.sendRentDecisionToRenter(accepted, buildEmailPayload(rentId));
        return updated;
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")
    public Rent acceptPayment(final Long rentId) {
        final Rent updated = transition(rentId, RentStatus.PAYMENT_PENDING, RentStatus.PAYMENT_ACCEPTED);
        emailService.sendPaymentAccepted(buildEmailPayload(rentId));
        return updated;
    }

    // --- Renter actions ---

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId.toString())")
    public Rent initiatePayment(final Long rentId, final byte[] paymentProofBytes) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.APPROVED) {
            LOGGER.warn("Rejected initiatePayment rentId={}: status={} (expected APPROVED)", rentId, rent.getStatus());
            throw new InvalidRentStateException(rent.getStatus());
        }
        final Image image = imageService.createRestrictedImage(
                paymentProofBytes,
                rent.getRenter().getId(),
                rent.getProduct().getProviderId());
        rentDao.updatePaymentImage(rentId, image);
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_PENDING);
        LOGGER.info("Rent transitioned rentId={} {} -> {} (paymentImageId={} renterId={} providerId={})",
                rentId, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING, image.getId(),
                rent.getRenter().getId(), rent.getProduct().getProviderId());
        final Rent updated = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        emailService.sendPaymentInitiated(buildEmailPayload(rentId));
        return updated;
    }

    // --- Return flow ---

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId.toString())")
    public Rent initiateReturn(final Long rentId) {
        final Rent updated = transition(rentId, RentStatus.PAYMENT_ACCEPTED, RentStatus.RETURN_PENDING);
        emailService.sendReturnInitiated(buildEmailPayload(rentId));
        return updated;
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")
    public Rent confirmReturn(final Long rentId) {
        final Rent updated = transition(rentId, RentStatus.RETURN_PENDING, RentStatus.RETURNED);
        emailService.sendReturnConfirmed(buildEmailPayload(rentId));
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
        LOGGER.info("Rent transitioned rentId={} {} -> {}", rentId, RentStatus.APPROVED, RentStatus.CANCELLED);
        final Rent updated = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        emailService.sendRentCancelled(cancelledByProvider, buildEmailPayload(rentId));
        return updated;
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId.toString())")
    public Rent cancelPayment(final Long rentId) {
        final Rent updated = transition(rentId, RentStatus.PAYMENT_PENDING, RentStatus.PAYMENT_CANCELLED);
        emailService.sendPaymentCancelled(buildEmailPayload(rentId));
        return updated;
    }

    // --- System actions (no auth) ---

    @Override
    @Transactional
    public Rent expirePayment(final Long rentId) {
        return transition(rentId, RentStatus.PAYMENT_PENDING, RentStatus.PAYMENT_EXPIRED);
    }

    @Override
    @Transactional
    public Rent expireRent(final Long rentId) {
        return transition(rentId, RentStatus.PAYMENT_ACCEPTED, RentStatus.EXPIRED);
    }

    private Rent transition(final Long rentId, final RentStatus expected, final RentStatus next) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != expected) {
            LOGGER.warn("Rejected transition to {} rentId={}: status={} (expected {})", next, rentId, rent.getStatus(), expected);
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, next);
        LOGGER.info("Rent transitioned rentId={} {} -> {}", rentId, expected, next);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Scheduled(cron = "0 0 8 * * *")
    public void sendUpcomingRentReminders() {
        final LocalDate target = LocalDate.now().plusDays(1);
        LOGGER.info("Daily rent reminders job started target={}", target);

        // Paso 1 — auto-expirar reservas no firmes (no llegaron a PAYMENT_ACCEPTED).
        final List<RentStatus> nonFinal = java.util.Arrays.asList(
                RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING);
        int expired = 0;
        for (final Rent rent : rentDao.findRentsByStatusesAndBlockFrom(nonFinal, target)) {
            try {
                rentDao.updateStatus(rent.getId(), expiredStateFor(rent.getStatus()));
                emailService.sendRentExpired(buildEmailPayload(rent.getId()));
                expired++;
            } catch (final RuntimeException e) {
                LOGGER.warn("Failed to auto-expire rent {}", rent.getId(), e);
            }
        }

        // Paso 2 — recordatorio a las reservas firmes.
        int reminders = 0;
        for (final Rent rent : rentDao.findRentsByStatusAndBlockFrom(RentStatus.PAYMENT_ACCEPTED, target, false)) {
            try {
                emailService.sendRentReminder(buildEmailPayload(rent.getId()));
                rentDao.markReminderSent(rent.getId());
                reminders++;
            } catch (final RuntimeException e) {
                LOGGER.warn("Failed to send 24h reminder for rent {}", rent.getId(), e);
            }
        }
        LOGGER.info("Daily rent reminders job finished target={} autoExpired={} remindersSent={}",
                target, expired, reminders);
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

    private static final int DASHBOARD_PAGE_SIZE = 12;

    @Override
    @Transactional(readOnly = true)
    public Map<RentDashboardCategory, Long> getDashboardCountsAsRenter(final Long renterId) {
        return rentDao.countDashboardCategoriesForRenter(renterId, LocalDate.now());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<RentDashboardCategory, Long> getDashboardCountsAsProvider(final Long providerId) {
        return rentDao.countDashboardCategoriesForProvider(providerId, LocalDate.now());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasRenterPendingAction(final Long renterId) {
        if (renterId == null) return false;
        return rentDao.existsRenterPendingAction(renterId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasProviderPendingAction(final Long providerId) {
        if (providerId == null) return false;
        return rentDao.existsProviderPendingAction(providerId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Rent> getRenterDashboardRents(final Long renterId, final RentDashboardCategory category,
                                              final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        return rentDao.findDashboardRentsAsRenter(renterId, category, LocalDate.now(), page, DASHBOARD_PAGE_SIZE);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Rent> getProviderDashboardRents(final Long providerId, final RentDashboardCategory category,
                                                final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        return rentDao.findDashboardRentsAsProvider(providerId, category, LocalDate.now(), page, DASHBOARD_PAGE_SIZE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentData> assembleAsRenter(final List<Rent> rents) {
        return assembleRentData(rents, r -> {
            if (r.getProduct() == null)
                throw new ResourceNotFoundException("product missing for rent " + r.getId());
            return r.getProduct().getProviderId();
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentData> assembleAsProvider(final List<Rent> rents) {
        return assembleRentData(rents, r -> r.getRenter().getId());
    }

    @Override
    public String computePricePerDay(final Rent rent) {
        final Block block = rent.getBlock();
        final long totalDays = block != null
                ? ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()) + 1
                : 0;
        final BigDecimal rentTotal = rent.getTotalPrice();
        if (rentTotal == null || totalDays <= 0) return null;
        return rentTotal.divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP).toPlainString();
    }

    private static final List<RentStatus> ACTIVE_ROW_ORDER =
            RentStatus.valuesForDashboardCategory(RentDashboardCategory.ACTIVE);

    @Override
    public Map<String, List<RentData>> groupForActiveTab(final List<RentData> rents) {
        final Map<RentStatus, List<RentData>> bucket = new EnumMap<>(RentStatus.class);
        for (final RentStatus s : ACTIVE_ROW_ORDER) bucket.put(s, new ArrayList<>());
        for (final RentData r : rents) {
            final List<RentData> list = bucket.get(r.getRentStatus());
            if (list != null) list.add(r);
        }
        final Map<String, List<RentData>> ordered = new LinkedHashMap<>();
        for (final RentStatus s : ACTIVE_ROW_ORDER) ordered.put(s.getSlug(), bucket.get(s));
        return ordered;
    }

    @Override
    public Map<String, List<RentData>> groupForFinishedTab(final List<RentData> rents) {
        final List<RentData> confirmed = new ArrayList<>();
        final List<RentData> completed = new ArrayList<>();
        for (final RentData r : rents) {
            if (r.isFinished()) completed.add(r);
            else                confirmed.add(r);
        }
        final Map<String, List<RentData>> ordered = new LinkedHashMap<>();
        ordered.put(FinishedDashboardRow.CONFIRMED.getSlug(), confirmed);
        ordered.put(FinishedDashboardRow.COMPLETED.getSlug(), completed);
        return ordered;
    }

    private List<RentData> assembleRentData(final List<Rent> rents,
                                            final Function<Rent, Long> counterpartyIdFn) {
        if (rents == null || rents.isEmpty()) return Collections.emptyList();
        final Set<Long> ids = rents.stream()
                .map(counterpartyIdFn)
                .collect(java.util.stream.Collectors.toSet());
        final Map<Long, User> byId = new HashMap<>();
        for (final User u : userService.findByIds(ids)) byId.put(u.getId(), u);
        final LocalDate today = LocalDate.now();
        final List<RentData> out = new ArrayList<>(rents.size());
        for (final Rent r : rents) {
            final Long counterpartyId = counterpartyIdFn.apply(r);
            final User other = byId.get(counterpartyId);
            if (other == null) {
                LOGGER.warn("Skipping rent {} because counterparty {} was not found", r.getId(), counterpartyId);
                continue;
            }
            out.add(RentData.of(r, other, today));
        }
        return out;
    }

    // --- Email payload builder ---

    private RentEmailPayload buildEmailPayload(final Long rentId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        final Product product = Optional.ofNullable(rent.getProduct())
                .orElseThrow(() -> new ResourceNotFoundException("product missing for rent " + rentId));
        final User renter = Optional.ofNullable(rent.getRenter())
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

    private static Locale userLocale(final User user) {
        if (user == null) return Locale.forLanguageTag("es");
        final String lang = user.getPreferredLanguage();
        return (lang != null && !lang.isEmpty()) ? Locale.forLanguageTag(lang) : Locale.forLanguageTag("es");
    }

    @Override
    @Transactional(readOnly = true)
    public List<Rent> findActiveByProduct(final Long productId) {
        return rentDao.findByProduct(productId, CALENDAR_STATUSES);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<RentStatus, Long> countByStatusForProduct(final Long productId) {
        return rentDao.countByStatusForProduct(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal sumRevenueByProduct(final Long productId) {
        return rentDao.sumRevenueByProduct(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<YearMonth, BigDecimal> sumRevenueByProductPerMonth(final Long productId, final LocalDate since) {
        return rentDao.sumRevenueByProductPerMonth(productId, since);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<YearMonth> findMonthsWithCompletedRents(final Long productId) {
        return rentDao.findMonthsWithCompletedRents(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Double> avgRentDurationDaysByProduct(final Long productId) {
        return rentDao.avgRentDurationDaysByProduct(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countRepeatRenters(final Long productId) {
        return rentDao.countRepeatRenters(productId);
    }
}
