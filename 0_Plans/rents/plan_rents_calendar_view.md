# Plan: Calendar View — Product Availability for Provider

## Context

The provider needs a way to see, from their "My Listings" page, when each product is occupied. The three-dot menu on each product card will get a new "View availability" option that opens a dedicated screen showing a calendar with two visual layers:
- **Rented** periods (date ranges of active/historical non-terminal rents) — colored red/danger
- **Provider pause** periods (blocks with no associated rent) — colored gray/secondary

A sidebar lists the upcoming/active rents with renter name and status badge.

---

## Files to Create

| File | Purpose |
|------|---------|
| `webapp/src/main/java/.../controller/ProductAvailabilityController.java` | `GET /products/{id}/availability` |
| `webapp/src/main/webapp/WEB-INF/views/products/availability.jsp` | Availability page JSP |
| `webapp/src/main/webapp/WEB-INF/tags/availability-calendar.tag` | Read-only calendar display tag |

## Files to Modify

| File | Change |
|------|--------|
| `persistence-contracts/.../RentDao.java` | Add `findByProduct(productId, statuses)` |
| `persistence/.../RentJpaDao.java` | Implement `findByProduct` with JOIN FETCH |
| `persistence-contracts/.../BlockDao.java` | Add `findPauseBlocksByProduct(productId)` |
| `persistence/.../BlockJpaDao.java` | Implement `findPauseBlocksByProduct` |
| `service-contracts/.../RentService.java` | Add `findActiveByProduct(productId)` |
| `services/.../RentServiceImpl.java` | Implement with `CALENDAR_STATUSES` constant |
| `service-contracts/.../BlockService.java` | Add `findPauseBlocksByProduct(productId)` |
| `services/.../BlockServiceImpl.java` | Implement, delegates to DAO |
| `webapp/.../tags/product-card.tag` | Add "View availability" menu item |
| `webapp/.../tags/rent-status-badge.tag` | Add missing cases: RETURN_PENDING, RETURNED, RETURN_LATE |
| `i18n/messages.properties` | New keys (Spanish default) |
| `i18n/messages_en.properties` | New keys (English) |
| `i18n/messages_fr.properties` | New keys (French) |
| `0_Plans/ui-ux/plan_availability-calendar.md` | Register plan per project convention |

> `messages_es.properties` is empty and inherits from `messages.properties` — no change needed.

---

## Implementation Phases

### Phase 1 — Persistence contracts

**`RentDao.java`** — add at the bottom:
```java
/** Returns all Rents for a product whose status is in the given set.
 *  JOIN FETCHes block and renter to avoid N+1 on calendar display. */
List<Rent> findByProduct(Long productId, Set<RentStatus> statuses);
```

**`BlockDao.java`** — add after `getBlocksByProduct`:
```java
/** Returns provider-pause Blocks: Blocks for this product that have NO associated Rent. */
List<Block> findPauseBlocksByProduct(Long productId);
```

### Phase 2 — Persistence implementations

**`RentJpaDao.java`** — add method:
```java
@Override
public List<Rent> findByProduct(final Long productId, final Set<RentStatus> statuses) {
    return em.createQuery(
            "SELECT DISTINCT r FROM Rent r " +
            "JOIN FETCH r.block b " +
            "JOIN FETCH r.renter u " +
            "WHERE r.product.id = :productId " +
            "AND r.status IN :statuses " +
            "ORDER BY b.blockFrom ASC",
            Rent.class)
            .setParameter("productId", productId)
            .setParameter("statuses", statuses)
            .getResultList();
}
```
`DISTINCT` guards against Hibernate duplicates from JOIN FETCH. `JOIN FETCH r.block` and `JOIN FETCH r.renter` prevent N+1 when the view accesses `rent.block.blockFrom` and `rent.renter.name`.

**`BlockJpaDao.java`** — add method:
```java
@Override
public List<Block> findPauseBlocksByProduct(final Long productId) {
    return em.createQuery(
            "SELECT b FROM Block b " +
            "WHERE b.product.id = :productId " +
            "AND NOT EXISTS (SELECT r FROM Rent r WHERE r.block = b) " +
            "ORDER BY b.blockFrom ASC",
            Block.class)
            .setParameter("productId", productId)
            .getResultList();
}
```

