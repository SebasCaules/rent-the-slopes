package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;

import java.util.List;
import java.util.Map;

/**
 * Pre-assembled data for /admin/reports/repeated. The service collects the leaderboards,
 * groups reports per product and per provider, and resolves cover images + reporter avatars,
 * so the controller stays a one-liner and the JSP renders without further service calls.
 */
public final class RepeatedReportsView {

    private final List<ProductReportCount> repeatedProducts;
    private final List<ProviderReportCount> repeatedProviders;
    private final Map<Long, List<Report>> reportsByProduct;
    private final Map<Long, List<Report>> reportsByProvider;
    private final Map<Long, Long> coverImageByProductId;
    private final Map<Long, Long> profilePictureByUserId;

    public RepeatedReportsView(final List<ProductReportCount> repeatedProducts,
                               final List<ProviderReportCount> repeatedProviders,
                               final Map<Long, List<Report>> reportsByProduct,
                               final Map<Long, List<Report>> reportsByProvider,
                               final Map<Long, Long> coverImageByProductId,
                               final Map<Long, Long> profilePictureByUserId) {
        this.repeatedProducts = repeatedProducts;
        this.repeatedProviders = repeatedProviders;
        this.reportsByProduct = reportsByProduct;
        this.reportsByProvider = reportsByProvider;
        this.coverImageByProductId = coverImageByProductId;
        this.profilePictureByUserId = profilePictureByUserId;
    }

    public List<ProductReportCount> getRepeatedProducts() { return repeatedProducts; }
    public List<ProviderReportCount> getRepeatedProviders() { return repeatedProviders; }
    public Map<Long, List<Report>> getReportsByProduct() { return reportsByProduct; }
    public Map<Long, List<Report>> getReportsByProvider() { return reportsByProvider; }
    public Map<Long, Long> getCoverImageByProductId() { return coverImageByProductId; }
    public Map<Long, Long> getProfilePictureByUserId() { return profilePictureByUserId; }
}
