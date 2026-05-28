package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ReportDao {

    Report create(Long productId, Long reporterUserId, ReportReason reason, String comments);

    Optional<Report> findById(Long id);

    /** Paginated list of reports. All filter parameters are optional (null = no filter). */
    Page<Report> findAll(int pageNumber, int pageSize,
                         ReportStatus status, ReportReason reason,
                         LocalDate fromDate, LocalDate toDate);

    /** All reports about a given product, paginated, newest first. */
    Page<Report> findByProductId(Long productId, int pageNumber, int pageSize);

    long countByProductId(Long productId);

    /** True iff there is at least one report in the given status. Fast EXISTS-style query for
     *  the admin navbar notification dot. */
    boolean existsByStatus(ReportStatus status);

    /** Total number of reports in the given status. Used for the pending-reports summary
     *  card on the admin reports dashboard. */
    long countByStatus(ReportStatus status);

    /** Aggregations for the "repeated reports" view. minCount must be >= 1. */
    List<ProductReportCount> findProductReportCounts(int minCount);
    List<ProviderReportCount> findProviderReportCounts(int minCount);

    /** Bulk-fetches every report whose product is in the given ids. Reporter is eager-fetched.
     *  Newest first. Empty input returns an empty list. */
    List<Report> findByProductIds(List<Long> productIds);

    /** Bulk-fetches every report whose product.provider is in the given ids. Reporter and product
     *  are eager-fetched. Newest first. Empty input returns an empty list. */
    List<Report> findByProviderIds(List<Long> providerIds);

    /**
     * Reports whose product belongs to the given provider that have an admin question pending a
     * response (admin_question IS NOT NULL AND provider_response IS NULL). Used to render the
     * provider's "answer to admin" inbox.
     */
    Page<Report> findAwaitingProviderResponseByProviderId(Long providerId, int pageNumber, int pageSize);

    /** Count helper for the navbar notification dot on the provider side. */
    long countAwaitingProviderResponseByProviderId(Long providerId);

    /** Returns the in-memory list of PENDING reports for the given product, newest first.
     *  Used by the bulk-resolve flow which iterates the list to update each report's status. */
    List<Report> findPendingByProductId(Long productId);

    /** Counts by status (PENDING / RESOLVED / REJECTED) for the dashboard summary. The returned
     *  array is always length 3: [pending, resolved, rejected]. */
    long[] countByStatusForProduct(Long productId);

    /** Counts by report reason for the dashboard summary. Keys with zero count are omitted. */
    java.util.Map<ar.edu.itba.paw.models.enums.ReportReason, Long> countByReasonForProduct(Long productId);

    /** First (oldest) and last (newest) report.createdAt for the product, or null if no reports. */
    java.time.LocalDateTime[] firstAndLastReportedAt(Long productId);
}