### Phase 3 — Service contracts and implementations

**`RentService.java`** — add:
```java
/** Non-terminal rents for a product (PENDING, APPROVED, PAYMENT_PENDING,
 *  PAYMENT_ACCEPTED, RETURN_PENDING, RETURNED, RETURN_LATE), ordered by start date. */
List<Rent> findActiveByProduct(Long productId);
```

**`RentServiceImpl.java`** — add constant and method:
```java
/** Non-terminal statuses that represent meaningful calendar occupancy. */
private static final Set<RentStatus> CALENDAR_STATUSES = Collections.unmodifiableSet(
    EnumSet.of(RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING,
               RentStatus.PAYMENT_ACCEPTED, RentStatus.RETURN_PENDING,
               RentStatus.RETURNED, RentStatus.RETURN_LATE));

@Override
@Transactional(readOnly = true)
public List<Rent> findActiveByProduct(final Long productId) {
    return rentDao.findByProduct(productId, CALENDAR_STATUSES);
}
```

**`BlockService.java`** — add:
```java
List<Block> findPauseBlocksByProduct(Long productId);
```

**`BlockServiceImpl.java`** — add:
```java
@Override
@Transactional(readOnly = true)
public List<Block> findPauseBlocksByProduct(final Long productId) {
    return blockDao.findPauseBlocksByProduct(productId);
}
```

### Phase 4 — Controller

**New file: `ProductAvailabilityController.java`**

```
package ar.edu.itba.paw.webapp.controller;

@Controller
public class ProductAvailabilityController {

    private final ProductService productService;
    private final RentService rentService;
    private final BlockService blockService;
    private final ObjectMapper objectMapper;

    @Autowired constructor(...)

    @RequestMapping(value = "/products/{id}/availability", method = RequestMethod.GET)
    public ModelAndView availability(
            @PathVariable("id") final Long id,
            @ModelAttribute("loggedUser") final User loggedUser) {

        // Ownership: throws ForbiddenException/ResourceNotFoundException → GlobalExceptionHandler → 403/404
        final Product product = productService.getOwnedProduct(id, loggedUser.getId());

        final List<Rent> rents = rentService.findActiveByProduct(id);
        final List<Block> pauseBlocks = blockService.findPauseBlocksByProduct(id);

        // Serialize to JSON for the tag — reuses existing JsonUtils.writeOrFallback
        final String rentedRangesJson = toRangesJson(rents);
        final String pausedRangesJson = toPauseJson(pauseBlocks);

        final ModelAndView mav = new ModelAndView("products/availability");
        mav.addObject("product", product);
        mav.addObject("rents", rents);
        mav.addObject("rentedRangesJson", rentedRangesJson);
        mav.addObject("pausedRangesJson", pausedRangesJson);
        return mav;
    }

    // Private helpers use a local DateRangeDto + JsonUtils.writeOrFallback(objectMapper, list, "[]")
    // JSON shape: [{"from":"2025-04-01","to":"2025-04-07"}, ...]
}
```

`DateRangeDto` is a `public static final class` inside the controller with `from`/`to` String fields and getters (needed for Jackson serialization). No external DTO module required.

**No WebAuthConfig change needed.** The catch-all rule `anyRequest().hasAnyRole("USER", "ADMIN")` already secures the route. `getOwnedProduct` enforces ownership.

### Phase 5 — `availability-calendar.tag`

New read-only calendar tag (no form fields, no selection). Key attributes:
- `id` (String, required)
- `rentedRangesJson` (String, required) — `[{from, to}]`
- `pausedRangesJson` (String, required) — `[{from, to}]`

Reads `calendar.months`, `calendar.days`, `calendar.prevMonth`, `calendar.nextMonth` from i18n (already exist). Uses new `availability.calendar.legend.*` keys.

Structure:
1. Nav row: `<button class="avail-calendar__prev">` / `<button class="avail-calendar__next">` + header label span
2. Two `<div class="avail-calendar__month" data-avail-month="0/1">` containers populated by JS
3. Legend row with colored swatches

