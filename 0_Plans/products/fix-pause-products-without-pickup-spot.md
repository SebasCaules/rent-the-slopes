# Plan — Pause spot-less products, fix the misleading 409, and add a "set up your pickup spot" email

## Context

The pickup-spot feature models a provider's catalog of pickup spots (`user_delivery_spots` / `PickupSpot`) and which spots each product offers (`delivery_spots_per_product` / `ProductPickupSpot`). A product is rentable only if it offers **≥1 active spot** (`ProductPickupSpot.active = true AND PickupSpot.active = true`, see `ProductPickupSpotJpaDao.findActiveSpotsByProductId`).

**The bug:** legacy products published before the feature can be `status = ACTIVE` while offering **zero** active pickup spots. V48 only seeded spots for complete-profile providers; V49's backfill only assigned a spot when the provider had one. So those products show in the catalog but **cannot be rented** — `RentServiceImpl.createRent` (`services/.../RentServiceImpl.java:130-132`) throws `ConflictException`, which `GlobalExceptionHandler.handleConflict` maps to `error/409.jsp`, whose static text is **"¡Operación ya realizada!"** — wrong, and shared by ~39 unrelated conflict scenarios.

**Goal (3 parts, all decisions confirmed with the user):**
1. **Fix the 409 message** — neutralize the shared generic 409 page *and* add a dedicated "this product has no pickup spot" message.
2. **Migration to pause spot-less products** + keep them paused until the provider sets up a pickup spot — **manual reactivation with a service guard, no new DB column**.
3. **Compose a notification email** (template + `EmailService` method + i18n es/en/fr) cloning the existing house style — **trigger wired by the user, not built here**.

Key facts that make "no column" work cleanly:
- `userHasAnyProduct` → `existsByProviderNotDeleted` counts PAUSED products, so the onboarding wall (`PickupSpotOnboardingPolicy.requiresOnboarding`) **keeps triggering** after the migration — providers won't get locked out.
- `createFirstPickupSpotWithBackfill` (`ProductServiceImpl.java:758-772`) already backfills the new spot onto every non-deleted publication. After the provider sets up their spot, paused products gain a spot; they then reactivate manually and the guard lets them through.

---

## Part 1 — Fix the 409 message (neutralize generic + dedicated pickup-spot message)

### New exception
- Add `MissingPickupSpotException extends ConflictException` in
  `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/MissingPickupSpotException.java`
  (mirror `DuplicatePickupSpotException` — a `ConflictException` subclass so it still defaults to 409).

### Throw it at the two real "no pickup spot" sites
- `services/.../RentServiceImpl.java:132` — change `throw new ConflictException("Product " + productId + " has no active pickup spot…")` → `throw new MissingPickupSpotException(...)`. Keep the `LOGGER.warn` line.
- The new resume guard in Part 2 also throws `MissingPickupSpotException`.

### GlobalExceptionHandler
`webapp/.../controller/GlobalExceptionHandler.java` — add a handler **before/independent of** `handleConflict` (Spring picks the most specific type):
```java
@ExceptionHandler(MissingPickupSpotException.class)
@ResponseStatus(HttpStatus.CONFLICT)
public ModelAndView handleMissingPickupSpot(final MissingPickupSpotException ex) {
    LOGGER.warn("Conflict (missing pickup spot): {}", ex.getMessage());
    final ModelAndView mav = new ModelAndView("error/409");
    mav.addObject("pickupSpotConflict", true);   // flag the dedicated message
    return mav;
}
```
Leave `handleConflict` returning the generic `error/409` (no flag).

### 409 view — branch on the flag (one JSP, no duplicate page)
`webapp/.../WEB-INF/views/error/409.jsp` — resolve `heading`/`description`/`pageTitle` via `<c:choose>` on `${pickupSpotConflict}`: when set, use the new `error.409.pickupSpot.*` keys; otherwise the existing `error.409.*` keys. Markup/icon stay as-is.

### i18n — `messages.properties` (es), `messages_en.properties`, `messages_fr.properties`
- **Neutralize** the generic keys (they currently lie for ~39 conflict scenarios). Representative es:
  - `error.409.pageTitle=Operación en conflicto — Rent The Slopes`
  - `error.409.heading=No se pudo completar la operación`
  - `error.409.description=La acción no puede completarse porque entra en conflicto con el estado actual del recurso. Revisá e intentá nuevamente.`
