# Plan: `GET /products/{id}/quote` endpoint

## Goal

Replace the client-side price-calculation logic in `products/detail.jsp` with a
server-side endpoint that uses the same `computeRentPrice` algorithm as `createRent`.

**Problem today**: the JS in `detail.jsp` computes a quote from `specialPricesJson`
embedded in the page — same rules as the server's segment algorithm but implemented
independently. Any divergence (e.g., the `nullsFirst` ordering bug we already fixed)
causes the preview total to differ from the amount actually stored when the rent is
created.

**After this plan**: the JS `fetch()`es `/products/{id}/quote?from=...&to=...`,
renders the response, and the two totals are guaranteed to match.

---

## No new dependencies

Jackson is already on the classpath (`ProductController`, `WebConfig`, `JsonUtils`).
`@ResponseBody` + `ObjectMapper` patterns are already established in `ProductController`.

---

## Layers affected (in dependency order)

| Layer | Change |
|---|---|
| `service-contracts` | New `PriceSegment` DTO; extend `RentPriceResult` with `segments` |
| `services` | `ProductServiceImpl.computeRentPrice()` collects segments; `ProductServiceImplTest` adds segment assertions |
| `webapp` | New `QuoteResponse` DTO; new endpoint in `ProductController`; rewrite JS block in `detail.jsp` |

---

## Step 1 — `service-contracts`: `PriceSegment` DTO

**New file**: `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/PriceSegment.java`

```java
package ar.edu.itba.paw.services.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class PriceSegment {

    private final LocalDate from;
    private final LocalDate to;
    private final BigDecimal pricePerDay;
    private final long days;
    private final BigDecimal subtotal;

    public PriceSegment(final LocalDate from, final LocalDate to,
                        final BigDecimal pricePerDay, final long days,
                        final BigDecimal subtotal) {
        this.from = from;
        this.to = to;
        this.pricePerDay = pricePerDay;
        this.days = days;
        this.subtotal = subtotal;
    }

    public LocalDate getFrom()          { return from; }
    public LocalDate getTo()            { return to; }
    public BigDecimal getPricePerDay()  { return pricePerDay; }
    public long getDays()               { return days; }
    public BigDecimal getSubtotal()     { return subtotal; }
}
```

---

## Step 2 — `service-contracts`: extend `RentPriceResult`

Add a `segments` field and a 3-arg constructor. Keep the existing 2-arg constructor
(delegates to the 3-arg one with an empty list) so `RentServiceImplTest` mocks don't
need to change.

```java
public final class RentPriceResult {

    private final BigDecimal total;
    private final Currency currency;
    private final List<PriceSegment> segments;

    public RentPriceResult(final BigDecimal total, final Currency currency,
                           final List<PriceSegment> segments) {
        this.total = total;
        this.currency = currency;
        this.segments = Collections.unmodifiableList(segments);
    }

    // convenience for test mocks — no segments needed
    public RentPriceResult(final BigDecimal total, final Currency currency) {
        this(total, currency, Collections.emptyList());
    }

    public BigDecimal getTotal()            { return total; }
    public Currency getCurrency()           { return currency; }
    public List<PriceSegment> getSegments() { return segments; }
}
```

Needed imports: `java.util.Collections`, `java.util.List`.

---

## Step 3 — `services`: update `ProductServiceImpl.computeRentPrice()`

Collect a `PriceSegment` for every covered interval and pass the list to the
`RentPriceResult` constructor. The rest of the algorithm is unchanged.

Replace the inner loop body:

```java
// before
final long days = ChronoUnit.DAYS.between(segFrom, segTo) + 1;
total = total.add(eff.getAmount().multiply(BigDecimal.valueOf(days)));
if (currency == null) {
    currency = eff.getCurrency();
}
```

With:

```java
final long days = ChronoUnit.DAYS.between(segFrom, segTo) + 1;
final BigDecimal subtotal = eff.getAmount().multiply(BigDecimal.valueOf(days));
total = total.add(subtotal);
segments.add(new PriceSegment(segFrom, segTo, eff.getAmount(), days, subtotal));
if (currency == null) {
    currency = eff.getCurrency();
}
```

Declare `segments` before the loop:

```java
final List<PriceSegment> segments = new ArrayList<>();
```

Change the final return:

```java
return new RentPriceResult(total, currency, segments);
```

Add import: `ar.edu.itba.paw.services.dto.PriceSegment`.

---

## Step 4 — `services`: update `ProductServiceImplTest`

The 3 existing `computeRentPrice` tests need segment assertions added to their
`// 3. Assert` section.

### Test 1 — single price, 10 days × $100 = $1000

```java
// 3. Assert
Assertions.assertEquals(0, BigDecimal.valueOf(1000).compareTo(result.getTotal()));
Assertions.assertEquals(Currency.ARS, result.getCurrency());
Assertions.assertEquals(1, result.getSegments().size());
final PriceSegment seg = result.getSegments().get(0);
Assertions.assertEquals(from, seg.getFrom());
Assertions.assertEquals(to, seg.getTo());
Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(seg.getPricePerDay()));
Assertions.assertEquals(10L, seg.getDays());
Assertions.assertEquals(0, BigDecimal.valueOf(1000).compareTo(seg.getSubtotal()));
```

