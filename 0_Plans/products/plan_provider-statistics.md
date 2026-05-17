# Plan — Per-product provider statistics page (`/products/{id}/stats`)

## Context

The provider has no way today to see how a publication is performing. We just added `product_views` (see [`plan_product-views.md`](plan_product-views.md)) and the project already records every rent with status and total price. With those data sources, the provider should be able to open a dedicated **statistics page per product** and see — at a glance — how many people viewed it, how many actually rented it, how much money it earned, how the rent requests resolved, and a couple of trend charts.

The goal is a visual, "cool-looking" page that uses the data we already have, with rigorous privacy: **no viewer's identity is ever exposed — only counts and aggregates**.

### Design decisions (confirmed)

| Question | Decision |
|---|---|
| Scope | **Per-product only.** One page at `/products/{id}/stats`, linked from the product card dropdown in `/my-listings`. A provider-wide overall dashboard is out of scope (future plan). |
| Charting library | **No JS library.** Charts are rendered with hand-written **SVG** (bars, doughnut) and **CSS grid** (calendar heatmap). The service pre-computes bar heights / arc offsets so the JSP just outputs values. |
| Time range | **All-time only.** Cards aggregate over the product's full lifetime. Trend charts always show the **last 12 calendar months** (fixed window). A range selector can come later. |
| Privacy | The page shows **counts and aggregates only**. It never lists names, surnames, emails, or any identifying field of viewers. (Renters appear elsewhere in the existing rents dashboard — out of scope here.) |
| Metric bundles included | Core + Trend charts + Rent funnel + Quality & loyalty (all four). |

---

## Metrics shown on the page

### Big-number cards (top section)

| Metric | Definition | Source |
|---|---|---|
| Total rents | `COUNT(*) FROM rents WHERE product_id = ? AND status = PAYMENT_ACCEPTED` | `RentDao` |
| Revenue (per currency) | `SUM(total_price) GROUP BY currency` over the same filter | `RentDao` |
| Total views | `SUM(view_count) FROM product_views WHERE product_id = ?` (includes anonymous rows) | `ProductViewDao` |
| Unique identified viewers | `COUNT(DISTINCT user_id) FROM product_views WHERE product_id = ? AND user_id IS NOT NULL` | `ProductViewDao` |
| Conversion rate | `totalRents / uniqueIdentifiedViewers` (rendered as `—` when viewers = 0) | service derives |
| Average rating ★ | Existing `ReviewDao.findAverageRatingByProductId` — rendered as `—` when no reviews | `ReviewDao` |
| Review count | New `ReviewDao.countByProductId` | `ReviewDao` |
| Average rent duration | `AVG(block_to - block_from + 1)` over PAYMENT_ACCEPTED rents, in days | `RentDao` |
| Repeat renters | Number of distinct renters who rented this product 2+ times | `RentDao` |

### Charts (lower section)

1. **Rent status doughnut** — slices for the 4 dashboard categories (`ACTIVE`, `PAYMENT_ACCEPTED`, `EXPIRED`, `REJECTED`) using the existing `RentDashboardCategory` enum. Pure SVG: a `<circle>` per slice with `stroke-dasharray` / `stroke-dashoffset` computed server-side.
2. **Views over time** — vertical bar chart, last 12 months, one bar per month. SVG `<rect>` elements. Heights pre-computed as percentages by the service.
3. **Revenue over time** — same bar-chart shape, last 12 months, one bar per month. If the product has multiple currencies, render **one chart per currency** stacked vertically (avoids fake-currency conversions and is honest about FX).
4. **Months with rents** — a 12-cell calendar heatmap for the current year (Jan…Dec). A cell is "filled" if at least one PAYMENT_ACCEPTED rent's `block_to` falls in that month. Plain CSS grid.

### Empty states

Every section degrades gracefully when there's no data: `0`, `—`, or a small "no data yet" message. A brand-new product with no views, rents, or reviews must render the page without errors.