- **Add** dedicated keys (audience-neutral — covers renter-on-reserve and provider-on-reactivate):
  - `error.409.pickupSpot.pageTitle=Falta un punto de entrega — Rent The Slopes`
  - `error.409.pickupSpot.heading=Falta un punto de entrega`
  - `error.409.pickupSpot.description=Esta publicación no tiene un punto de entrega configurado. Mientras no tenga uno, no puede reservarse ni reactivarse.`
  - `error.409.pickupSpot.goHome` (reuse `error.409.goHome` if identical)
- Mirror both blocks in `messages_en.properties` and `messages_fr.properties` (`messages_es.properties` stays inheriting).

---

## Part 2 — Migration to pause + resume guard (no column)

### Flyway migration `V56__pause_products_without_pickup_spot.sql`
`persistence/src/main/resources/db/migration/V56__pause_products_without_pickup_spot.sql` — **data-only** (like V54/V55), so **no `schema.sql` change**. Condition mirrors `findActiveSpotsByProductId` exactly:
```sql
-- Legacy products can be ACTIVE while offering zero active pickup spots (V48 seeded spots only for
-- complete-profile providers; V49 backfilled only when the provider had one). They show in the catalog
-- but cannot be rented, so pause them until the provider sets up a pickup spot. The provider reactivates
-- from Mis publicaciones; ProductServiceImpl.updateStatus refuses to reactivate while still spot-less.
-- Data-only (no structural edit) → the HSQLDB test schema.sql needs no update. Forward-only; never edit.
UPDATE products p SET status = 'PAUSED'
WHERE p.status = 'ACTIVE'
  AND NOT EXISTS (
    SELECT 1 FROM delivery_spots_per_product dspp
    JOIN user_delivery_spots uds ON uds.id = dspp.delivery_spot_id
    WHERE dspp.product_id = p.id AND dspp.active = TRUE AND uds.active = TRUE
  );
```
(Only `ACTIVE` is touched — `DELETED`/`UNDER_REVIEW`/`PENDING_LOCATION` are left alone. New/edited products always have ≥1 spot via `@AtLeastOnePickupSpot`, so only legacy rows match.)

### Resume guard — `ProductServiceImpl.updateStatus` (`services/.../ProductServiceImpl.java:488-512`)
`ProductPickupSpotService` is **already injected** (used by `assignPickupSpots`). After loading the product, before `productDao.updateStatus(...)`:
```java
if (status == ProductStatus.ACTIVE
        && productPickupSpotService.findOfferedByProductId(productId).isEmpty()) {
    LOGGER.warn("Resume rejected productId={} providerId={} reason=no-pickup-spot", productId, providerId);
    throw new MissingPickupSpotException(
            "Product " + productId + " has no pickup spot and cannot be reactivated");
}
```
Uses the same `findOfferedByProductId` the rent guard uses → single source of truth for "rentable/activable".

**Scope note:** the guard goes only on the provider path (`updateStatus`, called by `EditProductController` `/products/{id}/status`). Admin paths (`adminForceResume`) are left unguarded — admin override, and moderation only touches normal (spot-bearing) products.

### Provider recovery flow (already works, no new code)
Email → provider logs in → onboarding wall intercepts (still triggers; counts PAUSED) → sets up pickup spot → `createFirstPickupSpotWithBackfill` attaches it to their listings → provider reactivates from *Mis publicaciones* → guard passes (spot now exists). Providers who already have a catalog spot but a specific spot-less product fix it via the product edit form (`@AtLeastOnePickupSpot`), then reactivate.

---

## Part 3 — Notification email (machinery only; trigger left to the user)

Clone the `sendProductPausedByAdmin` pattern end-to-end. Count-free body so triggering is trivial (one call per affected provider).

### Interface — `service-contracts/.../EmailService.java` (near the other `sendProduct*` decls, ~line 78)
```java
/** Notifies a provider that one or more of their publications were paused for lacking a pickup spot. */
Boolean sendPickupSpotPendingNotice(Long providerId, Locale locale);
```

