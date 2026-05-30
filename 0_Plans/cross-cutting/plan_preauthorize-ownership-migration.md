# Plan — `@PreAuthorize` for resource ownership; remove service-layer ownership gates

## Context

The cátedra flagged (TP1 §2.1 + TP2 §4.1 #11, doble penalización por reincidencia) that **authorization/ownership must be declarative at the web layer** (`@PreAuthorize` on controllers **or** rules in `WebAuthConfig`) and that there must be **zero authorization decisions made inside services**. Goal: good `@PreAuthorize` usage; fine-grained *business* validations in services are fine, but ownership gates like the ones in `RentServiceImpl` must be corrected.

Current state (confirmed by reading the code):

- **Rents** are already gated declaratively at the web layer — `WebAuthConfig` `.access(...)` lambdas backed by `RentAccessHandler` / `ProductAccessHandler` (`canCreateRent`, `canAccessAsProvider/Renter/Participant`). This is cátedra-acceptable. **Kept as-is.**
- **Products, reports, reviews, cancel-rent** are gated **only inside the service** via methods that throw `ForbiddenException` — `ProductServiceImpl.getOwnedProduct(id,userId)`, `RentServiceImpl.cancelRent(rentId,userId)`, `ReviewServiceImpl.createReview(userId,…)`, `ReportServiceImpl.findByIdForProvider` / `respondToAdmin`. For the product-owner endpoints there is **no web-layer ownership barrier at all** (`/products/{id}/edit|status|replicate|pauses|availability|stats`, `/my-listings/**` fall through to `anyRequest().hasAnyRole(...)`). This is the exact flagged anti-pattern.
- No `@PreAuthorize` exists anywhere; method security is not enabled. Spring Security is **5.8.10** (`@EnableMethodSecurity(prePostEnabled=true)` available).

**Chosen approach (confirmed with user):**
- **Targeted scope** — leave the working rent `WebAuthConfig` handlers; add `@PreAuthorize` only where the service is currently the sole barrier (products + provider-reports). Reviews and cancel-rent already have a web-layer barrier (`canAccessAsRenter` / `canAccessAsParticipant`), so they get **no** new `@PreAuthorize` — only the redundant service check is removed.
- **Remove** the service-layer ownership checks (strip the authz params + `ForbiddenException` throws). Services keep only business validations (state machine, CBU, dates, duplicate-review, self-report, UNDER_REVIEW, block-date).

> **Implementation deviation:** after the core refactor, commit `cdf99ac4` also moved the rent requestMatchers out of `WebAuthConfig` and onto the controllers as `@PreAuthorize("@rentAccessHandler.can*(authentication, #rentId)")`. The final architecture is therefore a **unified `@PreAuthorize` approach** for all per-resource access; `WebAuthConfig` retains only coarse rules (public matchers, `/admin/**`, `anyRequest().hasAnyRole(...)`). `docs/security.md` reflects this final state.

## Critical mechanism notes

1. **Method security is enforceable here.** `web.xml` gives the `DispatcherServlet` an `AnnotationConfigWebApplicationContext` with **no** `contextConfigLocation`, so its servlet context is empty and every bean (controllers via `WebConfig`'s `@ComponentScan`, plus `WebAuthConfig`) lives in the single **root** context. Enabling method security in that context proxies the controllers, so `@PreAuthorize` on controller methods is enforced.
2. **`@EnableMethodSecurity(prePostEnabled=true)`** goes on `WebAuthConfig`. It defaults to CGLIB proxies (`proxyTargetClass=true`) → `@RequestMapping` on the concrete controller class is still detected. Smoke-test all previously-working endpoints after enabling (a proxying regression would show up as 404s).
3. **SpEL parameter names are fragile without `-parameters`.** Annotate the gated path-variable params with `@org.springframework.security.access.method.P("id")` (and `@P("productId")` / `@P("reportId")`) so `#id` resolves regardless of compiler flags — mirrors the project's own "always name `@PathVariable` explicitly" rule. SpEL root already exposes `authentication`.
4. **Lazy navigation in handlers is safe** — `OpenEntityManagerInViewFilter` (in `web.xml`) keeps the JPA session open across the request, so `ReportAccessHandler` can navigate `report.getProduct().getProvider()`.

## Implementation

### 1. Enable method security + access handlers (`webapp/.../auth`, `webapp/.../config`)
- `WebAuthConfig.java`: add `@EnableMethodSecurity(prePostEnabled = true)` (fallback to `@EnableGlobalMethodSecurity(prePostEnabled=true)` only if the 5.8 build rejects the modern annotation). Leave the existing rent `.access(...)` rules and matchers untouched.
- `ProductAccessHandler.java`: add a `Long` overload `isOwner(Authentication auth, Long productId)`; keep the existing `String` overload (still used by `WebAuthConfig` + `RentAccessHandler`) — parse and delegate.
- New `ReportAccessHandler.java` (`@Component`, in `webapp.auth`): `boolean isProviderOfReport(Authentication auth, Long reportId)` → resolves user id via `AuthSupport.resolveUserId`, loads `reportService.findById(reportId)`, returns `report.getProduct().getProvider().getId().equals(userId)`; false on missing/anonymous.

### 2. Add `@PreAuthorize` to the controller methods that lack a web-layer ownership barrier
Use `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` (or `#productId`), and `@P("…")` on the path var:
- `EditProductController` — `editForm` (GET), `saveEdit` (POST), `updateStatus` (POST) → `#id`.
- `ReplicateProductController` — `replicateForm` (GET), `submitReplicate` (POST) → `#id`.
- `PausesController` — `managePauses` (GET), `createPause` (POST), `deletePause` (POST) → `#productId`.
- `ProductAvailabilityController` — `availability` (GET) → `#id`.
- `ProductStatisticsController` — `productStats` (GET) → `#id`.
- `MyListingsProductReportsController` — `productReports` (GET) → `#productId`.
- `MyListingsReportsController` — `respondView` (GET `/{reportId}`) and `respond` (POST `/{reportId}/respond`) → `@PreAuthorize("@reportAccessHandler.isProviderOfReport(authentication, #reportId)")`. The list view `/my-listings/reports` (GET) is inherently scoped by provider id → no annotation.

### 3. Strip ownership out of the services (contracts + impls + controller calls)
Replace the removed authz loader with the existing non-authz loaders: `getProductById` (light, throws 404) or `getProductDetail` (full price bundle, throws 404). Keep all **business** validations.

- **`ProductService` / `ProductServiceImpl`**: delete `getOwnedProduct(Long,Long)` from contract + impl.
  - `updateProduct(...)`: drop the `userId` param; replace `getOwnedProduct(productId,userId)` with `getProductDetail(productId)` (needs the default/special price bundle); keep the `UNDER_REVIEW` `ConflictException`; log `providerId` from `product.getProviderId()`.
  - `updateStatus(...)`: drop the `userId` param; replace with `getProductById(productId)`; keep `UNDER_REVIEW` check; log `providerId` from the product.
  - Controllers (`EditProductController`) call the new signatures; load the product for the view via `getProductDetail(id)`.
- **`RentService` / `RentServiceImpl`**: `cancelRent(rentId, userId)` — **keep** `userId` (needed to compute `cancelledByProvider`), but replace the `.filter(matchesParticipant).orElseThrow(ForbiddenException)` with `rentDao.findById(rentId).orElseThrow(RentNotFoundException)`; keep the `APPROVED`-only `InvalidRentStateException`. **Keep** `isProvider/isRenter/isParticipant` and `findOwnedByProvider/Renter/Participant` — they are ownership *queries* consumed by the web-layer `RentAccessHandler`, not authorization *decisions*. `matchesParticipant` stays (used by `findOwnedByParticipant`).
- **`ReviewService` / `ReviewServiceImpl`**: `createReview(userId, rentId, rating, comment)` → `createReview(rentId, rating, comment)` (`userId` used *only* for the renter `ForbiddenException`; web layer already gates `/rents/{rentId}/review` via `canAccessAsRenter`). Keep `REVIEWABLE_STATUSES` + duplicate checks. Update `RentRequestController.submitReview` call. `isEligibleForReview(userId,rentId)` unchanged.
- **`ReportService` / `ReportServiceImpl`**:
  - Add `Optional<Report> findById(Long reportId)` (loads product+provider) to the contract; remove `findByIdForProvider(Long,Long)`.
  - `respondToAdmin(providerId, reportId, response)` → `respondToAdmin(reportId, response)`: remove the not-owner `ForbiddenException` block; keep `MissingRequiredFieldException` + the `PENDING` / `hasAdminQuestion` / `hasProviderResponse` `ConflictException`s; log `providerId` derived from `report.getProduct().getProvider().getId()`.
  - `MyListingsReportsController` calls `findById(reportId).orElseThrow(404)` and `respondToAdmin(reportId, response)`.
  - `submitReport` self-report rule (`reporter != owner`) is a **business rule** — keep.
- **`BlockService` / `BlockServiceImpl`**:
  - `createManualBlock(blockFrom, blockTo, productId, requesterId)` → drop `requesterId`; remove the `getOwnedProduct` call; keep `InvalidBlockDateException`.
  - `deleteManualBlock(blockId, requesterId)` → `deleteManualBlock(productId, blockId)`: load the block, verify `block.getProduct().getId().equals(productId)` else `ResourceNotFoundException` (path-integrity, not ownership — ownership is the `@PreAuthorize` on `#productId`). Update `PausesController`.
- **`ProductStatisticsService` / `ProductStatisticsServiceImpl`**: `getStatistics(productId, viewerUserId)` → `getStatistics(productId)`; replace `getOwnedProduct(productId, viewerUserId)` with `getProductById(productId)` **iff** the loaded `Product` is still used downstream — otherwise drop the load entirely. Update `ProductStatisticsController`.

### 4. Tests (`services/src/test`)
Update mocks to the new signatures/loaders and **remove tests for the deleted authorization behavior** (cross-user 403 paths are now a web-layer concern the service-test harness doesn't cover):
- `ProductServiceImplTest`: delete `testGetOwnedProduct*` (incl. not-owner `ForbiddenException`); retarget `updateProduct`/`updateStatus` tests to mock `getProductDetail`/`getProductById` + new param lists.
- `ProductStatisticsServiceImplTest`: change `getOwnedProduct(PRODUCT_ID, VIEWER_ID)` mocks → `getProductById(PRODUCT_ID)`; drop `VIEWER_ID`; remove not-owner test.
- `RentServiceImplTest`: keep `findOwnedByX` tests; replace the `cancelRent`-not-participant `ForbiddenException` test; keep happy + `InvalidRentState`.
- `ReviewServiceImplTest`: new `createReview(rentId,…)` signature; remove the not-renter `ForbiddenException` test; keep eligibility/duplicate.
- `ReportServiceImplTest`: adapt `findByIdForProvider` tests to `findById`; `respondToAdmin` tests drop `providerId` + remove not-owner test; keep state-check tests.
- `BlockServiceImplTest` (if present): new signatures + path-integrity 404.

### 5. Docs + cleanup
- `docs/security.md`: replace the "do not use `@PreAuthorize` / ownership lives in services via `findOwnedByX`" guidance with the new convention — product/report ownership via `@PreAuthorize` on controllers (backed by `ProductAccessHandler`/`ReportAccessHandler`, method security on `WebAuthConfig`); rents via `WebAuthConfig` `.access()` handlers; services expose ownership *queries* only; `@PreAuthorize` still **never** in services.
- `service-contracts/.../LocationService.java`: fix the Javadoc that falsely claims "enforced via `@PreAuthorize` in the impl" — admin location endpoints are gated by the `/admin/**` `hasRole("ADMIN")` matcher.

## Verification

1. `mvn clean package` — full compile + all persistence/service tests green.
2. `cd webapp && mvn jetty:run` — smoke-test every previously-working endpoint (no surprise 404s from proxying).
3. Manual cross-user denial: as user A, hit B's `/products/{id}/edit|status|replicate|pauses|availability|stats`, `/my-listings/products/{id}/reports`, `/my-listings/reports/{reportId}…` → **403**. Owner → success. Rent flows unchanged.
4. Confirm zero `@PreAuthorize` in any `services/` class and zero `ForbiddenException` for pure ownership in the changed service methods.