### Test 2 — no overlapping prices → throws exception

No change needed (exception is thrown before segments are built).

### Test 3 — default $100 for 4 days + special $200 for 6 days = $1600

```java
// 3. Assert
Assertions.assertEquals(0, BigDecimal.valueOf(1600).compareTo(result.getTotal()));
Assertions.assertEquals(2, result.getSegments().size());
final PriceSegment seg0 = result.getSegments().get(0);   // default segment
Assertions.assertEquals(from, seg0.getFrom());
Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(seg0.getPricePerDay()));
Assertions.assertEquals(4L, seg0.getDays());
Assertions.assertEquals(0, BigDecimal.valueOf(400).compareTo(seg0.getSubtotal()));
final PriceSegment seg1 = result.getSegments().get(1);   // special segment
Assertions.assertEquals(to, seg1.getTo());
Assertions.assertEquals(0, BigDecimal.valueOf(200).compareTo(seg1.getPricePerDay()));
Assertions.assertEquals(6L, seg1.getDays());
Assertions.assertEquals(0, BigDecimal.valueOf(1200).compareTo(seg1.getSubtotal()));
```

Add import: `ar.edu.itba.paw.services.dto.PriceSegment`.

---

## Step 5 — `webapp`: `QuoteResponse` DTO

**New file**: `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/QuoteResponse.java`

Jackson serializes public-getter POJOs without annotations.

```java
package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.services.dto.PriceSegment;
import ar.edu.itba.paw.services.dto.RentPriceResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

public final class QuoteResponse {

    private final BigDecimal total;
    private final String currencySymbol;
    private final List<SegmentDto> segments;

    private QuoteResponse(final BigDecimal total, final String currencySymbol,
                          final List<SegmentDto> segments) {
        this.total = total;
        this.currencySymbol = currencySymbol;
        this.segments = segments;
    }

    public static QuoteResponse from(final RentPriceResult result) {
        final List<SegmentDto> segs = result.getSegments().stream()
                .map(SegmentDto::from)
                .collect(Collectors.toList());
        return new QuoteResponse(result.getTotal(),
                result.getCurrency().getSymbol(), segs);
    }

    public BigDecimal getTotal()          { return total; }
    public String getCurrencySymbol()     { return currencySymbol; }
    public List<SegmentDto> getSegments() { return segments; }

    public static final class SegmentDto {

        private final String from;
        private final String to;
        private final BigDecimal pricePerDay;
        private final long days;
        private final BigDecimal subtotal;

        private SegmentDto(final String from, final String to,
                           final BigDecimal pricePerDay, final long days,
                           final BigDecimal subtotal) {
            this.from = from;
            this.to = to;
            this.pricePerDay = pricePerDay;
            this.days = days;
            this.subtotal = subtotal;
        }

        static SegmentDto from(final PriceSegment s) {
            return new SegmentDto(s.getFrom().toString(), s.getTo().toString(),
                    s.getPricePerDay(), s.getDays(), s.getSubtotal());
        }

        public String getFrom()           { return from; }
        public String getTo()             { return to; }
        public BigDecimal getPricePerDay() { return pricePerDay; }
        public long getDays()             { return days; }
        public BigDecimal getSubtotal()   { return subtotal; }
    }
}
```

`LocalDate.toString()` returns `"YYYY-MM-DD"` — consistent with what the JS date
pickers already produce and what the endpoint accepts as query params.

---

## Step 6 — `webapp`: add endpoint to `ProductController`

`ProductController` already imports `@ResponseBody`, `MediaType`, `ObjectMapper`, and
injects `ProductService`. The new endpoint follows the same pattern as
`/products/{id}/blocked-dates`.

**New imports** to add:

```java
import ar.edu.itba.paw.services.dto.RentPriceResult;
import ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException;
import ar.edu.itba.paw.webapp.dto.QuoteResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import java.time.LocalDate;
```

**New method** (add after `blockedDates`):

```java
@GetMapping(value = "/products/{id}/quote", produces = MediaType.APPLICATION_JSON_VALUE)
@ResponseBody
public ResponseEntity<?> quote(
        @PathVariable("id") final Long id,
        @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate from,
        @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate to) {
    if (from.isAfter(to)) {
        return ResponseEntity.badRequest().build();
    }
    try {
        final RentPriceResult result = productService.computeRentPrice(id, from, to);
        return ResponseEntity.ok(QuoteResponse.from(result));
    } catch (NoPriceForRentRangeException e) {
        return ResponseEntity.unprocessableEntity().build();
    }
}
```