JS (vanilla, same style as `calendar.tag`):
- Reads JSON from `data-*` attributes
- Renders 2-month grid starting at `viewYear/viewMonth`
- Day cell gets `avail-calendar__day--rented` or `avail-calendar__day--paused` CSS class based on range membership
- Prev/Next nav shifts `viewMonth` and re-renders

CSS classes added to `webapp/src/main/webapp/css/components.css`:
```css
.avail-calendar__day--rented   { background: var(--bs-danger-bg-subtle); color: var(--bs-danger-text-emphasis); }
.avail-calendar__day--paused   { background: var(--bs-secondary-bg-subtle); color: var(--bs-secondary-text-emphasis); }
.avail-calendar__swatch        { display: inline-block; width: 12px; height: 12px; border-radius: 2px; }
.avail-calendar__swatch--rented   { background: var(--bs-danger); }
.avail-calendar__swatch--paused   { background: var(--bs-secondary); }
.avail-calendar__swatch--available { background: var(--bs-success); }
```

### Phase 6 — `availability.jsp`

Two-column Bootstrap layout:
- **Left col (col-12 col-lg-8)**: `surface-card` wrapping `<paw:availability-calendar ...>`
- **Right col (col-12 col-lg-4)**: `surface-card` with a `<ul>` of rents; each `<li>` shows date range, renter name+surname, `<paw:rent-status-badge status="${rent.status}"/>`. Empty state if `${empty rents}`.
- Breadcrumb link back to `/my-listings`

> The renter's `name` and `surname` are accessed via `${rent.renter.name}` / `${rent.renter.surname}`. Both fields are loaded via `JOIN FETCH r.renter` in the DAO query.

### Phase 7 — `rent-status-badge.tag` fix

Add the three missing `<c:when>` branches before `</c:choose>`:

```jsp
<c:when test="${status.name() == 'RETURN_PENDING'}">
    <c:set var="badgeModifier" value="return-pending" />
    <c:set var="badgeKey"      value="rent.status.badge.return-pending" />
    <c:set var="badgeIcon"     value="bi-box-arrow-in-left" />
</c:when>
<c:when test="${status.name() == 'RETURNED'}">
    <c:set var="badgeModifier" value="returned" />
    <c:set var="badgeKey"      value="rent.status.badge.returned" />
    <c:set var="badgeIcon"     value="bi-check2-all" />
</c:when>
<c:when test="${status.name() == 'RETURN_LATE'}">
    <c:set var="badgeModifier" value="return-late" />
    <c:set var="badgeKey"      value="rent.status.badge.return-late" />
    <c:set var="badgeIcon"     value="bi-exclamation-triangle" />
</c:when>
```

These i18n keys (`rent.status.badge.return-pending` etc.) and CSS modifier classes already exist in `messages_en.properties` and `components.css` respectively.

### Phase 8 — `product-card.tag`

Add i18n var at top (after `pcStatsText`):
```jsp
<spring:message code="productCard.availability" var="pcAvailabilityText"/>
```

Add menu item after the Stats `<li>` (before the `<c:if test='...DELETED...'>` divider block):
```jsp
<li>
    <c:url var="availabilityUrl" value="/products/${resolvedId}/availability"/>
    <a class="dropdown-item" href="${availabilityUrl}">
        <i class="bi bi-calendar3 me-2"></i><c:out value="${pcAvailabilityText}"/>
    </a>
</li>
```

Final dropdown order: View → Stats → **View availability** → `<hr>` → Delete (if not DELETED).

### Phase 9 — i18n

Add to `messages.properties` (Spanish default) and `messages_en.properties`:

```properties
# messages.properties additions
productCard.availability=Ver disponibilidad

availability.title=Disponibilidad del producto
availability.calendar.legend.rented=Alquilado
availability.calendar.legend.paused=Pausado por el proveedor
availability.calendar.legend.available=Disponible
availability.rents.title=Reservas
availability.rents.empty=No hay reservas activas para este producto.
availability.backToListings=Volver a mis publicaciones

# messages_en.properties additions
productCard.availability=View availability

availability.title=Product Availability
availability.calendar.legend.rented=Rented
availability.calendar.legend.paused=Paused by provider
availability.calendar.legend.available=Available
availability.rents.title=Reservations
availability.rents.empty=No active reservations for this product.
availability.backToListings=Back to my listings

# messages_fr.properties additions
productCard.availability=Voir la disponibilité
availability.title=Disponibilité du produit
availability.calendar.legend.rented=Loué
availability.calendar.legend.paused=Suspendu par le prestataire
availability.calendar.legend.available=Disponible
availability.rents.title=Réservations
availability.rents.empty=Aucune réservation active pour ce produit.
availability.backToListings=Retour à mes annonces
```