---

## Architectural shape

| Layer | What we add |
|---|---|
| Persistence — `RentDao` (+ JPA impl) | 5 new aggregation methods (see below) |
| Persistence — `ProductViewDao` (+ JPA impl) | 4 new aggregation methods (see below) |
| Persistence — `ReviewDao` (+ JPA impl) | 1 new method: `countByProductId` |
| DTO | `ProductStatistics`, `MonthlyValue<T>`, `DoughnutSlice` in `service-contracts/.../dto/` |
| Service contract | `ProductStatisticsService.getStatistics(Long productId, Long viewerUserId)` |
| Service impl | `ProductStatisticsServiceImpl` — composes the DAO calls, pre-computes chart geometry, returns a ready-to-render DTO |
| Controller | New `ProductStatisticsController` at `GET /products/{id}/stats` |
| View | New `WEB-INF/views/statistics/product.jsp` |
| Tags | Update `product-card.tag` to add a "Statistics" item in the three-dots dropdown when `editUrl` is present |
| CSS | New `webapp/src/main/webapp/css/stats.css` (cards, bars, doughnut) — registered in `head.jsp` |
| Security | No `WebAuthConfig` change. `/products/{id}/stats` falls under the `anyRequest().hasAnyRole(USER, ADMIN)` catch-all. Ownership is enforced inside the service via `productService.getOwnedProduct(productId, viewerUserId)` which already throws `ForbiddenException` for non-owners. |
| i18n | New keys: `productStats.*`, `productCard.stats` (both `.properties` files) |
| Tests | DAO tests for the new aggregations; service test for DTO assembly |

---

## Database / aggregation queries

No schema changes. All aggregations run against the existing tables.

### New methods in `RentDao` (`persistence-contracts/.../RentDao.java`)

```java
/** Counts of rents per RentStatus for a single product. Returned map contains an entry
 *  for EVERY status (zero when none). */
Map<RentStatus, Long> countByStatusForProduct(Long productId);

/** SUM(total_price) GROUP BY currency for PAYMENT_ACCEPTED rents of one product. */
Map<Currency, BigDecimal> sumRevenueByProductGroupedByCurrency(Long productId);

/** Monthly revenue (PAYMENT_ACCEPTED) grouped by (currency, YearMonth), restricted to
 *  block_to >= since. Used for the revenue bar charts (last 12 months). */
Map<Currency, Map<YearMonth, BigDecimal>> sumRevenueByProductPerMonth(Long productId, LocalDate since);

/** Set of distinct YearMonth values where a PAYMENT_ACCEPTED rent's block_to falls.
 *  Powers the calendar heatmap. */
Set<YearMonth> findMonthsWithCompletedRents(Long productId);

/** AVG(DATE_PART('day', block_to - block_from) + 1) over PAYMENT_ACCEPTED rents. */
Optional<Double> avgRentDurationDaysByProduct(Long productId);

/** Number of distinct renters who have at least 2 PAYMENT_ACCEPTED rents on this product. */
long countRepeatRenters(Long productId);
```

Implementation notes for `RentJpaDao`:
- The first four follow the existing CASE/GROUP-BY patterns in `countByStatusForProvider` / `countDashboardCategoriesForProvider`.
- For `YearMonth` bucketing, prefer **JPQL `FUNCTION('to_char', r.block.blockTo, 'YYYY-MM')`** so the SQL is portable between PostgreSQL and HSQLDB. The DAO maps the string back to `YearMonth` before returning. The alternative (`EXTRACT(YEAR FROM …)` + `EXTRACT(MONTH FROM …)`) also works and may be cleaner — pick whichever is shorter to test.
- For `countRepeatRenters`, JPQL doesn't allow subqueries in FROM. Use a single grouped query and count in Java:
  ```jpql
  SELECT r.renter.id, COUNT(r) FROM Rent r
  WHERE r.product.id = :pid AND r.status = :status
  GROUP BY r.renter.id
  HAVING COUNT(r) >= 2
  ```
  Then return `results.size()`. Row count is bounded by distinct renters of one product — fine to load in memory.
