# Plan: Per-currency price range filter in the catalog

> Tipo: **Feature**. Tópico: `products/` (filtros de catálogo, junto a
> `plan_catalog-date-range-filter.md` y `plan_catalog-per-category-sizes.md`).

## Context

The catalog already lets a user filter by currency (USD / ARS / EUR) via checkboxes
(`pr.currency IN (...)` on the product's effective price). We now want, **per currency**,
a min and a max price input. The inputs appear only when that currency's checkbox is
checked and disappear when it is unchecked.

Behaviour agreed with the user:
- Both inputs empty for a currency → no price bound for that currency (just the currency filter).
- Only one input filled → apply that single bound (`min only` → `amount >= min`; `max only` → `amount <= max`).
- Values must be **positive numbers**; when both are present, **`min <= max`** (equal allowed = exact price).
- Invalid input shows an **inline validation error** and that currency's price bound is dropped
  (mirrors how the existing date-range filter surfaces `dateRangeErrors` and drops only the date filter).
- A price range only ever applies to a **checked** currency (the server ignores `minPrice.<slug>`
  for a currency that is not in the selected set — matches the UI, which hides the inputs).

The price range is a **sub-filter of currency**: each checked currency's products are
constrained by that currency's own range. Currencies remain OR'd together.

This is an extension of an existing, well-factored filter pipeline
(`CatalogCriteria` → `ProductService.searchCatalog` → `ProductJpaDao.findByCriteria`), not new infrastructure.

### Key existing code to reuse
- `models/.../CatalogCriteria.java` — builder + immutable copy pattern; mirror the `Map<Category,Set<Size>>` field.
- `models/.../enums/Currency.java` — `USD/ARS/EUR`, `getSlug()`, `getSymbol()`, `tryFromSlug()`.
- `persistence/.../ProductJpaDao.java` — `buildWhereClause()` (currency block at lines ~375-378),
  `buildPricesJoinForCount()` (adds the `prices pr` join only when currencies are present),
  `appendCategoryFiltersClause()` (the OR-enumeration pattern to copy), `placeholders()`.
- `webapp/.../controller/CatalogController.java` — `extractSizeFilters()` (reads `size.<slug>` from
  `allParams` MultiValueMap — the exact pattern to copy for `minPrice.<slug>`/`maxPrice.<slug>`),
  the `dateRangeErrors` collect-and-expose pattern, `buildCriteria()`.
- `webapp/.../views/catalog/catalog.jsp` — currency `paw:filter-section` (lines 146-155),
  inline error markup (`<p class="formError">`, lines 79-83), hidden-field state preservation in
  the search bar (lines 209-211) and pagination `<c:url>` (lines 304-306), the `change` listener
  and rating-widget JS block (lines 343-441).
- i18n: `webapp/src/main/resources/i18n/messages*.properties` (es default, en, es, fr).

### URL parameter convention
Mirror the existing `size.<categorySlug>` scheme: **`minPrice.<currencySlug>`** and
**`maxPrice.<currencySlug>`** (e.g. `?currency=usd&minPrice.usd=50&maxPrice.usd=150`),
read from the `allParams` `MultiValueMap` that the controller already injects.

---

## Step 1 — Model: `PriceRange` + `CatalogCriteria.priceRanges`  ✅ DONE

- New `models/.../PriceRange.java`: immutable value object, two `BigDecimal` fields `min`, `max`
  (either may be `null`); getters expose `Optional<BigDecimal>`; `isEmpty()` (both null) helper.
- `CatalogCriteria`: `Map<Currency, PriceRange> priceRanges` field + `copyPriceRanges` defensive
  copy (drops empty ranges, unmodifiable, empty by default) + `getPriceRanges()` + `Builder.priceRanges(...)`.

**Verified:** `mvn clean test` BUILD SUCCESS (338 persistence + 344 services, 0 failures).

---

## Step 2 — Persistence: apply the bounds in SQL + persistence tests  ✅ DONE

**Goal:** `findByCriteria` honours `priceRanges`. Vertical slice: criteria field → SQL → tested.

**Verified:** new `appendCurrencyAndPriceClause` in `ProductJpaDao`; 6 new `ProductJpaDaoTest`
cases (77 in class, full suite green). Note: run module tests with
`mvn test -pl persistence -am -Dsurefire.failIfNoSpecifiedTests=false` (plain `-pl` uses stale
local-repo jars and falsely fails to compile sibling tests).

- `ProductJpaDao.buildWhereClause()`: rewrite the currency block so that **when `priceRanges`
  is non-empty**, the currency condition becomes an OR-enumeration over the selected currencies
  (same shape as `appendCategoryFiltersClause`):
  ```
  AND ( (pr.currency = ? [AND pr.amount >= ?] [AND pr.amount <= ?])
        OR (pr.currency = ?) ... )
  ```
  Each selected currency gets a branch; if it has a `PriceRange`, append the present bound(s).
  When `priceRanges` is empty, keep the current `pr.currency IN (...)` clause unchanged
  (so existing currency-only tests stay on the identical SQL path).
- `buildPricesJoinForCount()` already adds the `prices pr` join whenever currencies are present;
  since a range only exists for a checked currency, the join is guaranteed — no join change needed.
- Keep `BigDecimal` params (column is `NUMERIC(12,2)`).

**Tests** — `persistence/src/test/java/.../ProductJpaDaoTest.java`, using existing `populator.sql`
USD fixtures (active products with amounts 25/50/70/100/150) — **no populator change expected**;
add class constants for expected ordered IDs/counts. Cover, asserting pagination metadata +
exact content per `docs/testing.md`:
1. currency + `[min,max]` both bounds → only in-range products of that currency.
2. currency + min only → `amount >= min`.
3. currency + max only → `amount <= max`.
4. `min == max` → exact-price match (single product).
5. Two currencies, one with a range and one without → ranged currency constrained, other currency
   unconstrained (proves the OR-enumeration doesn't drop the un-ranged currency).
6. Range with no matches → empty content, `totalCount == 0`.

---

## Step 3 — Controller: parse, validate, expose  ✅ DONE

**Verified:** full `mvn clean test` BUILD SUCCESS (webapp compiles; 344 + 344 tests green).
Implemented with **error message codes** exposed in `priceRangeErrors` (rendered by the view in
Step 4 via `<spring:message>`) rather than injecting `MessageSource` into the controller — keeps the
controller free of UI-text resolution and avoids a runtime landmine before Step 4 adds the keys.

In `CatalogController.catalog(...)`:
- Private helper (sibling to `extractSizeFilters`) that scans `allParams` for `minPrice.`/`maxPrice.`
  prefixes, resolves slug via `Currency.tryFromSlug`, and keeps only entries whose currency is in
  the already-parsed `currencies` list.
- Parse each value as a positive `BigDecimal`. Per currency: non-numeric or `<= 0` → error, drop bound;
  both present and `min > max` → error, drop that currency's range. Collect into `List<String> priceRangeErrors`.
- Build the `Map<Currency,PriceRange>`; pass through a new `priceRanges(...)` arg added to `buildCriteria(...)`.
- Expose `mav.addObject("priceRangeErrors", ...)` when non-empty (mirrors `dateRangeErrors`).

---

## Step 4 — View: inputs, state preservation, i18n  ✅ DONE

**Verified:** full `mvn clean test` BUILD SUCCESS (344 + 344). JSP runtime render to be confirmed
manually (`mvn jetty:run`).

**Deviation from plan:** instead of pre-filling inputs from `criteria.getPriceRanges()` (which exposes
`Optional`s — awkward in EL, and the codebase avoids EL method calls / Optionals in JSPs, and `min>max`
drops both bounds losing the user's input), the controller now exposes the **raw submitted values** as
`Map<String,String> priceRangeInputs` (param-name → trimmed value, selected currencies only) via two new
helpers (`collectPriceRangeInputs`/`putRawInput`). The view reads those for both the visible inputs and
the hidden search/pagination mirrors. Better UX: an invalid entry stays visible next to its error.

- `catalog.jsp` currency section: per currency, two `<input type="text" inputmode="decimal">` named
  `minPrice.${slug}` / `maxPrice.${slug}` pre-filled from `criteria.priceRanges[currencyOpt]`, wrapper
  hidden unless that currency is checked (server-side initial state). `currencyOpt.symbol` as prefix.
- Inline errors via the existing `<p class="formError">` block.
- State preservation: hidden mirrors in the search-bar block + `<c:param>` in pagination `<c:url>`,
  iterating `criteria.priceRanges`.
- i18n keys in all four `messages*.properties`. No hardcoded UI text; `placeholder`/`aria-label` via `<spring:message>`.
- Minor CSS for `.currency-price-range` layout + hidden toggle (no `<style>` in JSP, no `!important`).

---

## Step 5 — JS: show/hide on checkbox toggle + don't auto-submit on typing  ✅ DONE

**Verified:** full `mvn clean test` BUILD SUCCESS (344 + 344). JS-only edit to the `catalog.jsp` IIFE;
the delegated `change` handler now toggles `.currency-price-range[data-currency=...]` (clearing inputs
on uncheck) and submits when a `.currency-price-range__input` fires `change` (blur/Enter). Runtime
render still to be confirmed manually (`mvn jetty:run`).

- On the existing `change` listener, toggling a `name="currency"` checkbox shows/hides its
  `.currency-price-range[data-currency=...]` wrapper; on uncheck, clear that currency's two inputs first.
- Price inputs submit on `change` (blur/Enter), not per keystroke. The global checkbox handler already
  matches only `input[type="checkbox"]`, so text inputs are ignored — verify and keep.

---

## Bug fix (post-impl) — service dropped `priceRanges`

`ProductServiceImpl.searchCatalog` rebuilds the criteria into a `normalized` `CatalogCriteria` and
did **not** copy `priceRanges` → the DAO never saw the bounds (a product at 99 ARS still matched
`maxPrice.ars=70`). The Step 2 persistence test missed it because it calls `productDao.findByCriteria`
directly, bypassing the service. Fixes:
- `searchCatalog`: added `.priceRanges(raw.getPriceRanges())` to the rebuild.
- `ProductServiceImplTest.testSearchCatalogWhenFiltersProvidedReturnsFilteredPage`: the `argThat` now
  also asserts `priceRanges.equals(c.getPriceRanges())`, so dropping the field again fails the test.
- Audited every `CatalogCriteria.builder()` site (controller + service) — both now carry `priceRanges`.

## Verification

- `mvn clean test` after each step.
- Manual (`cd webapp && mvn jetty:run`, `/catalog`): toggle currency shows/hides inputs;
  `minPrice.usd=50&maxPrice.usd=100&currency=usd` filters to USD in [50,100] and survives reload;
  min-only/max-only apply single bound; `min>max` and negative/non-numeric show inline error w/o 500;
  page change + new search preserve all filters; two ranged currencies each constrain their own products.
