# Plan: PublicationService Implementation

## Context

Controllers like `PublishProductController` and `EditProductController` currently orchestrate multiple service calls (`productService.createProduct()` + `priceService.createPrice()`, etc.) directly. This spreads coordination logic across the web layer. The goal is to introduce `PublicationService` as a "super-service" that encapsulates this orchestration, so controllers only make a single call with complete publication data.

---

## Phase 1: Leave `PublicationJdbcDao` as a stub

**File:** `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java`

No implementation needed for now. DAOs must not call other DAOs — assembly of cross-table aggregates belongs in the service layer. Leave the class as an empty `@Repository` stub for future use (e.g., search/filter queries with complex SQL JOINs).

---

## Phase 2: No changes to `PublicationDao` interface

**File:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PublicationDao.java`

No changes needed at this stage.

---

## Phase 3: Extend `PublicationService` interface

**File:** `service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java`

Add two new methods:

```java
Publication createPublication(
    Long userId,
    String title, String description,
    Location location, Condition condition, Size size,
    String brand, Gender gender, Category category,
    List<byte[]> imageBytes,
    BigDecimal price, Currency currency,
    ProductStatus status
);

Publication updatePublication(
    Long productId,
    String title, String description,
    Location location, Condition condition, Size size,
    String brand, Gender gender, Category category,
    List<byte[]> imageBytes,         // empty list = no image change
    BigDecimal price, Currency currency,
    ProductStatus status
);
```

Keep existing `getPublicationByProductId(long productId)`.

---

## Phase 4: Implement `PublicationServiceImpl`

**File:** `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java`

Inject via constructor: `ProductService`, `PriceService` (both interfaces from `service-contracts`). No DAOs injected — `PublicationServiceImpl` only calls other services.

### `getPublicationByProductId(long productId)`
1. Call `productService.findById(productId).orElseThrow()` → returns `Product` (already contains `List<Image>`)
2. Call `priceService.getPriceHistory(productId)` → returns `List<Price>`
3. Return `new Publication(product, prices, product.getImages())`

### `createPublication(...)`
1. Call `productService.createProduct(userId, title, description, location, condition, size, brand, gender, category, imageBytes)` → returns `Product`
2. Call `productService.updateStatus(product.getId(), status)`
3. Call `priceService.createPrice(product.getId(), price, currency, LocalDate.now(), LocalDate.of(9999, 12, 31))`
4. Return `getPublicationByProductId(product.getId())`

### `updatePublication(...)`
1. Call `productService.updateProduct(productId, title, description, location, condition, size, brand, gender, category)`
2. Call `productService.updateStatus(productId, status)`
3. If `imageBytes` is not empty: call `productService.addImages(productId, imageBytes)`
4. Check current price: `priceService.getPriceAt(productId, LocalDate.now())`
5. If price changed (amount or currency differs): call `priceService.updatePrice(productId, price, currency)`
6. Return `getPublicationByProductId(productId)`

---

## Phase 5: Refactor `PublishProductController`

**File:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java`

- Add `PublicationService publicationService` (inject, remove `priceService` if only used here)
- Replace in `createProduct()`:
  - Remove: `productService.createProduct(...)` + `priceService.createPrice(...)`
  - Add: `Publication pub = publicationService.createPublication(loggedUser.getId(), ..., imageBytes, form.getPrice(), form.getCurrency())`
  - Use `pub.getProduct().getId()` for the redirect URL

---

## Phase 6: Refactor `EditProductController`

**File:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java`

- Add `PublicationService publicationService` (inject, remove `priceService` if only used here)
- Replace in `saveEdit()`:
  - Remove: `productService.updateProduct(...)`, `productService.addImages(...)`, `priceService.getPriceAt(...)`, `priceService.updatePrice(...)`
  - Add: `publicationService.updatePublication(id, ..., imageBytes, form.getPrice(), form.getCurrency())`

---

## Critical Files

| File | Action |
|------|--------|
| `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java` | Leave as stub |
| `service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java` | Add 2 methods |
| `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java` | Implement all 3 methods |
| `webapp/.../controller/PublishProductController.java` | Refactor createProduct() |
| `webapp/.../controller/EditProductController.java` | Refactor saveEdit() |

---

## Reused Existing Code

- `productService.createProduct()` — `ProductServiceImpl` (keeps all validation logic)
- `productService.updateProduct()` — `ProductServiceImpl`
- `productService.addImages()` — `ProductServiceImpl`
- `priceService.createPrice()` — `PriceServiceImpl`
- `priceService.updatePrice()` — `PriceServiceImpl`
- `priceService.getPriceAt()` — `PriceServiceImpl` (for checking price change in update flow)

---

## Verification

1. Run `mvn clean package` from project root — should compile without errors
2. Start server: `cd webapp && mvn jetty:run`
3. Log in and publish a new product → confirm product + price appear in DB and redirect works
4. Edit that product (change price, change images) → confirm changes persist
5. Check that `PublishProductController` no longer injects `priceService` (if it was the only caller)
6. Run `mvn test -pl services` — existing service tests should still pass