- For `avgRentDurationDaysByProduct`, JPQL: `SELECT AVG(FUNCTION('datediff','day', r.block.blockFrom, r.block.blockTo) + 1) FROM Rent r WHERE r.product.id = :pid AND r.status = :status`. PostgreSQL: subtracting two `DATE`s already yields an integer day-count, so `AVG((r.block.blockTo - r.block.blockFrom) + 1)` may suffice. Verify against HSQLDB and use `FUNCTION(...)` if dialects disagree.

### New methods in `ProductViewDao` (`persistence-contracts/.../ProductViewDao.java`)

```java
/** SUM(view_count) for all rows (logged-in + anonymous) of one product. */
long sumViewCountByProduct(Long productId);

/** COUNT(DISTINCT user_id) where user_id IS NOT NULL. Used for unique-viewers and
 *  conversion-rate metrics. */
long countDistinctIdentifiedViewers(Long productId);

/** Count of rows where user_id IS NULL — i.e., anonymous page loads. */
long countAnonymousViews(Long productId);

/** Monthly view totals (SUM(view_count)) bucketed by YearMonth of last_viewed_at,
 *  restricted to last_viewed_at >= since. Powers the views-over-time bar chart. */
Map<YearMonth, Long> sumViewsByProductPerMonth(Long productId, LocalDateTime since);
```

Implementation notes for `ProductViewJpaDao`:
- Same `FUNCTION('to_char', …)` pattern as the rent monthly query for portability.
- Be careful: `view_count` is the cumulative number of refreshes per identified viewer, so SUM correctly reflects total page loads for both anonymous (each row is one visit) and identified (rows accumulate via `touch()`).

### New methods in `ReviewDao` (`persistence-contracts/.../ReviewDao.java`)

```java
long countByProductId(Long productId);
```

A simple `SELECT COUNT(r) FROM Review r WHERE r.rent.product.id = :pid`. Cheap.

---

## DTOs

Location: `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/`

```java
public class ProductStatistics {

    // header / context
    private final Long productId;
    private final String productTitle;

    // big numbers — totals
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
    private final Double conversionRate;         // null when no identified viewers
    private final Double averageRating;          // null when no reviews
    private final long reviewCount;
    private final Double averageRentDurationDays; // null when no completed rents
    private final long repeatRenters;

    // charts — pre-rendered geometry
    private final List<DoughnutSlice> rentStatusSlices;
    private final List<MonthlyValue<Long>> viewsLast12Months;       // 12 entries in chronological order
    private final List<CurrencyMonthlySeries> revenueLast12Months;  // one series per currency
    private final Set<Month> monthsWithRentsThisYear;               // for the heatmap

    // constructor, getters only
}

public class MonthlyValue<T> {
    private final YearMonth month;
    private final T value;
    private final int barHeightPercent;  // pre-computed 0..100 for SVG height
}

public class DoughnutSlice {
    private final String label;          // e.g. "PAYMENT_ACCEPTED"
    private final long count;
    private final double percent;        // 0..100
    private final double dashLength;     // pre-computed for stroke-dasharray
    private final double dashOffset;     // pre-computed for stroke-dashoffset
    private final String cssClass;       // e.g. "doughnut-slice--accepted" (drives color)
}

public class CurrencyMonthlySeries {
    private final Currency currency;
    private final List<MonthlyValue<BigDecimal>> values;  // 12 entries
}
```

Per `docs/domain-and-layering.md`, DTOs are "fully ready to be consumed by the view." That is why the service pre-computes bar heights, dasharray/dashoffset, and CSS classes — the JSP only iterates and outputs values.

---

## Service layer

### `ProductStatisticsService` (new) — `service-contracts/.../ProductStatisticsService.java`

