# Price Logic Bug Report

## ~~Issue 1 — `hasMultiplePriceSegments` false positive with tombstones~~ ✅ RESOLVED

**Resolution:** `hasMultiplePriceSegments` was deleted entirely. `RentManageView` now always computes `pricePerDay = rentTotal / totalDays`, making the variable-pricing guard unnecessary. The buggy code no longer exists.


## ~~Issue 2 — Special price equal to default silently becomes a tombstone~~ ✅ RESOLVED

**Resolution:** `@NoSpecialMatchingDefault` was added to `PublishProductForm` (it was previously only on `EditProductForm`), and the validator type parameter was broadened from `EditProductForm` to `PublishProductForm` so it covers both flows.

The root cause was one edit cycle delayed: the service inserts the special price normally, but on the *next* edit it classifies it as a tombstone (because `amount == oldDefaultAmount`) and it silently disappears from the form. The form validation now blocks the submission upfront with a validation error, so this state is never created.


## ~~Issue 3 — `createPrice` returns a `Price` with `insertedAt = null`~~ ✅ RESOLVED

**Resolution:** After `executeAndReturnKey`, the row is re-fetched by its generated `id` via `queryForObject`, so the returned `Price` has the database-populated `inserted_at`.

---

**Severity:** Low — fragile, not currently observable  
**File:** `persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java` (~line 63)

### Description
`SimpleJdbcInsert` with `usingGeneratedKeyColumns("price_id")` does not populate `inserted_at` in the returned `Price` object — that column is filled by the database (`DEFAULT NOW()`), so the Java object is constructed without it. The `Price` returned by `createPrice` has `insertedAt = null`.

### Impact
Currently harmless because no code path reads `insertedAt` from the object returned by `createPrice` — it only reads it after a fresh DB query. However, if any future code uses the return value of `createPrice` for ordering or conflict detection (both of which depend on `insertedAt`), it will silently produce wrong results.

### Suggested Fix
After the insert, re-query the row by its generated ID to get the database-populated `inserted_at`, or use `INSERT ... RETURNING inserted_at` and map it in the result set.


## Issue 4 — Fallback in `findEffectivePriceAt` uses wrong ordering

**Severity:** Very Low — only affects impossible domain states  
**File:** `models/src/main/java/ar/edu/itba/paw/models/Product.java` (~line 87)

### Description
When no price covers the requested date, `findEffectivePriceAt` falls back to `prices.get(prices.size() - 1)` — the *last* element of the list. The list is ordered `price_from ASC`, so this returns the price with the *latest* start date. For a date before all prices (e.g. before the product was created), the most-recently-started price is likely the least appropriate fallback; the earliest-started price would be a more defensible default.

### Impact
Per the domain invariants, every product always has a current price and the service enforces this. This fallback is therefore unreachable in production. The risk is only if the invariant is ever violated (e.g. in tests or migration scripts that bypass the form).

### Suggested Fix
Use `prices.get(0)` (earliest price) as the fallback, since that is the closest to "default since creation." Alternatively, throw `IllegalStateException` here and rely on the domain invariant to keep the path unreachable.
