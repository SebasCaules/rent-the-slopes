package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.AdminActionType;

import java.time.LocalDate;

public class AdminActionCriteria {

    private final AdminActionType actionType;
    private final LocalDate       fromDate;
    private final LocalDate       toDate;
    private final String          actorQuery;
    private final int             pageNumber;
    // Page size is a service-level policy (AdminActionServiceImpl.PAGE_SIZE); callers must set it.
    private final int             pageSize;

    private AdminActionCriteria(final Builder builder) {
        this.actionType = builder.actionType;
        this.fromDate   = builder.fromDate;
        this.toDate     = builder.toDate;
        this.actorQuery = builder.actorQuery;
        this.pageNumber = builder.pageNumber;
        this.pageSize   = builder.pageSize;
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
        b.actionType = this.actionType;
        b.fromDate   = this.fromDate;
        b.toDate     = this.toDate;
        b.actorQuery = this.actorQuery;
        b.pageNumber = this.pageNumber;
        b.pageSize   = this.pageSize;
        return b;
    }

    public AdminActionType getActionType() { return actionType; }
    public LocalDate       getFromDate()   { return fromDate; }
    public LocalDate             getToDate()     { return toDate; }
    public String                getActorQuery() { return actorQuery; }
    public int                   getPageNumber() { return pageNumber; }
    public int                   getPageSize()   { return pageSize; }

    public static final class Builder {

        private AdminActionType actionType;
        private LocalDate       fromDate;
        private LocalDate       toDate;
        private String          actorQuery;
        private int             pageNumber = 1;
        private int             pageSize;

        private Builder() {
        }

        public Builder actionType(final AdminActionType actionType) {
            this.actionType = actionType;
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

        public Builder actorQuery(final String actorQuery) {
            this.actorQuery = actorQuery;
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

        public AdminActionCriteria build() {
            return new AdminActionCriteria(this);
        }
    }
}