```java
public interface ProductStatisticsService {
    /** Returns the full per-product stats DTO. Throws ForbiddenException if
     *  {@code viewerUserId} is not the product's provider, ResourceNotFoundException
     *  if the product does not exist. */
    ProductStatistics getStatistics(Long productId, Long viewerUserId);
}
```

### `ProductStatisticsServiceImpl` — `services/.../ProductStatisticsServiceImpl.java`

Responsibilities (all in one `@Transactional(readOnly = true)` method to avoid N+1 traffic across multiple round-trips):

1. **Ownership check**: `productService.getOwnedProduct(productId, viewerUserId)` — already throws `ForbiddenException` / `ResourceNotFoundException`.
2. **Fan-out queries** (each is a single SQL):
   - `rentDao.countByStatusForProduct(productId)`
   - `rentDao.sumRevenueByProductGroupedByCurrency(productId)`
   - `rentDao.sumRevenueByProductPerMonth(productId, twelveMonthsAgo)`
   - `rentDao.findMonthsWithCompletedRents(productId)`
   - `rentDao.avgRentDurationDaysByProduct(productId)`
   - `rentDao.countRepeatRenters(productId)`
   - `productViewDao.sumViewCountByProduct(productId)`
   - `productViewDao.countDistinctIdentifiedViewers(productId)`
   - `productViewDao.countAnonymousViews(productId)`
   - `productViewDao.sumViewsByProductPerMonth(productId, twelveMonthsAgoTs)`
   - `reviewService.getAverageRating(productId)` (existing)
   - `reviewDao.countByProductId(productId)`
3. **Derive**: conversion rate, percentages, status-category totals (collapse the 10 raw statuses into the 4 `RentDashboardCategory` buckets).
4. **Pre-compute chart geometry**:
   - Doughnut slices: for each non-zero category, compute `percent`, `dashLength = (percent/100) * 2π·r` where `r = 40` (fixed), and cumulative `dashOffset`.
   - Bar heights: find the max value across the 12 months and compute each bar's `barHeightPercent = round(100 * value / max)`. If max is 0, all bars get 0% (and the chart renders the empty-state).
5. **Materialize 12 chronological months** so the chart always has exactly 12 bars (months with no data → value = 0). Use `YearMonth.now()` and subtract.
6. Return the DTO.

Injection: `ProductService`, `RentDao`, `ProductViewDao`, `ReviewDao`, `ReviewService` (for `getAverageRating`; or call `reviewDao` directly — either way, per the layering doc, a service can read from its own DAO and call sibling services, but should not inject another DAO. **`ReviewDao` should not be injected here**; use `reviewService` and add a `countReviewsByProduct(Long productId)` method on `ReviewService` that delegates to the new DAO method.)

> **Layering correction** noted: the DTO fan-out above lists `reviewDao.countByProductId` directly. The actual implementation must go through `ReviewService.countReviewsByProduct(productId)` (new method, one-line delegation). Likewise for any rent / view aggregations, the new methods belong on the existing DAOs but the **service** that owns each DAO is the one that exposes them. `ProductStatisticsService` injects:
> - its **own** DAOs only if it has its own DAO (it does not — it composes from others), so it injects the **services** that own each underlying DAO.
> - **Reality check**: per `docs/domain-and-layering.md`, "If it needs data managed by another DAO, it must depend on the service responsible for that DAO instead of injecting the DAO directly." So `ProductStatisticsServiceImpl` injects `ProductService`, `RentService`, `ProductViewService`, `ReviewService` — and **each of those services must expose the new aggregation methods** as thin delegations to their DAO.

### Methods added to each existing service (thin delegations)