### Impl — `services/.../EmailServiceImpl.java`
- Add field `private final String pickupSpotPendingNoticeTemplate;` + constructor `loadTemplate("pickup-spot-pending-notice.html")`.
- Add `@Async @Override` method cloning `sendProductPausedByAdmin` (`:1274-1307`): resolve provider via `findUserById`, enabled-guard, `LocaleUtils.orDefault(locale)`, `listingsUrl = baseUrl + "/my-listings"`, token replacements (`{LANG}`,`{T_TITLE}`,`{T_GREETING}`,`{T_BODY}`,`{T_NEXT_STEPS}`,`{T_CTA}`,`{T_COPYRIGHT}`,`{LISTINGS_URL}`), `send(...)` with subject key. Same two `catch` blocks.

### Template — `services/src/main/resources/email-templates/pickup-spot-pending-notice.html`
Clone `product-paused-by-admin.html` (same Outlook-safe 600px table, Manrope, footer). Use an **action-needed** accent (teal→blue, e.g. the `#0e7490→#2563eb` already used for the CTA) and the `Rent The Slopes` eyebrow. Same token set.

### i18n — es/en/fr (reuse `email.footer.copyright`)
es (representative):
```
email.pickup-spot-pending.subject=Configurá tu punto de entrega para reactivar tus publicaciones
email.pickup-spot-pending.title=Tenés un trabajo pendiente
email.pickup-spot-pending.greeting=Hola <strong>{0}</strong>,
email.pickup-spot-pending.body=Una o más de tus publicaciones fueron pausadas porque no tienen un punto de entrega configurado, así que dejaron de aparecer en el catálogo.
email.pickup-spot-pending.next-steps=Configurá tu punto de entrega y reactivá tus publicaciones desde "Mis publicaciones".
email.pickup-spot-pending.cta=Ir a mis publicaciones
```
Mirror in `messages_en.properties` / `messages_fr.properties`.

### Triggering (documented, not built)
The user calls `emailService.sendPickupSpotPendingNotice(providerId, LocaleUtils.fromLanguageTag(provider.getPreferredLanguage()))` from wherever they choose (admin endpoint / one-shot job). It is `@Async` and safe to fire per affected provider.

---

## Tests

- **`services` (Mockito) — `ProductServiceImplTest`:** add the resume guard cases —
  `testUpdateStatusWhenResumeWithoutPickupSpotThrowsMissingPickupSpotException` (stub `productPickupSpotService.findOfferedByProductId` → empty, assert `assertThrows`) and `…WhenResumeWithPickupSpotSucceeds` (stub → non-empty). Update any existing `updateStatus`→ACTIVE test to stub `findOfferedByProductId` (STRICT_STUBS).
- **Email:** only add a test if `EmailServiceImplTest` already exists (mirror an existing `sendProduct*` test); otherwise skip — consistent with the current codebase, and the method is a pure mapping clone.
- **Migration:** data-only, no DAO method added → no persistence test. The rent/resume guards (the behavioral contract) are covered by the service test above and the existing rent-no-spot path.

---

## Verification

1. `mvn clean compile` then `mvn test` (esp. `-pl services`) — guard tests pass, existing pass.
2. Run the app (`cd webapp && mvn jetty:run`). Apply V56 against a DB that has a legacy spot-less ACTIVE product (or craft one: ACTIVE product with no active `delivery_spots_per_product` row). Confirm it flips to PAUSED and disappears from the catalog.
3. As the renter, hitting the old rent path (or any `MissingPickupSpotException`) shows the **dedicated** "Falta un punto de entrega" 409 page; trigger any other conflict (e.g. reserve already-booked dates) → the **neutral** generic 409 page.
4. As the provider of a paused spot-less product: try to reactivate from *Mis publicaciones* → blocked with the pickup-spot 409. Set up a pickup spot (onboarding wall) → reactivate succeeds; product returns to the catalog.
5. Email: call `sendPickupSpotPendingNotice` (temporary harness or `EmailServiceImplTest`); confirm the rendered HTML matches house style in es/en/fr.

## Housekeeping
- Register this plan in `0_Plans/CATALOG.md` (products section) during implementation.
- French translations are mandatory (3 locales) for every new key.