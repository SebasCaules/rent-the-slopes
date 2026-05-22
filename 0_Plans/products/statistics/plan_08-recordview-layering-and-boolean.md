# Plan 08 — `recordView` boolean return + layering fix

## Motivation

Three related issues with the current view-recording flow:

1. **`ProductViewServiceImpl.recordView` is `void`.** Per `docs/testing.md`:
   > "Métodos `void` son los más difíciles de testear. […] casi siempre conviene cambiar la firma a `boolean` (o devolver el objeto creado / un resultado más rico) para poder assertar el retorno."

   The existing test class only covers the package-private `shouldRecord` helper. The public `recordView` (the actual contract) has no test of its observable outcome.

2. **`ProductController.productDetail` does two service calls back-to-back** (`getProductDetail` + `recordView`). The "loading a product detail for a viewer also records a view" decision is business logic and belongs in the service layer, not in the controller.

3. **`ProductViewServiceImpl` depends on `ProductService` only to read the provider id for the self-view check.** That extra `getProductById` query inside every `recordView` call is redundant whenever the caller has already loaded the product — which is exactly the case we are moving to.

The teacher asked specifically to make `getProductDetail` (or an equivalent service method) drive the `recordView` call so the controller only orchestrates one call.

## Investigation — callers of `getProductDetail`

Cannot simply make `getProductDetail` call `recordView` because not every caller is a "real" page view:

| Caller | File:line | Should record view? |
|---|---|---|
| `ProductController.productDetail` | `webapp/.../ProductController.java:75` | **Yes** — public detail page |
| `ProductController.renderProductDetail` | `webapp/.../ProductController.java:127` | **No** — re-render after `RentForm` validation error |
| `ProductServiceImpl.getOwnedProduct` | `services/.../ProductServiceImpl.java:91` | **No** — owner managing their own product |

Conclusion: keep `getProductDetail` as a pure read, and introduce a **new** composing method for the one caller that needs both behaviours.

## Design decision — where to put the composing method

`recordView` already has a self-view safeguard (`shouldRecord` returns false when viewer == provider). That makes the `getOwnedProduct` case (owner managing their own product) a no-op even if `recordView` were called from inside `getProductDetail`. So the obvious shortcut would be: just call `recordView` directly at the end of `getProductDetail` and let the existing checks handle the edge cases.

We considered four designs:

**Option A — separate `getProductDetailAndRecordView` on `ProductService`, with `@Lazy` to break the cycle.**
- `getProductDetail` stays a pure read; no double-counting on form-error re-render; no wasted query on owner screens.
- Requires `@Lazy` on the new injection because `ProductViewService` already depends on `ProductService`.
- `@Lazy` is a recognised escape hatch but it's also a code smell — it hides a design issue rather than fixing it.

**Option B — `getProductDetail` calls `recordView` directly.**
- Simpler API on `ProductService`.
- Closer to the teacher's literal instruction.
- `renderProductDetail` (form-error re-render) would `touch` the row → `view_count` inflation per real visit.
- `getOwnedProduct` pays a wasted `getProductById` query inside `recordView` just to detect self-view.
- Still needs `@Lazy` for the new `ProductService → ProductViewService` injection.

**Option C — put `getProductDetailAndRecordView` on `ProductViewService` (uses the existing dependency direction).**
- No `@Lazy` needed at first glance (the dependency `ProductViewService → ProductService` already exists).
- But a `Product`-returning method belongs on the service that owns `Product`, not on a tracking service — semantic mismatch.
- Worse: the self-invocation `this.recordView(...)` inside that method **bypasses Spring's AOP proxy**, so `@Async` would not apply. The view-record DB write would block the detail-page render — the exact behaviour `@Async` was added to avoid. Working around that re-introduces `@Lazy` (self-injection) and undoes the savings.

**Option D — eliminate the cycle at its root by passing `providerId` to `recordView` (chosen).**
- New signature: `boolean recordView(Long productId, Long providerId, Long viewerUserId)`.
- `ProductViewServiceImpl` no longer needs `ProductService` — the self-view check uses the passed-in `providerId` directly. The cycle disappears entirely.
- `ProductServiceImpl` injects `ProductViewService` **without** `@Lazy`. Clean wiring.
- The composing method lives where it semantically belongs (`ProductService`, the owner of `Product`).
- Bonus: removes the redundant `getProductById` query that `recordView` does today on every call — the composing method already has the loaded `Product`, so `product.getProviderId()` is free.
- The only direct caller of `recordView` after this change is `ProductServiceImpl.getProductDetailAndRecordView`, so widening the parameter list affects exactly one call site.