- `RentService.countByStatusForProduct(Long)`, `sumRevenueByProductGroupedByCurrency(Long)`, `sumRevenueByProductPerMonth(Long, LocalDate)`, `findMonthsWithCompletedRents(Long)`, `avgRentDurationDaysByProduct(Long)`, `countRepeatRenters(Long)`.
- `ProductViewService.sumViewCountByProduct(Long)`, `countDistinctIdentifiedViewers(Long)`, `countAnonymousViews(Long)`, `sumViewsByProductPerMonth(Long, LocalDateTime)`.
- `ReviewService.countByProductId(Long)`.

All marked `@Transactional(readOnly = true)`.

---

## Controller

### `ProductStatisticsController` — `webapp/.../controller/ProductStatisticsController.java`

```java
@Controller
public class ProductStatisticsController {

    private final ProductStatisticsService productStatisticsService;

    @Autowired
    public ProductStatisticsController(final ProductStatisticsService productStatisticsService) {
        this.productStatisticsService = productStatisticsService;
    }

    @RequestMapping(value = "/products/{id}/stats", method = RequestMethod.GET)
    public ModelAndView productStats(@PathVariable("id") final Long id,
                                     @ModelAttribute("loggedUser") final User loggedUser) {
        final ProductStatistics stats = productStatisticsService.getStatistics(id, loggedUser.getId());
        final ModelAndView mav = new ModelAndView("statistics/product");
        mav.addObject("stats", stats);
        return mav;
    }
}
```

`loggedUser` is non-null because the route is covered by the existing `anyRequest().hasAnyRole(USER, ADMIN)` rule. Ownership is enforced inside the service. Non-owners receive `ForbiddenException`, which the existing `@ControllerAdvice` translates to a 403 page.

---

## View — `WEB-INF/views/statistics/product.jsp`

Sections, top to bottom:

1. **Header** — product title, "Statistics" page heading, link back to product detail.
2. **Big number cards** — a Bootstrap grid (`row g-3`) of `<paw:stat-card>` (new small tag) entries with icon + number + label. Cards render dashes for `null`/`0` to express "no data yet".
3. **Rent status doughnut** — inline SVG (~200×200) iterating `stats.rentStatusSlices`. Each slice is a `<circle>` with `stroke-dasharray="${slice.dashLength} ${circumference - slice.dashLength}"` and `stroke-dashoffset="${slice.dashOffset}"`. Legend below with counts + percentages.
4. **Views over time bar chart** — inline SVG (~480×220). 12 `<rect>` bars sized via `stats.viewsLast12Months` `barHeightPercent`. `<text>` labels for month short-names below. Hover via native `<title>` element inside each `<g>` (accessible tooltip with the exact number).
5. **Revenue over time bar chart(s)** — one SVG per currency (`stats.revenueLast12Months`). Same shape as the views chart; values in the currency's `symbol` (use existing `Currency.getSymbol()`).
6. **Months with rents heatmap** — 12-cell CSS grid (`grid-template-columns: repeat(12, 1fr)` on desktop, wraps on mobile). Cell colored if `stats.monthsWithRentsThisYear` contains it.
7. **Reviews & loyalty footer** — average rating ★ display + review count + repeat-renters count.

Reuse the existing layout primitives (`<paw:navbar>`, `<paw:h1>`, `<paw:h2>`, `<paw:p>`, `<paw:footer>`).

### New tag — `WEB-INF/tags/stat-card.tag`

A small reusable card for the big numbers:

```jsp
<%@ attribute name="label" required="true" %>
<%@ attribute name="value" required="true" %>
<%@ attribute name="icon" required="false" %>
<%@ attribute name="hint" required="false" %>
<div class="stat-card">
    <div class="stat-card__icon"><i class="bi ${icon}"></i></div>
    <div class="stat-card__value"><c:out value="${value}"/></div>
    <div class="stat-card__label"><c:out value="${label}"/></div>
    <c:if test="${not empty hint}">
        <div class="stat-card__hint"><c:out value="${hint}"/></div>
    </c:if>
</div>
```

### New CSS — `webapp/src/main/webapp/css/stats.css`