**Security**: `/products/{id}/quote` must be accessible to unauthenticated users
(the product detail page is public). Verify in `WebAuthConfig` that the existing
`/products/**` rule already permits this, same as `/products/{id}/blocked-dates`.

---

## Step 7 — `detail.jsp`: replace JS price block

### 7a. Remove `specialPricesJson` variable (line 63)

Delete the entire `<c:set var="specialPricesJson">` line.

### 7b. Update `product-price-data` div

Remove `data-default-amount`, `data-special-prices`. Add `data-quote-url`.

**Before**:
```jsp
<div id="product-price-data"
     data-default-amount="${fn:escapeXml(publication.defaultPrice.amount)}"
     data-currency-symbol="${fn:escapeXml(publication.effectivePrice.currency.symbol)}"
     data-special-prices="<c:out value='${specialPricesJson}'/>"
     hidden></div>
```

**After**:
```jsp
<c:url value="/products/${publication.id}/quote" var="quoteUrl"/>
<div id="product-price-data"
     data-quote-url="${quoteUrl}"
     hidden></div>
```

`currencySymbol` now comes from the JSON response, so the data attribute is no longer
needed.

### 7c. Replace the JS price calculation block

The entire `<script>` block that starts at `(function () {` and ends before
`<%-- Favorite button` gets replaced with:

```javascript
<script>
(function () {
    var priceData = document.getElementById('product-price-data').dataset;
    var quoteUrl  = priceData.quoteUrl;

    var summaryEl  = document.getElementById('price-summary');
    var perDayEl   = document.getElementById('summary-per-day');
    var daysEl     = document.getElementById('summary-days');
    var totalEl    = document.getElementById('summary-total');

    function updatePriceSummary(startDate, endDate) {
        if (!startDate || !endDate) {
            summaryEl.classList.add('d-none');
            return;
        }
        var fromIso = startDate.toISOString().slice(0, 10);
        var toIso   = endDate.toISOString().slice(0, 10);

        fetch(quoteUrl + '?from=' + fromIso + '&to=' + toIso)
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (quote) {
                if (!quote || !quote.total) {
                    summaryEl.classList.add('d-none');
                    return;
                }
                var totalDays = quote.segments.reduce(function (s, seg) { return s + seg.days; }, 0);
                var sym = quote.currencySymbol;
                var singleSegment = quote.segments.length === 1;
                var perDay = singleSegment
                    ? Number(quote.segments[0].pricePerDay)
                    : Number(quote.total) / totalDays;

                if (perDayEl) perDayEl.textContent = sym + ' ' + perDay.toFixed(2);
                if (daysEl)   daysEl.textContent   = '× ' + totalDays;
                if (totalEl)  totalEl.textContent  = sym + ' ' + Number(quote.total).toFixed(2);
                summaryEl.classList.remove('d-none');
            })
            .catch(function () { summaryEl.classList.add('d-none'); });
    }

    document.addEventListener('DOMContentLoaded', function () {
        var pickerRoot = document.querySelector('[data-calendar-picker]');
        if (!pickerRoot) return;
        var instance = pickerRoot._calendarInstance;
        if (!instance) return;

        var origUpdate = instance.updateFieldValues.bind(instance);
        instance.updateFieldValues = function () {
            origUpdate();
            updatePriceSummary(instance.startDate, instance.endDate);
        };
    });
}());
</script>
```

Key differences from the old block:
- `quoteRange()` and `effectiveAmount()` are gone — replaced by `fetch()`
- Currency symbol comes from `quote.currencySymbol` (server-provided)
- If the fetch fails or the response is non-OK, the summary is hidden gracefully

---

## Step 8 — verify tag files still compiling

The `<c:set var="specialPricesJson">` was also referenced from two tag calls further
down in `detail.jsp` (lines 225 and 346 in the original, passing `specialPricesJson`
as an attribute). Check whether those tag files use the attribute and remove it from
both the tag invocation and the tag file definition if it is no longer needed.

Run `mvn test -pl webapp` to catch any JSP compilation errors.

---

## JSON response shape

```json
{
  "total": 1600.00,
  "currencySymbol": "AR$",
  "segments": [
    { "from": "2026-06-01", "to": "2026-06-04", "pricePerDay": 100.00, "days": 4, "subtotal": 400.00 },
    { "from": "2026-06-05", "to": "2026-06-10", "pricePerDay": 200.00, "days": 6, "subtotal": 1200.00 }
  ]
}
```

---

## Test strategy

No new service tests are needed for the endpoint itself — it is a pass-through from
`productService.computeRentPrice()` to `QuoteResponse`. The existing `ProductServiceImplTest`
tests (updated in Step 4) already verify the segment data. Controller tests are
out of scope for this project stack.

---

## Risk: `specialPricesJson` used by tag files

Before removing the JSP variable, search for every reference to `specialPricesJson`
across all JSP and tag files to confirm they are all in `detail.jsp` and not shared.
If a tag file renders a special-prices breakdown using that JSON, that tag must be
updated too or replaced with server-side rendering.
