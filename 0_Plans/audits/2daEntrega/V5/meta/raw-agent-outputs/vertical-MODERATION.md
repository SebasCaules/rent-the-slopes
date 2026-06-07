# MODERATION / ADMIN — Vertical audit (V5)

**Branch:** main · **Commit:** d005ce61 · **Date:** 2026-06-03 · **Auditor:** Claude (Opus 4.7)

---

## ⚡ RE-VERIFICACIÓN CONTRA CÓDIGO ACTUAL (2026-06-07)

| ID | Finding | Veredicto |
|----|---------|-----------|
| T-MOD-12 | Sin tests para `AdminActionService` | **STALE** — `AdminActionServiceImplTest.java` existe con 5 tests |
| A-MOD-05 | Flash attr `bulkResolvedResolution` con raw `.name()` | **STALE** — `.name()` es el patrón correcto; JSP lo usa para construir una message key i18n (`report.resolution.${bulkResolvedResolution}`), no lo imprime crudo |
| V-MOD-06/07 | `fn:substring` para formatear fechas | **PARCIALMENTE ABIERTO** — la mayoría migrada a `pawfn:fmtDateTime`; **quedan 2 instancias** en `admin/report-detail.jsp:422,440` → **ESTADO.md: M-V-DATE-01** |
| M-MOD-10 | N+1 en `LocationJpaDao.findByStatus` — sin JOIN FETCH para `requester` | **ABIERTO** — confirmado en código: `findByStatus` (línea 65) no tiene JOIN FETCH; solo `findByIdWithRequester` (línea 43) lo tiene → **ESTADO.md: M-MOD-10** |

---

## Scope

Audit covers admin panel + reports submit/dashboard/detail + back-and-forth admin↔provider + repeated reports + locations admin + audit log + deactivate/reactivate users + admin invite, from controllers → services → DAOs → models/migrations → forms/validators → views.

Files reviewed (absolute paths):