Holds:
- `.stat-card` and modifiers (uses the existing colour variables in `colors.css`).
- `.stats-chart` SVG container styles, `.stats-bar` `<rect>` styles with hover transform.
- `.doughnut-slice--active|accepted|expired|rejected` stroke colour classes — each maps to an existing palette colour.
- `.calendar-heatmap` grid + `.calendar-cell` + `.calendar-cell--active`.

Register it in `head.jsp` after `dashboard.css`.

---

## Product card "Statistics" link

`webapp/src/main/webapp/WEB-INF/tags/product-card.tag` (existing).

Inside the existing three-dots dropdown (rendered only when `editUrl` is present — i.e. the provider is looking at their own product), add a list item **between "View" and "Delete"**:

```jsp
<li>
    <a class="dropdown-item" href="${ctx}/products/${resolvedId}/stats">
        <i class="bi bi-bar-chart me-2"></i><c:out value="${pcStatsText}"/>
    </a>
</li>
```

with `<spring:message code="productCard.stats" var="pcStatsText"/>` next to the other label declarations at the top.

---

## i18n keys (both `messages.properties` and `messages_en.properties`)

Add a `## Statistics` section:

```
productCard.stats=...
productStats.title=...
productStats.subtitle.for=...        (e.g. "para «{0}»" / "for \"{0}\"")
productStats.card.totalRents=...
productStats.card.revenue=...
productStats.card.totalViews=...
productStats.card.uniqueViewers=...
productStats.card.conversion=...
productStats.card.avgRating=...
productStats.card.reviewCount=...
productStats.card.avgDuration=...
productStats.card.repeatRenters=...
productStats.chart.rentStatus=...
productStats.chart.viewsByMonth=...
productStats.chart.revenueByMonth=...
productStats.heatmap.title=...
productStats.empty.value=—
productStats.tooltip.month={0}: {1}
nav.stats=...    (optional, only if we add a navbar link later)
```

---

## Tests

### Persistence — new tests / new test classes

- `RentJpaDaoTest` (existing) — add cases for `countByStatusForProduct`, `sumRevenueByProductGroupedByCurrency`, `sumRevenueByProductPerMonth`, `findMonthsWithCompletedRents`, `avgRentDurationDaysByProduct`, `countRepeatRenters`. Use the rents/blocks/prices fixtures already in `populator.sql` (the populator has accepted, pending, cancelled, expired rents on product IDs in the 23–34 range). Add a couple of extra fixtures only if needed for "repeat renters" (one renter renting the same product twice).
- `ProductViewJpaDaoTest` (existing) — add cases for `sumViewCountByProduct`, `countDistinctIdentifiedViewers`, `countAnonymousViews`, `sumViewsByProductPerMonth`. Reuse the 6 product-view rows the populator already has.
- `ReviewJpaDaoTest` (existing) — add a single case for `countByProductId`.

All tests follow `docs/testing.md` conventions: AAA, `final` locals, table-name and PAGE_SIZE constants, no `Mockito.verify`, no helper inserts in `Arrange` for read methods.

### Service — `ProductStatisticsServiceImplTest`

Mockito test (`@MockitoSettings(strictness = LENIENT)` is fine — there are many dependencies).

Cases:
- `testGetStatisticsWhenViewerIsOwnerReturnsFullDto` — set up all the underlying service mocks; assert every field of the returned DTO.
- `testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden` — `ProductService.getOwnedProduct` throws `ForbiddenException`; assert that propagates.
- `testGetStatisticsWhenProductHasNoViewsReturnsConversionRateNull` — viewer count 0 → conversion is null.
- `testGetStatisticsWhenAllChartsAreEmptyReturnsZeroHeights` — months-with-rents empty, viewsLast12Months all zero — assert that 12 entries exist with `barHeightPercent = 0`.
- `testGetStatisticsReturns12ChronologicalMonths` — assert the trend lists have exactly 12 entries in chronological order regardless of where data exists.

---

## Critical files

