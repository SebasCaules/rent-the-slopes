# Phase 1 — Persistence layer (DAO interfaces + JPA implementations + tests)

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md) for full context.
> Implement this phase first. Nothing else depends on it yet.

---

## Goal

Add the new aggregation methods to the three existing DAO interfaces and their JPA implementations, plus write the corresponding persistence tests. No service or view changes in this phase.

---

## 1. `RentDao` — 5 new methods

**Interface:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java`

Add:

```java
/** Counts of rents per RentStatus for a single product. The map contains an entry
 *  for EVERY RentStatus (zero when none). */
Map<RentStatus, Long> countByStatusForProduct(Long productId);

/** SUM(total_price) for PAYMENT_ACCEPTED rents of one product.
 *  No currency grouping — a product has a single currency for its lifetime. */
BigDecimal sumRevenueByProduct(Long productId);

/** Monthly revenue (PAYMENT_ACCEPTED) bucketed by YearMonth of block_to,
 *  restricted to block_to >= since. */
Map<YearMonth, BigDecimal> sumRevenueByProductPerMonth(Long productId, LocalDate since);

/** Set of distinct YearMonth values where a PAYMENT_ACCEPTED rent's block_to falls. */
Set<YearMonth> findMonthsWithCompletedRents(Long productId);

/** AVG(block_to - block_from + 1) in days over PAYMENT_ACCEPTED rents. */
Optional<Double> avgRentDurationDaysByProduct(Long productId);

/** Number of distinct renters who have at least 2 PAYMENT_ACCEPTED rents on this product. */
long countRepeatRenters(Long productId);
```

**Implementation:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java`

Implementation notes:
- `countByStatusForProduct`: GROUP BY `r.status` over `r.product.id = :pid`. Initialise a map with all `RentStatus` values at 0, then overwrite with query results.
- `sumRevenueByProduct`: `SELECT SUM(r.totalPrice) FROM Rent r WHERE r.product.id = :pid AND r.status = :status`. Return `BigDecimal.ZERO` if the result is null (no accepted rents).
- `sumRevenueByProductPerMonth`: use `FUNCTION('to_char', r.block.blockTo, 'YYYY-MM')` to get a string key, parse to `YearMonth`, then build a `Map<YearMonth, BigDecimal>`.
- `findMonthsWithCompletedRents`: same `to_char` trick, return a `Set<YearMonth>`.
- `avgRentDurationDaysByProduct`: JPQL `SELECT AVG(FUNCTION('datediff', 'day', r.block.blockFrom, r.block.blockTo) + 1)` — check HSQLDB compatibility. If `datediff` doesn't work in HSQLDB, use the `TIMESTAMPDIFF` approach or compute it differently. Wrap result in `Optional`.
- `countRepeatRenters`: JPQL below; Java counts the result list size.
  ```jpql
  SELECT r.renter.id, COUNT(r) FROM Rent r
  WHERE r.product.id = :pid AND r.status = :status
  GROUP BY r.renter.id
  HAVING COUNT(r) >= 2
  ```

---

## 2. `ProductViewDao` — 4 new methods

**Interface:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductViewDao.java`

Add:

```java
/** SUM(view_count) for all rows (logged-in + anonymous) of one product. */
long sumViewCountByProduct(Long productId);

/** COUNT(DISTINCT user_id) where user_id IS NOT NULL. */
long countIdentifiedViewers(Long productId);

/** Count of rows where user_id IS NULL. */
long countAnonymousViews(Long productId);

/** Monthly view totals (SUM(view_count)) bucketed by YearMonth of last_viewed_at,
 *  restricted to last_viewed_at >= since. */
Map<YearMonth, Long> sumViewsByProductPerMonth(Long productId, LocalDateTime since);
```

**Implementation:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java`

Notes:
- `sumViewCountByProduct`: `SELECT SUM(pv.viewCount) FROM ProductView pv WHERE pv.product.id = :pid`. Return 0L if null.
- `countIdentifiedViewers`: `SELECT COUNT(pv) FROM ProductView pv WHERE pv.product.id = :pid AND pv.user IS NOT NULL`. No DISTINCT needed — the table has one row per (product, user) pair.
- `countAnonymousViews`: `SELECT COUNT(pv) FROM ProductView pv WHERE pv.product.id = :pid AND pv.user IS NULL`.
- `sumViewsByProductPerMonth`: `FUNCTION('to_char', pv.lastViewedAt, 'YYYY-MM')` → parse to `YearMonth`.

---

## 3. `ReviewDao` — 1 new method

**Interface:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ReviewDao.java`

Add:

```java
long countByProductId(Long productId);
```

**Implementation:** (check which class implements `ReviewDao` — find it in `persistence/`)

JPQL: `SELECT COUNT(r) FROM Review r WHERE r.rent.product.id = :pid`.

---

## 4. Persistence tests

### `RentJpaDaoTest` (existing class in `persistence/src/test/`)

Add test methods for:
- `testCountByStatusForProductWhenHasRents` — assert the full map (all statuses, correct counts). Use a `productId` from `populator.sql` that has rents with various statuses.
- `testCountByStatusForProductWhenNoRents` — use a product with no rents; all values must be 0.
- `testSumRevenueByProductWhenHasAcceptedRents` — assert the returned `BigDecimal` equals the expected sum.
- `testSumRevenueByProductWhenNoAcceptedRents` — returns `BigDecimal.ZERO`.
- `testSumRevenueByProductPerMonth` — assert correct bucketing for a product with accepted rents.
- `testFindMonthsWithCompletedRents` — assert the set contains the expected months.
- `testAvgRentDurationDaysByProductWhenHasAcceptedRents` — returns `Optional.of(...)`.
- `testAvgRentDurationDaysByProductWhenNoAcceptedRents` — returns `Optional.empty()`.
- `testCountRepeatRentersWhenSomeRenterHasMultipleRents` — add 2 rents for same renter to same product via `JdbcTemplate` in Arrange if `populator.sql` doesn't have this case.
- `testCountRepeatRentersWhenNoRepeatRenters` — returns 0.

Follow all conventions in `docs/testing.md`: `final` locals, `private static final` table/page constants, no `Mockito.verify`, no helper inserts in read tests, use populator data where possible.

### `ProductViewJpaDaoTest` (existing or new class)

Add tests for:
- `testSumViewCountByProductWhenHasViews`
- `testSumViewCountByProductWhenNoViews` — returns 0.
- `testCountDistinctIdentifiedViewersWhenHasIdentified`
- `testCountDistinctIdentifiedViewersWhenNone` — returns 0.
- `testCountAnonymousViewsWhenHasAnonymous`
- `testCountAnonymousViewsWhenNone` — returns 0.
- `testSumViewsByProductPerMonthWhenHasViews`

### `ReviewJpaDaoTest` (existing class)

Add:
- `testCountByProductIdWhenHasReviews`
- `testCountByProductIdWhenNoReviews` — returns 0.

---

## Verification

```bash
mvn test -pl persistence
```

All new tests must pass. No existing tests must break.