- Controllers: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java`, `AdminLocationController.java`, `ReportController.java`, `MyListingsProductReportsController.java`, `MyListingsReportsController.java`, `CurrentUserAdvice.java`, `GlobalExceptionHandler.java`
- Auth: `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ReportAccessHandler.java`; `WebAuthConfig.java`
- Services: `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java`, `AdminActionServiceImpl.java`, `LocationServiceImpl.java`, `UserServiceImpl.java` (admin-invite path)
- DAOs: `persistence/src/main/java/ar/edu/itba/paw/persistence/ReportJpaDao.java`, `AdminActionJpaDao.java`, `LocationJpaDao.java`
- Model: `models/.../Report.java`, `AdminAction.java`, `ProductReportCount.java`, `ProviderReportCount.java`, enums (`ReportReason`, `ReportStatus`, `ReportResolution`, `AdminActionType`, `AdminActionTargetType`, `LocationStatus`, `HasMessageCode`)
- Forms: `ReportProductForm`, `ResolveReportForm`, `BulkResolveReportsForm`, `DeactivateUserForm`, `AskProviderForm`, `InviteAdminForm`, `ApproveLocationForm`, `ProviderResponseForm`
- Validator: `ReportReasonRequired*`
- Views: `webapp/.../views/admin/*.jsp` (8) + `my-listings/{reports,product-reports,report-respond}.jsp`
- Tags: `admin-tabs.tag`, `admin-reports-list-modal.tag`
- Migrations: V25, V26, V31, V32, V33, V35, V37 + paridad `persistence/src/test/resources/schema.sql`

---

## Summary table

| # | Prefix | Severity | Title |
|---|---|---|---|
| 1 | S | medium | Provider PII (name+surname) rendered in `admin/locations.jsp` row (acceptable per logging.md, debatable for moderation surface) |
| 2 | M | medium | `Page<Report> findAllPaginated` Patron 1+1 — query 2 does `SELECT DISTINCT r ... JOIN FETCH ... WHERE r.id IN :ids ORDER BY ...` but does NOT explicitly preserve the order from the IDs query; depends on the DB returning rows in the requested ORDER BY (works in practice but brittle) |
| 3 | L | medium | `ReportServiceImpl.findAllPaginated` defensively normalises `pageNumber` to 1 but never clamps `pageNumber > totalPages` — pages past the end render empty page N (PAW pagination doc requires clamp) |
| 4 | A | low | `AdminController#reportDetail` calls `productService.findById(productId)` instead of `getProductDetail(productId)`; the JSP uses `paw:product-card` which needs `images` + `effectivePrice` — the fix relies on `findById` already hydrating these (verify) |
| 5 | A | medium | `AdminController#bulkResolve` flash includes `result.getResolutionApplied().name()` (raw enum name) — view (`reports-by-product.jsp:38`) translates via `report.resolution.${bulkResolvedResolution}` with `text="${bulkResolvedResolution}"` fallback. Fragile pattern: a NEW enum value added later without an i18n key would silently render the enum name to end users (no `NoSuchMessageException` thanks to `text=`) |
| 6 | V | low | `admin/report-detail.jsp:104-108` formats `report.createdAt` via `fn:substring(createdRaw, 0, 16)` then `fn:replace(.,'T',' ')` — works only because `LocalDateTime.toString()` happens to start with `yyyy-MM-ddTHH:mm`. Per `docs/views-and-jsp.md` and the `reviewview-temporal-types` refactor pattern, should use `fmt:parseDate`+`fmt:formatDate` for locale-correct display |
| 7 | V | low | Same string-substring `LocalDateTime` formatting in 6 other places: `admin/reports.jsp:255-258`, `admin/reports-by-product.jsp:88,94`, `admin/actions.jsp:99`, `my-listings/reports.jsp:69`, `my-listings/report-respond.jsp:62`, `my-listings/product-reports.jsp:79,108,128,164,173,183`. Only `admin-reports-list-modal.tag:82-84` uses `fmt:parseDate`+`fmt:formatDate` correctly |
| 8 | V | low | `admin/products.jsp:142` renders provider as `<small>#${p.providerId}</small>` (sentinel — never shows in real data because `providersById` map is fully populated) — leftover defensive fallback |
| 9 | B | low | `ApproveLocationForm.java:13` has a blank line between `@Pattern(...)` and the field declaration — JSR-303 still works but style is inconsistent with rest of forms |
| 10 | M | low | `Location` getters used in `admin/locations.jsp` row (`loc.requester.name` / `loc.requester.surname`) lazy-load the `requester`. `LocationJpaDao.findByStatus` does **no** `JOIN FETCH requester` → N+1 over N pending locations |
| 11 | M | medium | `AdminActionJpaDao.findByTarget` returns `List<AdminAction>` but `ReportAccessHandler` is never injected in services. **Confirmed safe.** However `AdminController#reportDetail:310-317` issues 3 separate calls to `findByTarget` per page (REPORT, PRODUCT, USER). Each fires a query + JOIN FETCH. Not strictly N+1 but the report-detail page does 5+ extra queries (report+product+reportedProduct+3×actions). |
| 12 | T | medium | No explicit JUnit test class for `AdminActionServiceImpl` (only `ReportServiceImplTest`, `LocationServiceImplTest`). Per `docs/testing.md`, methods like `log(...)` have validation branches (4×`MissingRequiredFieldException`) that constitute business logic worth testing |
| 13 | C | medium | The 3 controllers + auth handler use `@PreAuthorize` correctly (cero violations in services). However `AdminController` is `hasRole("ADMIN")` gated at `WebAuthConfig:96` and has NO method-level @PreAuthorize. Acceptable per `docs/security.md` (coarse rule at WebAuthConfig), but the doc explicitly says "Never gate the *same* endpoint twice" — the `@PreAuthorize` on `MyListingsProductReportsController:49` (`@productAccessHandler.isOwner`) is correct because `/my-listings/**` is NOT in the `hasRole("ADMIN")` matcher. No violation. |
| 14 | I | medium | `AdminController#bulkResolve` calls `reportService.bulkResolveProductReports` but the controller does **not** validate `productId` belongs to a real product with pending reports — that's pushed to the service (correct). However if the form is replayed with `productId=99999`, the service throws `ConflictException("Product 99999 has no pending reports")` → 409 → admin sees a generic error/400 page with no contextual link back. Minor UX issue, not a security flaw |

(Severities continue as detailed findings below.)

---

## Detailed findings

### S-01 — Provider name+surname rendered in `admin/locations.jsp` row [MEDIUM]

`webapp/src/main/webapp/WEB-INF/views/admin/locations.jsp:119`:

```jsp
<c:out value="${loc.requester.name}"/> <c:out value="${loc.requester.surname}"/>
```

`docs/logging.md` declares that name/surname/address/CBU are PII and must never appear in **logs**, but does NOT explicitly forbid rendering them in admin-only views. However, all OTHER admin views in this audit use `email` only (`admin/reports.jsp:300`, `report-detail.jsp:140`, `reports-by-product.jsp:82`, `reports-repeated.jsp:195`) — `locations.jsp` is the lone outlier surfacing full name.

**Severity:** medium (inconsistency vs. team convention, not a regulatory breach).

**Fix:** replace with `<c:out value="${loc.requester.email}"/>` to align with the moderation surface convention. Source: `docs/logging.md` + observed convention across the other 7 admin JSPs.

---

### M-02 — `findAllPaginated` query 2 does not preserve the IDs-page ordering [MEDIUM]

`persistence/src/main/java/ar/edu/itba/paw/persistence/ReportJpaDao.java:86-96`:

```java
final List<Report> content = em.createQuery(
        "SELECT DISTINCT r FROM Report r " +
                "JOIN FETCH r.product p " +
                "JOIN FETCH p.provider " +
                "JOIN FETCH r.reporter " +
                "WHERE r.id IN :ids " +
                "ORDER BY r.createdAt DESC, r.id DESC",
        Report.class)
        .setParameter("ids", ids)
        .getResultList();
```

The 1+1 pattern is correctly applied, but the order of `:ids` (computed by the first query with `ORDER BY r.createdAt DESC, r.id DESC`) is NOT preserved by the second query: it re-applies the same `ORDER BY` clause. This works only because `createdAt` ties are broken by `id DESC` deterministically in both queries. Brittle against future changes where the IDs query and the content query diverge in their ORDER BY (`findByProductId:124-131` and `findAwaitingProviderResponseByProviderId:245-249` have the same pattern). **Bonus check:** all three pass the `:ids` collection that was just produced, so any reordering by the DB engine could silently shift report rows around the page.

**Source:** `docs/correcciones-cohorte.md` §4.1 "Paginación con relaciones sin modelo 1+1" — the doc requires that the second query preserve the pagination order; the current implementation relies on duplicated `ORDER BY` clauses being deterministic.

**Severity:** medium — works today, regression risk on future changes.

**Fix options:** (a) document the invariant with a code comment ("ORDER BY must match the IDs query exactly"); (b) sort the result list in-memory using the `:ids` order; (c) build an `ORDER BY FIELD(id, …)` (HQL-incompatible, would need a different approach in JPQL).

---

### L-03 — `findAllPaginated` and other paginated methods clamp `pageNumber < 1` to 1 but never clamp `pageNumber > totalPages` [MEDIUM]

`services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:138`:

```java
final int normalizedPage = pageNumber < 1 ? 1 : pageNumber;
```

`docs/pagination-and-search.md` explicitly requires:

> Page out of range → clamp to nearest valid page (1 or `totalPages`).

The service only clamps the lower bound. `pageNumber=999999` happily returns page 999999 with empty content. Same pattern in `findByProductIdPaginated:150`, `findReportsAwaitingProviderResponse:497`, `AdminActionServiceImpl.findAllPaginated:59`. This was flagged by the cátedra in TP1 (`docs/anti-patterns.md` "No validar `@RequestParam` (`page=-1` → 500)") — clamping was only half-implemented.

**Severity:** medium — not a 500 but contradicts the documented contract.

**Fix:** after computing `totalCount`, also clamp upward (or rely on DAOs to do it).

---

### A-04 — `AdminController#reportDetail` uses `findById` rather than `getProductDetail` [LOW]

`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:306-308`:

```java
final Product reportedProduct = productId != null
        ? productService.findById(productId).orElse(null)
        : null;
```

The accompanying view (`admin/report-detail.jsp:521-526`) renders the product through `paw:product-card`, which needs `images` and `effectivePrice` hydrated. The controller passes `reportedProduct.getEffectivePrice()` (line 322) which would be `null` unless `findById` materialises the transient field.

**Verification needed.** If `findById` does NOT hydrate `effectivePrice` (the doc says `effectivePrice` is `@Transient` and computed by the service), the product card would silently fall back to a degraded view path. The current convention used by `MyListingsProductReportsController:56` is `productService.getProductById(productId)`. Investigate whether `findById(...)` and `getProductById(...)` apply the same hydration.

**Severity:** low — defensive fallback to `null` keeps the page rendering, but admin would see a broken or partial product preview.

---

### A-05 — Flash attribute carrying raw enum name [MEDIUM]

`AdminController.java:415`:

```java
ra.addFlashAttribute("bulkResolvedResolution", result.getResolutionApplied().name());
```

The view (`reports-by-product.jsp:38-43`) does:

```jsp
<spring:message code="report.resolution.${bulkResolvedResolution}" var="bulkResolvedResolutionLbl"
                text="${bulkResolvedResolution}"/>
```

If a NEW `ReportResolution` value is added without the matching `report.resolution.NEW_NAME` key, the user would see the raw enum constant. Better: resolve the message code in the controller using `messageSource` (as `notifyAdminsResolved:663` already does), or pass the `ReportResolution` enum directly and let the view get the localised label via `report.resolution.${bulkResolvedResolution}` with a CI test guarding the key set. This is the same anti-pattern documented in `docs/correcciones-cohorte.md` §3.1 #1 (lógica en controllers — `enum.name()` exposure to the view).

**Severity:** medium — not active today (all 4 enum values have keys), but the pattern leaks i18n responsibility into the controller string. The CTA dropdown elsewhere uses `report.resolution.action.${opt}` (`report-detail.jsp:399`) — i.e. the project already accepts that the view does the `${name}`-based i18n lookup. The flash should either use the same `${name}` strategy OR pre-resolve. Mixing both is the smell.

---

### V-06, V-07 — `LocalDateTime` formatted via string substring instead of `fmt:` [LOW × multiple]

Pattern found in 12 places across 6 JSPs. Example `admin/reports.jsp:255-258`:

```jsp
<c:set var="createdRaw" value="${r.createdAt}"/>
<c:set var="createdStr" value="${fn:substring(createdRaw, 0, 16)}"/>
<c:set var="createdDisplay" value="${fn:replace(createdStr, 'T', ' ')}"/>
```

This relies on `LocalDateTime.toString()` always producing `yyyy-MM-ddTHH:mm:ss.SSS` (always true for `LocalDateTime`, but only by luck of the JDK API). Better: `fmt:parseDate` + `fmt:formatDate` as already done in `admin-reports-list-modal.tag:82-84`:

```jsp
<fmt:parseDate value="${createdMinutes}" pattern="yyyy-MM-dd'T'HH:mm" type="both" var="createdDate"/>
<fmt:formatDate value="${createdDate}" pattern="yyyy-MM-dd HH:mm" var="createdDisplay"/>
```

**Locations** (all use the `fn:substring + fn:replace` anti-pattern):

- `admin/reports.jsp:255-258`
- `admin/report-detail.jsp:104-108, 216, 238, 449, 469, 490`
- `admin/reports-by-product.jsp:88, 94`
- `admin/actions.jsp:99`
- `my-listings/reports.jsp:69`
- `my-listings/report-respond.jsp:62`
- `my-listings/product-reports.jsp:79, 108, 128, 164, 173, 183`

**Source:** `docs/views-and-jsp.md`, "**Modelos del dominio con fechas formateadas como `String` — el formateo es responsabilidad de la vista**" + the existing refactor pattern in `0_Plans/reviews/plan_reviewview-temporal-types.md` (which solved this exact issue for `ReviewView`).

**Severity:** low — works in es/en/fr because the format string is locale-independent, but doesn't respect locale conventions (e.g. `dd/MM/yyyy` for `es`) and won't survive a switch to ISO-with-timezone serialization.

---

### A-08 — `admin/products.jsp:142` defensive fallback that never fires [LOW]

The line:

```jsp
<span class="text-muted">#<c:out value="${p.providerId}"/></span>
```

is unreachable: the controller (`AdminController.java:186`) populates `providersById` from `userService.findAsMapByIds(providerIds)` where `providerIds` is derived from `productsPage.getContent()` itself. Every product has a provider. The fallback exists only for a hypothetical case (provider was hard-deleted while page was rendering) which the DB FK + soft-delete model makes impossible.

**Severity:** low — dead defensive code, minor confusion.

---

### B-09 — `ApproveLocationForm` `@Pattern` separated from field by blank line [LOW]

`webapp/src/main/java/ar/edu/itba/paw/webapp/form/ApproveLocationForm.java:12-14`:

```java
    @Pattern(regexp = "([a-z0-9]+(-[a-z0-9]+)*)?")

    private String slug;
```

The blank line is cosmetic — Bean Validation still picks up the annotation. But every other form in the project has no blank line between annotations and field. Minor inconsistency.

---

### M-10 — `LocationJpaDao.findByStatus` lazy-loads `Location.requester` → N+1 on admin pending list [MEDIUM]

`persistence/src/main/java/ar/edu/itba/paw/persistence/LocationJpaDao.java:47-51`:

```java
return em.createQuery("FROM Location l WHERE l.status = :status ORDER BY l.name ASC", Location.class)
        .setParameter("status", status)
        .getResultList();
```

The view `admin/locations.jsp:118-119` calls `loc.requester.name` + `loc.requester.surname`. With `@ManyToOne(fetch = LAZY)` on `Location.requester` (assumed, since most relations are LAZY by default in the codebase per `docs/correcciones-cohorte.md` §4.1 #3), each of N pending locations fires its own `SELECT FROM users` → classic N+1.

**Severity:** medium — pending location count is typically small (<10), but the pattern is the exact one the cátedra penalises.

**Fix:** add `JOIN FETCH l.requester` to `findByStatus` (or a dedicated method for the admin list).

---

### M-11 — `AdminController#reportDetail` issues 3 separate `adminActionService.findByTarget` calls [MEDIUM, design]

`webapp/.../AdminController.java:310-317`:

```java
final List<AdminAction> reportActions = adminActionService.findByTarget(REPORT, reportId);
final List<AdminAction> productActions = productId != null
        ? adminActionService.findByTarget(PRODUCT, productId) : ...;
final List<AdminAction> userActions = providerId != null
        ? adminActionService.findByTarget(USER, providerId) : ...;
```

These are 3 separate transactions (`@Transactional(readOnly = true)` on each service method). Not N+1 in the classical sense (constant 3), but the controller could batch them into one query. Lower priority than M-10.

---

### T-12 — Missing `AdminActionServiceImplTest` [MEDIUM]

Only `ReportServiceImplTest` and `LocationServiceImplTest` exist. `AdminActionServiceImpl.log(...)` has 4 validation branches (4×`MissingRequiredFieldException`) — per `docs/testing.md` "Test services **only when they have business logic**" + "Required test coverage", these validation branches need tests:

- `log(null, type, type, id, reason)` → `MissingRequiredFieldException("adminUserId")`
- `log(actor, null, type, id, reason)` → `MissingRequiredFieldException("actionType")`
- `log(actor, type, null, id, reason)` → `MissingRequiredFieldException("targetType")`
- `log(actor, type, type, null, reason)` → `MissingRequiredFieldException("targetId")`
- Happy path: `log(...)` returns the created `AdminAction` (assert id non-null, fields match).

`findAllPaginated`, `findByTarget`, `findByTargets` are pure passthroughs → per `docs/testing.md` no service test needed.

---

### I-13 — `AdminController#bulkResolve` ConflictException UX [LOW]

If admin replays the form with stale `productId` (no pending reports left), service throws `ConflictException("Product N has no pending reports")` → 409 → `error/400` view. Admin sees a generic page with no link back to the dashboard. Minor UX issue.

---

## Cross-cutting checks (all PASS)

### CSRF — confirmed disabled
`WebAuthConfig.java:142`: `.csrf(AbstractHttpConfigurer::disable)`. Out of scope per audit directives (don't flag).

### Admin invite token — single use, secure [PASS]
`UserServiceImpl.java:262-280` (`acceptAdminInvite`):
- Validates `adminInviteToken` is non-null, non-empty, matches `user.getAdminInviteToken()`.
- Validates `adminInviteExpiresAt` is non-null and `.isAfter(LocalDateTime.now())`.
- Calls `userDao.consumeAdminInvite(user.getId())` → single-use.
- Throws `InvalidAdminInviteTokenException` on failure (mapped to 410 GONE in `GlobalExceptionHandler.java:147`).
- Migration V35 declares `admin_invite_token VARCHAR(128)` with `UNIQUE INDEX` — token collision impossible.
- TTL controlled by `ADMIN_INVITE_TTL_DAYS` constant.

### `@PreAuthorize` placement [PASS]
`grep @PreAuthorize` in `services/` + `service-contracts/` returns only **comments and javadoc**, never an actual annotation. All `@PreAuthorize` annotations are on controllers (`MyListingsReportsController.java:55,67`, `MyListingsProductReportsController.java:49`). `WebAuthConfig:96` `requestMatchers("/admin/**").hasRole("ADMIN")` handles the rest at the URL layer.

### Order of WebAuthConfig matchers [PASS]
`/admin/**` (line 96) declared **before** `anyRequest().hasAnyRole("USER","ADMIN")` (line 100) — first-match-wins is correct.

### `@Transactional` on writes [PASS]
Every write method in `ReportServiceImpl`, `AdminActionServiceImpl`, `LocationServiceImpl`, and `UserServiceImpl.inviteAdmin` is `@Transactional` (not readOnly). All reads are `@Transactional(readOnly = true)`. Verified per-method.

### `Report` domain transitions = intention-revealing methods, no raw setters [PASS]
`models/.../Report.java:120-167` exposes `resolve()`, `reject()`, `markTerminal()`, `askProviderForInfo()`, `recordProviderResponse()`. No setter for status/resolution/timestamps. This is the M-12 fix from prior audit, verified intact.

### Bulk action does NOT re-fire notifications [PASS]
`ReportServiceImpl.bulkResolveProductReports:540-561` applies the terminal action ONCE, then `report.markTerminal(...)` per report without re-running emails. Reporters are deduplicated via `notifiedReporters` set (line 579). One broadcast email to peer admins. One audit-log entry (`BULK_REPORTS_RESOLVED`).

### XSS in admin JSPs [PASS]
All user-controlled / DB strings are wrapped in `<c:out>`. Verified:
- Report comments (`report-detail.jsp:189`, `reports-by-product.jsp:235`, `admin-reports-list-modal.tag:152`)
- Reporter email (`reports.jsp:300`, `report-detail.jsp:140`, `reports-by-product.jsp:231`)
- Product title (`reports.jsp:280`, `report-detail.jsp:126`)
- Admin question + provider response (`report-detail.jsp:220, 242`, `product-reports.jsp:112, 132`, `report-respond.jsp:66`)
- User name+surname in deactivation modal data-attribute (`users.jsp:328-329` uses `<c:out>` inside `data-user-email`)
- Slug template in JS (`users.jsp:420` uses `escapeXml="true"` explicitly)

### M-26 fix verified [PASS]
`AdminController.java:236-251`:
- `status = parseEnumOrNull(ReportStatus.class, statusParam)` (validated)
- `mav.addObject("filterStatus", status != null ? status.name() : null)` — view receives validated enum name OR null, never the raw `?status=GARBAGE` param. `NoSuchMessageException` cannot occur.

### `<sec:authorize>` instead of magic-string c:if [PASS]
Admin views are rendered only when `/admin/**` matches `hasRole("ADMIN")`. No `c:if` with `loggedUser.role == 'ADMIN'` in any admin JSP audited.

### `<spring:message>` for all visible labels in admin views [PASS]
Every text label is resolved via `<spring:message>` — including `aria-label` (e.g. `admin/users.jsp:242`, `report-detail.jsp:295`, `admin-tabs.tag:23`). No hardcoded strings spotted in audited JSPs.

### `messages_fr.properties` parity — NOT VERIFIED here (out of scope)

### PII in logs [PASS]
`grep "name|surname|address|cbu|getName|getSurname|getAddress|getCbu"` in `ReportServiceImpl`, `AdminActionServiceImpl`, `LocationServiceImpl` returned ZERO LOGGER lines. `LocationServiceImpl` logs `name='{}'` for location name (city name, not user name → not PII). Logs use IDs + emails only, per `docs/logging.md`.

### Schema parity Flyway ↔ HSQLDB [PASS]
`persistence/src/test/resources/schema.sql:217-267` contains all moderation tables with all columns from V25, V31, V32, V33, V35, V37 (including `admin_question*`, `provider_response*`, `BULK_REPORTS_RESOLVED`, the V37 `UNIQUE (product_id, reporter_user_id)`).

### Validators that talk to DB inject Services [PASS]
`ReportReasonRequiredValidator.java:9-15` does no DB lookup. `InviteAdminForm` uses only `@NotBlank @Email @Size`. No DAO is injected into any moderation validator.

### Cross-field validation: BulkResolve `@AssertTrue` confirmation [PASS]
`BulkResolveReportsForm.java:17-18` enforces `confirmed=true` via `@AssertTrue` with i18n message key — correct pattern per `docs/forms-and-validation.md`.

### `@PathVariable` named explicitly [PASS]
All admin/moderation controllers use `@PathVariable("id")` etc. with explicit name.

### Spring stereotype [PASS]
`ReportAccessHandler` is `@Component` (correct, not `@Service`).

### `equals/hashCode` on `Report` and `AdminAction` use `id` only [PASS]
`Report.java:175-186`, `AdminAction.java:73-85` — JPA-correct.

---

## Reincidencias vs prior audits — none

- M-26 (raw query param → `NoSuchMessageException`): **fixed** in `AdminController.java:248-249`. ESTADO.md confirms ☑.
- M-12 (Report setters → intention methods): **fixed** in `Report.java:120-167`. ESTADO.md confirms ☑.
- A-04 (AtomicReference verify-pattern in `ReportServiceImplTest`): **fixed** per ESTADO.md ☑.

No regression detected for any closed moderation finding.

---

## Plan-of-action priority (suggested triage)

1. **M-10** N+1 in `LocationJpaDao.findByStatus` → 1 line fix (`JOIN FETCH`).
2. **L-03** Clamp `pageNumber > totalPages` in 4 paginated methods → small util.
3. **T-12** Add `AdminActionServiceImplTest` covering 4 missing-field validations + happy path.
4. **V-06/V-07** Replace `fn:substring` + `fn:replace` date pattern with `fmt:parseDate/formatDate` consistently (12 sites). Low priority, low risk.
5. **S-01** Replace `loc.requester.name + surname` with `loc.requester.email` in `admin/locations.jsp:118-122`.
6. **M-02** Document the `:ids` order invariant on the 3 paginated DAO methods OR sort in-memory after fetch.
7. **A-05** Resolve `bulkResolvedResolution` to its i18n label in the controller (or commit to the `${name}`-only pattern across the board).

Out-of-scope / NOT findings: CSRF (per directives), `<sec:authorize>` (correct), admin invite token security (correct + single-use), `@PreAuthorize` in services (zero violations), schema parity (correct).

---

## Files referenced

All paths absolute:

- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminLocationController.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReportController.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ReportAccessHandler.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/AdminActionServiceImpl.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java` (admin-invite path lines 240-280, 527-565)
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/ReportJpaDao.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/AdminActionJpaDao.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/LocationJpaDao.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/models/src/main/java/ar/edu/itba/paw/models/Report.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/models/src/main/java/ar/edu/itba/paw/models/AdminAction.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V25__create_admin_actions_table.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V26__create_reports_table.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V31__add_product_review_status.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V32__add_report_back_and_forth.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V33__add_bulk_report_action.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V35__admin_invite_token.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V37__reports_product_reporter_unique.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/test/resources/schema.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/reports-repeated.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/reports-by-product.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/users.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/products.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/locations.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/actions.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/my-listings/reports.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/my-listings/report-respond.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/my-listings/product-reports.jsp`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/tags/admin-tabs.tag`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/tags/admin-reports-list-modal.tag`
