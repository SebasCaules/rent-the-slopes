# Price Logic Bug Report

## ~~Issue 1 — `hasMultiplePriceSegments` false positive with tombstones~~ ✅ RESOLVED

**Resolution:** `hasMultiplePriceSegments` was deleted entirely. `RentManageView` now always computes `pricePerDay = rentTotal / totalDays`, making the variable-pricing guard unnecessary. The buggy code no longer exists.


## Issue 2 — Special price equal to default silently becomes a tombstone

**Severity:** Medium — silent UX bug  
**File:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java` (~lines 146–148)

### Description
When saving special prices, the service checks `amount.compareTo(currentDefault.getAmount()) == 0` and, if true, inserts a tombstone instead of the intended special price. This condition is also triggered when a user *intentionally* enters a special price whose rate happens to match the current default.

The special price disappears from the UI without any feedback to the user — the form reloads and the entry is simply gone.

### Impact
Users cannot set a special price that equals the default price. There is no error message or explanation. This is confusing and may cause accidental data loss if the user intended to lock a rate for a date range (even at the same amount).

### Suggested Fix
Tombstoning should only be triggered when the user explicitly removes an existing special price, not when a newly entered price amount coincidentally matches the default. A dedicated removal action (e.g. the trash button) should be the only path to tombstone insertion.


## Issue 3 — `createPrice` returns a `Price` with `insertedAt = null`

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
