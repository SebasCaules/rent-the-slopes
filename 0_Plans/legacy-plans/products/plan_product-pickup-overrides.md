# Plan — Per-product pickup **address** & **availability** overrides

## Context

A provider's **pickup address** (`User.address`) and **availability hours** (`User.availabilityFrom/To`, `LocalTime`) are profile-level fields that are **mandatory before publishing** (`PublishPrerequisite.ADDRESS`/`AVAILABILITY`, see `UserServiceImpl.getMissingPublishPrerequisites`) and are shown to a renter **after** a rent in `rent/manage.jsp` (`RentManageView.providerAddress` / `providerAvailability`, built in `RentServiceImpl.toManageView`). Today every listing inherits these profile values — a provider with gear stored in two different places, or available at different hours per item, cannot express that.

This feature lets a provider **optionally** set a listing-specific pickup **address** and **availability range** when publishing / editing / replicating. Confirmed decisions:

- **"location" = pickup address** (`User.address`), *not* the ski resort `Location` (which is already chosen per-product via `locationId` and is unrelated here).
- **Independent overrides** — address and availability are each optional and independent; either can be set without the other.
- **`null` in DB = inherit the profile default** (live-follow, *not* a snapshot). The profile defaults stay mandatory before publishing, so a fallback value always exists.
- **Rework the availability UI into one clean shared component** (custom 12h AM/PM, **no** slot-machine drum) and use it in **both** the profile page and the product form.

Intended outcome: a provider can leave the new fields blank (listing uses profile defaults, exactly as today) or fill them (listing shows its own pickup point/hours to renters), and the profile's confusing time-wheel is replaced by a clearer reusable picker.

---

## Data model & semantics

Three nullable columns added to `products`: `pickup_address VARCHAR(200)`, `availability_from TIME`, `availability_to TIME`. `null` ⇒ inherit from `provider`. The **fallback resolution is a business rule → lives in the service layer** (never in the model getter, never in the JSP, never in the controller).

The publish gate is **unchanged**: profile ADDRESS/AVAILABILITY/CBU remain required. Overrides are purely additive.

---

## Implementation phases

### Phase 1 — Schema (PostgreSQL migration + HSQLDB parity)

- **New** `persistence/src/main/resources/db/migration/V36__product_pickup_overrides.sql` (next number — latest is V35):
  ```sql
  ALTER TABLE products ADD COLUMN pickup_address    VARCHAR(200);
  ALTER TABLE products ADD COLUMN availability_from TIME;
  ALTER TABLE products ADD COLUMN availability_to   TIME;
  ```
- **Edit** `persistence/src/test/resources/schema.sql` — add the same three nullable columns to the `products` table (keep HSQLDB-compatible types: `VARCHAR(200)`, `TIME`). Required for `hbm2ddl.auto=validate` and the test schema to match.
- `persistence/src/test/resources/populator.sql` — existing product rows stay valid (all three nullable). **Add at least one fixture product that has overrides set** (non-null pickup_address + availability_from/to) so persistence read tests can assert the override path, and keep one with all three NULL for the inherit path.

### Phase 2 — `models/Product.java`

- Add three fields with JPA mappings mirroring the column names:
  - `@Column(name = "pickup_address", length = 200) private String pickupAddress;`
  - `@Column(name = "availability_from") private LocalTime availabilityFrom;`
  - `@Column(name = "availability_to") private LocalTime availabilityTo;` (`import java.time.LocalTime`)
- Extend the full-hydration constructor (currently 15 args, `Product.java:99`) to accept the three new values (place them logically, e.g. right after `status`). Update the one caller: `ProductJpaDao.createProduct`.
- Add getters `getPickupAddress()`, `getAvailabilityFrom()`, `getAvailabilityTo()`. **No fallback logic in these getters** (raw override values only). No setters needed (create goes through the constructor; update goes through a JPQL `UPDATE`).

### Phase 3 — Persistence (`ProductDao` + `ProductJpaDao`)

- `persistence-contracts/.../ProductDao.java`: add `String pickupAddress, LocalTime availabilityFrom, LocalTime availabilityTo` to both `createProduct(...)` and `updateProduct(...)`.
- `persistence/.../ProductJpaDao.java`:
  - `createProduct` — pass the three values into the extended `Product` constructor.
  - `updateProduct` — add `p.pickupAddress = :pickupAddress, p.availabilityFrom = :availabilityFrom, p.availabilityTo = :availabilityTo` to the existing JPQL `UPDATE` + bind the params.
