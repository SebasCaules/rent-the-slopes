package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.ReportCriteria;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.ReportStatus;
import ar.edu.itba.paw.persistence.ReportDao;
import ar.edu.itba.paw.services.dto.BulkResolutionResult;
import ar.edu.itba.paw.services.dto.ProductReportSummary;
import ar.edu.itba.paw.services.dto.RepeatedReportsView;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.util.LocaleUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

@Service
public class ReportServiceImpl implements ReportService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReportServiceImpl.class);

    private static final int REPORTS_PAGE_SIZE = 20;

    // Domain rule: a product/provider is "repeatedly reported" once it has at least this many reports.
    private static final int REPEATED_REPORTS_THRESHOLD = 2;

    private final ReportDao reportDao;
    private final ProductService productService;
    private final UserService userService;
    private final AdminActionService adminActionService;
    private final EmailService emailService;
    private final MessageSource messageSource;
    private final ProductImageService productImageService;

    @Autowired
    public ReportServiceImpl(final ReportDao reportDao, final ProductService productService,
                             final UserService userService, final AdminActionService adminActionService,
                             final EmailService emailService, final MessageSource messageSource,
                             final ProductImageService productImageService) {
        this.reportDao = reportDao;
        this.productService = productService;
        this.userService = userService;
        this.adminActionService = adminActionService;
        this.emailService = emailService;
        this.messageSource = messageSource;
        this.productImageService = productImageService;
    }

    @Override
    @Transactional
    public Report submitReport(final Long reporterUserId, final Long productId,
                               final ReportReason reason, final String comments) {
        if (reporterUserId == null) {
            throw new MissingRequiredFieldException("reporterUserId");
        }
        if (productId == null) {
            throw new MissingRequiredFieldException("productId");
        }
        if (reason == null) {
            throw new MissingRequiredFieldException("reason");
        }
        final Product product = productService.getProductById(productId);
        if (product.isDeleted()) {
            // No action is possible on a deleted product: it is gone for moderation purposes.
            LOGGER.warn("Report rejected reporter={} productId={} reason=product-deleted",
                    reporterUserId, productId);
            throw new ResourceNotFoundException("Product not available: " + productId);
        }
        // Self-report ownership is enforced declaratively at the web layer via
        // @PreAuthorize("!@productAccessHandler.isOwner(...)") on ReportController — not here.
        // A user may report the same product multiple times (no per-user limit). The DB UNIQUE that
        // previously forbade duplicates was dropped in V46 — see that migration for the rationale.
        final String normalizedComments = normalizeComments(comments);
        final Report created = reportDao.create(productId, reporterUserId, reason, normalizedComments);
        LOGGER.info("Report submitted reportId={} productId={} reporterUserId={} reason={}",
                created.getId(), productId, reporterUserId, reason);

        // Notify reporter (confirmation) — fire and forget @Async
        final User reporter = userService.findById(reporterUserId).orElse(null);
        if (reporter != null) {
            final Locale reporterLocale = LocaleUtils.fromLanguageTag(reporter.getPreferredLanguage());
            final String reasonLbl = translateEnum("report.reason.", reason.name(), reporterLocale);
            emailService.sendReportReceived(
                    reporter.getEmail(),
                    safeName(reporter),
                    product.getTitle(),
                    reasonLbl,
                    normalizedComments,
                    reporterLocale);
        }

        // Notify all admins — fire and forget @Async per admin
        final List<User> admins = userService.findAdmins();
        for (final User admin : admins) {
            final Locale adminLocale = LocaleUtils.fromLanguageTag(admin.getPreferredLanguage());
            final String reasonLbl = translateEnum("report.reason.", reason.name(), adminLocale);
            emailService.sendReportSubmittedAdminAlert(
                    admin.getEmail(),
                    safeName(admin),
                    product.getTitle(),
                    reasonLbl,
                    reporter != null ? reporter.getEmail() : "unknown",
                    created.getId(),
                    adminLocale);
        }

        return created;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Report> findById(final Long id) {
        return reportDao.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Report> findByCriteria(final ReportCriteria criteria) {
        // Inject the service-owned page-size policy; all other filters carry over unchanged.
        final ReportCriteria normalized = criteria.toBuilder()
                .pageSize(REPORTS_PAGE_SIZE)
                .build();
        return reportDao.findByCriteria(normalized);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Report> findByProductIdPaginated(final Long productId, final int pageNumber) {
        return reportDao.findByProductId(productId, pageNumber, REPORTS_PAGE_SIZE);
    }

    @Override
    @Transactional(readOnly = true)
    public long countByProductId(final Long productId) {
        return reportDao.countByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPendingReports() {
        return reportDao.existsByStatus(ReportStatus.PENDING);
    }

    @Override
    @Transactional(readOnly = true)
    public long countByStatus(final ReportStatus status) {
        return reportDao.countByStatus(status);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductReportCount> getRepeatedProductReports() {
        return reportDao.findProductReportCounts(REPEATED_REPORTS_THRESHOLD);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProviderReportCount> getRepeatedProviderReports() {
        return reportDao.findProviderReportCounts(REPEATED_REPORTS_THRESHOLD);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Report>> findReportsGroupedByProduct(final List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // Flat list in ONE query (anti N+1) → group by product id. The leaderboard JSP drives row
        // order from the repeatedProducts list and reads the map with null-safe EL (${map[id]}), so
        // neither insertion order nor a guaranteed key-per-id is needed here.
        return reportDao.findByProductIds(productIds).stream()
                .collect(java.util.stream.Collectors.groupingBy(r -> r.getProduct().getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Report>> findReportsGroupedByProvider(final List<Long> providerIds) {
        if (providerIds == null || providerIds.isEmpty()) {
            return Collections.emptyMap();
        }
        final List<Report> all = reportDao.findByProviderIds(providerIds);
        final Map<Long, List<Report>> grouped = new LinkedHashMap<>();
        for (final Long uid : providerIds) {
            grouped.put(uid, new ArrayList<>());
        }
        for (final Report r : all) {
            grouped.get(r.getProduct().getProvider().getId()).add(r);
        }
        return grouped;
    }

    @Override
    @Transactional
    public Report resolveReport(final Long adminId, final Long reportId,
                                final ReportResolution resolution, final String adminReason) {
        if (adminId == null) {
            throw new MissingRequiredFieldException("adminId");
        }
        if (reportId == null) {
            throw new MissingRequiredFieldException("reportId");
        }
        if (resolution == null) {
            throw new MissingRequiredFieldException("resolution");
        }
        if (!resolution.isAdminSelectable()) {
            // Auto-only resolution (e.g. PROVIDER_DELETED_PRODUCT): applied when the provider deletes
            // the product, never selectable by an admin. Defense in depth for @AdminSelectableResolution.
            LOGGER.warn("Report resolve rejected reportId={} actor={} reason=auto-only-resolution resolution={}",
                    reportId, adminId, resolution);
            throw new ConflictException("Resolution " + resolution + " is auto-applied only");
        }
        if (resolution == ReportResolution.NO_ACTION) {
            // Semantic guard: NO_ACTION is rejection, not resolution.
            return rejectReport(adminId, reportId, adminReason);
        }
        final Report report = reportDao.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        if (report.getStatus() != ReportStatus.PENDING) {
            LOGGER.warn("Report resolve rejected reportId={} actor={} reason=not-pending status={}",
                    reportId, adminId, report.getStatus());
            throw new ConflictException("Report " + reportId + " is not pending");
        }
        assertNotSelfProvider(report, adminId);
        final Long productId = report.getProduct() != null ? report.getProduct().getId() : null;
        final User provider = report.getProduct() != null ? report.getProduct().getProvider() : null;
        final Long providerId = provider != null ? provider.getId() : null;
        final String normalizedReason = normalizeAdminReason(adminReason);

        // Cascade to the underlying action. Each underlying call also logs its own admin_action entry.
        // If the product is currently UNDER_REVIEW we must transition it out first, because admin
        // force-actions expect the product to be in a "normal" status (ACTIVE/PAUSED) — they don't
        // know how to clear the review snapshot themselves.
        final boolean productWasUnderReview = report.getProduct() != null
                && report.getProduct().getStatus() == ar.edu.itba.paw.models.enums.ProductStatus.UNDER_REVIEW;
        switch (resolution) {
            case PRODUCT_PAUSED:
                if (productId != null) {
                    if (productWasUnderReview) productService.adminEndReview(adminId, productId);
                    productService.adminForcePause(adminId, productId);
                }
                break;
            case PRODUCT_DELETED:
                if (productId != null) {
                    if (productWasUnderReview) productService.adminEndReview(adminId, productId);
                    productService.adminForceDelete(adminId, productId);
                }
                break;
            case USER_DEACTIVATED:
                if (providerId != null) userService.deactivateUser(adminId, providerId, normalizedReason);
                if (productId != null && productWasUnderReview) {
                    // Release the snapshot/lock even though the resolution targets the user, not the product.
                    productService.clearReviewSnapshot(productId);
                }
                break;
            default:
                // Already handled NO_ACTION above
                break;
        }

        final User adminRef = userService.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found: " + adminId));
        report.resolve(resolution, adminRef, LocalDateTime.now());

        adminActionService.log(adminId, AdminActionType.REPORT_RESOLVED,
                AdminActionTargetType.REPORT, reportId, normalizedReason);

        LOGGER.info("Report resolved reportId={} adminId={} resolution={}",
                reportId, adminId, resolution);

        notifyReporterReviewed(report);
        notifyAdminsResolved(report, adminId, resolution);
        notifyProviderModerated(report, resolution);
        return report;
    }

    @Override
    @Transactional
    public Report rejectReport(final Long adminId, final Long reportId, final String adminReason) {
        if (adminId == null) {
            throw new MissingRequiredFieldException("adminId");
        }
        if (reportId == null) {
            throw new MissingRequiredFieldException("reportId");
        }
        final Report report = reportDao.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        if (report.getStatus() != ReportStatus.PENDING) {
            LOGGER.warn("Report reject rejected reportId={} actor={} reason=not-pending status={}",
                    reportId, adminId, report.getStatus());
            throw new ConflictException("Report " + reportId + " is not pending");
        }
        assertNotSelfProvider(report, adminId);
        final String normalizedReason = normalizeAdminReason(adminReason);
        final User adminRef = userService.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found: " + adminId));
        report.reject(adminRef, LocalDateTime.now());

        adminActionService.log(adminId, AdminActionType.REPORT_REJECTED,
                AdminActionTargetType.REPORT, reportId, normalizedReason);

        LOGGER.info("Report rejected reportId={} adminId={}", reportId, adminId);

        // If we had preventively paused the product while investigating, lift the review now.
        final Product rejectedReportProduct = report.getProduct();
        if (rejectedReportProduct != null
                && rejectedReportProduct.getStatus() == ar.edu.itba.paw.models.enums.ProductStatus.UNDER_REVIEW) {
            productService.adminEndReview(adminId, rejectedReportProduct.getId());
        }

        notifyReporterReviewed(report);
        notifyAdminsResolved(report, adminId, ReportResolution.NO_ACTION);
        return report;
    }

    @Override
    @Transactional
    public boolean applyResolution(final Long adminId, final Long reportId,
                                   final ReportResolution resolution, final String adminReason) {
        if (resolution == ReportResolution.NO_ACTION) {
            rejectReport(adminId, reportId, adminReason);
            return true;
        }
        resolveReport(adminId, reportId, resolution, adminReason);
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public RepeatedReportsView buildRepeatedReportsView() {
        final List<ProductReportCount> products = getRepeatedProductReports();
        final List<ProviderReportCount> providers = getRepeatedProviderReports();

        final List<Long> productIds = products.stream()
                .map(ProductReportCount::getProductId)
                .collect(java.util.stream.Collectors.toList());
        final List<Long> providerIds = providers.stream()
                .map(ProviderReportCount::getProviderId)
                .collect(java.util.stream.Collectors.toList());

        final Map<Long, List<Report>> reportsByProduct = findReportsGroupedByProduct(productIds);
        final Map<Long, List<Report>> reportsByProvider = findReportsGroupedByProvider(providerIds);

        final Set<Long> productIdsForCovers = new HashSet<>(productIds);
        productIdsForCovers.addAll(collectIds(reportsByProvider,
                r -> r.getProduct() != null ? r.getProduct().getId() : null));
        final Map<Long, Long> coverImageByProductId =
                productImageService.findCoverImageIdsByProductIds(productIdsForCovers);

        final Function<Report, Long> reporterId =
                r -> r.getReporter() != null ? r.getReporter().getId() : null;
        final Set<Long> userIdsForAvatars = new HashSet<>(providerIds);
        userIdsForAvatars.addAll(collectIds(reportsByProduct, reporterId));
        userIdsForAvatars.addAll(collectIds(reportsByProvider, reporterId));
        final Map<Long, Long> profilePictureByUserId =
                userService.findProfilePictureIdsByUserIds(userIdsForAvatars);

        return new RepeatedReportsView(products, providers, reportsByProduct, reportsByProvider,
                coverImageByProductId, profilePictureByUserId);
    }

    private static Set<Long> collectIds(final Map<Long, List<Report>> grouped,
                                        final Function<Report, Long> extractor) {
        final Set<Long> ids = new HashSet<>();
        for (final List<Report> reports : grouped.values()) {
            if (reports == null) continue;
            for (final Report r : reports) {
                final Long id = extractor.apply(r);
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    // ============ Mejora 2: back-and-forth admin↔provider (1 round) ============

    @Override
    @Transactional
    public Report askProviderForInfo(final Long adminId, final Long reportId, final String question) {
        if (adminId == null) {
            throw new MissingRequiredFieldException("adminId");
        }
        if (reportId == null) {
            throw new MissingRequiredFieldException("reportId");
        }
        final String cleanQuestion = normalizeConversationText(question, 2000);
        if (cleanQuestion == null) {
            throw new MissingRequiredFieldException("question");
        }
        final Report report = reportDao.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        if (report.getStatus() != ReportStatus.PENDING) {
            LOGGER.warn("askProviderForInfo rejected reportId={} actor={} reason=not-pending status={}",
                    reportId, adminId, report.getStatus());
            throw new ConflictException("Report " + reportId + " is not pending");
        }
        if (report.hasAdminQuestion()) {
            LOGGER.warn("askProviderForInfo rejected reportId={} actor={} reason=already-asked",
                    reportId, adminId);
            throw new ConflictException("Report " + reportId + " already has an admin question");
        }
        assertNotSelfProvider(report, adminId);
        final User admin = userService.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found: " + adminId));
        report.askProviderForInfo(cleanQuestion, admin, LocalDateTime.now());

        LOGGER.info("Admin question sent reportId={} adminId={}", reportId, adminId);

        final User provider = report.getProduct() != null ? report.getProduct().getProvider() : null;
        if (provider != null) {
            final Locale locale = LocaleUtils.fromLanguageTag(provider.getPreferredLanguage());
            final String productTitle = report.getProduct().getTitle();
            emailService.sendAdminQuestionToProvider(
                    provider.getEmail(), safeName(provider), productTitle,
                    cleanQuestion, reportId, locale);
        }
        return report;
    }

    @Override
    @Transactional
    public Report respondToAdmin(final Long reportId, final String response) {
        if (reportId == null) {
            throw new MissingRequiredFieldException("reportId");
        }
        final String cleanResponse = normalizeConversationText(response, 2000);
        if (cleanResponse == null) {
            throw new MissingRequiredFieldException("response");
        }
        final Report report = reportDao.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        // Ownership (caller is the provider of the reported product) is enforced by @PreAuthorize
        // on the controller. providerId below is derived only for the log line.
        final Long providerId = report.getProduct() != null && report.getProduct().getProvider() != null
                ? report.getProduct().getProvider().getId() : null;
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new ConflictException("Report " + reportId + " is not pending");
        }
        if (!report.hasAdminQuestion()) {
            throw new ConflictException("Report " + reportId + " has no admin question to respond to");
        }
        if (report.hasProviderResponse()) {
            throw new ConflictException("Report " + reportId + " already has a provider response");
        }
        report.recordProviderResponse(cleanResponse, LocalDateTime.now());

        LOGGER.info("Provider response sent reportId={} providerId={}", reportId, providerId);

        // Broadcast to all admins (response is short-enough text, one email per admin is acceptable).
        final String productTitle = report.getProduct().getTitle();
        final String providerEmail = report.getProduct().getProvider().getEmail();
        final List<User> admins = userService.findAdmins();
        for (final User admin : admins) {
            final Locale locale = LocaleUtils.fromLanguageTag(admin.getPreferredLanguage());
            emailService.sendProviderResponseToAdmin(
                    admin.getEmail(), safeName(admin), productTitle,
                    providerEmail, cleanResponse, reportId, locale);
        }
        return report;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Report> findReportsAwaitingProviderResponse(final Long providerId, final int pageNumber) {
        return reportDao.findAwaitingProviderResponseByProviderId(providerId, pageNumber, REPORTS_PAGE_SIZE);
    }

    @Override
    @Transactional(readOnly = true)
    public long countReportsAwaitingProviderResponse(final Long providerId) {
        if (providerId == null) return 0L;
        return reportDao.countAwaitingProviderResponseByProviderId(providerId);
    }

    // ============ Mejora 3: dashboard agregado + bulk uniforme ============

    @Override
    @Transactional
    public BulkResolutionResult bulkResolveProductReports(final Long adminId, final Long productId,
                                                          final ReportResolution resolution,
                                                          final String adminReason) {
        if (adminId == null) {
            throw new MissingRequiredFieldException("adminId");
        }
        if (productId == null) {
            throw new MissingRequiredFieldException("productId");
        }
        if (resolution == null) {
            throw new MissingRequiredFieldException("resolution");
        }
        if (!resolution.isAdminSelectable()) {
            // Auto-only resolution (e.g. PROVIDER_DELETED_PRODUCT) is never admin-selectable. Without
            // this guard a forged POST falls through the switch's default branch, taking no terminal
            // action yet still marking every pending report RESOLVED with that label. Defense in depth
            // for @AdminSelectableResolution; mirrors the resolveReport guard.
            LOGGER.warn("Bulk resolve rejected productId={} actor={} reason=non-admin-selectable resolution={}",
                    productId, adminId, resolution);
            throw new ConflictException("Resolution " + resolution + " is auto-applied only");
        }
        // Serialize concurrent bulk resolutions of the SAME product: take a pessimistic write lock on
        // the product before reading its pending reports. Two admins acting at once would otherwise both
        // read the same pending set and apply contradictory terminal actions (one PAUSES while the other
        // DELETES). With the lock the second admin blocks until the first commits, then finds no pending
        // reports left and gets a clean ConflictException (409) instead of a contradictory write. Mirrors
        // the pessimistic-lock pattern already used by createRent / syncOfferedSpots.
        productService.getProductByIdForUpdate(productId);
        final List<Report> pending = reportDao.findPendingByProductId(productId);
        if (pending.isEmpty()) {
            throw new ConflictException("Product " + productId + " has no pending reports");
        }
        final String normalizedReason = normalizeAdminReason(adminReason);

        // Resolve the provider id from the first pending report's product (all pending reports
        // share the same product → same provider).
        final Long providerId = pending.get(0).getProduct() != null
                && pending.get(0).getProduct().getProvider() != null
                ? pending.get(0).getProduct().getProvider().getId() : null;
        final boolean productWasUnderReview = pending.get(0).getProduct() != null
                && pending.get(0).getProduct().getStatus()
                        == ar.edu.itba.paw.models.enums.ProductStatus.UNDER_REVIEW;

        // Defense in depth for the conflict-of-interest gate (authoritative barrier is the
        // @PreAuthorize on AdminController.bulkResolve). An admin cannot bulk-resolve reports of
        // their own product. Runs before any terminal action below.
        if (providerId != null && providerId.equals(adminId)) {
            LOGGER.warn("Self-moderation blocked (bulk) productId={} adminId={} (admin is provider)",
                    productId, adminId);
            throw new ForbiddenException("Admin " + adminId + " cannot moderate their own product's reports");
        }

        // Apply the terminal action ONCE (each underlying call logs its own admin_action entry
        // and sends one email to the provider).
        switch (resolution) {
            case PRODUCT_PAUSED:
                if (productWasUnderReview) productService.adminEndReview(adminId, productId);
                productService.adminForcePause(adminId, productId);
                break;
            case PRODUCT_DELETED:
                if (productWasUnderReview) productService.adminEndReview(adminId, productId);
                productService.adminForceDelete(adminId, productId);
                break;
            case USER_DEACTIVATED:
                if (providerId != null) {
                    userService.deactivateUser(adminId, providerId, normalizedReason);
                    if (productWasUnderReview) productService.clearReviewSnapshot(productId);
                }
                break;
            case NO_ACTION:
                if (productWasUnderReview) productService.adminEndReview(adminId, productId);
                break;
            default:
                break;
        }

        // Mark each pending report. We do this directly (not via resolveReport / rejectReport) to
        // avoid duplicating the terminal action and the provider email.
        final User adminRef = userService.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found: " + adminId));
        final LocalDateTime now = LocalDateTime.now();
        final ReportStatus newStatus = resolution == ReportResolution.NO_ACTION
                ? ReportStatus.REJECTED : ReportStatus.RESOLVED;
        final List<Long> affectedIds = new ArrayList<>(pending.size());
        for (final Report r : pending) {
            r.markTerminal(newStatus, resolution, adminRef, now);
            affectedIds.add(r.getId());
        }

        // Per-reporter notification: one mail per UNIQUE reporter — if the same user reported the
        // same product twice (which is allowed), they shouldn't get two identical "reviewed"
        // emails for what they perceive as one moderation outcome.
        final java.util.Set<Long> notifiedReporters = new java.util.HashSet<>();
        for (final Report r : pending) {
            final Long reporterId = r.getReporter() != null ? r.getReporter().getId() : null;
            if (reporterId != null && notifiedReporters.add(reporterId)) {
                notifyReporterReviewed(r);
            }
        }

        // One broadcast to admin peers summarising the bulk action.
        final String productTitle = pending.get(0).getProduct() != null
                ? pending.get(0).getProduct().getTitle() : "";
        final List<User> peers = userService.findAdminsExcept(adminId);
        final User resolver = userService.findById(adminId).orElse(null);
        final String resolverEmail = resolver != null ? resolver.getEmail() : "unknown";
        for (final User peer : peers) {
            final Locale locale = LocaleUtils.fromLanguageTag(peer.getPreferredLanguage());
            final String resolutionLbl = translateEnum("report.resolution.", resolution.name(), locale);
            emailService.sendBulkReportsResolvedAdminBroadcast(
                    peer.getEmail(), safeName(peer), resolverEmail,
                    pending.size(), productTitle, resolutionLbl, locale);
        }

        // Single audit-log entry summarising the bulk operation.
        final String metadata = "N=" + pending.size() + " resolution=" + resolution.name()
                + (normalizedReason != null ? (" | " + normalizedReason) : "");
        adminActionService.log(adminId, AdminActionType.BULK_REPORTS_RESOLVED,
                AdminActionTargetType.PRODUCT, productId, metadata);

        LOGGER.info("Bulk reports resolved productId={} adminId={} resolution={} affected={}",
                productId, adminId, resolution, pending.size());

        return new BulkResolutionResult(productId, resolution, affectedIds, pending.size());
    }

    @Override
    @Transactional
    public int concludeReportsOnProductDeletion(final Long actorUserId, final Long productId,
                                                final ReportResolution resolution) {
        if (productId == null) {
            return 0;
        }
        final List<Report> pending = reportDao.findPendingByProductId(productId);
        if (pending.isEmpty()) {
            return 0;
        }
        // The deletion itself already logged its admin_action and emailed the provider, so here we
        // only flip the reports to terminal and notify reporters. resolvedBy = the actor who deleted.
        final User actorRef = actorUserId != null
                ? userService.findById(actorUserId).orElse(null) : null;
        final LocalDateTime now = LocalDateTime.now();
        // One "your report was reviewed" mail per UNIQUE reporter (a user may report the same
        // product twice) — same dedup as bulkResolveProductReports.
        final Set<Long> notifiedReporters = new HashSet<>();
        for (final Report r : pending) {
            r.markTerminal(ReportStatus.RESOLVED, resolution, actorRef, now);
            final Long reporterId = r.getReporter() != null ? r.getReporter().getId() : null;
            if (reporterId != null && notifiedReporters.add(reporterId)) {
                notifyReporterReviewed(r);
            }
        }
        LOGGER.info("Reports auto-concluded on product deletion productId={} actor={} resolution={} affected={}",
                productId, actorUserId, resolution, pending.size());
        return pending.size();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Report> findPendingByProductId(final Long productId) {
        if (productId == null) return Collections.emptyList();
        return reportDao.findPendingByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductReportSummary getProductReportSummary(final Long productId) {
        if (productId == null) {
            return new ProductReportSummary(0L, 0L, 0L, Collections.emptyMap(), null, null);
        }
        final long[] byStatus = reportDao.countByStatusForProduct(productId);
        final java.util.Map<ReportReason, Long> byReason = reportDao.countByReasonForProduct(productId);
        final LocalDateTime[] firstLast = reportDao.firstAndLastReportedAt(productId);
        return new ProductReportSummary(byStatus[0], byStatus[1], byStatus[2],
                byReason, firstLast[0], firstLast[1]);
    }

    private static String normalizeConversationText(final String input, final int maxLen) {
        if (input == null) return null;
        final String trimmed = input.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    private void notifyReporterReviewed(final Report report) {
        final User reporter = report.getReporter();
        if (reporter == null) return;
        final Locale locale = LocaleUtils.fromLanguageTag(reporter.getPreferredLanguage());
        final String statusLbl = translateEnum("report.status.", report.getStatus().name(), locale);
        final String productTitle = report.getProduct() != null ? report.getProduct().getTitle() : "";
        emailService.sendReportReviewedToReporter(
                reporter.getEmail(),
                safeName(reporter),
                productTitle,
                statusLbl,
                locale);
    }

    private void notifyAdminsResolved(final Report report, final Long resolverAdminId,
                                      final ReportResolution resolution) {
        final List<User> peers = userService.findAdminsExcept(resolverAdminId);
        if (peers.isEmpty()) return;
        final User resolver = userService.findById(resolverAdminId).orElse(null);
        final String resolverEmail = resolver != null ? resolver.getEmail() : "unknown";
        final String productTitle = report.getProduct() != null ? report.getProduct().getTitle() : "";
        for (final User peer : peers) {
            final Locale locale = LocaleUtils.fromLanguageTag(peer.getPreferredLanguage());
            final String resolutionLbl = translateEnum("report.resolution.", resolution.name(), locale);
            emailService.sendReportResolvedAdminBroadcast(
                    peer.getEmail(),
                    safeName(peer),
                    resolverEmail,
                    report.getId(),
                    productTitle,
                    resolutionLbl,
                    locale);
        }
    }

    private void notifyProviderModerated(final Report report, final ReportResolution resolution) {
        if (resolution == null || resolution == ReportResolution.NO_ACTION) return;
        final User provider = report.getProduct() != null ? report.getProduct().getProvider() : null;
        if (provider == null) return;
        final Locale locale = LocaleUtils.fromLanguageTag(provider.getPreferredLanguage());
        final String resolutionLbl = translateEnum("report.resolution.", resolution.name(), locale);
        final String productTitle = report.getProduct().getTitle();
        emailService.sendProductModeratedToProvider(
                provider.getEmail(),
                safeName(provider),
                productTitle,
                resolutionLbl,
                locale);
    }

    private String translateEnum(final String prefix, final String name, final Locale locale) {
        return messageSource.getMessage(prefix + name, null, name, locale);
    }

    private static String safeName(final User user) {
        final String n = user.getName();
        if (n == null || n.trim().isEmpty()) {
            // Fallback to local-part of email to never leak something else, but always satisfy requireText
            final String email = user.getEmail();
            if (email == null) return "user";
            final int at = email.indexOf('@');
            return at > 0 ? email.substring(0, at) : email;
        }
        return n;
    }

    private static String normalizeComments(final String input) {
        if (input == null) return null;
        final String trimmed = input.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > 1000 ? trimmed.substring(0, 1000) : trimmed;
    }

    private static String normalizeAdminReason(final String input) {
        if (input == null) return null;
        final String trimmed = input.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }

    // Defense in depth for the conflict-of-interest gate. The authoritative barrier is the
    // declarative @PreAuthorize on AdminController (an admin who is the provider of the reported
    // product gets a 403). This guard makes a forged POST that bypasses the view die at the
    // service too. Throws ForbiddenException (→ 403) when the acting admin owns the product.
    private void assertNotSelfProvider(final Report report, final Long adminId) {
        final Long providerId = report.getProduct() != null && report.getProduct().getProvider() != null
                ? report.getProduct().getProvider().getId() : null;
        if (providerId != null && providerId.equals(adminId)) {
            LOGGER.warn("Self-moderation blocked reportId={} adminId={} (admin is provider of reported product)",
                    report.getId(), adminId);
            throw new ForbiddenException("Admin " + adminId + " cannot moderate their own product's report");
        }
    }
}
