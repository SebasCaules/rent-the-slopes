package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.dto.MonthlyValue;
import ar.edu.itba.paw.services.dto.ProductPriceBundle;
import ar.edu.itba.paw.services.dto.ProductStatistics;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ProductStatisticsServiceImplTest {

    private static final Long PRODUCT_ID  = 1L;
    private static final Long VIEWER_ID   = 10L;
    private static final String PRODUCT_TITLE = "[PRODUCT_TITLE]";

    @Mock private ProductService productService;
    @Mock private RentService rentService;
    @Mock private ProductViewService productViewService;
    @Mock private ReviewService reviewService;
    @Mock private PriceService priceService;

    @InjectMocks private ProductStatisticsServiceImpl productStatisticsService;

    // Happy path: the viewer owns the product, so the service returns a fully
    // populated ProductStatistics DTO with every aggregated field correctly mapped.
    @Test
    public void testGetStatisticsWhenViewerIsOwnerReturnsFullDto() {
        // 1. Arrange
        // Mock the Product returned by the ownership check: getOwnedProduct
        // succeeds (no ForbiddenException) and exposes the title used in the DTO.
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID)).thenReturn(product);

        // Rent breakdown by status — the service buckets these into
        // pending/approved/expired/rejected and sums them into totalRents.
        final Map<RentStatus, Long> countsByStatus = new EnumMap<>(RentStatus.class);
        countsByStatus.put(RentStatus.PENDING, 2L);
        countsByStatus.put(RentStatus.PAYMENT_ACCEPTED, 3L);
        countsByStatus.put(RentStatus.EXPIRED, 1L);
        countsByStatus.put(RentStatus.REJECTED, 1L);
        Mockito.when(rentService.countByStatusForProduct(PRODUCT_ID)).thenReturn(countsByStatus);
        // Aggregate rent metrics: total revenue, monthly revenue series (empty
        // here — chart shape is exercised in another test), avg duration, repeats.
        Mockito.when(rentService.sumRevenueByProduct(PRODUCT_ID)).thenReturn(new BigDecimal("900.00"));
        Mockito.when(rentService.sumRevenueByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDate.class))).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.findMonthsWithCompletedRents(PRODUCT_ID)).thenReturn(Collections.emptySet());
        Mockito.when(rentService.avgRentDurationDaysByProduct(PRODUCT_ID)).thenReturn(Optional.of(4.5));
        Mockito.when(rentService.countRepeatRenters(PRODUCT_ID)).thenReturn(2L);

        // View metrics: 100 total views split into 60 identified + 40 anonymous.
        // identifiedViewers (60) is the denominator of the conversion rate.
        Mockito.when(productViewService.sumViewCountByProduct(PRODUCT_ID)).thenReturn(100L);
        Mockito.when(productViewService.countIdentifiedViewers(PRODUCT_ID)).thenReturn(60L);
        Mockito.when(productViewService.countAnonymousViews(PRODUCT_ID)).thenReturn(40L);
        Mockito.when(productViewService.sumViewsByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDateTime.class))).thenReturn(Collections.emptyMap());

        // Review aggregates: an average rating and a review count.
        Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.of(4.2));
        Mockito.when(reviewService.countByProductId(PRODUCT_ID)).thenReturn(7L);

        // Price bundle drives the currency shown in the DTO (ARS here).
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        final ProductPriceBundle bundle = new ProductPriceBundle(defaultPrice, defaultPrice, Collections.emptyList());
        Mockito.when(priceService.getPriceBundle(PRODUCT_ID)).thenReturn(bundle);

        // 2. Exercise
        // Single call to the method under test — its return value is the only
        // observable behaviour we assert (no Mockito.verify, per docs/testing.md).
        final ProductStatistics result = productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        // Identity and title come straight from the inputs / mocked Product.
        Assertions.assertEquals(PRODUCT_ID, result.getProductId());
        Assertions.assertEquals(PRODUCT_TITLE, result.getProductTitle());
        // Rent counts: totalRents is the sum across all statuses; the rest are
        // bucketed mappings (PENDING → pending, PAYMENT_ACCEPTED → approved, …).
        Assertions.assertEquals(7L, result.getTotalRents());           // 2+3+1+1
        Assertions.assertEquals(2L, result.getPendingRents());         // ACTIVE: PENDING only
        Assertions.assertEquals(3L, result.getApprovedRents());        // FINISHED: PAYMENT_ACCEPTED
        Assertions.assertEquals(1L, result.getExpiredRents());
        Assertions.assertEquals(1L, result.getRejectedRents());
        // Revenue and currency come from the rent sum + the price bundle.
        Assertions.assertEquals(new BigDecimal("900.00"), result.getTotalRevenue());
        Assertions.assertEquals(Currency.ARS, result.getCurrency());
        // View counts pass through unchanged.
        Assertions.assertEquals(100L, result.getTotalViews());
        Assertions.assertEquals(60L, result.getIdentifiedViewers());
        Assertions.assertEquals(40L, result.getAnonymousViews());
        // Conversion rate is computed in the service: approvedRents / identifiedViewers.
        // approvedRents (3) / identifiedViewers (60) = 0.05
        Assertions.assertEquals(0.05, result.getConversionRate(), 1e-9);
        // Review + rent-quality metrics pass through from their respective services.
        Assertions.assertEquals(4.2, result.getAverageRating());
        Assertions.assertEquals(7L, result.getReviewCount());
        Assertions.assertEquals(4.5, result.getAverageRentDurationDays());
        Assertions.assertEquals(2L, result.getRepeatRenters());
        // 12-month chart series always have 12 entries (one per month window),
        // even when the underlying monthly maps are empty — the service pads them.
        Assertions.assertEquals(12, result.getViewsLast12Months().size());
        Assertions.assertEquals(12, result.getRevenueLast12Months().size());
    }