**Decision: Option D.** It is architecturally cleaner than A (no `@Lazy`), avoids the double-count and wasted-query downsides of B, sidesteps Option C's semantic mismatch and `@Async` self-invocation pitfall, and removes a pre-existing redundant query from the production hot path.

## Approach

### 1. Change `recordView` signature and return type

From:
```java
void recordView(Long productId, Long viewerUserId);
```
To:
```java
Boolean recordView(Long productId, Long providerId, Long viewerUserId);
```

Returns:
- `true` when a view row is inserted **or** an existing row is touched (i.e. the side effect happened).
- `false` in every short-circuit branch (`productId == null`, viewer equals provider, caught `RuntimeException`).

**Important: the return type is the boxed `Boolean`, not the primitive `boolean`.** `@Async` stays on the method. `ProductViewService` is an interface, so Spring uses a JDK dynamic proxy. For non-`Future`/non-`void` return types, Spring's async dispatcher returns `null` to the proxy. If the declared return type were primitive `boolean`, the proxy would have to unbox that `null` → `NullPointerException` propagated as HTTP 500. Boxed `Boolean` lets the proxy return `null` cleanly; the production caller (`getProductDetailAndRecordView`) discards the return value; and unit tests still observe `Boolean.TRUE`/`Boolean.FALSE` directly because `@InjectMocks` bypasses the proxy.

This is the pattern `docs/testing.md` recommends as the "narrow exception" for void-with-side-effect methods — adjusted to fit Spring's `@Async` proxy contract.

The internal `productService.getProductById(productId)` call inside `recordView` is removed: the self-view check now uses the `providerId` parameter directly.

### 2. Drop `ProductService` from `ProductViewServiceImpl`

`ProductViewServiceImpl` only uses `ProductService` for the self-view lookup. After Option D's signature change, that lookup is gone, so the field, constructor parameter, and `@Autowired` reference can all be removed. The class now depends only on `ProductViewDao`.

### 3. Refactor the `shouldRecord` helper

Today: `shouldRecord(Product product, Long viewerUserId)` with a null-product guard.
Tomorrow: `shouldRecord(Long providerId, Long viewerUserId)` — anonymous viewer (`null`) always records; otherwise compare `viewerUserId.equals(providerId)`.

The "null product" branch goes away: by the time `recordView` runs (called from `getProductDetailAndRecordView` after `getProductDetail` succeeded), the product is guaranteed to exist.

### 4. Add `getProductDetailAndRecordView` to `ProductService`

New method that composes the two existing operations:

```java
// service-contracts: ar.edu.itba.paw.services.ProductService
Product getProductDetailAndRecordView(Long productId, Long viewerUserId);
```

Implementation in `ProductServiceImpl`:

```java
@Override
@Transactional(readOnly = true)
public Product getProductDetailAndRecordView(final Long productId, final Long viewerUserId) {
    final Product product = getProductDetail(productId);
    productViewService.recordView(productId, product.getProviderId(), viewerUserId);
    return product;
}
```

The return value of `recordView` is intentionally not consumed (the boolean exists for the test, not for the caller). The `@Async` proxy on `recordView` ensures the view recording does not block the page render — the call goes through Spring's proxy because `productViewService` is a separate bean (no self-invocation pitfall).

### 5. Inject `ProductViewService` into `ProductServiceImpl` — no `@Lazy`

Because step 2 removed the reverse dependency, the cycle is gone. The new injection is a plain constructor parameter:

```java
@Autowired
public ProductServiceImpl(final ProductDao productDao,
                          final PriceService priceService,
                          final ProductImageService productImageService,
                          final UserService userService,
                          final EmailService emailService,
                          final ProductViewService productViewService) {
    ...
}
```

### 6. Update `ProductController`

Replace the two-call sequence:

```java
final Product product = productService.getProductDetail(id);
...
productViewService.recordView(id, loggedUser != null ? loggedUser.getId() : null);
```

with a single call:

```java
final Product product = productService.getProductDetailAndRecordView(
        id, loggedUser != null ? loggedUser.getId() : null);
```

Remove the `ProductViewService` field, constructor parameter, and import from `ProductController` (it has no other use in that controller).

`renderProductDetail` (the validation-error re-render) keeps using `getProductDetail` — that path should not record a view.

## File-by-file changes