### Phase 10 — Tests

#### `RentJpaDaoTest` — add 2 methods

Add constants (reuse `STATS_PRODUCT_ID = 16L` and `POPULATOR_NO_RENT_PRODUCT_ID = 23L` already in the file):

```java
// testFindByProductWhenRentsExistReturnsRents
// Arrange: product 16 has rents 5+6 (PENDING), 7 (APPROVED), 8+24+25 (PAYMENT_ACCEPTED) = 6 total
final Set<RentStatus> statuses = EnumSet.of(RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_ACCEPTED);
// Exercise: findByProduct(STATS_PRODUCT_ID, statuses)
// Assert: size == 6; each has product.id == 16, status in statuses, non-null block, non-null renter

// testFindByProductWhenStatusExcludedReturnsEmpty
// Arrange: product 16 has no REJECTED rents
// Exercise: findByProduct(STATS_PRODUCT_ID, EnumSet.of(REJECTED))
// Assert: result is empty
```

#### `BlockJpaDaoTest` — add 2 methods

Reuse existing constants `POPULATOR_PRODUCT_BLOCK_WITHOUT_RENT_ID = 23L`, `POPULATOR_BLOCK_WITHOUT_RENT_ID = 4L`, `POPULATOR_PRODUCT_ID = 1L`.

```java
// testFindPauseBlocksByProductWhenPauseBlocksExistReturnsThem
// Arrange: product 23 has block 4 with no rent
// Exercise: findPauseBlocksByProduct(POPULATOR_PRODUCT_BLOCK_WITHOUT_RENT_ID)
// Assert: exactly [4L] — compare as list of IDs

// testFindPauseBlocksByProductWhenOnlyRentBlocksExistReturnsEmpty
// Arrange: product 1 has blocks 1,16,17,18 all with rents (PENDING + 3×CANCELLED)
// Exercise: findPauseBlocksByProduct(POPULATOR_PRODUCT_ID)
// Assert: result is empty
```

No new `populator.sql` rows needed — existing data covers both cases.

#### `RentServiceImplTest` — add 1 method

```java
// testFindActiveByProductDelegatesToDaoWithNonTerminalStatuses
// Arrange: mock rentDao.findByProduct(42L, argThat(s -> contains PENDING/APPROVED/... and !contains REJECTED/CANCELLED/...))
//          → returns List.of(mockRent)
// Exercise: rentService.findActiveByProduct(42L)
// Assert: result equals List.of(mockRent)
```

---

## Implementation Order (avoids compilation failures)

1. `RentDao.java` + `BlockDao.java` (contracts first)
2. `RentJpaDao.java` + `BlockJpaDao.java`
3. `RentService.java` + `BlockService.java`
4. `RentServiceImpl.java` + `BlockServiceImpl.java`
5. `ProductAvailabilityController.java`
6. `availability-calendar.tag`
7. `availability.jsp`
8. `rent-status-badge.tag` (fix, needed by availability.jsp sidebar)
9. `product-card.tag` (add menu item)
10. i18n keys (must be present before any JSP render)
11. Tests

---

## Verification

1. Run `mvn test -pl persistence` → new `BlockJpaDaoTest` and `RentJpaDaoTest` tests pass
2. Run `mvn test -pl services` → new `RentServiceImplTest` test passes
3. `cd webapp && mvn jetty:run`
4. Log in as a provider → go to `/my-listings`
5. Open 3-dot menu on a product → "Ver disponibilidad" option appears
6. Click it → navigates to `/products/{id}/availability`
7. Calendar shows current + next month with nav arrows
8. Products with active rents show red cells; provider-paused products show gray cells
9. Sidebar lists rents with renter name, date range, status badge
10. Log in as a different user (renter) → navigate to `/products/{id}/availability` directly → 403 error page
11. Non-existent product ID → 404 error page
