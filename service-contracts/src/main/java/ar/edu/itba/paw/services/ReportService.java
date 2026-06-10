package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.ReportCriteria;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.ReportStatus;
import ar.edu.itba.paw.services.dto.BulkResolutionResult;
import ar.edu.itba.paw.services.dto.ProductReportSummary;
import ar.edu.itba.paw.services.dto.RepeatedReportsView;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ReportService {

    /** Submits a new report. Throws ForbiddenException if reporter is the provider of the product.
     *  Throws ResourceNotFoundException if the product does not exist. Returns the persisted report. */
    Report submitReport(Long reporterUserId, Long productId, ReportReason reason, String comments);

    Optional<Report> findById(Long id);

    /** Paginated reports list for the admin dashboard with optional filters. */
    Page<Report> findByCriteria(ReportCriteria criteria);

    /** Reports about a specific product. */
    Page<Report> findByProductIdPaginated(Long productId, int pageNumber);

    long countByProductId(Long productId);

    /** True iff there is at least one report in PENDING status — drives the admin navbar dot. */
    boolean hasPendingReports();

    /** Total number of reports in the given status — drives the pending-reports summary card. */
    long countByStatus(ReportStatus status);

    /** Products with enough reports to be considered "repeatedly reported" (see the threshold in the impl). */
    List<ProductReportCount> getRepeatedProductReports();
    /** Providers with enough reports to be considered "repeatedly reported" (see the threshold in the impl). */
    List<ProviderReportCount> getRepeatedProviderReports();

    /** Returns every report grouped by product id, for the given products. Used to render the
     *  per-product report list in the "repeated reports" view without N+1 queries. */
    Map<Long, List<Report>> findReportsGroupedByProduct(List<Long> productIds);

    /** Returns every report grouped by provider id, for the given providers. Used to render the
     *  per-provider report list in the "repeated reports" view without N+1 queries. */
    Map<Long, List<Report>> findReportsGroupedByProvider(List<Long> providerIds);

    /**
     * Pre-assembled view for /admin/reports/repeated: leaderboards + per-product + per-provider
     * grouped reports + cover-image map + reporter-avatar map.
     */
    RepeatedReportsView buildRepeatedReportsView();

    /** Resolves a report (status = RESOLVED). Cascades to the relevant action depending on resolution.
     *  Throws ConflictException if the report is not PENDING.
     *  Resolution NO_ACTION is not allowed here — use {@link #rejectReport(Long, Long, String)}. */
    Report resolveReport(Long adminId, Long reportId, ReportResolution resolution, String adminReason);

    /** Rejects a report (status = REJECTED, resolution = NO_ACTION). Throws ConflictException if not PENDING. */
    Report rejectReport(Long adminId, Long reportId, String adminReason);

    /**
     * Single entry-point for the admin's "apply resolution" form. Routes internally:
     * {@link ReportResolution#NO_ACTION} → {@link #rejectReport}; anything else → {@link #resolveReport}.
     * Returns true iff the resolution was a rejection (so the controller can flash the right message).
     */
    boolean applyResolution(Long adminId, Long reportId, ReportResolution resolution, String adminReason);

    // ============ Mejora 2: back-and-forth admin↔provider (1 round) ============

    /**
     * Admin asks the provider a single question to clarify a report before deciding. Only allowed
     * once per report: throws ConflictException if a question is already present or the report is
     * not PENDING. Sends an email to the provider with a link to /my-listings/reports/{id}.
     */
    Report askProviderForInfo(Long adminId, Long reportId, String question);

    /**
     * Provider answers the admin's question. Only allowed once and only if a question exists and
     * the report is still PENDING. Ownership (the caller is the provider of the reported product)
     * is enforced by {@code @PreAuthorize} on the controller, not here. Broadcasts the response to
     * all admins.
     */
    Report respondToAdmin(Long reportId, String response);

    /** Reports about the provider's products that have a pending admin question. */
    Page<Report> findReportsAwaitingProviderResponse(Long providerId, int pageNumber);

    /** Count helper for the navbar notification dot on the provider side. */
    long countReportsAwaitingProviderResponse(Long providerId);

    // ============ Mejora 3: dashboard agregado + bulk uniforme ============

    /**
     * Applies a single resolution to ALL PENDING reports of the product, atomically:
     *  - the terminal action (pause / delete / deactivate user) runs exactly once;
     *  - every pending report is marked RESOLVED (or REJECTED if NO_ACTION) with that resolution;
     *  - each reporter receives a "your report was reviewed" email (one per reporter);
     *  - admins peers receive ONE broadcast email summarising the bulk action;
     *  - audit log: a single BULK_REPORTS_RESOLVED entry (per-report entries are not created — the
     *    terminal admin_action — pause/delete/deactivate — covers its own log).
     * Throws ConflictException if there are no pending reports for the product.
     */
    BulkResolutionResult bulkResolveProductReports(Long adminId, Long productId,
                                                   ReportResolution resolution, String adminReason);

    /**
     * Auto-concludes (status = RESOLVED) every PENDING report of a product that has just been
     * deleted, stamping the given resolution: {@link ReportResolution#PROVIDER_DELETED_PRODUCT} when
     * the product's own provider deletes it, {@link ReportResolution#PRODUCT_DELETED} when an admin
     * deletes it from the admin panel. The delete itself already logged/emailed, so this produces no
     * admin_action entry and no provider-moderated email; each affected reporter is notified once.
     * No-op (returns 0) if the product has no pending reports.
     *
     * @param actorUserId the user who triggered the deletion (provider or admin), recorded as
     *                    resolved_by; may be null.
     * @return the number of reports concluded.
     */
    int concludeReportsOnProductDeletion(Long actorUserId, Long productId, ReportResolution resolution);

    /** All PENDING reports for the given product, newest first. Used by the by-product dashboard. */
    List<Report> findPendingByProductId(Long productId);

    /** Aggregated summary (counts by status / reason, first/last reported_at) for the dashboard. */
    ProductReportSummary getProductReportSummary(Long productId);
}
