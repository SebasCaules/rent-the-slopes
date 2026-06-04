# Phase 9 — Move statistics DTOs to `models` as a self-computing domain object

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md).
> **Prerequisites:** Phases 1–8 done (the feature already works end-to-end).
> **Type:** Refactor (no behaviour change, no new endpoint, no schema).

---

## Goal

Today the statistics "DTOs" live in `service-contracts/.../services/dto/` and are dumb data
carriers; **all** the math (status bucketing, conversion rate, doughnut geometry, 12-month bar
charts, heatmap months) lives in `ProductStatisticsServiceImpl`.

The user wants the opposite split:

1. Move `ProductStatistics`, `MonthlyValue`, `DoughnutSlice` from the **service layer** to the
   **`models`** layer.
2. They stop being DTOs. **The calculation logic moves into `ProductStatistics` itself.**
3. `ProductStatisticsServiceImpl` becomes thin: it only **calls the other services** to gather raw
   data, hands that raw data to `ProductStatistics`, and returns the computed object to `webapp`.

This is a single cohesive change (≈7 files), so it stays as **one plan** — not split.

---

## End-state responsibility split

| Layer | Before | After |
|---|---|---|
| `ProductStatisticsServiceImpl` | fan-out queries **+** all derivations **+** all chart geometry | fan-out queries **only**, then `new ProductStatistics(rawData...)` |
| `ProductStatistics` (model) | passive holder of pre-computed fields | receives raw aggregates, **computes** every derived field + chart geometry in its constructor |
| `MonthlyValue`, `DoughnutSlice` (models) | passive holders | passive holders (sub-parts built by `ProductStatistics` private helpers) |
| JSP `statistics/product.jsp` | reads getters | **unchanged** — same getters, EL only, no Java import |

---

## 1. New location & package

Move the three classes to the `models` module. The existing models are flat under
`ar.edu.itba.paw.models` (only `enums` is a sub-package), so keep them flat to match convention:

```
models/src/main/java/ar/edu/itba/paw/models/
├── ProductStatistics.java   (moved + enriched)
├── MonthlyValue.java        (moved, unchanged body)
└── DoughnutSlice.java       (moved, unchanged body)
```

**Delete** the old files:

```
service-contracts/src/main/java/ar/edu/itba/paw/services/dto/ProductStatistics.java
service-contracts/src/main/java/ar/edu/itba/paw/services/dto/MonthlyValue.java
service-contracts/src/main/java/ar/edu/itba/paw/services/dto/DoughnutSlice.java
```

### Layering check (must hold)

`models` may import **JDK only + other `models`/`enums`**. The enriched `ProductStatistics` will use:

- JDK: `BigDecimal`, `YearMonth`, `Month`, `List`, `Map`, `Set`, `EnumSet`, `ArrayList`,
  `Collections`, `Math`.
- models/enums: `Currency`, `RentStatus`, `RentDashboardCategory`.

All allowed — **no Spring, no `java.sql.*`, no service/persistence imports.** ✅
`new java.util.Currency` clash note still applies: the project's `Currency` is the enum from
`models.enums` — import it explicitly.

---

## 2. `MonthlyValue` and `DoughnutSlice` — move only

Copy both files verbatim into `ar.edu.itba.paw.models`, changing only the `package` line to
`package ar.edu.itba.paw.models;`. Their bodies (final fields + getters) stay exactly as they are —
they remain immutable value objects. Keep the explanatory comments (the SVG doughnut math note on
`DoughnutSlice`, the `barHeightPercent` note on `MonthlyValue`).

---

## 3. `ProductStatistics` — absorb the logic

New public **constructor takes the raw aggregates** (what the services produce) and computes
everything internally into `final` fields. The current service helpers
(`sumByCategory`, `buildDoughnutSlices`, `addSlice`, `buildBarChart`, `zeroFor`,
`buildLast12Months`) become `private static` methods of this class.

### Raw constructor inputs (from the services)

