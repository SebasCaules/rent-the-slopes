# Horizontal Audit — Services Layer
**Audit:** 2daEntrega/V2 · branch `main` · commit `38f6d5f`
**Scope:** `service-contracts/src/main/java/`, `services/src/main/java/`, DTOs, exceptions.

---

## Inventory

### Service implementations (18 files)
`AdminActionServiceImpl`, `AdminBootstrap`, `BlockServiceImpl`, `EmailServiceImpl`, `EmailVerificationServiceImpl`, `FavoriteServiceImpl`, `ImageServiceImpl`, `LocationServiceImpl`, `PasswordResetServiceImpl`, `PriceServiceImpl`, `ProductImageServiceImpl`, `ProductServiceImpl`, `ProductStatisticsServiceImpl`, `ProductViewServiceImpl`, `RentServiceImpl`, `ReportServiceImpl`, `ReviewServiceImpl`, `UserServiceImpl`.

### DAO injection map (1 DAO per service — clean)
| Service | DAO injected | Other services injected |
|---|---|---|
| `ReportServiceImpl` | `ReportDao` | `ProductService, UserService, AdminActionService, EmailService, MessageSource` |
| `LocationServiceImpl` | `LocationDao` | `ProductService, EmailService, UserService` |
| `ImageServiceImpl` | `ImageDao` | — |
| `ReviewServiceImpl` | `ReviewDao` | `RentService` |
| `BlockServiceImpl` | `BlockDao` | `ProductService` |
| `AdminActionServiceImpl` | `AdminActionDao` | — |
| `ProductImageServiceImpl` | `ProductImageDao` | `ImageService` |
| `ProductViewServiceImpl` | `ProductViewDao` | — |
| `FavoriteServiceImpl` | `FavoriteDao` | `ProductService` |
| `RentServiceImpl` | `RentDao` | `BlockService, ProductService, UserService, ImageService, EmailService` |
| `UserServiceImpl` | `UserDao` | `ImageService, EmailService, AdminActionService, PasswordEncoder` |
| `ProductServiceImpl` | `ProductDao` | `PriceService, ProductImageService, UserService, EmailService, AdminActionService, ProductViewService` |
| `PriceServiceImpl` | `PriceDao` | — |
| `EmailServiceImpl` | none | `UserService` (`@Lazy`) |
| `ProductStatisticsServiceImpl` | none | `ProductService, RentService, ProductViewService, ReviewService, PriceService` |
| `EmailVerificationServiceImpl` | none | `UserService, EmailService` |
| `PasswordResetServiceImpl` | none | `UserService, EmailService` |

No cross-DAO injection violations. Pure service-aggregator pattern.

---

## Findings

### CRITICAL — `@ResponseStatus` on `ResourceNotFoundException` and `ForbiddenException` (violates docs/architecture.md)

**File:** `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java:6`
**File:** `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java:6`

Both classes are annotated with `@ResponseStatus(HttpStatus.NOT_FOUND)` / `@ResponseStatus(HttpStatus.FORBIDDEN)`. `docs/architecture.md` (ControllerAdvice pair section) is explicit:

> `ResourceNotFoundException` and `ForbiddenException` live in `service-contracts` … They are plain `RuntimeException`s — the HTTP mapping lives in `GlobalExceptionHandler`, **not** as `@ResponseStatus` on the exception class.

Consequences:
- Couples `service-contracts` to `org.springframework.http`/`org.springframework.web` — a contract module that is supposed to be Spring-MVC-agnostic. This bleeds web-tier dependency into a non-web module.
- Two mapping mechanisms compete. `@ResponseStatus` short-circuits before `GlobalExceptionHandler.handleResourceNotFound` runs, so the team’s declared "single source of truth" never executes for these two cases. Adding a custom error view, MDC, or response body in the handler will silently no-op.
- Asymmetry with the other 11 exceptions (`ConflictException`, `InvalidRentStateException`, etc.) which are correctly plain — invites further drift.

**Fix:** delete the two `@ResponseStatus` annotations and rely on `GlobalExceptionHandler`.

Severity: **C** (corrector explicitly flags this in `docs/architecture.md`).

---

