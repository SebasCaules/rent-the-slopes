package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.ReportStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ReportService {

    /** Submits a new report. Throws ForbiddenException if reporter is the provider of the product.
     *  Throws ResourceNotFoundException if the product does not exist. Returns the persisted report. */
    Report submitReport(Long reporterUserId, Long productId, ReportReason reason, String comments);

    Optional<Report> findById(Long id);

    /** Paginated reports list for the admin dashboard with optional filters. */
    Page<Report> findAllPaginated(int pageNumber, ReportStatus status, ReportReason reason,
                                  LocalDate fromDate, LocalDate toDate);

    /** Reports about a specific product. */
    Page<Report> findByProductIdPaginated(Long productId, int pageNumber);

    long countByProductId(Long productId);

    /** True iff there is at least one report in PENDING status — drives the admin navbar dot. */
    boolean hasPendingReports();

    List<ProductReportCount> getRepeatedProductReports(int minCount);
    List<ProviderReportCount> getRepeatedProviderReports(int minCount);

    /** Returns every report grouped by product id, for the given products. Used to render the
     *  per-product report list in the "repeated reports" view without N+1 queries. */
    Map<Long, List<Report>> findReportsGroupedByProduct(List<Long> productIds);

    /** Returns every report grouped by provider id, for the given providers. Used to render the
     *  per-provider report list in the "repeated reports" view without N+1 queries. */
    Map<Long, List<Report>> findReportsGroupedByProvider(List<Long> providerIds);

    /** Resolves a report (status = RESOLVED). Cascades to the relevant action depending on resolution.
     *  Throws ConflictException if the report is not PENDING.
     *  Resolution NO_ACTION is not allowed here — use {@link #rejectReport(Long, Long, String)}. */
    Report resolveReport(Long adminId, Long reportId, ReportResolution resolution, String adminReason);

    /** Rejects a report (status = REJECTED, resolution = NO_ACTION). Throws ConflictException if not PENDING. */
    Report rejectReport(Long adminId, Long reportId, String adminReason);
}