```java
public ProductStatistics(
        Long productId,
        String productTitle,
        Map<RentStatus, Long> countsByStatus,        // → buckets + doughnut + totalRents
        BigDecimal totalRevenue,
        Currency currency,
        long totalViews,
        long identifiedViewers,
        long anonymousViews,
        Map<YearMonth, Long> viewsPerMonth,          // → views bar chart
        Map<YearMonth, BigDecimal> revenuePerMonth,  // → revenue bar chart
        Set<YearMonth> monthsWithCompletedRents,     // → heatmap (this year)
        Double averageRating,                        // nullable (service unwraps Optional)
        long reviewCount,
        Double averageRentDurationDays,              // nullable (service unwraps Optional)
        long repeatRenters) { ... }
```

> **`Optional` rule:** the constructor receives **nullable `Double`**, never `Optional` — `Optional`
> as a parameter is banned. The service unwraps `Optional.orElse(null)` before calling (it already
> does this for `avgDuration`; do the same for `avgRating`, which today comes from
> `product.hasReviews() ? product.getRating() : null`).

### Fields the constructor computes (were pre-computed by the service)

- `pendingRents / approvedRents / expiredRents / rejectedRents` via
  `sumByCategory(countsByStatus, RentDashboardCategory.X)` using
  `RentStatus.valuesForDashboardCategory(...)`.
- `totalRents` = sum of the four buckets.
- `conversionRate` = `identifiedViewers > 0 ? (double) approvedRents / identifiedViewers : null`.
- `rentStatusSlices` via `buildDoughnutSlices(...)` (radius 40, circumference `2π·40`, cumulative
  dash offset, css classes `doughnut-slice--active/finished/expired/rejected`, `label = null`).
- `viewsLast12Months` / `revenueLast12Months` via `buildLast12Months()` + `buildBarChart(...)`
  (exactly 12 chronological entries, `barHeightPercent` scaled to the series max, missing months
  padded with a typed zero).
- `monthsWithRentsThisYear` = `monthsWithCompletedRents` filtered to the current year, mapped to
  `Month`, collected into an `EnumSet`.

### Fields passed straight through

`productId, productTitle, totalRevenue, currency, totalViews, identifiedViewers, anonymousViews,
averageRating, reviewCount, averageRentDurationDays, repeatRenters`.

### Getters

Keep **every** getter currently on `ProductStatistics` with the **same name and type** — the JSP
binds to them by name (`stats.approvedRents`, `stats.rentStatusSlices`,
`stats.viewsLast12Months`, `stats.monthsWithRentsThisYear`, `stats.currency.symbol`, etc.). No getter
may be renamed or dropped, or the view breaks silently.

### Notes / accepted smells (carried over, not introduced)

- `YearMonth.now()` / current-year filtering now lives in the model. This is the chart-**window**
  logic and is the same computation the service did via `buildLast12Months()`; acceptable for a
  computed value object. (The query "since" boundary stays in the service as a DAO param — see §4.)
- The `12` window length appears both as the service's query `since` (`minusMonths(12)`) and as the
  model's window. That duplication already exists today; leave it. Optionally extract a
  `private static final int MONTHS_WINDOW = 12;` inside the model for the window loop.
- `DoughnutSlice` css-class strings in the model are a minor presentation-in-model smell, but they
  were already in the service and the JSP keys off them; keep identical so behaviour is unchanged.

---

## 4. `ProductStatisticsServiceImpl` — slim it down

