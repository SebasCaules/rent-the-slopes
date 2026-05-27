package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.enums.ReportResolution;

import java.util.Collections;
import java.util.List;

/**
 * Result of {@code ReportService.bulkResolveProductReports}: the resolution that was applied,
 * the list of affected report IDs, and a count. The terminal action (pause / delete / deactivate)
 * is applied exactly once at the service layer; this DTO simply summarizes what happened for the
 * controller / flash message.
 */
public final class BulkResolutionResult {

    private final Long productId;
    private final ReportResolution resolutionApplied;
    private final List<Long> affectedReportIds;
    private final int totalAffected;

    public BulkResolutionResult(final Long productId, final ReportResolution resolutionApplied,
                                final List<Long> affectedReportIds, final int totalAffected) {
        this.productId = productId;
        this.resolutionApplied = resolutionApplied;
        this.affectedReportIds = affectedReportIds != null
                ? Collections.unmodifiableList(affectedReportIds) : Collections.emptyList();
        this.totalAffected = totalAffected;
    }

    public Long getProductId() { return productId; }
    public ReportResolution getResolutionApplied() { return resolutionApplied; }
    public List<Long> getAffectedReportIds() { return affectedReportIds; }
    public int getTotalAffected() { return totalAffected; }
}
