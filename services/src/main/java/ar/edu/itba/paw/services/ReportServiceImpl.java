package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.ReportStatus;
import ar.edu.itba.paw.persistence.ReportDao;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class ReportServiceImpl implements ReportService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReportServiceImpl.class);

    private static final int REPORTS_PAGE_SIZE = 20;

    private final ReportDao reportDao;
    private final ProductService productService;
    private final UserService userService;
    private final AdminActionService adminActionService;
    private final EmailService emailService;
    private final MessageSource messageSource;

    @Autowired
    public ReportServiceImpl(final ReportDao reportDao, final ProductService productService,
                             final UserService userService, final AdminActionService adminActionService,
                             final EmailService emailService, final MessageSource messageSource) {
        this.reportDao = reportDao;
        this.productService = productService;
        this.userService = userService;
        this.adminActionService = adminActionService;
        this.emailService = emailService;
        this.messageSource = messageSource;
    }

    @Override
    @Transactional
    public Report submitReport(final Long reporterUserId, final Long productId,
                               final ReportReason reason, final String comments) {
        if (reporterUserId == null || productId == null || reason == null) {
            throw new IllegalArgumentException("reporterUserId, productId and reason are required");
        }
        final Product product;
        try {
            product = productService.getProductById(productId);
        } catch (final ResourceNotFoundException ex) {
            throw new ResourceNotFoundException("Product not found: " + productId);
        }
        if (product.getProviderId() != null && product.getProviderId().equals(reporterUserId)) {
            LOGGER.warn("Report rejected reporter={} productId={} reason=self-report",
                    reporterUserId, productId);
            throw new ForbiddenException("Cannot report your own product");
        }
        final String normalizedComments = normalizeComments(comments);
        final Report created = reportDao.create(productId, reporterUserId, reason, normalizedComments);
        LOGGER.info("Report submitted reportId={} productId={} reporterUserId={} reason={}",
                created.getId(), productId, reporterUserId, reason);

        // Notify reporter (confirmation) — fire and forget @Async
        final User reporter = userService.findById(reporterUserId).orElse(null);
        if (reporter != null) {
            final Locale reporterLocale = parseLocale(reporter.getPreferredLanguage());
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
            final Locale adminLocale = parseLocale(admin.getPreferredLanguage());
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
    public Page<Report> findAllPaginated(final int pageNumber, final ReportStatus status,
                                         final ReportReason reason, final LocalDate fromDate,
                                         final LocalDate toDate) {
        final int normalizedPage = pageNumber < 1 ? 1 : pageNumber;
        // If fromDate > toDate, ignore both filters (no 500). docs/pagination-and-search.md:
        // "filtros inválidos se ignoran".
        final boolean invertedRange = fromDate != null && toDate != null && toDate.isBefore(fromDate);
        final LocalDate fromNormalized = invertedRange ? null : fromDate;
        final LocalDate toNormalized   = invertedRange ? null : toDate;
        return reportDao.findAll(normalizedPage, REPORTS_PAGE_SIZE, status, reason, fromNormalized, toNormalized);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Report> findByProductIdPaginated(final Long productId, final int pageNumber) {
        final int normalizedPage = pageNumber < 1 ? 1 : pageNumber;
        return reportDao.findByProductId(productId, normalizedPage, REPORTS_PAGE_SIZE);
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
    public List<ProductReportCount> getRepeatedProductReports(final int minCount) {
        final int safe = Math.max(2, minCount);
        return reportDao.findProductReportCounts(safe);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProviderReportCount> getRepeatedProviderReports(final int minCount) {
        final int safe = Math.max(2, minCount);
        return reportDao.findProviderReportCounts(safe);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Report>> findReportsGroupedByProduct(final List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        final List<Report> all = reportDao.findByProductIds(productIds);
        final Map<Long, List<Report>> grouped = new LinkedHashMap<>();
        for (final Long pid : productIds) {
            grouped.put(pid, new ArrayList<>());
        }
        for (final Report r : all) {
            final Long pid = r.getProduct() != null ? r.getProduct().getId() : null;
            if (pid == null) continue;
            grouped.computeIfAbsent(pid, k -> new ArrayList<>()).add(r);
        }
        return grouped;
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
            final Long uid = r.getProduct() != null && r.getProduct().getProvider() != null
                    ? r.getProduct().getProvider().getId() : null;
            if (uid == null) continue;
            grouped.computeIfAbsent(uid, k -> new ArrayList<>()).add(r);
        }
        return grouped;
    }

    @Override
    @Transactional
    public Report resolveReport(final Long adminId, final Long reportId,
                                final ReportResolution resolution, final String adminReason) {
        if (adminId == null || reportId == null || resolution == null) {
            throw new IllegalArgumentException("adminId, reportId and resolution are required");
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
        final Long productId = report.getProduct() != null ? report.getProduct().getId() : null;
        final User provider = report.getProduct() != null ? report.getProduct().getProvider() : null;
        final Long providerId = provider != null ? provider.getId() : null;
        final String normalizedReason = normalizeAdminReason(adminReason);

        // Cascade to the underlying action. Each underlying call also logs its own admin_action entry.
        switch (resolution) {
            case PRODUCT_PAUSED:
                if (productId != null) productService.adminForcePause(adminId, productId);
                break;
            case PRODUCT_DELETED:
                if (productId != null) productService.adminForceDelete(adminId, productId);
                break;
            case USER_DEACTIVATED:
                if (providerId != null) userService.deactivateUser(adminId, providerId, normalizedReason);
                break;
            default:
                // Already handled NO_ACTION above
                break;
        }

        report.setStatus(ReportStatus.RESOLVED);
        report.setResolution(resolution);
        report.setResolvedAt(LocalDateTime.now());
        final User adminRef = userService.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found: " + adminId));
        report.setResolvedBy(adminRef);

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
        if (adminId == null || reportId == null) {
            throw new IllegalArgumentException("adminId and reportId are required");
        }
        final Report report = reportDao.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        if (report.getStatus() != ReportStatus.PENDING) {
            LOGGER.warn("Report reject rejected reportId={} actor={} reason=not-pending status={}",
                    reportId, adminId, report.getStatus());
            throw new ConflictException("Report " + reportId + " is not pending");
        }
        final String normalizedReason = normalizeAdminReason(adminReason);
        report.setStatus(ReportStatus.REJECTED);
        report.setResolution(ReportResolution.NO_ACTION);
        report.setResolvedAt(LocalDateTime.now());
        final User adminRef = userService.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found: " + adminId));
        report.setResolvedBy(adminRef);

        adminActionService.log(adminId, AdminActionType.REPORT_REJECTED,
                AdminActionTargetType.REPORT, reportId, normalizedReason);

        LOGGER.info("Report rejected reportId={} adminId={}", reportId, adminId);

        notifyReporterReviewed(report);
        notifyAdminsResolved(report, adminId, ReportResolution.NO_ACTION);
        return report;
    }

    private void notifyReporterReviewed(final Report report) {
        final User reporter = report.getReporter();
        if (reporter == null) return;
        final Locale locale = parseLocale(reporter.getPreferredLanguage());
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
            final Locale locale = parseLocale(peer.getPreferredLanguage());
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
        final Locale locale = parseLocale(provider.getPreferredLanguage());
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

    private static Locale parseLocale(final String tag) {
        if (tag == null || tag.trim().isEmpty()) {
            return Locale.forLanguageTag("es");
        }
        return Locale.forLanguageTag(tag);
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
}