Keep the fan-out (it is the service's job: orchestrate the other services). **Remove** all the
private helpers (`sumByCategory`, `buildLast12Months`, `buildBarChart`, `zeroFor`,
`buildDoughnutSlices`, `addSlice`) — they now live in `ProductStatistics`.

The method becomes: gather raw values → unwrap the two `Optional`s → `return new ProductStatistics(...)`.

```java
@Override
@Transactional(readOnly = true)
public ProductStatistics getStatistics(final Long productId) {
    final Product product = productService.getProductById(productId);

    final LocalDate twelveMonthsAgo = LocalDate.now().minusMonths(12);
    final LocalDateTime twelveMonthsAgoTs = twelveMonthsAgo.atStartOfDay();

    final Map<RentStatus, Long> countsByStatus = rentService.countByStatusForProduct(productId);
    final BigDecimal totalRevenue              = rentService.sumRevenueByProduct(productId);
    final Map<YearMonth, BigDecimal> revenuePerMonth =
            rentService.sumRevenueByProductPerMonth(productId, twelveMonthsAgo);
    final Set<YearMonth> monthsWithRents       = rentService.findMonthsWithCompletedRents(productId);
    final Double avgDuration                   = rentService.avgRentDurationDaysByProduct(productId).orElse(null);
    final long repeatRenters                   = rentService.countRepeatRenters(productId);

    final long totalViews        = productViewService.sumViewCountByProduct(productId);
    final long identifiedViewers = productViewService.countIdentifiedViewers(productId);
    final long anonymousViews    = productViewService.countAnonymousViews(productId);
    final Map<YearMonth, Long> viewsPerMonth =
            productViewService.sumViewsByProductPerMonth(productId, twelveMonthsAgoTs);

    final Double avgRating  = product.hasReviews() ? product.getRating() : null;
    final long reviewCount  = product.getRatingCount();

    final Currency currency = priceService.getPriceBundle(productId).getDefaultPrice().getCurrency();

    return new ProductStatistics(
            productId, product.getTitle(),
            countsByStatus, totalRevenue, currency,
            totalViews, identifiedViewers, anonymousViews,
            viewsPerMonth, revenuePerMonth, monthsWithRents,
            avgRating, reviewCount, avgDuration, repeatRenters);
}
```

Update imports: drop `services.dto.{DoughnutSlice,MonthlyValue,ProductStatistics}` and the now-unused
`java.time.Month`, `EnumSet`, `Collections`, `ArrayList`, `stream.Collectors`; add
`ar.edu.itba.paw.models.ProductStatistics`. Keep `@Transactional(readOnly = true)` (read path).

---

## 5. Update the remaining references

- **`ProductStatisticsService`** (contract): change import to
  `ar.edu.itba.paw.models.ProductStatistics`. Signature unchanged.
- **`ProductStatisticsController`**: change import to `ar.edu.itba.paw.models.ProductStatistics`.
  Body unchanged.
- **`ProductStatisticsServiceImplTest`**: change imports
  `services.dto.ProductStatistics` → `models.ProductStatistics` and
  `services.dto.MonthlyValue` → `models.MonthlyValue`. **No test logic changes** — behaviour is
  identical, so all 4 existing tests (full DTO, null conversion rate, zero bar heights, 12
  chronological months) must still pass as-is. They keep asserting return-value fields (no
  `Mockito.verify`).
- **JSP** `statistics/product.jsp`: **no change** (EL getters only).

---

## 6. Verification

```bash
mvn clean package -DskipTests   # all modules compile; models has no forbidden imports
mvn test -pl services           # ProductStatisticsServiceImplTest: 4 tests green, unchanged
```

Manual smoke (optional): `cd webapp && mvn jetty:run`, open `/products/{ownedId}/stats`, confirm the
cards, doughnut, both bar charts and the heatmap render identically to before.

### Definition of done

- [ ] `ProductStatistics`, `MonthlyValue`, `DoughnutSlice` live in `ar.edu.itba.paw.models`; old
      `services/dto/` copies deleted.
- [ ] `ProductStatistics` computes all derived fields + chart geometry in its constructor; no
      computation helpers remain in `ProductStatisticsServiceImpl`.
- [ ] Service only fans out to other services and constructs the model; injects only service
      interfaces (no DAOs).
- [ ] No `Optional` parameter on the model constructor (service unwraps).
- [ ] `models` still imports JDK + models/enums only (no Spring / no `java.sql.*`).
- [ ] Contract, controller and test import paths updated; JSP untouched.
- [ ] `mvn clean package` + `mvn test -pl services` green; statistics page renders unchanged.
```