### CRITICAL — `EmailServiceImpl` — `@Async` methods with no method-level try/catch (silent SMTP failures before `send()`)

**File:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java` lines 125-700 (every `@Async` method except those listed at 768, 868, 894, 918, 948, 980, 1010, 1038).

`EmailServiceImpl` centralises the `try { mailSender.send }/catch (RuntimeException) LOGGER.error` inside the private `send()` helper (lines 1105-1112). That successfully captures SMTP send failures.

But the heavy lifting **before** `send()` runs unguarded:
- `payload.getRenter()`, `payload.getProvider()` — NPE if payload is malformed.
- `requireText(...)` — throws `InvalidEmailException` (extends `RuntimeException`) when fields are null/blank.
- `validateDateFormat(...)` — throws `InvalidEmailException` on bad date.
- `tStatic(...)` / `messageSource.getMessage(...)` — throws `NoSuchMessageException` when an i18n key is missing.

All of these run inside `@Async public void send*(...)`. The `@Async` boundary swallows the exception silently. The only methods that wrap the whole body in `try { ... } catch (final RuntimeException e) { LOGGER.error(...) }` are: `sendAdminInvite`, `sendLocationApproved`, `sendLocationRejected`, `sendReportReceived`, `sendReportSubmittedAdminAlert`, `sendReportResolvedAdminBroadcast`, `sendReportReviewedToReporter`, `sendProductModeratedToProvider` (lines 773, 868, 894, 918, 948, 980, 1010, 1038).

The 18 rent/payment/reminder/admin-product/verification/reset methods do **not** have the wrapper. A typo in a `messages_*.properties` key for a new email type, a stale `RentEmailPayload`, or any unexpected runtime exception vanishes silently.

`docs/architecture.md` (Async + ThreadLocal section) and `docs/logging.md` (Async methods section) are explicit: every `@Async` method must wrap risky work in `try/catch (RuntimeException) + LOGGER.error`. Half-coverage is inconsistent.

**Fix:** wrap every `@Async` body in `try { ... } catch (final RuntimeException e) { LOGGER.error("send failed type=... to={}", recipient, e); }`. The directive applies to the **whole body**, not just the SMTP call.

Severity: **C**. Documented anti-pattern.

---

### HIGH — `ProductStatisticsServiceImpl` hardcoded UI labels (i18n violation)

**File:** `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java:167-170`

```java
cumulativeDash = addSlice(slices, "Activas",    pending,  total, circumference, cumulativeDash, "doughnut-slice--active");
cumulativeDash = addSlice(slices, "Finalizadas", approved, total, circumference, cumulativeDash, "doughnut-slice--finished");
cumulativeDash = addSlice(slices, "Expiradas",  expired,  total, circumference, cumulativeDash, "doughnut-slice--expired");
                 addSlice(slices, "Rechazadas", rejected, total, circumference, cumulativeDash, "doughnut-slice--rejected");
```

Labels are stored as Spanish literals in `DoughnutSlice.label` and travel all the way to the JSP. Three concrete violations:

1. **i18n** — `docs/views-and-jsp.md` says "todos los textos visibles van por `MessageSource`". These labels are visible UI text from the service.
2. **Service produces presentation content** — `docs/domain-and-layering.md` says services do not produce display text.
3. **Magic strings** — `docs/guidelines.md` says enum or `private static final` constants only. The same labels appear nowhere else but the catch is they’re tied to `RentDashboardCategory.ACTIVE/FINISHED/EXPIRED/REJECTED`, so they should resolve via i18n keys (e.g. `rent.dashboard.category.active`).

**Fix:** the service emits a stable enum key (`RentDashboardCategory.name()` or a `kind` field), the JSP resolves through `<spring:message>`.

Severity: **A**.

---

### HIGH — `RentServiceImpl.findOwnedByX` returns `Optional`, does not throw `ForbiddenException`

**File:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:106-123`

The convention documented in `docs/security.md` (Ownership — service-level pattern section) is:

> Pattern: a `findOwnedByX(resourceId, userId)` method in the service that throws `ResourceNotFoundException` or `ForbiddenException`.
> … The controller never branches on ownership. The service throws; the `GlobalExceptionHandler` maps it to 403 / 404.

