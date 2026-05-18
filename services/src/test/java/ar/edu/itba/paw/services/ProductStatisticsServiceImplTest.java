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

    @Test
    public void testGetStatisticsWhenViewerIsOwnerReturnsFullDto() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID)).thenReturn(product);

        final Map<RentStatus, Long> countsByStatus = new EnumMap<>(RentStatus.class);
        countsByStatus.put(RentStatus.PENDING, 2L);
        countsByStatus.put(RentStatus.PAYMENT_ACCEPTED, 3L);
        countsByStatus.put(RentStatus.EXPIRED, 1L);
        countsByStatus.put(RentStatus.REJECTED, 1L);
        Mockito.when(rentService.countByStatusForProduct(PRODUCT_ID)).thenReturn(countsByStatus);
        Mockito.when(rentService.sumRevenueByProduct(PRODUCT_ID)).thenReturn(new BigDecimal("900.00"));
        Mockito.when(rentService.sumRevenueByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyMap());
        Mockito.when(rentService.findMonthsWithCompletedRents(PRODUCT_ID)).thenReturn(Collections.emptySet());
        Mockito.when(rentService.avgRentDurationDaysByProduct(PRODUCT_ID)).thenReturn(Optional.of(4.5));
        Mockito.when(rentService.countRepeatRenters(PRODUCT_ID)).thenReturn(2L);

        Mockito.when(productViewService.sumViewCountByProduct(PRODUCT_ID)).thenReturn(100L);
        Mockito.when(productViewService.countIdentifiedViewers(PRODUCT_ID)).thenReturn(60L);
        Mockito.when(productViewService.countAnonymousViews(PRODUCT_ID)).thenReturn(40L);
        Mockito.when(productViewService.sumViewsByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDateTime.class)))
                .thenReturn(Collections.emptyMap());

        Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.of(4.2));
        Mockito.when(reviewService.countByProductId(PRODUCT_ID)).thenReturn(7L);

        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        final ProductPriceBundle bundle = new ProductPriceBundle(defaultPrice, defaultPrice, Collections.emptyList());
        Mockito.when(priceService.getPriceBundle(PRODUCT_ID)).thenReturn(bundle);

        // 2. Exercise
        final ProductStatistics result = productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getProductId());
        Assertions.assertEquals(PRODUCT_TITLE, result.getProductTitle());
        Assertions.assertEquals(7L, result.getTotalRents());           // 2+3+1+1
        Assertions.assertEquals(2L, result.getPendingRents());         // ACTIVE: PENDING only
        Assertions.assertEquals(3L, result.getApprovedRents());        // FINISHED: PAYMENT_ACCEPTED
        Assertions.assertEquals(1L, result.getExpiredRents());
        Assertions.assertEquals(1L, result.getRejectedRents());
        Assertions.assertEquals(new BigDecimal("900.00"), result.getTotalRevenue());
        Assertions.assertEquals(Currency.ARS, result.getCurrency());
        Assertions.assertEquals(100L, result.getTotalViews());
        Assertions.assertEquals(60L, result.getIdentifiedViewers());
        Assertions.assertEquals(40L, result.getAnonymousViews());
        // approvedRents (3) / identifiedViewers (60) = 0.05
        Assertions.assertEquals(0.05, result.getConversionRate(), 1e-9);
        Assertions.assertEquals(4.2, result.getAverageRating());
        Assertions.assertEquals(7L, result.getReviewCount());
        Assertions.assertEquals(4.5, result.getAverageRentDurationDays());
        Assertions.assertEquals(2L, result.getRepeatRenters());
        Assertions.assertEquals(12, result.getViewsLast12Months().size());
        Assertions.assertEquals(12, result.getRevenueLast12Months().size());
    }

    @Test
    public void testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden() {
        // 1. Arrange
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID))
                .thenThrow(new ForbiddenException("not owner"));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID));
    }

    @Test
    public void testGetStatisticsWhenNoIdentifiedViewersReturnsConversionRateNull() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID)).thenReturn(product);

        Mockito.when(rentService.countByStatusForProduct(PRODUCT_ID)).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.sumRevenueByProduct(PRODUCT_ID)).thenReturn(BigDecimal.ZERO);
        Mockito.when(rentService.sumRevenueByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyMap());
        Mockito.when(rentService.findMonthsWithCompletedRents(PRODUCT_ID)).thenReturn(Collections.emptySet());
        Mockito.when(rentService.avgRentDurationDaysByProduct(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(rentService.countRepeatRenters(PRODUCT_ID)).thenReturn(0L);

        Mockito.when(productViewService.sumViewCountByProduct(PRODUCT_ID)).thenReturn(50L);
        Mockito.when(productViewService.countIdentifiedViewers(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.countAnonymousViews(PRODUCT_ID)).thenReturn(50L);
        Mockito.when(productViewService.sumViewsByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDateTime.class)))
                .thenReturn(Collections.emptyMap());

        Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(reviewService.countByProductId(PRODUCT_ID)).thenReturn(0L);

        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        final ProductPriceBundle bundle = new ProductPriceBundle(defaultPrice, defaultPrice, Collections.emptyList());
        Mockito.when(priceService.getPriceBundle(PRODUCT_ID)).thenReturn(bundle);

        // 2. Exercise
        final ProductStatistics result = productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertNull(result.getConversionRate());
        Assertions.assertNull(result.getAverageRating());
        Assertions.assertNull(result.getAverageRentDurationDays());
    }

    @Test
    public void testGetStatisticsWhenAllChartDataEmptyReturnsZeroBarHeights() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID)).thenReturn(product);

        Mockito.when(rentService.countByStatusForProduct(PRODUCT_ID)).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.sumRevenueByProduct(PRODUCT_ID)).thenReturn(BigDecimal.ZERO);
        Mockito.when(rentService.sumRevenueByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyMap());
        Mockito.when(rentService.findMonthsWithCompletedRents(PRODUCT_ID)).thenReturn(Collections.emptySet());
        Mockito.when(rentService.avgRentDurationDaysByProduct(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(rentService.countRepeatRenters(PRODUCT_ID)).thenReturn(0L);

        Mockito.when(productViewService.sumViewCountByProduct(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.countIdentifiedViewers(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.countAnonymousViews(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.sumViewsByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDateTime.class)))
                .thenReturn(Collections.emptyMap());

        Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(reviewService.countByProductId(PRODUCT_ID)).thenReturn(0L);

        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        final ProductPriceBundle bundle = new ProductPriceBundle(defaultPrice, defaultPrice, Collections.emptyList());
        Mockito.when(priceService.getPriceBundle(PRODUCT_ID)).thenReturn(bundle);

        // 2. Exercise
        final ProductStatistics result = productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        final boolean allViewBarsZero = result.getViewsLast12Months().stream()
                .allMatch(mv -> mv.getBarHeightPercent() == 0);
        Assertions.assertTrue(allViewBarsZero);

        final boolean allRevenueBarsZero = result.getRevenueLast12Months().stream()
                .allMatch(mv -> mv.getBarHeightPercent() == 0);
        Assertions.assertTrue(allRevenueBarsZero);
    }

    @Test
    public void testGetStatisticsReturns12ChronologicalMonthsRegardlessOfData() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID)).thenReturn(product);

        final Map<YearMonth, Long> sparseViews = new HashMap<>();
        sparseViews.put(YearMonth.now().minusMonths(1), 5L);
        Mockito.when(productViewService.sumViewsByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDateTime.class)))
                .thenReturn(sparseViews);
        Mockito.when(productViewService.sumViewCountByProduct(PRODUCT_ID)).thenReturn(5L);
        Mockito.when(productViewService.countIdentifiedViewers(PRODUCT_ID)).thenReturn(0L);
        Mockito.when(productViewService.countAnonymousViews(PRODUCT_ID)).thenReturn(5L);

        Mockito.when(rentService.countByStatusForProduct(PRODUCT_ID)).thenReturn(Collections.emptyMap());
        Mockito.when(rentService.sumRevenueByProduct(PRODUCT_ID)).thenReturn(BigDecimal.ZERO);
        Mockito.when(rentService.sumRevenueByProductPerMonth(Mockito.eq(PRODUCT_ID), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyMap());
        Mockito.when(rentService.findMonthsWithCompletedRents(PRODUCT_ID)).thenReturn(Collections.emptySet());
        Mockito.when(rentService.avgRentDurationDaysByProduct(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(rentService.countRepeatRenters(PRODUCT_ID)).thenReturn(0L);

        Mockito.when(reviewService.getAverageRating(PRODUCT_ID)).thenReturn(Optional.empty());
        Mockito.when(reviewService.countByProductId(PRODUCT_ID)).thenReturn(0L);

        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        final ProductPriceBundle bundle = new ProductPriceBundle(defaultPrice, defaultPrice, Collections.emptyList());
        Mockito.when(priceService.getPriceBundle(PRODUCT_ID)).thenReturn(bundle);

        // 2. Exercise
        final ProductStatistics result = productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        final List<MonthlyValue<Long>> views = result.getViewsLast12Months();
        Assertions.assertEquals(12, views.size());

        final YearMonth expectedFirst = YearMonth.now().minusMonths(11);
        Assertions.assertEquals(expectedFirst, views.get(0).getMonth());
        Assertions.assertEquals(YearMonth.now(), views.get(11).getMonth());

        for (int i = 0; i < views.size() - 1; i++) {
            Assertions.assertTrue(views.get(i).getMonth().isBefore(views.get(i + 1).getMonth()));
        }
    }
}