| Purpose | Path |
|---|---|
| Existing rent aggregations to mirror | `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java` (`countByStatusForProvider`, `countDashboardCategoriesForProvider`) |
| Existing ownership check | `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java` → `getOwnedProduct` |
| Rent status semantics | `models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java` (use `PAYMENT_ACCEPTED` for "successfully earned") and `RentDashboardCategory.java` (use for the doughnut buckets) |
| ProductView model | `models/src/main/java/ar/edu/itba/paw/models/ProductView.java` |
| JSON endpoint pattern (reference only, not used here) | `webapp/.../controller/ProductController.java` → `blockedDates` |
| Product card to extend | `webapp/src/main/webapp/WEB-INF/tags/product-card.tag` |
| Layout head.jsp (where to register stats.css) | `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp` |
| i18n files | `webapp/src/main/resources/i18n/messages.properties` + `messages_en.properties` |
| CATALOG of plans | `0_Plans/CATALOG.md` (this plan must be registered in the `products/` section) |
| Layering rules to follow | `docs/domain-and-layering.md`, `docs/guidelines.md` |

---

## Verification

1. **Build & unit tests:** `mvn install -DskipTests` then `mvn test` from the project root — all DAO and service tests must pass.
2. **Migration smoke:** no DB changes in this plan, so nothing to verify on the schema. Confirm Flyway still applies cleanly with `cd webapp && mvn jetty:run`.
3. **Page renders for owner (happy path):**
   - Log in as provider (user 1 in the populator).
   - Visit `/my-listings`. Open the three-dots dropdown on any product card → click **Statistics**.
   - Verify the URL is `/products/{id}/stats` and the page shows: header, ≥1 stat card, the doughnut, the views bar chart, the revenue bar chart, and the calendar heatmap.
4. **Empty-state product:**
   - Visit `/products/{id}/stats` for a brand-new product with no rents, no views, no reviews.
   - Verify the page renders without exceptions and shows `—` / `0` / "no data" placeholders, not blank spaces or stack traces.
5. **Non-owner blocked:**
   - Log in as a different user.
   - Visit `/products/{id-of-someone-elses-product}/stats` directly via URL.
   - Verify the existing `ForbiddenException` handler renders a 403 page (no info leakage about the product).
6. **Anonymous viewer blocked:**
   - Logged out, visit `/products/{id}/stats` directly. Verify redirect to `/login` (via the existing `anyRequest().authenticated()` chain).
7. **Privacy check:**
   - In a browser DevTools "View source" of `/products/{id}/stats`, confirm there is **no** rendering of any viewer's name, surname, email, address, or user id. Only counts and aggregates.
   - Confirm logs in `webapp/logs/paw-2026a-10.YYYY-MM-DD.log` contain only `productId`/`userId` (the owner's), no viewer PII.
8. **Charts honesty:**
   - Take a product with rents in multiple currencies (or add a couple of test rents). Verify the revenue bar chart renders **one chart per currency** and never sums different currencies into one number.
9. **Heatmap correctness:**
   - Verify only months whose `block_to` for a PAYMENT_ACCEPTED rent falls in the current year are highlighted.

---

## Out of scope (explicit non-goals)

- **Provider-wide overall stats page** (`/my-stats` aggregating across all the provider's products). Future plan.
- **Time-range selector** (30d / 90d / 12mo / all). Future plan; this version is all-time + fixed 12-month trend windows.
- **Renter-side stats** (e.g. "how much have I spent renting"). Out of scope.
- **CSV/PDF export** of stats. Out of scope.
- **Real-time auto-refresh** of the page (e.g., polling for new views while the page is open). Out of scope.
- **Cross-currency conversion** for combined revenue. Out of scope on purpose — we already have `exchange_rates` but mixing currencies on a chart hides FX volatility; one chart per currency is the honest representation.
- **Caching the DTO.** First pass computes it on every request. If the page is slow on real data, a future plan can add a short-TTL cache.
