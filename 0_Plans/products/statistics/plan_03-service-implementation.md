# Phase 3 — Service implementations

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md) for full context.
> **Prerequisites:** Phase 1 (persistence) + Phase 2 (DTOs + contracts).

---

## Goal

1. Add thin delegation implementations of the new aggregation methods to the three existing service impl classes.
2. Implement `ProductStatisticsServiceImpl` — the main orchestration logic that calls everything, derives metrics, and pre-computes chart geometry.
3. Write service tests for `ProductStatisticsServiceImpl`.

---

## 1. Thin delegations in existing service impls

Each method is a one-liner that calls the DAO and is annotated `@Transactional(readOnly = true)`.

### `RentServiceImpl`

```java
@Override
@Transactional(readOnly = true)
public Map<RentStatus, Long> countByStatusForProduct(final Long productId) {
    return rentDao.countByStatusForProduct(productId);
}

// ... same pattern for the other 5 methods
```

Repeat for all 5 methods added to `RentService` in Phase 2 (`sumRevenueByProduct` returns `BigDecimal`, `sumRevenueByProductPerMonth` returns `Map<YearMonth, BigDecimal>`).

### `ProductViewServiceImpl`

Same pattern — 4 one-liner delegations to `productViewDao`.

### `ReviewServiceImpl`

One delegation: `countByProductId` → `reviewDao.countByProductId(productId)`.

---

## 2. `ProductStatisticsServiceImpl`

**Location:** `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java`

```java
@Service
public class ProductStatisticsServiceImpl implements ProductStatisticsService {

    private final ProductService productService;
    private final RentService rentService;
    private final ProductViewService productViewService;
    private final ReviewService reviewService;
    private final PriceService priceService;

    @Autowired
    public ProductStatisticsServiceImpl(ProductService productService,
                                        RentService rentService,
                                        ProductViewService productViewService,
                                        ReviewService reviewService,
                                        PriceService priceService) { ... }

    @Override
    @Transactional(readOnly = true)
    public ProductStatistics getStatistics(final Long productId, final Long viewerUserId) {
        // 1. Ownership check (throws ForbiddenException / ResourceNotFoundException)
        final Product product = productService.getOwnedProduct(productId, viewerUserId);

        // 2. Fan-out queries
        final LocalDate twelveMonthsAgo = LocalDate.now().minusMonths(12);
        final LocalDateTime twelveMonthsAgoTs = twelveMonthsAgo.atStartOfDay();

        final Map<RentStatus, Long> countsByStatus =
                rentService.countByStatusForProduct(productId);
        final BigDecimal totalRevenue =
                rentService.sumRevenueByProduct(productId);
        final Map<YearMonth, BigDecimal> revenuePerMonth =
                rentService.sumRevenueByProductPerMonth(productId, twelveMonthsAgo);
        final Set<YearMonth> monthsWithRents =
                rentService.findMonthsWithCompletedRents(productId);
        final Optional<Double> avgDuration =
                rentService.avgRentDurationDaysByProduct(productId);
        final long repeatRenters =
                rentService.countRepeatRenters(productId);

        final long totalViews =
                productViewService.sumViewCountByProduct(productId);
        final long identifiedViewers =
                productViewService.countIdentifiedViewers(productId);
        final long anonymousViews =
                productViewService.countAnonymousViews(productId);
        final Map<YearMonth, Long> viewsPerMonth =
                productViewService.sumViewsByProductPerMonth(productId, twelveMonthsAgoTs);

        final Optional<Double> avgRating =
                reviewService.getAverageRating(productId);   // existing method
        final long reviewCount =
                reviewService.countByProductId(productId);

        // 3. Derive simple metrics
        final long totalRents = countsByStatus.getOrDefault(RentStatus.PAYMENT_ACCEPTED, 0L);
        // Map raw RentStatus values → RentDashboardCategory buckets for the doughnut
        // (use RentDashboardCategory enum to collapse statuses)
        final long pendingRents   = sumByCategory(countsByStatus, RentDashboardCategory.ACTIVE);
        final long approvedRents  = sumByCategory(countsByStatus, RentDashboardCategory.PAYMENT_ACCEPTED);
        final long expiredRents   = sumByCategory(countsByStatus, RentDashboardCategory.EXPIRED);
        final long rejectedRents  = sumByCategory(countsByStatus, RentDashboardCategory.REJECTED);

        final Double conversionRate = identifiedViewers > 0
                ? (double) approvedRents / identifiedViewers
                : null;

        // 4. Pre-compute chart geometry
        final List<DoughnutSlice> slices = buildDoughnutSlices(
                pendingRents, approvedRents, expiredRents, rejectedRents);

        final List<YearMonth> last12Months = buildLast12Months();
        final List<MonthlyValue<Long>> viewsChart =
                buildBarChart(last12Months, viewsPerMonth);
        final List<MonthlyValue<BigDecimal>> revenueChart =
                buildBarChart(last12Months, revenuePerMonth);

        final Set<Month> heatmapMonths = monthsWithRents.stream()
                .filter(ym -> ym.getYear() == YearMonth.now().getYear())
                .map(YearMonth::getMonth)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Month.class)));

        // Product has no getCurrency() — currency lives on Price entities and is immutable after publish
        final Currency currency = priceService.getPriceBundle(productId)
                .getDefaultPrice().getCurrency();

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
    // private helpers below
}
```