//TENGO QE PREGUNTAR SOBRE ESTE TEST
//    @Test
//    public void testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden() {
//        // 1. Arrange
//        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID))
//                .thenThrow(new ForbiddenException("not owner"));
//
//        // 2. Exercise & 3. Assert
//        Assertions.assertThrows(ForbiddenException.class,
//                () -> productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID));
//    }

    // Edge case: when there's no data to compute a derived metric, the service
    // must return null (not 0, not throw a divide-by-zero). This verifies the
    // null-safe branches for conversionRate, averageRating, and avg duration.
    @Test
    public void testGetStatisticsWhenNoIdentifiedViewersReturnsConversionRateNull() {
        // 1. Arrange
        // Ownership check passes — same setup as the happy path.
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID)).thenReturn(product);

        // No rent data at all: empty status map, zero revenue, no duration
        // (Optional.empty), no repeat renters. This makes avgRentDurationDays
        // unresolved → service should map it to null in the DTO.
        Mockito.when(rentService.countByStatusForProduct(PRODUCT_ID)).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.sumRevenueByProduct(PRODUCT_ID)).thenReturn(BigDecimal.ZERO);
        Mockito.when(rentService.sumRevenueByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDate.class))).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.findMonthsWithCompletedRents(PRODUCT_ID)).thenReturn(Collections.emptySet());
        Mockito.when(rentService.avgRentDurationDaysByProduct(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(rentService.countRepeatRenters(PRODUCT_ID)).thenReturn(0L);

        // 50 anonymous views and 0 identified viewers → denominator is 0.
        // The service must NOT divide by zero; it should return null instead.
        Mockito.when(productViewService.sumViewCountByProduct(PRODUCT_ID)).thenReturn(50L);
        Mockito.when(productViewService.countIdentifiedViewers(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.countAnonymousViews(PRODUCT_ID)).thenReturn(50L);
        Mockito.when(productViewService.sumViewsByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDateTime.class))).thenReturn(Collections.emptyMap());

        // No reviews → averageRating Optional is empty → DTO field must be null.
        Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(reviewService.countByProductId(PRODUCT_ID)).thenReturn(0L);

        // Price bundle still required because the service always reads currency.
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        final ProductPriceBundle bundle = new ProductPriceBundle(defaultPrice, defaultPrice, Collections.emptyList());
        Mockito.when(priceService.getPriceBundle(PRODUCT_ID)).thenReturn(bundle);

        // 2. Exercise
        final ProductStatistics result = productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        // All three derived metrics must be null when their inputs are absent —
        // this is the contract that lets the view render "—" instead of "0" or NaN.
        Assertions.assertNull(result.getConversionRate());
        Assertions.assertNull(result.getAverageRating());
        Assertions.assertNull(result.getAverageRentDurationDays());
    }

    // Edge case for the bar-chart series: when there is no view or revenue
    // activity at all, every monthly bar must render with barHeightPercent = 0
    // (so the JSP can draw an empty/flat chart instead of crashing on a NaN scale).
    @Test
    public void testGetStatisticsWhenAllChartDataEmptyReturnsZeroBarHeights() {
        // 1. Arrange
        // Ownership check passes.
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID)).thenReturn(product);

        // No rents at all — every rent aggregate is empty/zero.
        Mockito.when(rentService.countByStatusForProduct(PRODUCT_ID)).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.sumRevenueByProduct(PRODUCT_ID)).thenReturn(BigDecimal.ZERO);
        Mockito.when(rentService.sumRevenueByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDate.class))).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.findMonthsWithCompletedRents(PRODUCT_ID)).thenReturn(Collections.emptySet());
        Mockito.when(rentService.avgRentDurationDaysByProduct(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(rentService.countRepeatRenters(PRODUCT_ID)).thenReturn(0L);

        // No views at all — total = identified = anonymous = 0, empty monthly map.
        // This is what forces every bar in the chart to be 0% high.
        Mockito.when(productViewService.sumViewCountByProduct(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.countIdentifiedViewers(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.countAnonymousViews(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.sumViewsByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDateTime.class))).thenReturn(Collections.emptyMap());

        // No reviews.
        Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(reviewService.countByProductId(PRODUCT_ID)).thenReturn(0L);

        // Price bundle still required because the service always reads currency.
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        final ProductPriceBundle bundle = new ProductPriceBundle(defaultPrice, defaultPrice, Collections.emptyList());
        Mockito.when(priceService.getPriceBundle(PRODUCT_ID)).thenReturn(bundle);

        // 2. Exercise
        final ProductStatistics result = productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        // Stream every MonthlyValue<Long> in the views series and check that
        // every single one has barHeightPercent == 0 (allMatch). Same for revenue.
        final boolean allViewBarsZero = result.getViewsLast12Months().stream().allMatch(mv -> mv.getBarHeightPercent() == 0);
        Assertions.assertTrue(allViewBarsZero);

        final boolean allRevenueBarsZero = result.getRevenueLast12Months().stream().allMatch(mv -> mv.getBarHeightPercent() == 0);
        Assertions.assertTrue(allRevenueBarsZero);
    }

    // Verifies the chart-window contract: regardless of how sparse the input
    // data is, the views series must always contain 12 entries, sorted from
    // (now - 11 months) up to (now). Missing months get padded with zero values.
    @Test
    public void testGetStatisticsReturns12ChronologicalMonthsRegardlessOfData() {
        // 1. Arrange
        // Ownership check passes.
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID)).thenReturn(product);

        // Sparse data: only ONE month has views (last month, with 5 views).
        // The other 11 months are missing from the map — the service must
        // synthesize zero-valued entries to keep the series complete.
        final Map<YearMonth, Long> sparseViews = new HashMap<>();
        sparseViews.put(YearMonth.now().minusMonths(1), 5L);
        Mockito.when(productViewService.sumViewsByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDateTime.class))).thenReturn(sparseViews);
        Mockito.when(productViewService.sumViewCountByProduct(PRODUCT_ID)).thenReturn(5L);
        Mockito.when(productViewService.countIdentifiedViewers(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.countAnonymousViews(PRODUCT_ID)).thenReturn(5L);

        // Everything else is empty — this test only cares about the view series shape.
        Mockito.when(rentService.countByStatusForProduct(PRODUCT_ID)).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.sumRevenueByProduct(PRODUCT_ID)).thenReturn(BigDecimal.ZERO);
        Mockito.when(rentService.sumRevenueByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDate.class))).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.findMonthsWithCompletedRents(PRODUCT_ID)).thenReturn(Collections.emptySet());
        Mockito.when(rentService.avgRentDurationDaysByProduct(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(rentService.countRepeatRenters(PRODUCT_ID)).thenReturn(0L);

        Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(reviewService.countByProductId(PRODUCT_ID)).thenReturn(0L);

        // Price bundle still required because the service always reads currency.
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        final ProductPriceBundle bundle = new ProductPriceBundle(defaultPrice, defaultPrice, Collections.emptyList());
        Mockito.when(priceService.getPriceBundle(PRODUCT_ID)).thenReturn(bundle);

        // 2. Exercise
        final ProductStatistics result = productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        // Size: exactly 12 entries, even though only 1 month had data.
        final List<MonthlyValue<Long>> views = result.getViewsLast12Months();
        Assertions.assertEquals(12, views.size());

        // Boundaries: first entry is (now - 11 months), last entry is current month.
        // This pins the rolling-window edges so the JSP can label the axis correctly.
        final YearMonth expectedFirst = YearMonth.now().minusMonths(11);
        Assertions.assertEquals(expectedFirst, views.get(0).getMonth());
        Assertions.assertEquals(YearMonth.now(), views.get(11).getMonth());

        // Order: each entry's month is strictly before the next one — i.e.
        // the list is sorted chronologically ascending with no duplicates or gaps.
        for (int i = 0; i < views.size() - 1; i++) {
            Assertions.assertTrue(views.get(i).getMonth().isBefore(views.get(i + 1).getMonth()));
        }
    }
}
