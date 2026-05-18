package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.Month;
import java.util.List;
import java.util.Set;

public final class ProductStatistics {

    // header
    private final Long productId;
    private final String productTitle;

    // rent counts
    private final long totalRents;
    private final long pendingRents;
    private final long approvedRents;
    private final long expiredRents;
    private final long rejectedRents;

    // revenue — single currency per product lifetime
    private final BigDecimal totalRevenue;
    private final Currency currency;

    // views
    private final long totalViews;
    private final long identifiedViewers;
    private final long anonymousViews;

    // derived
    private final Double conversionRate;          // null when identifiedViewers == 0
    private final Double averageRating;           // null when no reviews
    private final long reviewCount;
    private final Double averageRentDurationDays; // null when no completed rents
    private final long repeatRenters;

    // chart geometry (pre-computed by service)
    private final List<DoughnutSlice> rentStatusSlices;
    private final List<MonthlyValue<Long>> viewsLast12Months;         // exactly 12 entries
    private final List<MonthlyValue<BigDecimal>> revenueLast12Months; // exactly 12 entries
    private final Set<Month> monthsWithRentsThisYear;

    public ProductStatistics(final Long productId,
                             final String productTitle,
                             final long totalRents,
                             final long pendingRents,
                             final long approvedRents,
                             final long expiredRents,
                             final long rejectedRents,
                             final BigDecimal totalRevenue,
                             final Currency currency,
                             final long totalViews,
                             final long identifiedViewers,
                             final long anonymousViews,
                             final Double conversionRate,
                             final Double averageRating,
                             final long reviewCount,
                             final Double averageRentDurationDays,
                             final long repeatRenters,
                             final List<DoughnutSlice> rentStatusSlices,
                             final List<MonthlyValue<Long>> viewsLast12Months,
                             final List<MonthlyValue<BigDecimal>> revenueLast12Months,
                             final Set<Month> monthsWithRentsThisYear) {
        this.productId = productId;
        this.productTitle = productTitle;
        this.totalRents = totalRents;
        this.pendingRents = pendingRents;
        this.approvedRents = approvedRents;
        this.expiredRents = expiredRents;
        this.rejectedRents = rejectedRents;
        this.totalRevenue = totalRevenue;
        this.currency = currency;
        this.totalViews = totalViews;
        this.identifiedViewers = identifiedViewers;
        this.anonymousViews = anonymousViews;
        this.conversionRate = conversionRate;
        this.averageRating = averageRating;
        this.reviewCount = reviewCount;
        this.averageRentDurationDays = averageRentDurationDays;
        this.repeatRenters = repeatRenters;
        this.rentStatusSlices = rentStatusSlices;
        this.viewsLast12Months = viewsLast12Months;
        this.revenueLast12Months = revenueLast12Months;
        this.monthsWithRentsThisYear = monthsWithRentsThisYear;
    }

    public Long getProductId() { return productId; }
    public String getProductTitle() { return productTitle; }
    public long getTotalRents() { return totalRents; }
    public long getPendingRents() { return pendingRents; }
    public long getApprovedRents() { return approvedRents; }
    public long getExpiredRents() { return expiredRents; }
    public long getRejectedRents() { return rejectedRents; }
    public BigDecimal getTotalRevenue() { return totalRevenue; }
    public Currency getCurrency() { return currency; }
    public long getTotalViews() { return totalViews; }
    public long getIdentifiedViewers() { return identifiedViewers; }
    public long getAnonymousViews() { return anonymousViews; }
    public Double getConversionRate() { return conversionRate; }
    public Double getAverageRating() { return averageRating; }
    public long getReviewCount() { return reviewCount; }
    public Double getAverageRentDurationDays() { return averageRentDurationDays; }
    public long getRepeatRenters() { return repeatRenters; }
    public List<DoughnutSlice> getRentStatusSlices() { return rentStatusSlices; }
    public List<MonthlyValue<Long>> getViewsLast12Months() { return viewsLast12Months; }
    public List<MonthlyValue<BigDecimal>> getRevenueLast12Months() { return revenueLast12Months; }
    public Set<Month> getMonthsWithRentsThisYear() { return monthsWithRentsThisYear; }
}