The actual implementation returns `Optional.empty()` for both "not found" and "not owner":
```java
public Optional<Rent> findOwnedByProvider(final Long rentId, final Long providerId) {
    return rentDao.findById(rentId)
            .filter(r -> r.getProduct() != null && providerId.equals(r.getProduct().getProviderId()));
}
```

Consequences:
- Controllers must remember to handle the empty case (a doc-comment on the interface even hints the controller emits the same 403 manually — moving the policy *back* into the controller).
- `RentRequestController:128` already uses this and must hand-roll a fallback.
- Inconsistent with `ProductServiceImpl.getOwnedProduct(productId, userId)` (line 105), which **does** throw `ForbiddenException`. Two services, two patterns, same intent.

Note: this `findOwnedBy*` flavour is largely **dead code** now that `@PreAuthorize("@rentAccessHandler.canAccess*")` enforces ownership at the method boundary. Either:
- delete the three `findOwnedBy*` methods (their only legitimate consumer is `RentRequestController:128`, replaceable by a regular `findById` + `@PreAuthorize`), or
- align them to throw the documented exceptions.

Severity: **A**.

---

### HIGH — `ProductImageServiceImpl` has no SLF4J logger; write methods silent

**File:** `services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java`

`addImages` and `syncImages` mutate state (`productImageDao.addImages`, `removeFromProduct`, `setOrder`, `imageService.deleteByIds`) but the class declares no `LOGGER` and emits zero log lines on success/failure. `docs/logging.md` (When to add a logger):

> Every new `*ServiceImpl` method that mutates state … must include a log line.

The same applies to `ProductStatisticsServiceImpl` — no logger declared. (It is read-only, but warning conditions like "default price missing" at line 97 would benefit.)

Severity: **A**.

---

### HIGH — `ReportServiceImpl.submitReport` fires `@Async` emails from inside an active `@Transactional` block (race risk)

**File:** `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:62-114`

```java
@Transactional
public Report submitReport(...) {
    ...
    final Report created = reportDao.create(productId, reporterUserId, reason, normalizedComments);
    // BUG-prone: emailService.sendReportReceived(...) fires before the transaction commits.
    // The async thread may read state that has not been visible yet.
```

The same race appears in `RentServiceImpl.createRent:88` (`emailService.sendRentRequest(buildEmailPayload(created.getId()))` inside `@Transactional`), `RentServiceImpl.confirmReturn:205`, `cancelRent:225`, and every `@Transactional` method that calls an `emailService.send*` mid-transaction (10+ call sites).

This is not currently broken because `EmailServiceImpl.findUserById` re-reads in a new (no) transaction and Hibernate eventually commits — but the email body is rendered from data passed in the payload, so the symptom would be a stale or missing renter/provider name once an `@Async` method runs before commit.

The clean fix is `TransactionSynchronizationManager.registerSynchronization(...)` or refactor each method to commit first, then dispatch (since the email is fire-and-forget, no rollback semantics matter). Documented in `docs/architecture.md` `@Async and ThreadLocal pitfalls`.

Pattern observed across ≥3 services (Report, Rent, Location, User, Product); fits the cross-feature criterion.

Severity: **A**.

---

### HIGH — `ProductViewServiceImpl.recordView` is `@Async` + `@Transactional(REQUIRES_NEW)` — unverifiable in service unit tests

**File:** `services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java:34-37`

```java
@Async
@Transactional(propagation = Propagation.REQUIRES_NEW)
public Boolean recordView(...) { ... }
```

This is **intentional** per the comment in plan_08, but two practical issues remain:

- `@Async` + `@Transactional` on a method that already opens `REQUIRES_NEW` means: the proxy first hands off to the executor, then the executor enters a fresh tx. Fine, but it requires `EnableAsync` + `EnableTransactionManagement` to both wrap the bean — verify the bean ordering doesn't accidentally suppress one.
- `ProductService.getProductDetailAndRecordView` (which is itself `@Transactional(readOnly=true)`) calls `productViewService.recordView`. Since `@Async` dispatches off the thread, the outer read-only transaction does not propagate, and the inner tries to write in a fresh tx. This is OK but fragile — a stack trace from `recordView` won't tie back to the calling controller.

Severity: **A**.

---

