package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportStatus;

import java.time.LocalDate;

public class ReportCriteria {

    private final ReportStatus status;
    private final ReportReason reason;
    private final LocalDate    fromDate;
    private final LocalDate    toDate;
    private final String       productQuery;
    private final String       reporterQuery;
    private final int          pageNumber;
    // Page size is a service-level policy (ReportServiceImpl.REPORTS_PAGE_SIZE); callers must set it.
    private final int          pageSize;

    private ReportCriteria(final Builder builder) {
        this.status        = builder.status;
        this.reason        = builder.reason;
        this.fromDate      = builder.fromDate;
        this.toDate        = builder.toDate;
        this.productQuery  = builder.productQuery;
        this.reporterQuery = builder.reporterQuery;
        this.pageNumber    = builder.pageNumber;
        this.pageSize      = builder.pageSize;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns a Builder pre-populated with this criteria's values, so a caller can derive a
     * modified copy (e.g. the service injecting its page-size policy) without re-copying every
     * field by hand — which would silently drop any field a future change forgets to carry over.
     */
    public Builder toBuilder() {
        final Builder b = new Builder();
        b.status        = this.status;
        b.reason        = this.reason;
        b.fromDate      = this.fromDate;
        b.toDate        = this.toDate;
        b.productQuery  = this.productQuery;
        b.reporterQuery = this.reporterQuery;
        b.pageNumber    = this.pageNumber;
        b.pageSize      = this.pageSize;
        return b;
    }

    public ReportStatus getStatus()        { return status; }
    public ReportReason getReason()        { return reason; }
    public LocalDate    getFromDate()      { return fromDate; }
    public LocalDate    getToDate()        { return toDate; }
    public String       getProductQuery()  { return productQuery; }
    public String       getReporterQuery() { return reporterQuery; }
    public int          getPageNumber()    { return pageNumber; }
    public int          getPageSize()      { return pageSize; }

    public static final class Builder {

        private ReportStatus status;
        private ReportReason reason;
        private LocalDate    fromDate;
        private LocalDate    toDate;
        private String       productQuery;
        private String       reporterQuery;
        private int          pageNumber = 1;
        private int          pageSize;

        private Builder() {
        }

        public Builder status(final ReportStatus status) {
            this.status = status;
            return this;
        }

        public Builder reason(final ReportReason reason) {
            this.reason = reason;
            return this;
        }

        public Builder fromDate(final LocalDate fromDate) {
            this.fromDate = fromDate;
            return this;
        }

        public Builder toDate(final LocalDate toDate) {
            this.toDate = toDate;
            return this;
        }

        public Builder productQuery(final String productQuery) {
            this.productQuery = productQuery;
            return this;
        }

        public Builder reporterQuery(final String reporterQuery) {
            this.reporterQuery = reporterQuery;
            return this;
        }

        public Builder pageNumber(final int pageNumber) {
            this.pageNumber = pageNumber;
            return this;
        }

        public Builder pageSize(final int pageSize) {
            this.pageSize = pageSize;
            return this;
        }

        public ReportCriteria build() {
            return new ReportCriteria(this);
        }
    }
}
