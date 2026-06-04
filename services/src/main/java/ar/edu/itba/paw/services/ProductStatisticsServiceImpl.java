package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductStatistics;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Map;
import java.util.Set;

@Service
public class ProductStatisticsServiceImpl implements ProductStatisticsService {

    private final ProductService productService;
    private final RentService rentService;
    private final ProductViewService productViewService;
    private final PriceService priceService;

    @Autowired
    public ProductStatisticsServiceImpl(final ProductService productService,
                                        final RentService rentService,
                                        final ProductViewService productViewService,
                                        final PriceService priceService) {
        this.productService = productService;
        this.rentService = rentService;
        this.productViewService = productViewService;
        this.priceService = priceService;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductStatistics getStatistics(final Long productId) {
        final Product product = productService.getProductById(productId);

        final LocalDate twelveMonthsAgo = LocalDate.now().minusMonths(12);
        final LocalDateTime twelveMonthsAgoTs = twelveMonthsAgo.atStartOfDay();

        final Map<RentStatus, Long> countsByStatus = rentService.countByStatusForProduct(productId);
        final BigDecimal totalRevenue = rentService.sumRevenueByProduct(productId);
        final Map<YearMonth, BigDecimal> revenuePerMonth =
                rentService.sumRevenueByProductPerMonth(productId, twelveMonthsAgo);
        final Set<YearMonth> monthsWithRents = rentService.findMonthsWithCompletedRents(productId);
        final Double avgDuration = rentService.avgRentDurationDaysByProduct(productId).orElse(null);
        final long repeatRenters = rentService.countRepeatRenters(productId);

        final long totalViews = productViewService.sumViewCountByProduct(productId);
        final long identifiedViewers = productViewService.countIdentifiedViewers(productId);
        final long anonymousViews = productViewService.countAnonymousViews(productId);
        final Map<YearMonth, Long> viewsPerMonth =
                productViewService.sumViewsByProductPerMonth(productId, twelveMonthsAgoTs);

        final Double avgRating = product.hasReviews() ? product.getRating() : null;
        final long reviewCount = product.getRatingCount();

        final Currency currency = priceService.getPriceBundle(productId).getDefaultPrice().getCurrency();

        return new ProductStatistics(
                productId, product.getTitle(),
                countsByStatus, totalRevenue, currency,
                totalViews, identifiedViewers, anonymousViews,
                viewsPerMonth, revenuePerMonth, monthsWithRents,
                avgRating, reviewCount, avgDuration, repeatRenters);
    }
}