### MEDIUM — `EmailServiceImpl.send()` catches `MessagingException` and silently returns (no propagation)

**File:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:1090-1112`

```java
try {
    final MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
    ...
} catch (MessagingException e) {
    LOGGER.error("Failed to build mail message to={} subject={}", cleanTo, cleanSubject, e);
    return;
}
```

A logged-and-swallowed failure inside an `@Async` method is acceptable, but the **`return` is the only failure signal** to the caller (a service mid-transaction). The caller has no way to know the email was never built, never sent. Combined with `void` return type, this is the classic "fire and forget that silently drops" pattern documented in `docs/anti-patterns.md` (Métodos `void`).

Severity: **M** (acceptable for fire-and-forget, but worth noting).

---

### MEDIUM — `@PreAuthorize` on services contradicts the team’s single-source-of-truth rule

**File:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:78,134,141,148,157,168,193,202,231`

`docs/security.md` (ACL — single source of truth):

> Do **NOT** mix `requestMatchers` in `WebAuthConfig` with `@PreAuthorize` annotations on controllers/services. Pick one.
> … **Do not** put `@PreAuthorize` in services. Authorization belongs at the web boundary.

`WebAuthConfig` already runs the same `rentAccessHandler.canAccessAsParticipant(...)` rule at line 86 for `/rents/{rentId}/...` paths. The `@PreAuthorize` annotations duplicate the policy — once at the URL filter, once at the service method. If they ever drift, the cátedra will flag inconsistency.

The team's own comments throughout the rest of the codebase (e.g. `ProductServiceImpl.adminForceDelete`'s comment: "Ownership intentionally NOT checked: this method is reachable only from /admin/** endpoints, gated by hasRole('ADMIN') in WebAuthConfig.") show the team understands the convention and applies it to admin endpoints — but the rent flow doubles up.

