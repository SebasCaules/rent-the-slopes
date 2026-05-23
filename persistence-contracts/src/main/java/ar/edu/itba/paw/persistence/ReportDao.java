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

    /** Aggregations for the "repeated reports" view. minCount must be >= 1. */
    List<ProductReportCount> findProductReportCounts(int minCount);
    List<ProviderReportCount> findProviderReportCounts(int minCount);

    /** Bulk-fetches every report whose product is in the given ids. Reporter is eager-fetched.
     *  Newest first. Empty input returns an empty list. */
    List<Report> findByProductIds(List<Long> productIds);

    /** Bulk-fetches every report whose product.provider is in the given ids. Reporter and product
     *  are eager-fetched. Newest first. Empty input returns an empty list. */
    List<Report> findByProviderIds(List<Long> providerIds);
}
