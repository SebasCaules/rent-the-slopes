package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.DisplayFormat;
import ar.edu.itba.paw.models.enums.ReportReason;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;

/**
 * Aggregated counts for the /admin/reports/by-product/{productId} dashboard.
 * Built from one or two aggregate SQL queries — no per-report iteration.
 */
public final class ProductReportSummary {

    private final long pendingCount;
    private final long resolvedCount;
    private final long rejectedCount;
    private final Map<ReportReason, Long> countByReason;
    private final LocalDateTime firstReportedAt;
    private final LocalDateTime lastReportedAt;

    public ProductReportSummary(final long pendingCount, final long resolvedCount,
                                final long rejectedCount, final Map<ReportReason, Long> countByReason,
                                final LocalDateTime firstReportedAt, final LocalDateTime lastReportedAt) {
        this.pendingCount = pendingCount;
        this.resolvedCount = resolvedCount;
        this.rejectedCount = rejectedCount;
        this.countByReason = countByReason != null
                ? Collections.unmodifiableMap(countByReason) : Collections.emptyMap();
        this.firstReportedAt = firstReportedAt;
        this.lastReportedAt = lastReportedAt;
    }

    public long getPendingCount() { return pendingCount; }
    public long getResolvedCount() { return resolvedCount; }
    public long getRejectedCount() { return rejectedCount; }
    public long getTotalCount() { return pendingCount + resolvedCount + rejectedCount; }
    public Map<ReportReason, Long> getCountByReason() { return countByReason; }
    public LocalDateTime getFirstReportedAt() { return firstReportedAt; }
    public LocalDateTime getLastReportedAt() { return lastReportedAt; }
    public String getFirstReportedAtDisplay() { return DisplayFormat.fmtDate(firstReportedAt); }
    public String getLastReportedAtDisplay()  { return DisplayFormat.fmtDate(lastReportedAt); }
}