If `@PreAuthorize` is the intentional policy here (because the rent flow has rules WebAuthConfig can't express), `docs/security.md` requires a documented justification per the directive "If there is a justified reason to use `@PreAuthorize`, document why." There's no such doc in `services/.../RentServiceImpl.java`.

Severity: **M**.

---

### MEDIUM — `parseLocale` duplicated across 4 services (`UserServiceImpl`, `ProductServiceImpl`, `ReportServiceImpl`, `LocationServiceImpl`, `EmailVerificationServiceImpl`, `PasswordResetServiceImpl`)

**Files:**
- `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:440-445`
- `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:338-343`
- `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:351-356`
- `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:145-150`
- `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:107-112`
- `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java:99-104`

Same 5-line snippet duplicated six times:

```java
private static Locale parseLocale(final String tag) {
    if (tag == null || tag.trim().isEmpty()) return Locale.forLanguageTag("es");
    return Locale.forLanguageTag(tag);
}
```

The "default fallback locale" decision (Spanish vs JVM default vs accepted-languages header) is a business policy. Hard-coding `"es"` six times means a future locale change must touch six files. Move to a utility under `services/.../LocaleUtils.java` or a constant on `User` (e.g. `User.getPreferredLocaleOrDefault()`). Same applies to the inline `Locale.forLanguageTag("es")` literals inside `EmailServiceImpl` (30+ occurrences as fallback).

Severity: **M**.

---

### MEDIUM — Inconsistent `LOGGER` formats — single quotes around strings in some logs, plain `{}` in others

**File:** `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:47,56,73,94`

Examples like `LOGGER.info("Location requested locationId={} name='{}' requesterId={}", ...)` quote some fields and not others; other services don't quote at all. Cosmetic but the team’s logging directive in `docs/logging.md` says "key=value pairs for the relevant identifiers" with no quoting convention. Inconsistency makes grep-based analysis harder.

Severity: **M** (style).

---

### MEDIUM — `ReportServiceImpl.submitReport` catches `ResourceNotFoundException` and re-throws an identical one

**File:** `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:68-73`

```java
try {
    product = productService.getProductById(productId);
} catch (final ResourceNotFoundException ex) {
    throw new ResourceNotFoundException("Product not found: " + productId);
}
```

`docs/guidelines.md` (Exception handling — pick the specific exception type):

> Wrapping risky calls only to log and rethrow is noise. Either add context by wrapping in a domain exception with a useful message; or let the exception propagate.

Here the catch only rewords the message — no added context. `productService.getProductById` already throws `ResourceNotFoundException("Product not found")`. Delete the try/catch.

Severity: **M**.

---

### LOW — `EmailServiceImpl` constructor injection uses `@Lazy UserService` — possible bidirectional cycle

**File:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:71-87`

```java
public EmailServiceImpl(final JavaMailSender mailSender,
                        final MessageSource messageSource,
                        @Lazy final UserService userService, ...) {
```

`@Lazy` is used when there's a circular dependency. Since `UserServiceImpl` injects `EmailService`, and `EmailServiceImpl` injects `UserService`, the cycle is real. The `@Lazy` works, but the cleaner pattern is to make every "send X email about user Y" method accept the resolved user/email/name/locale as parameters (as the rent/return/payment emails already do). The `sendAdminPromoted(Long userId, Locale locale)` / `sendProductRemovedByAdmin(Long providerId, ...)` / `sendProductPausedByAdmin(...)` / `sendProductResumedByAdmin(...)` methods (each call `findUserById(...)` inside) are the ones that force the cycle. Refactor those four to accept already-resolved `email/name/locale` params.

Severity: **L**.

---

### LOW — `RentServiceImpl.sendUpcomingRentReminders` is `@Scheduled` + `void` with no explicit `@Transactional`

**File:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:263-296`

The method runs daily, calls `rentDao.findRentsByStatusesAndBlockFrom`, `rentDao.updateStatus`, `rentDao.markReminderSent`, and fires `emailService.sendRentExpired` / `sendRentReminder`. There is no `@Transactional` on the method itself — each DAO call opens its own implicit JDBC tx (because `JdbcTemplate` uses the connection’s default). For a job that updates and sends emails for N rents, the absence of a per-rent or per-job transaction means:

- A failure mid-loop leaves an inconsistent state.
- The two-pass design (Step 1 auto-expire; Step 2 reminders) catches per-rent `RuntimeException` and continues, which is correct — but the underlying state mutation is uncommitted/committed depending on DataSource defaults.

`docs/testing.md` (Transactional ausente en métodos de servicio que escriben):

> Cualquier método público de service que mute estado debe tener `@Transactional`.

`docs/logging.md` (`@Scheduled` and multi-instance deployments) also reminds that for multi-instance deployments, a lock is needed — irrelevant for a single-server deploy but worth flagging.

Severity: **L** (intentional batching, but document the choice).

---

### LOW — `UserServiceImpl.promoteToAdmin` allows actor `0L` (bootstrap) but interface signature does not document this contract

**File:** `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:292-306` + `services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java:38-40`

```java
// AdminBootstrap.java:39
userService.promoteToAdmin(0L, user.getId());
```

`promoteToAdmin(Long actorUserId, Long targetUserId)` has a hidden contract: `actorUserId == null || actorUserId == 0` skips `adminActionService.log(...)`. This is encoded in `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:300`:

```java
if (actorUserId != null && actorUserId > 0L) {
    adminActionService.log(...);
}
```

The `0L` sentinel is a magic number not declared anywhere as a constant. `docs/guidelines.md` (Magic Strings & Magic Numbers) → use a `SYSTEM_ACTOR_ID` constant or null instead. Also document the contract on the interface.

Severity: **L**.

---

### LOW — `Location.requester` accessed in `LocationServiceImpl.approve()` outside the active transaction context

**File:** `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:75-80`

```java
final User requester = location.getRequester();
if (requester != null) {
    final Locale locale = parseLocale(requester.getPreferredLanguage());
    emailService.sendLocationApproved(requester.getId(), location.getName(), locale);
}
```

`location` was loaded inside `@Transactional`, so `location.getRequester()` triggers a Hibernate lazy load. The load happens **after** `locationDao.updateStatus / updateSlug` mutated the row. This is OK because we're still in the same tx, but the email is dispatched from the same tx (race with commit per the earlier finding). Combine with the `Async + Transactional` race issue.

Severity: **L**.

---

### LOW — Interfaces in `service-contracts/` carry no `final` on method signatures, but DTOs have `public` on every getter (which is correct for classes but redundant for interfaces if any methods there had it)

Spot check: interface methods are not declared `public` (good — interfaces methods are implicitly public). DTOs declare `public` on getters (correct). No problem here — included for completeness.

---

## Pattern summary

| Pattern | Compliance |
|---|---|
| `@Transactional` per method, `readOnly = true` on reads | ✅ Consistent across 91 read methods and 68 write methods. None on class level. None in DAOs. |
| Ownership pattern `findOwnedBy*` throws domain exception | ❌ `RentServiceImpl` returns Optional; only `ProductServiceImpl.getOwnedProduct` throws. Inconsistent. |
| Cross-DAO injection | ✅ Each service injects only its own DAO; cross-domain data via other services. |
| `SecurityContextHolder` outside `webapp.auth`/`CurrentUserAdvice` | ✅ Zero occurrences in `services/`. |
| `LocaleContextHolder` in services | ✅ Zero occurrences. |
| `@PreAuthorize` in services | ⚠️ 9 occurrences in `RentServiceImpl`; team policy says SoT is `WebAuthConfig`. Undocumented duplication. |
| `recipient.getPreferredLanguage()` in mails | ✅ `RentEmailPayload` carries both renter and provider locales; `UserServiceImpl/ReportServiceImpl/LocationServiceImpl/etc.` call `parseLocale(user.getPreferredLanguage())`. |
| `@Async` + `try/catch (RuntimeException) + LOGGER.error` | ❌ Partial: 8 of ~28 `@Async` methods wrap the whole body. The other 20 only catch in the private `send()` helper. |
| Interface in `service-contracts` covers all impl public methods | ✅ verified for `RentService`, `ProductService`, `UserService`, `ReportService`. |
| Exceptions in `service-contracts/exceptions/` without `@ResponseStatus` | ❌ `ResourceNotFoundException` and `ForbiddenException` have `@ResponseStatus`. |
| SLF4J parameterized, no PII | ✅ no logged passwords, tokens, CBU, address, surname. emails are logged (allowed). |
| Email service references `WEB-INF/` | ✅ Templates live in `services/.../resources/email-templates/` — properly inside the `services` module classpath. |
| Service passthrough → no service test | Per directory: `ProductImageServiceImplTest`, `ImageServiceImplTest`, `PriceServiceImplTest`, `BlockServiceImplTest` exist for services that have very little logic. Need spot check — not done here. |
| `@Scheduled` in services that mutate state | ⚠️ `RentServiceImpl.sendUpcomingRentReminders` has no `@Transactional`. |
| `@Async` + `@Transactional` on email/notification service that doesn’t touch DB | ✅ `EmailServiceImpl` has only `@Async`, no `@Transactional`. ✅ |
| `@Async` + `@Transactional(REQUIRES_NEW)` on `ProductViewServiceImpl.recordView` | ⚠️ Intentional but fragile — verify proxy ordering. |
| Hard-coded UI text in service layer | ❌ `ProductStatisticsServiceImpl.buildDoughnutSlices` returns Spanish labels. |
| Logger on every service that mutates state | ❌ `ProductImageServiceImpl` and `ProductStatisticsServiceImpl` declare no logger. |
| Duplicated `parseLocale` snippet | ❌ 6 services repeat the same helper. |
| Magic actor IDs | ⚠️ `AdminBootstrap` passes `0L` — undeclared sentinel. |

---

## Quick file references

- `ResourceNotFoundException` / `ForbiddenException` `@ResponseStatus`: `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java:6`, `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java:6`.
- `@Async` no method-level guard: `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:125-700`.
- Hardcoded slice labels: `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java:167-170`.
- `findOwnedByX` returning Optional: `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:106-123`.
- No logger in ProductImageServiceImpl: `services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java` (entire file).
- `@PreAuthorize` in service: `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:78,134,141,148,157,168,193,202,231`.
- Email dispatched mid-transaction: `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:88, 151, 160, 185, 196, 205, 225, 234` (and `ReportServiceImpl:89,103`).
- `parseLocale` duplication: see Medium finding above.
- `@Scheduled` no `@Transactional`: `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:264`.
- Magic actor ID `0L`: `services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java:40`.
- Catch-and-rethrow noise: `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:68-73`.
