# Phase 2 — DTOs + service contracts (no logic yet)

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md) for full context.
> **Prerequisite:** Phase 1 (persistence) must be done.

---

## Goal

Create the four DTO classes that carry pre-computed chart data to the view, create the `ProductStatisticsService` interface, and add the new method signatures to the existing service interfaces (`RentService`, `ProductViewService`, `ReviewService`). No implementations yet.

---

## 1. DTOs

**Location:** `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/`

Create the package if it doesn't exist.

### `MonthlyValue.java`

```java
public class MonthlyValue<T> {
    private final YearMonth month;
    private final T value;
    private final int barHeightPercent;  // 0..100, pre-computed by service

    public MonthlyValue(YearMonth month, T value, int barHeightPercent) { ... }
    // getters only
}
```

### `DoughnutSlice.java`

```java
public class DoughnutSlice {
    private final String label;          // e.g. "PAYMENT_ACCEPTED"
    private final long count;
    private final double percent;        // 0..100
    private final double dashLength;     // pre-computed for stroke-dasharray
    private final double dashOffset;     // pre-computed for stroke-dashoffset
    private final String cssClass;       // e.g. "doughnut-slice--accepted"

    public DoughnutSlice(String label, long count, double percent,
                         double dashLength, double dashOffset, String cssClass) { ... }
    // getters only
}
```

### `CurrencyMonthlySeries.java`

```java
public class CurrencyMonthlySeries {
    private final Currency currency;
    private final List<MonthlyValue<BigDecimal>> values;  // always 12 entries

    public CurrencyMonthlySeries(Currency currency, List<MonthlyValue<BigDecimal>> values) { ... }
    // getters only
}
```

### `ProductStatistics.java`

```java
public class ProductStatistics {

    // header
    private final Long productId;
    private final String productTitle;

    // rent counts
    private final long totalRents;
    private final long pendingRents;
    private final long approvedRents;
    private final long expiredRents;
    private final long rejectedRents;

    // revenue
    private final Map<Currency, BigDecimal> revenueByCurrency;

    // views
    private final long totalViews;
    private final long uniqueIdentifiedViewers;
    private final long anonymousViews;

    // derived
    private final Double conversionRate;           // null when uniqueIdentifiedViewers == 0
    private final Double averageRating;            // null when no reviews
    private final long reviewCount;
    private final Double averageRentDurationDays;  // null when no completed rents
    private final long repeatRenters;

    // chart geometry (pre-computed by service)
    private final List<DoughnutSlice> rentStatusSlices;
    private final List<MonthlyValue<Long>> viewsLast12Months;          // exactly 12 entries
    private final List<CurrencyMonthlySeries> revenueLast12Months;     // one per currency
    private final Set<Month> monthsWithRentsThisYear;

    // all-args constructor + getters only
}
```

Import note: `Currency` and `Month` (`java.time.Month`) — make sure there's no clash with `java.util.Currency`. The project uses its own `Currency` enum from `models`. Use the fully-qualified name or a careful import.

---

## 2. `ProductStatisticsService` interface

**Location:** `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductStatisticsService.java`

```java
public interface ProductStatisticsService {
    /**
     * Returns the full per-product statistics DTO.
     * Throws ForbiddenException if viewerUserId is not the product's provider.
     * Throws ResourceNotFoundException if the product does not exist.
     */
    ProductStatistics getStatistics(Long productId, Long viewerUserId);
}
```

---

## 3. New method signatures on existing service interfaces

### `RentService` (`service-contracts/.../RentService.java`)

Add at the bottom:

```java
Map<RentStatus, Long> countByStatusForProduct(Long productId);
Map<Currency, BigDecimal> sumRevenueByProductGroupedByCurrency(Long productId);
Map<Currency, Map<YearMonth, BigDecimal>> sumRevenueByProductPerMonth(Long productId, LocalDate since);
Set<YearMonth> findMonthsWithCompletedRents(Long productId);
Optional<Double> avgRentDurationDaysByProduct(Long productId);
long countRepeatRenters(Long productId);
```

### `ProductViewService` (`service-contracts/.../ProductViewService.java`)

Add:

```java
long sumViewCountByProduct(Long productId);
long countDistinctIdentifiedViewers(Long productId);
long countAnonymousViews(Long productId);
Map<YearMonth, Long> sumViewsByProductPerMonth(Long productId, LocalDateTime since);
```

### `ReviewService` (`service-contracts/.../ReviewService.java`)

Add:

```java
long countByProductId(Long productId);
```

---

## Verification

```bash
mvn clean package -DskipTests
```

The build must succeed. There will be compilation errors in the `services` module until Phase 3 provides the implementations — that's fine to note, but the `service-contracts` module itself must compile cleanly. If the compiler complains about missing implementations, add stub `throws UnsupportedOperationException` bodies temporarily in Phase 3 rather than leaving unimplemented interface methods in the concrete classes.

> In practice, adding methods to existing interfaces will force their existing `*ServiceImpl` classes to implement them. Add stub implementations in Phase 3; in this phase just make the interfaces compile.
