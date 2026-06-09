package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.Month;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Self-computing per-product statistics model. The constructor receives the raw aggregates produced
 * by the service layer (status counts, revenue, view counts, per-month series) and derives every
 * presentation value itself: rent-status buckets, conversion rate, doughnut-chart geometry, the two
 * 12-month bar-chart series, and the heatmap months. The owning service only orchestrates the
 * queries and hands the raw data here; all the math lives in this class.
 */
public final class ProductStatistics {

    // Rolling chart window: the views/revenue series always span the last 12 months.
    private static final int MONTHS_WINDOW = 12;

    // Doughnut geometry: the SVG circle in the view uses radius 40, so the circumference is 2π·40.
    private static final double DOUGHNUT_RADIUS = 40;
    private static final double DOUGHNUT_CIRCUMFERENCE = 2 * Math.PI * DOUGHNUT_RADIUS;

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

    // chart geometry (computed in this constructor)
    private final List<DoughnutSlice> rentStatusSlices;
    private final List<MonthlyValue<Long>> viewsLast12Months;         // exactly 12 entries
    private final List<MonthlyValue<BigDecimal>> revenueLast12Months; // exactly 12 entries
    private final Set<Month> monthsWithRentsThisYear;

    public ProductStatistics(final Long productId,
                             final String productTitle,
                             final Map<RentStatus, Long> countsByStatus,
                             final BigDecimal totalRevenue,
                             final Currency currency,
                             final long totalViews,
                             final long identifiedViewers,
                             final long anonymousViews,
                             final Map<YearMonth, Long> viewsPerMonth,
                             final Map<YearMonth, BigDecimal> revenuePerMonth,
                             final Set<YearMonth> monthsWithCompletedRents,
                             final Double averageRating,
                             final long reviewCount,
                             final Double averageRentDurationDays,
                             final long repeatRenters) {
        this.productId = productId;
        this.productTitle = productTitle;
        this.totalRevenue = totalRevenue;
        this.currency = currency;
        this.totalViews = totalViews;
        this.identifiedViewers = identifiedViewers;
        this.anonymousViews = anonymousViews;
        this.averageRating = averageRating;
        this.reviewCount = reviewCount;
        this.averageRentDurationDays = averageRentDurationDays;
        this.repeatRenters = repeatRenters;

        // Bucket the raw status counts into the four dashboard categories shown by the doughnut.
        this.pendingRents  = sumByCategory(countsByStatus, RentDashboardCategory.ACTIVE);
        this.approvedRents = sumByCategory(countsByStatus, RentDashboardCategory.FINISHED);
        this.expiredRents  = sumByCategory(countsByStatus, RentDashboardCategory.EXPIRED);
        this.rejectedRents = sumByCategory(countsByStatus, RentDashboardCategory.REJECTED);
        this.totalRents = pendingRents + approvedRents + expiredRents + rejectedRents;

        this.conversionRate = identifiedViewers > 0
                ? (double) approvedRents / identifiedViewers
                : null;

        this.rentStatusSlices =
                buildDoughnutSlices(pendingRents, approvedRents, expiredRents, rejectedRents);

        final List<YearMonth> last12Months = buildLast12Months();
        this.viewsLast12Months = buildBarChart(last12Months, viewsPerMonth);
        this.revenueLast12Months = buildBarChart(last12Months, revenuePerMonth);

        this.monthsWithRentsThisYear = monthsWithCompletedRents.stream()
                .filter(ym -> ym.getYear() == YearMonth.now().getYear())
                .map(YearMonth::getMonth)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Month.class)));
    }

    private static long sumByCategory(final Map<RentStatus, Long> counts,
                                      final RentDashboardCategory category) {
        return RentStatus.valuesForDashboardCategory(category).stream()
                .mapToLong(s -> counts.getOrDefault(s, 0L))
                .sum();
    }

    private static List<YearMonth> buildLast12Months() {
        final YearMonth now = YearMonth.now();
        final List<YearMonth> months = new ArrayList<>(MONTHS_WINDOW);
        for (int i = MONTHS_WINDOW - 1; i >= 0; i--) {
            months.add(now.minusMonths(i));
        }
        return months;
    }

    private static <T extends Number> List<MonthlyValue<T>> buildBarChart(
            final List<YearMonth> months, final Map<YearMonth, T> data) {
        double max = 0;
        for (final YearMonth month : months) {
            final T val = data.get(month);
            if (val != null && val.doubleValue() > max) {
                max = val.doubleValue();
            }
        }
        final List<MonthlyValue<T>> result = new ArrayList<>(months.size());
        for (final YearMonth month : months) {
            final T val = data.get(month);
            final int barHeight = (val != null && max > 0)
                    ? (int) Math.round(100.0 * val.doubleValue() / max)
                    : 0;
            final T value = val != null ? val : zeroFor(data);
            result.add(new MonthlyValue<>(month, value, barHeight));
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Number> T zeroFor(final Map<YearMonth, T> data) {
        final T sample = data.values().stream().findFirst().orElse(null);
        if (sample instanceof BigDecimal) {
            return (T) BigDecimal.ZERO;
        }
        return (T) Long.valueOf(0L);
    }

    private static List<DoughnutSlice> buildDoughnutSlices(final long pending, final long approved,
                                                           final long expired, final long rejected) {
        final long total = pending + approved + expired + rejected;
        if (total == 0) {
            return Collections.emptyList();
        }
        final List<DoughnutSlice> slices = new ArrayList<>();
        double cumulativeDash = 0;

        cumulativeDash = addSlice(slices, pending,  total, cumulativeDash, "productStats.doughnut.active",   "doughnut-slice--active");
        cumulativeDash = addSlice(slices, approved, total, cumulativeDash, "productStats.doughnut.finished", "doughnut-slice--finished");
        cumulativeDash = addSlice(slices, expired,  total, cumulativeDash, "productStats.doughnut.expired",  "doughnut-slice--expired");
                         addSlice(slices, rejected, total, cumulativeDash, "productStats.doughnut.rejected", "doughnut-slice--rejected");

        return slices;
    }

    private static double addSlice(final List<DoughnutSlice> slices, final long count,
                                   final long total, final double cumulativeDash,
                                   final String labelCode, final String cssClass) {
        if (count == 0) {
            return cumulativeDash;
        }
        final double percent = 100.0 * count / total;
        final double dashLength = (percent / 100.0) * DOUGHNUT_CIRCUMFERENCE;
        final double dashGap    = DOUGHNUT_CIRCUMFERENCE - dashLength;
        final double dashOffset = DOUGHNUT_CIRCUMFERENCE - cumulativeDash;
        // label holds the i18n MESSAGE CODE (not the translated text — translation stays in the
        // view, same convention as the HasMessageCode enums). The JSP renders it with
        // <spring:message code="${slice.label}"/> for the legend and the per-slice SVG <title>
        // (accessibility), so it no longer re-maps cssClass -> message key by hand.
        slices.add(new DoughnutSlice(labelCode, count, percent, dashLength, dashGap, dashOffset, cssClass));
        return cumulativeDash + dashLength;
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
