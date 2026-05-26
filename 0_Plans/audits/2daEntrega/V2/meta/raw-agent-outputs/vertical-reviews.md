# Vertical audit — REVIEWS (2daEntrega/V2)

Branch: `main` · Commit: `38f6d5f` · Auditor: vertical-reviews agent

## Scope

- `models/src/main/java/ar/edu/itba/paw/models/Review.java`
- `models/src/main/java/ar/edu/itba/paw/models/ReviewView.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java`
- `service-contracts/.../ReviewService.java`
- `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java`
- `persistence-contracts/.../ReviewDao.java`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java` (legacy)
- `persistence/src/main/resources/db/migration/V17__add_reviews.sql`
- `persistence/src/main/resources/db/migration/V23__remove_redundant_reviews_columns.sql`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`
- `webapp/src/main/webapp/WEB-INF/views/rent/review.jsp`
- `webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp` (review sections)
- `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp` (review sections)
- `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag` (review CTA)
- `webapp/src/main/resources/i18n/messages*.properties` (review keys)
- `persistence/src/test/resources/schema.sql` (reviews table)
- `services/src/test/java/.../ReviewServiceImplTest.java`

## Architectural observation

Three independent definitions of "eligible for review" exist, and **they disagree**:

| Method | Status criteria | block_to check | Renter check |
|---|---|---|---|
| `ReviewJpaDao.findEligibleRentForReview` (DAO) | `PAYMENT_ACCEPTED` only | NONE | yes |
| `ReviewJpaDao.isEligibleForReview` (DAO) | `(PAYMENT_ACCEPTED AND block_to < today)` OR `RETURN_PENDING` OR `RETURNED` | yes (for PAYMENT_ACCEPTED only) | yes |
| `ReviewServiceImpl.createReview` (service write) | `status.isCompleted()` (= `PAYMENT_ACCEPTED` OR `RETURNED`) AND `block_to < today` | yes (always) | yes |
| `RentData.isFinished()` (dashboard CTA badge) | `RETURNED` OR (`PAYMENT_ACCEPTED` AND `block_to < today`) | yes (only for PAYMENT_ACCEPTED) | n/a |

Consequences (real, reachable bugs):