- `ProductJdbcDao` is fully commented-out/deprecated — leave untouched.

### Phase 4 — Service layer

- `service-contracts/.../ProductService.java`: add the three params to `createProduct`, `updateProduct`, `replicateProduct`.
- `services/.../ProductServiceImpl.java`:
  - `createProduct` (`:222`) — forward to `productDao.createProduct(...)` (`:232`).
  - `updateProduct` (`:248`) — forward to `productDao.updateProduct(...)` (`:260`).
  - `replicateProduct` (`:692`) — pass the three values through to the internal `createProduct` call (the controller supplies them from the replicate form, which was prefilled from the source product's **override columns** — preserving inherit semantics).
  - Keep `@Transactional` (writes) / no re-validation of the range (form already validated it).
- **Fallback resolution (the business rule) — single source of truth in `ProductService`:**
  - New tiny immutable DTO `service-contracts/.../dto/PickupDetails.java` — `address`, `availabilityFrom`, `availabilityTo` (data carrier only, no logic).
  - New `ProductService.resolveEffectivePickupDetails(Product product)` → returns override value when non-null, else the `product.getProvider()` default, per field independently. (Takes the already-loaded aggregate to avoid a redundant query; `provider` is reachable inside the read transaction.)
- `services/.../RentServiceImpl.java` `toManageView` (`~:522`): replace the direct `provider.getAddress()` / `provider.getAvailabilityFrom()/To()` reads with `productService.resolveEffectivePickupDetails(product)`. Keep the `MANAGE_TIME_FMT` formatting here (view-formatting stays in the view-builder; only the *which-value-wins* rule moves to `ProductService`). `RentManageView`/`rent/manage.jsp` need **no** structural change — the strings now carry the effective pickup point/hours.

> **🎓 Learn-by-Doing candidate (during implementation):** `resolveEffectivePickupDetails` is a clean, self-contained business rule — a good place for the human to write the per-field fallback + its service test (override-present, override-null-inherit). I'll stage a `TODO(human)` there when we reach Phase 4 in `/implementation`.

### Phase 5 — Forms & validation (the trickiest layer — design validated against the codebase)

Goal: one shared availability form-object reused by the profile (required) and the product form (optional/all-or-nothing), decoupled from any concrete form via a contract interface (the project's `PasswordsMatching`/`DateRange` pattern). Confirmed: `PublishGroup`/`EditGroup` both `extends Default`, so un-grouped constraints fire under `@Validated(PublishGroup/EditGroup)`.

- **New** `webapp/.../form/AvailabilityRangeForm.java` — extract from today's `UpdateAvailabilityForm`: the 6 fields (`hourFrom/minuteFrom/periodFrom`, `hourTo/minuteTo/periodTo`) **with `@Min/@Max/@Pattern` but NO field-level `@NotNull`** (presence is enforced by the class validator's `required` flag, otherwise the optional product usage could never be blank), plus all the conversion helpers moved verbatim (`toLocalTimeFrom/To`, `fromLocalTimes`, `populateDefaultsFor`, `isUntouched`) and new `isAllPresent()`. Implements `HasAvailabilityRange`. Add `getOverrideFrom()/getOverrideTo()` returning `isAllPresent() ? toLocalTime…() : null` (so controllers get a clean null for "no override").
- **New** `webapp/.../validation/HasAvailabilityRange.java` — contract interface (`getRangeFrom()`, `getRangeTo()`, `isComplete()`, `isEmpty()`, `getRangeErrorField()`), mirroring `webapp/.../validation/DateRange.java`.
- **Edit** `webapp/.../validation/annotations/AvailabilityRange.java` — add `boolean required() default false;`.
- **Rewrite** `webapp/.../validation/validators/AvailabilityRangeValidator.java` to validate `HasAvailabilityRange`:
  - empty + `required` → invalid (`{validation.availability.required}`)
  - empty + `!required` → valid (inherit)
  - partial (some-but-not-all set) → invalid (`{validation.availability.incomplete}`)
  - complete + `from < to` → valid; else invalid (existing `{validation.availability.range.invalid}`)
  - bind every violation to `getRangeErrorField()` ("hourTo") via `addPropertyNode` so it renders next to the To input (Bean Validation prepends the cascade path → `availability.hourTo` on the product form automatically, like `specialPrices[i].priceTo` today).
- **Two thin subclasses fix `required` at compile time** (cleaner than runtime flags/groups):
  - Profile: keep the name `UpdateAvailabilityForm extends AvailabilityRangeForm` annotated `@AvailabilityRange(required = true)` — minimizes churn (`ProfileController` + `profile/index.jsp` `modelAttribute="updateAvailabilityForm"` keep working; `toLocalTimeFrom/To`, `populateDefaultsFor`, `isUntouched` are inherited). May re-add `@NotNull` **only on this subclass** if per-field required markers are desired — never on the base.
  - Product: `OptionalAvailabilityForm extends AvailabilityRangeForm` annotated `@AvailabilityRange(required = false)`.
- **Edit** `webapp/.../form/PublishProductForm.java`:
  - `@Valid private OptionalAvailabilityForm availability = new OptionalAvailabilityForm();` (+ getter/setter; field-initialized so nested binding `path="availability.*"` works on a fresh GET).
  - `@Size(max = 200) private String pickupAddress = "";` (+ getter/setter; no `@NotBlank` → blank = inherit, independent of availability).
  - `EditProductForm extends PublishProductForm` inherits both.
- **Edit** `webapp/.../controller/BaseProductFormController.buildFormFromProduct` — prefill from the product's **override columns**: `pickupAddress` from `product.getPickupAddress()` (or `""`), and seed `availability` via `AvailabilityRangeForm.fromLocalTimes(product.getAvailabilityFrom(), product.getAvailabilityTo())` **only when at least one is non-null**. **Do NOT call `populateDefaultsFor`** here — an empty override must render empty (the product asymmetry vs the profile, which *does* default to 9AM→6PM).
- **Edit** controllers `PublishProductController.createProduct` / `EditProductController` / `ReplicateProductController` — pass `form.getPickupAddress()` normalized to null-if-blank, and `form.getAvailability().getOverrideFrom()/getOverrideTo()` (null when no override) as the three new trailing service args.

### Phase 6 — Views: reworked shared picker + pickup section (custom 12h AM/PM, no drum)

- **New** tag `webapp/.../WEB-INF/tags/availability-range-picker.tag` — accepts a `pathPrefix` attr (`""` for profile, `"availability."` for product) and renders, per from/to group: an **hour `<form:select>` (1–12)**, **minute `<form:select>` (00–59)**, and an **AM/PM segmented toggle** (styled `<form:select>` or `<form:radiobuttons>`), using design-system select styling (reuse `.publish-select` look). No hidden duplicate selects, no drag/drum JS, no slot-machine animation. Renders `<form:errors path="${pathPrefix}hourTo"/>` for the consolidated range error.
- **New** tag `webapp/.../WEB-INF/tags/pickup-override-section.tag` (used by all three product forms) — a `<paw:form-section>` titled "Pickup details for this listing" containing:
  - a hint showing the provider's current profile default (`${loggedUser.address}` + formatted hours) and copy "leave blank to use your profile default";
  - the optional address override via existing `<paw:text-input path="pickupAddress" …>`;
  - the optional availability override via `<paw:availability-range-picker pathPrefix="availability."/>`.
- **Edit** `publish/publishProduct.jsp`, `edit/editProduct.jsp`, `replicate/replicateProduct.jsp` — include `<paw:pickup-override-section …/>` after `<paw:product-details-fields …>`.
- **Rework profile** `profile/index.jsp` availability section — replace the ~140 lines of drum markup with `<paw:availability-range-picker/>` (no prefix) inside the existing inline-form/edit-toggle wrapper. **Remove** the inline drum `<script>` block in that JSP and the now-dead `.profile-tw-*` / `.profile-time-wheel` / `.profile-time-range` rules in `webapp/css/profile.css`; add lean styles for the new picker (in CSS files only — **no `<style>` in JSP**, no `!important`). The address section already uses a plain text input — leave it, or lightly align its styling with the new section.
- Run the reworked component through `/design` or `/enhance` for visual polish + dark-mode/responsive check (respecting PAW JSP rules).

### Phase 7 — i18n (es default + en + **fr**)

Add to `messages.properties`, `messages_en.properties`, `messages_fr.properties` (and keep `messages_es.properties` present): pickup-section title/description, address-override label + "use profile default" hint, availability-override label/hint, and the two new validation keys `validation.availability.required`, `validation.availability.incomplete` (reuse existing `validation.availability.range.invalid`). No hardcoded UI strings; `aria-label`/`title` also via `<spring:message>`.

### Phase 8 — Tests

- **Persistence** (`ProductJpaDaoTest`): `createProduct` test must assert **all** persisted columns including the three new ones (`JdbcTestUtils.countRowsInTableWhere`), plus a test creating with overrides null. `updateProduct` test asserts the new columns updated. Use `em.flush()` before asserts (JPA first-level cache). Read fixtures come from `populator.sql` only.
- **Service** (`ProductServiceImplTest`): update existing create/update/replicate stubs for the new params; add tests for `resolveEffectivePickupDetails` (override-present → returns override; override-null → returns provider default; mixed per-field). `RentServiceImplTest` `toManageView`: effective values reflect override when set, provider when null. **No `Mockito.verify`/`spy`** — assert return values.
- Confirm validator behavior is covered (incomplete/required/range) at least via a form-level test if the project unit-tests validators; otherwise document the truth table.

---

## Reuse (don't reinvent)

- Validator decoupling pattern: `webapp/.../validation/DateRange.java` + `DateRangeValidator.java`; password pattern `PasswordsMatching`.
- Conversion helpers already written in `UpdateAvailabilityForm` (`toLocalTime*`, `fromLocalTimes`, `populateDefaultsFor`) — move, don't rewrite.
- Form tags `text-input.tag`, `form-section.tag`, `dropdown.tag`; select styling `.publish-select`.
- Pickup data path to renter already exists end-to-end: `RentServiceImpl.toManageView` → `RentManageView` → `rent/manage.jsp` — only the *source* of the values changes.

## Out of scope

- Showing the override on the public `detail.jsp` or owner `my-listings` (address/availability stay renter-visible post-rent, as today).
- Touching the publish gate / prerequisites (profile defaults stay mandatory).
- The resort `Location` selector (already per-product, unrelated).

---

## Verification

1. **Build & tests:** from project root `mvn clean package`; targeted `mvn test -pl persistence -Dtest=ProductJpaDaoTest`, `mvn test -pl services -Dtest=ProductServiceImplTest,RentServiceImplTest`.
2. **Schema parity:** confirm app boots with `hbm2ddl.auto=validate` (HSQLDB schema matches the new columns) — `cd webapp && mvn jetty:run`.
3. **Manual (localhost only — never the deployed URL):**
   - Publish a listing leaving pickup fields blank → rent it from another account → `rent/manage` shows the **profile** address/hours.
   - Edit the listing, set a custom address + availability (e.g. 8:00 AM → 11:30 AM) → re-open manage → shows the **override**; reopen edit → fields show the saved override (not 9–6 defaults).
   - Submit a **partial** availability (hour only) → form re-renders with the incomplete error next to the To input; submit `to ≤ from` → range error.
   - Replicate the listing → override is carried over; clearing it falls back to profile.
   - Profile page: the reworked picker sets/saves availability correctly (parity with old behavior), and the publish gate still flags a missing profile availability/address.
4. **`/good-practice` (`/gp`)** + **`/i18n`** + **`/xss`** before closing: no business logic in controllers/JSP, no missing `<c:out>`/`<spring:message>`, es/en/fr in sync, no `Mockito.verify`.

## Risk / cátedra notes

- Keep the fallback rule only in `ProductService` (single source of truth) — not duplicated in JSP/controller/model getter.
- Field-level `@NotNull` must **not** live on the shared `AvailabilityRangeForm` base (would break the optional product usage).
- Nested `@Valid` cascade on `availability` is mandatory or the class validator never runs.
- `@Async` is not involved; no lazy-init across threads. `resolveEffectivePickupDetails` runs in the existing read transaction.
- Schema change touches both `db/migration/V36…` **and** test `schema.sql` (parity rule).