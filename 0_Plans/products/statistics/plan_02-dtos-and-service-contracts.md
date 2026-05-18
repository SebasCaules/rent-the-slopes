# Phase 2 — DTOs + service contracts (no logic yet)

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md) for full context.
> **Prerequisite:** Phase 1 (persistence) must be done.

---

## Goal

Create the three DTO classes that carry pre-computed chart data to the view, create the `ProductStatisticsService` interface, and add the new method signatures to the existing service interfaces (`RentService`, `ProductViewService`, `ReviewService`). No implementations yet.

---

## 1. DTOs

**Location:** `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/`

The package already exists — add the new files alongside `ProductPriceBundle.java`, `RentPriceResult.java`, etc.

### `MonthlyValue.java`

```java
public class MonthlyValue<T> {
    private final YearMonth month;
    private final T value;
    private final int barHeightPercent;  // 0..100; pre-computed by service as (value / maxValue) * 100
                                         // so the JSP can set bar height directly: style="height: ${entry.barHeightPercent}%"
                                         // without any arithmetic in the template

    public MonthlyValue(YearMonth month, T value, int barHeightPercent) { ... }
    // getters only
}
```

### `DoughnutSlice.java`

A doughnut chart in SVG is drawn by painting each slice as a `<circle>` with two CSS stroke properties:

- **`stroke-dasharray`**: sets the "dash, gap" pattern along the circle's stroke.
  Setting it to `dashLength (C − dashLength)` draws exactly one arc of length `dashLength`
  and leaves the rest transparent. For a circle of radius 50, C = 2π × 50 ≈ 314.16.
  `dashLength = (percent / 100) × C`.

- **`stroke-dashoffset`**: shifts where the dash starts along the circumference,
  positioning each slice immediately after the previous one.
  `dashOffset = C − (sum of all preceding slices' dashLengths)`.
  Conventionally subtract C/4 to rotate the chart so the first slice starts at the top.

The service pre-computes both values for every slice so the JSP can render the whole chart
with no arithmetic:

```jsp
<circle stroke-dasharray="${slice.dashLength} ${remaining}"
        stroke-dashoffset="${slice.dashOffset}"
        class="${slice.cssClass}" />
```

```java
public class DoughnutSlice {
    private final String label;          // e.g. "PAYMENT_ACCEPTED"
    private final long count;            // raw count for this status
    private final double percent;        // count / totalRents * 100
    private final double dashLength;     // (percent / 100) * C  — arc length for stroke-dasharray
    private final double dashOffset;     // C − cumulative dashLength so far — positions the arc start
    private final String cssClass;       // e.g. "doughnut-slice--accepted", used for slice colour

    public DoughnutSlice(String label, long count, double percent,
                         double dashLength, double dashOffset, String cssClass) { ... }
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

    // revenue — single currency per product lifetime
    private final BigDecimal totalRevenue;
    private final Currency currency;

    // views
    private final long totalViews;
    private final long identifiedViewers;
    private final long anonymousViews;

    // derived
    private final Double conversionRate;           // null when identifiedViewers == 0
    private final Double averageRating;            // null when no reviews
    private final long reviewCount;
    private final Double averageRentDurationDays;  // null when no completed rents
    private final long repeatRenters;

    // chart geometry (pre-computed by service)
    private final List<DoughnutSlice> rentStatusSlices;
    private final List<MonthlyValue<Long>> viewsLast12Months;        // exactly 12 entries
    private final List<MonthlyValue<BigDecimal>> revenueLast12Months; // exactly 12 entries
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
BigDecimal sumRevenueByProduct(Long productId);
Map<YearMonth, BigDecimal> sumRevenueByProductPerMonth(Long productId, LocalDate since);
Set<YearMonth> findMonthsWithCompletedRents(Long productId);
Optional<Double> avgRentDurationDaysByProduct(Long productId);
long countRepeatRenters(Long productId);
```

### `ProductViewService` (`service-contracts/.../ProductViewService.java`)

Add:

```java
long sumViewCountByProduct(Long productId);
long countIdentifiedViewers(Long productId);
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
