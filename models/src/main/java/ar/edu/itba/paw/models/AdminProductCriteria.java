package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.ProductStatus;

public class AdminProductCriteria {

    private final ProductStatus status;
    private final Category      category;
    private final String        titleQuery;
    private final String        providerQuery;
    private final int           pageNumber;
    // Page size is a service-level policy (ProductServiceImpl.ADMIN_PRODUCTS_PAGE_SIZE); callers must set it.
    private final int           pageSize;

    private AdminProductCriteria(final Builder builder) {
        this.status        = builder.status;
        this.category      = builder.category;
        this.titleQuery    = builder.titleQuery;
        this.providerQuery = builder.providerQuery;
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
        b.category      = this.category;
        b.titleQuery    = this.titleQuery;
        b.providerQuery = this.providerQuery;
        b.pageNumber    = this.pageNumber;
        b.pageSize      = this.pageSize;
        return b;
    }

    public ProductStatus getStatus()        { return status; }
    public Category      getCategory()      { return category; }
    public String        getTitleQuery()    { return titleQuery; }
    public String        getProviderQuery() { return providerQuery; }
    public int           getPageNumber()    { return pageNumber; }
    public int           getPageSize()      { return pageSize; }

    public static final class Builder {

        private ProductStatus status;
        private Category      category;
        private String        titleQuery;
        private String        providerQuery;
        private int           pageNumber = 1;
        private int           pageSize;

        private Builder() {
        }

        public Builder status(final ProductStatus status) {
            this.status = status;
            return this;
        }

        public Builder category(final Category category) {
            this.category = category;
            return this;
        }

        public Builder titleQuery(final String titleQuery) {
            this.titleQuery = titleQuery;
            return this;
        }

        public Builder providerQuery(final String providerQuery) {
            this.providerQuery = providerQuery;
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

        public AdminProductCriteria build() {
            return new AdminProductCriteria(this);
        }
    }
}