### `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductViewService.java`
- Change `void recordView(Long productId, Long viewerUserId);` → `Boolean recordView(Long productId, Long providerId, Long viewerUserId);` (boxed `Boolean`, see step 1 for the JDK-proxy / `@Async` reason)
- Update Javadoc:
  - Add `providerId` parameter doc: the provider of the product, used for the self-view check; pass `product.getProviderId()` from a freshly loaded `Product`.
  - Document that it returns `true` when a view row is inserted or touched, `false` otherwise (no-op cases: null product id, self-view, internal failure).
  - Note that the intended caller is `ProductService.getProductDetailAndRecordView`; controllers should not call this directly.

### `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java`
- Add `Product getProductDetailAndRecordView(Long productId, Long viewerUserId);` with Javadoc explaining it composes `getProductDetail` + `recordView` and is the intended entry point for public detail pages.

### `services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java`
- Remove the `ProductService productService` field, the constructor parameter, and the `@Autowired` import if no longer needed.
- Change `recordView` signature to `Boolean recordView(Long productId, Long providerId, Long viewerUserId)` and `return true;` / `return false;` from each branch (the primitives auto-box).
- Inside `recordView`, delete the `productService.getProductById(productId)` lookup; use the `providerId` parameter in the self-view check instead.
- Refactor `shouldRecord` to `shouldRecord(Long providerId, Long viewerUserId)`:
  ```java
  /* package */ boolean shouldRecord(final Long providerId, final Long viewerUserId) {
      if (viewerUserId == null) return true;
      return !viewerUserId.equals(providerId);
  }
  ```
- Recommended branch outcomes for `recordView`:
  - `productId == null` → `return false;`
  - `shouldRecord(providerId, viewerUserId) == false` → log self-view skip + `return false;`
  - Anonymous insert succeeded → `return true;`
  - Identified viewer, existing row touched → `return true;`
  - Identified viewer, new row inserted → `return true;`
  - `catch (RuntimeException)` → log error + `return false;`

### `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`
- Add `private final ProductViewService productViewService;` field.
- Add it as a constructor parameter (no `@Lazy`).
- Implement `getProductDetailAndRecordView` as shown in step 4. Annotate `@Transactional(readOnly = true)` (matches `getProductDetail`).

### `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java`
- Remove `private final ProductViewService productViewService;` field, constructor parameter, and `import` line.
- In `productDetail`, replace the two calls with the single `getProductDetailAndRecordView` call.
- `renderProductDetail` is unchanged.

## Tests

### `services/src/test/java/ar/edu/itba/paw/services/ProductViewServiceImplTest.java`

Remove the `@Mock ProductService productService` — the SUT no longer depends on it.

**Update existing `shouldRecord` tests to the new signature** (`shouldRecord(Long providerId, Long viewerUserId)`):

1. `testShouldRecordWhenViewerIsProviderReturnsFalse` — `shouldRecord(VIEWER_ID, VIEWER_ID)` → false.
2. `testShouldRecordWhenViewerIsNotProviderReturnsTrue` — `shouldRecord(PROVIDER_ID, VIEWER_ID)` → true.
3. `testShouldRecordWhenViewerIsNullReturnsTrue` — `shouldRecord(PROVIDER_ID, null)` → true.

**Remove `testShouldRecordWhenProductIsNullReturnsFalse`** — that case is no longer reachable; the helper no longer takes a `Product`.

**Add new tests for `recordView` (now `boolean`)** — all follow AAA + naming from `docs/testing.md`:

```java
private static final Long PRODUCT_ID    = 10L;
private static final Long VIEWER_ID     = 1L;
private static final Long PROVIDER_ID   = 99L;
```

1. **`testRecordViewWhenProductIdIsNullReturnsFalse`**
   - Arrange: nothing
   - Exercise: `productViewService.recordView(null, PROVIDER_ID, VIEWER_ID)`
   - Assert: `Assertions.assertFalse(result)`

2. **`testRecordViewWhenViewerIsProviderReturnsFalse`**
   - Arrange: nothing (no DAO stubs needed — short-circuits before DAO)
   - Exercise: `recordView(PRODUCT_ID, VIEWER_ID, VIEWER_ID)`
   - Assert: `assertFalse`

3. **`testRecordViewWhenViewerIsAnonymousReturnsTrue`**
   - Arrange: nothing for the anonymous-insert path beyond letting `productViewDao.save(...)` accept any args (default mock behaviour returns `null`/void)
   - Exercise: `recordView(PRODUCT_ID, PROVIDER_ID, null)`
   - Assert: `assertTrue`