1. A renter in `RETURN_PENDING` sees the review CTA from `isEligibleForReview` (GET `/rents/{rentId}/review` succeeds), fills out the form, submits — and `createReview` rejects with `InvalidRentStateException` because `RentStatus.RETURN_PENDING.isCompleted()` is **false** (it's `ACTIVE`, not `FINISHED`). The user lands on `error/400`.
2. `RentData.isFinished()` returns false for `RETURN_PENDING`, but `isEligibleForReview` returns true. The dashboard ("my-rents") will NOT show the "Leave review" CTA for a renter whose rent is in `RETURN_PENDING`, but the user can still hit `/rents/{rentId}/review` manually and see the form.
3. `findEligibleRentForReview` (the only DAO method named like the service-contract interface, no block_to check, no support for `RETURN_PENDING`/`RETURNED`) is declared in the interface and implemented in the JPA DAO but **not called by anyone in production code**. Dead method, but its existence and divergent criteria mean future devs will read it and pick up the wrong rule.

The V1 dictamen marked this divergence as M3. It is unchanged in V2 (criteria are still incoherent; one of the three is unused dead code).

## HALLAZGOS

---

### C1 [Critical · webapp + services] `AlreadyReviewedException` is unreachable; duplicate review on same rent triggers 500

**Location:**
- `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:95-101`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:66-73` (the JPA save)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java:25` (the wrong-scope handler)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java` (no mapping for `AlreadyReviewedException`)

**Problem:**
```java
try {
    final Review review = reviewDao.save(rentId, rating, comment);
    ...
} catch (DuplicateKeyException e) {
    throw new AlreadyReviewedException();
}
```
- The DAO is **JPA**, not JDBC. `em.persist` + flush on a `UNIQUE (rent_id)` violation throws `javax.persistence.PersistenceException` (or `EntityExistsException`) and Spring translates the underlying `ConstraintViolationException` into `org.springframework.dao.DataIntegrityViolationException`, **not** `DuplicateKeyException`. `DuplicateKeyException` is JDBC-specific (Spring's `JdbcTemplate` translation).
- Therefore the catch never fires.
- Additionally: even if it did, `ProductControllerAdvice` is `@ControllerAdvice(assignableTypes = ProductController.class)` — but the review POST goes through `RentRequestController.submitReview`, so the advice doesn't intercept anything. `GlobalExceptionHandler` has no `@ExceptionHandler(AlreadyReviewedException.class)`. So the exception (if it ever fired) would propagate to the generic `handle500` and the user would see `error/500` instead of the friendly review-error redirect.

**Impact:**
- Reproducible race (two concurrent POSTs from the same renter on the same rent — unlikely but possible) → 500.
- More importantly: the only "documented" path for duplicate review handling is dead. The system has no behavioural contract for "already reviewed" today.

**Remediation:**
1. Catch `org.springframework.dao.DataIntegrityViolationException` (Spring's translation of JPA constraint violation) instead of `DuplicateKeyException`. Or, better, do a pre-check via `reviewDao.findByRentId(rentId).isPresent()` inside the transactional service before calling `save` and throw `AlreadyReviewedException` explicitly — the DB UNIQUE constraint stays as a backstop.
2. Move `AlreadyReviewedException` mapping to `GlobalExceptionHandler` (it is a generic conflict, not Product-specific) with `@ResponseStatus(CONFLICT)` and a view (e.g., the review form re-rendered with a flash) — or at minimum add an explicit handler in `RentRequestController` so the user gets the redirect to `/rents/{rentId}` with a flash.
3. Either delete `ProductControllerAdvice.handleReviewError` (it covers paths that never throw under ProductController) or move it to `RentRequestController` scope.

---

### A1 [High · services + persistence] Eligibility criteria diverge across three methods (M3 still open)

**Location:**
- `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:80-102` (`createReview`)
- `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:104-114` (`isEligibleForReview`, `findEligibleRentForReview`)
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:76-111`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java:50-71`

**Problem:** see "Architectural observation" above. Concrete reachable bug: a renter on a `RETURN_PENDING` rent sees the review CTA on the manage view (`canReview` = `isEligibleForReview` returns true because `r.status = RETURN_PENDING` matches), submits, and the service rejects with `InvalidRentStateException` → 400 page. UI shows "Leave a review" then crashes the submission. Bad UX, but also a data-consistency/correctness bug: either RETURN_PENDING is reviewable or it isn't.

**Impact:** Inconsistent UX. Possible 400 errors triggered by the user following the prompt. Violates `docs/domain-and-layering.md`'s "Single Source of Truth" rule.

**Remediation:** Pick one canonical predicate (recommendation: "renter, rent is finished, block_to before today, no review yet"). Implement it once in `ReviewServiceImpl` (e.g., `isEligibleForReview(userId, rentId)`), and have:
- `createReview` call it as the validation gate.
- `findEligibleRentForReview` either be removed (dead code, see below) or rewritten to use the same predicate.
- `RentData.isFinished` is a derived display flag; align it to the same predicate or document that "finished" in RentData is a UI concept (current rent ended in time) distinct from "reviewable".

---

### A2 [High · service-contracts + persistence + services] `findEligibleRentForReview` is dead code with wrong criteria

**Location:**
- `service-contracts/src/main/java/ar/edu/itba/paw/services/ReviewService.java:25`
- `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:106-108`
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ReviewDao.java:20`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:76-89`

**Problem:** Verified with grep — `findEligibleRentForReview` has zero call sites outside its own declaration in interfaces and the implementation. It's never invoked. AND its criteria are incoherent with the other eligibility methods (only `PAYMENT_ACCEPTED`, no block_to check, doesn't accept `RETURN_PENDING` / `RETURNED`).

**Impact:** Maintenance trap — a future developer will pick this method as the canonical "is this rent reviewable" check and add a bug. Also bloats the test surface (unit tests for an unused method).

**Remediation:** Delete the method from all four files (`ReviewService`, `ReviewServiceImpl`, `ReviewDao`, `ReviewJpaDao`). Also delete any associated test.

---

### A3 [High · persistence] `ReviewJdbcDao.java` is a 166-line commented-out file

**Location:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java`

**Problem:** Entire file is `//`-commented Java code (lines 1-166). Per cátedra anti-pattern: "Tests comentados / archivos basura commiteados — delete them or fix them." This is the JDBC implementation that was superseded by `ReviewJpaDao`, kept around as a `git`-grade museum piece in the working tree. Confuses search results (e.g., `grep -rn findEligibleRentForReview` returns hits in commented code).

**Impact:** Repo hygiene; the corrector flags this category (`docs/anti-patterns.md` → "No hay archivos basura commiteados").

**Remediation:** Delete the file. Git history preserves it.

---

### A4 [High · webapp] `ReviewForm.rentId` is dead state

**Location:** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java:18-27`

**Problem:**
```java
private Long rentId;
public Long getRentId() { ... }
public void setRentId(final Long rentId) { ... }
```
`form.getRentId()` is never read (verified by grep). The POST endpoint takes `rentId` from `@PathVariable`, not from the form. The JSP doesn't bind a hidden input to `rentId`. The field exists, is settable from any request that posts `rentId=N` (Spring binds it because it's a setter), but its value is then ignored. **Plus**: there is no validator that confirms the path's `rentId` belongs to the renter — that check lives in the service via `createReview` (good), but having a dangling settable `rentId` on the form is a code smell that suggests "users can edit which rent the review goes to" — they cannot, because the service uses the path variable, but the form field misleads readers.

**Impact:** Confusing form contract; dead code; minor security-review red flag (settable field that looks like it would influence the target rent).

**Remediation:** Delete `rentId` + getter + setter from `ReviewForm`. The path variable carries that ID.

---

### M1 [Medium · webapp] `RentRequestController` uses `@AuthenticationPrincipal AuthUser` instead of project convention

**Location:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:65, 87, 102, 122, 138, 156, 169, 176`

**Problem:** Per `docs/security.md`: "Controllers MUST NOT depend on AuthUser directly. They receive the domain User via `@ModelAttribute("loggedUser")`." This controller uses `@AuthenticationPrincipal AuthUser authUser` on every method and unwraps with `authUser.getUser().getId()` / `authUser.getUserId()`. Convention drift — `ProductController` does use `@ModelAttribute("loggedUser") User loggedUser`. Inconsistent.

**Impact:** Style / convention violation flagged in `docs/security.md`. Couples this controller to the `webapp.auth` implementation detail.

**Remediation:** Replace `@AuthenticationPrincipal AuthUser` with `@ModelAttribute("loggedUser") final User loggedUser` in all 8 handler methods of `RentRequestController`. Read `loggedUser.getId()` directly.

---

### M2 [Medium · services] `getReviewViewsByProduct` is presentation logic in the service (formats date with a `DateTimeFormatter`)

**Location:**
- `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:59-72`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/ReviewService.java:19`
- `models/src/main/java/ar/edu/itba/paw/models/ReviewView.java`

**Problem:** The service receives a `DateTimeFormatter` parameter and produces a `ReviewView` with a pre-formatted `createdAtFormatted` string. Date formatting is a presentation concern (`docs/domain-and-layering.md` → "Views are only responsible for rendering data already computed by the server; simple UI transformations (formatting, filtering already resolved data)"). The service shouldn't know how dates render — leave that to JSTL `<fmt:formatDate>` or a small view-layer helper. The formatter is built statically in the controller as `dd/MM/yyyy` regardless of the user's locale, so the same date renders identically for `es`, `en`, `fr` users (minor i18n bug too).

**Impact:**
- Architectural: layering violation (controller / service hold a `DateTimeFormatter`).
- I18n: hardcoded `dd/MM/yyyy` for all locales — French users expect `dd/MM/yyyy`, English users typically expect `MM/dd/yyyy` or ISO. Not a blocker, but flagged.

**Remediation:**
- Move the date formatting out of the service. Return `LocalDateTime` in `ReviewView` (or just expose `Review` directly). Format in JSP with `<fmt:formatDate>` or expose a helper.
- If the controller continues to format, derive the formatter from `LocaleContextHolder.getLocale()` so each request gets the locale-appropriate pattern.

---

### M3 [Medium · webapp] `ProductController.productDetail` does not clamp `reviewPage` upper bound

**Location:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:72`

**Problem:** `@RequestParam(value = "page", defaultValue = "1") final int reviewPage` is forwarded straight to `reviewService.getReviewViewsByProduct`. The service clamps `page` to `>= 1` (`Math.max`), but there is no upper-bound clamp. `/products/{id}?page=9999` returns an empty page with `pageNumber=9999, totalPages= small number`, the pagination tag renders weirdly, and the user is not redirected back to a valid page. Per `docs/pagination-and-search.md`: "Page out of range → clamp to nearest valid page (1 or totalPages)."

**Impact:** Bad UX on invalid input; cátedra flagged similar patterns (`pag=999 shows page 7 with empty results instead of clamping or redirecting to 1`).

**Remediation:** Compute `totalPages` first, then clamp `reviewPage = Math.min(Math.max(reviewPage, 1), Math.max(totalPages, 1))`. Or do a `redirect:` to the clamped page so the URL state matches.

---

### M4 [Medium · services + tests] Service tests for pure DAO passthroughs violate `docs/testing.md`

**Location:** `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java:48-118, 218-240`

**Problem:** Per `docs/testing.md` (and cátedra rule): "Si el service solo llama al DAO y nada más, NO se testea. El test del DAO ya cubre el comportamiento."

The following service tests are pure DAO-passthrough tests with no service-level logic:
- `testGetReviewsByProductWhenHasReviewsReturnsPage` — service just calls `reviewDao.findByProductId`.
- `testGetAverageRatingWhenNoReviewsReturnsEmptyOptional` / `WhenReviewsExistReturnsAverageRating` — pure passthrough.
- `testIsEligibleForReviewWhenEligibleReturnsTrue` / `WhenNotEligibleReturnsFalse` — pure passthrough.

The one that **is** legitimate: `testGetReviewsByProductNormalizesPageBelowOneReturnsFirstPage` — it exercises the `Math.max(pageNumber, 1)` clamp, which is real logic.

**Impact:** Bloated test surface, false sense of coverage, will be flagged by `/gp` and the corrector.

**Remediation:** Delete the passthrough tests. Keep `testGetReviewsByProductNormalizesPageBelowOneReturnsFirstPage` and all `createReview*` tests (those exercise real logic).

---

### M5 [Medium · services] `testCreateReviewWhenAlreadyReviewedReturnsException` is testing a code path that cannot occur

**Location:** `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java:188-206`

**Problem:** The test stubs `reviewDao.save(...)` to throw `DuplicateKeyException`, then asserts `AlreadyReviewedException`. In production, the JPA DAO never throws `DuplicateKeyException` (see C1). The test is internally consistent but exercises an impossible scenario; once C1 is fixed, this test will need to mock `DataIntegrityViolationException` or be rewritten around an explicit pre-check.

**Impact:** Test passes today, gives the false impression that the "already reviewed" path is covered. After C1's fix it will need an update.

**Remediation:** Once C1 is fixed, update this test to stub whatever exception the new implementation handles (or, if you switch to a pre-check via `reviewDao.findByRentId`, stub that to return a present `Review` and assert `AlreadyReviewedException`).

---

### V1 [Low/View · views] Slight schema inconsistency for comment column (HSQLDB vs Postgres)

**Location:**
- `persistence/src/main/resources/db/migration/V17__add_reviews.sql:7` → `comment TEXT`
- `persistence/src/test/resources/schema.sql:178` → `comment VARCHAR(2000)`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java:15` → `@Size(max = 500)`

**Problem:** Three different limits in three files. Prod is unlimited (`TEXT`), HSQLDB caps at 2000, form caps at 500. The form is the binding constraint at runtime (the input never reaches the DB above 500), but the schema parity rule (`docs/setup.md`: "Every Flyway migration that changes structure or constraints must also update `persistence/src/test/resources/schema.sql`") is violated.

**Impact:** A test that tries to insert a 1500-char comment would pass on HSQLDB but be silently truncated to 500 by the form in prod. Today no test does so, but the inconsistency is real.

**Remediation:** Pick a canonical limit (recommendation: 500 to match the form), enforce it in:
- A new Flyway migration `ALTER TABLE reviews ALTER COLUMN comment TYPE VARCHAR(500)` (or keep `TEXT` and document the form as the source of truth).
- `schema.sql` matching.
- Form constraint matching.

---

### V2 [Low · views] `aria-label="${review.rating}/5"` and `aria-label="${ratingValue}"` not wrapped in `<c:out>`

**Location:**
- `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:350`
- `webapp/src/main/webapp/WEB-INF/views/rent/review.jsp:102`

**Problem:** Both expressions are numeric (`Review.rating` is `short`, `ratingValue` is `1..5`), so the XSS risk is nil in practice. However, the project convention (`docs/views-and-jsp.md`) is "**Todo** valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`." For consistency, attribute interpolations from server-side values should still go through `fn:escapeXml` or `<c:out>` when the value originates from the DB.

**Impact:** Style consistency only — no real XSS vector for integer ratings constrained `CHECK (rating BETWEEN 1 AND 5)`. The `manage.jsp` review block already uses `fn:escapeXml(ratingAria)` for the same data, demonstrating that the team knows the pattern.

**Remediation:** Either (a) wrap with `fn:escapeXml` to match `manage.jsp`'s style, or (b) leave as-is and document the exception (numeric, range-checked).

---

### I1 [Info · services] No log line on rent transitions in `createReview`

**Location:** `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java:80-102`

**Observation:** The happy path logs at `INFO` (line 97). The four reject paths (`RentNotFoundException`, `ForbiddenException`, `InvalidRentStateException`, `RentPeriodNotEndedException`) throw without a `LOGGER.warn` line. Per `docs/logging.md`: "WARN — Business rules rejected (ownership violation, invalid state transition, validation failure, cooldown hit)."

**Impact:** Operationally, rejected attempts are invisible in the app log (handled later by `GlobalExceptionHandler` at `WARN`, but only for `ForbiddenException` — `RentNotFoundException` falls through to a 404 with no warn). Hard to audit "users trying to review rents they didn't take."

**Remediation:** Add a `LOGGER.warn` line at each reject path with `rentId={}, userId={}` and a short reason. Avoid PII per `docs/logging.md`.

---

## Summary

| ID | Sev | Area | Title |
|----|-----|------|-------|
| C1 | Critical | webapp/services | `AlreadyReviewedException` is unreachable; duplicate review → 500 |
| A1 | High | services/persistence | Eligibility criteria diverge across `createReview`/`isEligibleForReview`/`findEligibleRentForReview` (M3 V1 still open) |
| A2 | High | service-contracts/persistence | `findEligibleRentForReview` is dead code with incoherent criteria |
| A3 | High | persistence | `ReviewJdbcDao.java` is 166 lines of commented-out code in the repo |
| A4 | High | webapp | `ReviewForm.rentId` is a dead settable field |
| M1 | Medium | webapp | `RentRequestController` uses `@AuthenticationPrincipal AuthUser` instead of `@ModelAttribute("loggedUser")` |
| M2 | Medium | services | `getReviewViewsByProduct` formats dates in the service layer with a hardcoded locale-insensitive pattern |
| M3 | Medium | webapp | `productDetail` does not clamp `reviewPage` upper bound |
| M4 | Medium | services/tests | Service tests for pure DAO passthroughs (5 tests) violate `docs/testing.md` |
| M5 | Medium | services/tests | `testCreateReviewWhenAlreadyReviewedReturnsException` exercises an impossible code path (depends on C1) |
| V1 | Low/View | persistence/webapp | `comment` column size inconsistent across V17.sql / test schema.sql / ReviewForm (`TEXT` / `VARCHAR(2000)` / 500) |
| V2 | Low/View | views | Numeric `aria-label` interpolations not wrapped in `<c:out>`/`fn:escapeXml` (cosmetic consistency only) |
| I1 | Info | services | No `WARN` log line on rejected `createReview` paths |

**No findings on:**
- XSS in review content rendering — every `${review.comment}`, `${review.reviewer.name}`, `${reviewView.comment}` etc. is wrapped in `<c:out>`.
- AVG calculation — `findAverageRatingByProductId` correctly uses SQL `AVG(r.rating)` (JPA DAO line 58-62), not Java aggregation. ✓
- Ownership in controllers — controllers delegate to the service, no manual owner-check.
- Form validation — `@Min(1)/@Max(5)/@NotNull` on rating; `@Size(max=500)` on comment.
- i18n keys present in `es` / `en` / `fr` (`reviews.*`, `manage.review.*`, `rentCard.cta.leaveReview`). ✓
- Spring Security routing: `/rents/{rentId}/**` is gated by `rentAccessHandler.canAccessAsParticipant` (good), and the GET review form rechecks renter-only eligibility via the service.
- `assignableTypes` on `ProductControllerAdvice` is consistent with how Spring resolves advice; the bug is that the advice covers the wrong controller for the exceptions it claims to handle.
