package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.dto.DoughnutSlice;
import ar.edu.itba.paw.services.dto.MonthlyValue;
import ar.edu.itba.paw.services.dto.ProductStatistics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProductStatisticsServiceImpl implements ProductStatisticsService {

    private final ProductService productService;
    private final RentService rentService;
    private final ProductViewService productViewService;
    private final ReviewService reviewService;
    private final PriceService priceService;

    @Autowired
    public ProductStatisticsServiceImpl(final ProductService productService,
                                        final RentService rentService,
                                        final ProductViewService productViewService,
                                        final ReviewService reviewService,
                                        final PriceService priceService) {
        this.productService = productService;
        this.rentService = rentService;
        this.productViewService = productViewService;
        this.reviewService = reviewService;
        this.priceService = priceService;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductStatistics getStatistics(final Long productId, final Long viewerUserId) {
        final Product product = productService.getOwnedProduct(productId, viewerUserId);

        final LocalDate twelveMonthsAgo = LocalDate.now().minusMonths(12);
        final LocalDateTime twelveMonthsAgoTs = twelveMonthsAgo.atStartOfDay();

        final Map<RentStatus, Long> countsByStatus = rentService.countByStatusForProduct(productId);
        final BigDecimal totalRevenue = rentService.sumRevenueByProduct(productId);
        final Map<YearMonth, BigDecimal> revenuePerMonth =
                rentService.sumRevenueByProductPerMonth(productId, twelveMonthsAgo);
        final Set<YearMonth> monthsWithRents = rentService.findMonthsWithCompletedRents(productId);
        final Optional<Double> avgDuration = rentService.avgRentDurationDaysByProduct(productId);
        final long repeatRenters = rentService.countRepeatRenters(productId);

        final long totalViews = productViewService.sumViewCountByProduct(productId);
        final long identifiedViewers = productViewService.countIdentifiedViewers(productId);
        final long anonymousViews = productViewService.countAnonymousViews(productId);
        final Map<YearMonth, Long> viewsPerMonth =
                productViewService.sumViewsByProductPerMonth(productId, twelveMonthsAgoTs);

        final Optional<Double> avgRating = reviewService.getAverageRating(productId);
        final long reviewCount = reviewService.countByProductId(productId);

        final long pendingRents  = sumByCategory(countsByStatus, RentDashboardCategory.ACTIVE);
        final long approvedRents = sumByCategory(countsByStatus, RentDashboardCategory.FINISHED);
        final long expiredRents  = sumByCategory(countsByStatus, RentDashboardCategory.EXPIRED);
        final long rejectedRents = sumByCategory(countsByStatus, RentDashboardCategory.REJECTED);
        final long totalRents = pendingRents + approvedRents + expiredRents + rejectedRents;

        final Double conversionRate = identifiedViewers > 0
                ? (double) approvedRents / identifiedViewers
                : null;

        final List<DoughnutSlice> slices =
                buildDoughnutSlices(pendingRents, approvedRents, expiredRents, rejectedRents);

        final List<YearMonth> last12Months = buildLast12Months();
        final List<MonthlyValue<Long>> viewsChart = buildBarChart(last12Months, viewsPerMonth);
        final List<MonthlyValue<BigDecimal>> revenueChart = buildBarChart(last12Months, revenuePerMonth);

        final Set<Month> heatmapMonths = monthsWithRents.stream()
                .filter(ym -> ym.getYear() == YearMonth.now().getYear())
                .map(YearMonth::getMonth)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Month.class)));

        final Currency currency = priceService.getPriceBundle(productId).getDefaultPrice().getCurrency();

        return new ProductStatistics(
                productId, product.getTitle(),
                totalRents, pendingRents, approvedRents, expiredRents, rejectedRents,
                totalRevenue, currency,
                totalViews, identifiedViewers, anonymousViews,
                conversionRate, avgRating.orElse(null), reviewCount,
                avgDuration.orElse(null), repeatRenters,
                slices, viewsChart, revenueChart, heatmapMonths
        );
    }

    private long sumByCategory(final Map<RentStatus, Long> counts,
                                final RentDashboardCategory category) {
        return RentStatus.valuesForDashboardCategory(category).stream()
                .mapToLong(s -> counts.getOrDefault(s, 0L))
                .sum();
    }

    private List<YearMonth> buildLast12Months() {
        final YearMonth now = YearMonth.now();
        final List<YearMonth> months = new ArrayList<>(12);
        for (int i = 11; i >= 0; i--) {
            months.add(now.minusMonths(i));
        }
        return months;
    }

    private <T extends Number> List<MonthlyValue<T>> buildBarChart(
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
            @SuppressWarnings("unchecked")
            final T zero = val != null ? val : (T) zeroFor(data);
            result.add(new MonthlyValue<>(month, zero, barHeight));
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private <T extends Number> T zeroFor(final Map<YearMonth, T> data) {
        final T sample = data.values().stream().findFirst().orElse(null);
        if (sample instanceof BigDecimal) {
            return (T) BigDecimal.ZERO;
        }
        return (T) Long.valueOf(0L);
    }

    private List<DoughnutSlice> buildDoughnutSlices(final long pending, final long approved,
                                                     final long expired, final long rejected) {
        final long total = pending + approved + expired + rejected;
        if (total == 0) {
            return Collections.emptyList();
        }
        final double circumference = 2 * Math.PI * 40;
        final List<DoughnutSlice> slices = new ArrayList<>();
        double cumulativeDash = 0;

        cumulativeDash = addSlice(slices, "Activas",    pending,  total, circumference, cumulativeDash, "doughnut-slice--active");
        cumulativeDash = addSlice(slices, "Finalizadas", approved, total, circumference, cumulativeDash, "doughnut-slice--finished");
        cumulativeDash = addSlice(slices, "Expiradas",  expired,  total, circumference, cumulativeDash, "doughnut-slice--expired");
                         addSlice(slices, "Rechazadas", rejected, total, circumference, cumulativeDash, "doughnut-slice--rejected");

        return slices;
    }

    private double addSlice(final List<DoughnutSlice> slices, final String label, final long count,
                             final long total, final double circumference,
                             final double cumulativeDash, final String cssClass) {
        if (count == 0) {
            return cumulativeDash;
        }
        final double percent = 100.0 * count / total;
        final double dashLength = (percent / 100.0) * circumference;
        final double dashOffset = circumference - cumulativeDash;
        slices.add(new DoughnutSlice(label, count, percent, dashLength, dashOffset, cssClass));
        return cumulativeDash + dashLength;
    }
}