### Private helpers

```java
private List<YearMonth> buildLast12Months() {
    final YearMonth now = YearMonth.now();
    final List<YearMonth> months = new ArrayList<>(12);
    for (int i = 11; i >= 0; i--) {
        months.add(now.minusMonths(i));
    }
    return months;
}

private <T extends Number> List<MonthlyValue<T>> buildBarChart(
        List<YearMonth> months, Map<YearMonth, T> data) {
    // find max value (for percentage computation)
    // for each month: value = data.getOrDefault(month, zero)
    // barHeightPercent = max > 0 ? round(100 * value / max) : 0
}

private List<DoughnutSlice> buildDoughnutSlices(
        long pending, long approved, long expired, long rejected) {
    final long total = pending + approved + expired + rejected;
    if (total == 0) return Collections.emptyList();

    // circumference = 2 * PI * r, r = 40 (fixed)
    final double circumference = 2 * Math.PI * 40;
    double offset = 0;
    final List<DoughnutSlice> slices = new ArrayList<>();

    // for each category with count > 0:
    //   percent = 100.0 * count / total
    //   dashLength = (percent / 100) * circumference
    //   dashOffset = circumference - offset  (or cumulative offset pattern)
    //   cssClass = "doughnut-slice--" + lowerCaseLabel
    //   advance offset += dashLength
}

private long sumByCategory(Map<RentStatus, Long> counts, RentDashboardCategory category) {
    // use RentDashboardCategory.getStatuses() (or however the enum groups statuses)
    // to get the RentStatus values belonging to this category, then sum their counts
}
```

**Layering reminder:** `ProductStatisticsServiceImpl` injects only **service interfaces** (`ProductService`, `RentService`, `ProductViewService`, `ReviewService`, `PriceService`) — never DAOs directly. `PriceService` is needed to retrieve the product's `Currency` since `Product` has no `getCurrency()` — currency is stored on `Price` entities and is immutable after publish.

---

## 3. Service tests — `ProductStatisticsServiceImplTest`

**Location:** `services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java`

```java
@ExtendWith(MockitoExtension.class)
public class ProductStatisticsServiceImplTest {

    @Mock private ProductService productService;
    @Mock private RentService rentService;
    @Mock private ProductViewService productViewService;
    @Mock private ReviewService reviewService;
    @Mock private PriceService priceService;

    @InjectMocks private ProductStatisticsServiceImpl productStatisticsService;
}
```

Test cases (5 required):

1. **`testGetStatisticsWhenViewerIsOwnerReturnsFullDto`** — set up all mocks with realistic values; assert every field of the returned `ProductStatistics`.
2. **`testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden`** — `productService.getOwnedProduct` throws `ForbiddenException`; assert it propagates.
3. **`testGetStatisticsWhenNoIdentifiedViewersReturnsConversionRateNull`** — `countIdentifiedViewers` returns 0; assert `conversionRate` is null.
4. **`testGetStatisticsWhenAllChartDataEmptyReturnsZeroBarHeights`** — all view/revenue per-month maps empty; assert all 12 `MonthlyValue` entries have `barHeightPercent == 0`.
5. **`testGetStatisticsReturns12ChronologicalMonthsRegardlessOfData`** — assert `viewsLast12Months.size() == 12` and months are in chronological order.

All tests: AAA structure, `final` locals, no `Mockito.verify`.

---

## Verification

```bash
mvn test -pl services
```

All new tests pass. No existing tests break.