4. **`testRecordViewWhenViewerIsIdentifiedAndNewReturnsTrue`**
   - Arrange: mock `productViewDao.findByUserAndProduct(VIEWER_ID, PRODUCT_ID)` → `Optional.empty()`
   - Exercise: `recordView(PRODUCT_ID, PROVIDER_ID, VIEWER_ID)`
   - Assert: `assertTrue`

5. **`testRecordViewWhenViewerIsIdentifiedAndExistingReturnsTrue`**
   - Arrange: mock `findByUserAndProduct(...)` → `Optional.of(productViewMock)`
   - Exercise: `recordView(PRODUCT_ID, PROVIDER_ID, VIEWER_ID)`
   - Assert: `assertTrue`

6. **`testRecordViewWhenDaoThrowsRuntimeExceptionReturnsFalse`**
   - Arrange: mock `findByUserAndProduct(...)` to throw `new RuntimeException("boom")`
   - Exercise: `recordView(PRODUCT_ID, PROVIDER_ID, VIEWER_ID)`
   - Assert: `assertFalse` (the catch block returns false instead of letting `@Async` swallow it)

**Mockito rules to respect** (per `docs/testing.md`):
- No `Mockito.verify`. Behaviour is observed through the boolean return only.
- All `result` variables are `final`.
- `MockitoExtension` is `STRICT_STUBS`, so each `when(...)` must be exercised by the test it lives in — keep stubs minimal per test.

### `ProductServiceImplTest`

Add coverage for the new method. Add `@Mock private ProductViewService productViewService;` to the field list so `@InjectMocks` wires it.

1. **`testGetProductDetailAndRecordViewReturnsProductDetail`**
   - Arrange: stub everything that `getProductDetail(productId)` reaches (same setup as existing `getProductDetail` happy-path test). No special stubbing for `productViewService` needed — the mock's default `false` return is fine since the test does not assert it.
   - Exercise: `productService.getProductDetailAndRecordView(productId, viewerUserId)`
   - Assert: returned product equals the expected detail object (same assertions as the existing `getProductDetail` happy-path test).

No need for a "did it call recordView?" test — that would require `Mockito.verify`, which the cátedra forbids. The behavioural guarantee here is "returns the same product as `getProductDetail`"; the view-recording side effect is independently covered by the `ProductViewServiceImplTest` cases above.

## Out of scope

- Changing `recordView` to non-`@Async` (would force a synchronous DB write on every detail page).
- Touching `recordView`'s self-view logic beyond replacing the `Product` lookup with the `providerId` parameter (semantics stay identical).
- Cleaning up other circular dependencies in the project unrelated to this flow.

## Acceptance checklist

- [ ] `ProductViewService.recordView` is `Boolean recordView(Long productId, Long providerId, Long viewerUserId)` (boxed; primitive would NPE through the `@Async` JDK proxy).
- [ ] `recordView` returns `true` only when a row is inserted or touched; returns `false` in every short-circuit and in the `catch` block.
- [ ] `ProductViewServiceImpl` no longer depends on `ProductService` (field, constructor parameter, and import all gone).
- [ ] `shouldRecord` helper now takes `(Long providerId, Long viewerUserId)` and no longer has a "null product" branch.
- [ ] `ProductService.getProductDetailAndRecordView` exists, is `@Transactional(readOnly = true)`, and is the only place that combines the two operations.
- [ ] `ProductServiceImpl` injects `ProductViewService` **without** `@Lazy` and the app starts without circular-dependency errors (`mvn jetty:run` boots cleanly).
- [ ] `ProductController` no longer imports or injects `ProductViewService`.
- [ ] `ProductController.renderProductDetail` and `ProductServiceImpl.getOwnedProduct` still use plain `getProductDetail` (no view recorded on validation-error re-render or on owner management screens).
- [ ] `ProductViewServiceImplTest` no longer mocks `ProductService`; the three `shouldRecord` tests use the new signature; the obsolete null-product `shouldRecord` test is removed.
- [ ] `ProductViewServiceImplTest` has the 6 new `recordView` tests, all following AAA + naming convention.
- [ ] `ProductServiceImplTest` has a happy-path test for `getProductDetailAndRecordView`.
- [ ] `mvn test` passes.
- [ ] No `Mockito.verify` / `Mockito.spy` in any new test.
