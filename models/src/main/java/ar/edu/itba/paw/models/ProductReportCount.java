package ar.edu.itba.paw.models;

/** Read DTO for the "products with multiple reports" view. */
public final class ProductReportCount {
    private final Long productId;
    private final String productTitle;
    private final long reportCount;

    public ProductReportCount(final Long productId, final String productTitle, final long reportCount) {
        this.productId = productId;
        this.productTitle = productTitle;
        this.reportCount = reportCount;
    }

    public Long getProductId()      { return productId; }
    public String getProductTitle() { return productTitle; }
    public long getReportCount()    { return reportCount; }
}
