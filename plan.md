# Plan: Introduce PublicationDao and consolidate Publication as the central model

## Context

Currently the codebase has three separate concepts — `Product`, `Price`, and `Publication` — each with their own model, DAO, and service layer. `Publication` is just a thin wrapper that assembles the other two. Controllers and validators reach into `ProductService` and `PriceService` directly, creating fragmented ownership.

The goal is to make `Publication` the single domain entity: remove the `Product` model (flatten its fields into `Publication`), keep `Price` as a value object inside `Publication`'s price history, introduce a `PublicationDao` that owns the `products`, `prices`, and `product_images` tables, and collapse `ProductService`/`PriceService` into an expanded `PublicationService`. All controllers and validators are then updated to depend only on `PublicationService`.

---

## Phase 1 — Update the `Publication` model (`models` module)

**File:** `models/src/main/java/ar/edu/itba/paw/models/Publication.java`

Replace the current wrapper (`Product product`, `List<Price> prices`, `List<Image> images`) with a flat model that holds all product fields directly plus the price history list:

```java
public class Publication {
    private final Long id;            // the product's id
    private final Long providerId;
    private final String title;
    private final String description;
    private final Location location;
    private final Condition condition;
    private final Size size;
    private final String brand;
    private final Gender gender;
    private final Category category;
    private final ProductStatus status;
    private final List<Image> images;
    private final List<Price> prices;  // full history, ordered price_from ASC

    // constructor + getters
    public Price getCurrentPrice() { return prices.get(prices.size() - 1); }
}
```

**Delete:** `models/src/main/java/ar/edu/itba/paw/models/Product.java`
Keep: `models/src/main/java/ar/edu/itba/paw/models/Price.java` (still used as a value object in the history list)

---

## Phase 2 — Add `PublicationDao` interface (`persistence-contracts` module)

**New file:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PublicationDao.java`

```java
public interface PublicationDao {
    Publication createPublication(Long providerId, String title, String description,
                                  Location location, Condition condition, Size size,
                                  String brand, Gender gender, Category category,
                                  List<Image> images, BigDecimal amount, Currency currency);

    Optional<Publication> findByProductId(Long productId);
    List<Publication> findByProvider(Long providerId);
    List<Publication> findByLocation(Location location); // ACTIVE only

    Optional<Publication> updatePublication(Long productId, String title, String description,
                                            Location location, Condition condition, Size size,
                                            String brand, Gender gender, Category category,
                                            ProductStatus status);
    // updates only the products table; price is managed separately via updatePrice

    void updatePrice(Long productId, BigDecimal amount, Currency currency);
    // closes the current active price row (sets price_to = today) and inserts a new one (price_from = today, price_to = 9999-12-31)

    void addImages(Long productId, List<Image> images);
    void updateStatus(Long productId, ProductStatus status);
    boolean existsById(Long productId);
}
```

**Delete:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java`
**Delete:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PriceDao.java`

---

## Phase 3 — Add `PublicationJdbcDao` (`persistence` module)

**New file:** `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java`

Key implementation notes:
- Reuse `mapSize()` helper from `ProductJdbcDao` (same logic).
- `createPublication`: insert into `products` (via `SimpleJdbcInsert`), insert into `prices` with `price_from = today`, `price_to = 9999-12-31`, insert into `product_images`.
- `findByProductId` / `findByProvider` / `findByLocation`: two-step approach — one query for `products JOIN prices` (all history, `ORDER BY price_from ASC`), one query for images; merge in memory. Mirrors the existing JOIN pattern in `ProductJdbcDao.findByProvider`.
- `updatePublication`: `UPDATE products SET title = ?, ... WHERE id = ?`. Updates only the `products` table.
- `updatePrice`: `UPDATE prices SET price_to = today WHERE product_id = ? AND price_from <= today AND price_to >= today`, then `INSERT INTO prices` with today → 9999-12-31.
- `addImages`: same logic as existing `ProductJdbcDao.addImages`.
- `updateStatus`: `UPDATE products SET status = ? WHERE id = ?`.
- `existsById`: `SELECT COUNT(*) FROM products WHERE id = ?`.

**Delete:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java`
**Delete:** `persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java`

---

## Phase 4 — Update `PublicationService` interface (`service-contracts` module)

**File:** `service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java`

Absorb everything from `ProductService` and `PriceService`:

```java
public interface PublicationService {
    // Existing
    Publication getPublicationByProductId(long productId);
    List<Publication> getPublicationsByProvider(Long userId);
    Publication createPublication(Long userId, String title, String description,
                                  Location location, Condition condition, Size size,
                                  String brand, Gender gender, Category category,
                                  List<byte[]> imageBytes, BigDecimal price, Currency currency);
    Publication updatePublication(Long productId, String title, String description,
                                  Location location, Condition condition, Size size,
                                  String brand, Gender gender, Category category,
                                  List<byte[]> imageBytes, BigDecimal price, Currency currency,
                                  ProductStatus status);

    // From ProductService
    List<Publication> findByLocation(Location location);
    void updateStatus(Long productId, ProductStatus status);
    void validateSizeForCategory(Size size, Category category);

    // For validators
    boolean existsById(Long productId);
}
```

**Delete:** `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java`
**Delete:** `service-contracts/src/main/java/ar/edu/itba/paw/services/PriceService.java`

---

## Phase 5 — Rewrite `PublicationServiceImpl` (`services` module)

**File:** `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java`

- Remove dependencies on `ProductService` and `PriceService`.
- Inject `PublicationDao` and `ImageService` directly.
- `createPublication`: call `imageService.createImage(bytes)` for each byte[], then `publicationDao.createPublication(...)`.
- `updatePublication`: receives all parameters (product fields + price + images + status). Steps: (1) call `publicationDao.updatePublication(productId, title, ..., status)` to update the products table; (2) fetch the current publication via `publicationDao.findByProductId(productId)` and compare `getCurrentPrice()` with the received amount/currency — if different, call `publicationDao.updatePrice(productId, amount, currency)`; (3) if images were provided, call `publicationDao.addImages(productId, images)`; (4) return updated publication.
- `findByLocation`: delegate to `publicationDao.findByLocation(location)`.
- `updateStatus`: delegate to `publicationDao.updateStatus(...)`.
- `validateSizeForCategory`: move logic from `ProductServiceImpl` (category group checks using `CategoryGroup`).
- `existsById`: delegate to `publicationDao.existsById(...)`.

**Delete:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`
**Delete:** `services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java`

---

## Phase 6 — Update controllers (`webapp` module)

### `CatalogController`
- Remove `ProductService`, `PriceService` deps. Inject `PublicationService`.
- Replace `productService.findByLocation(location)` + per-product `priceService.getCurrentPrice(...)` with a single `publicationService.findByLocation(location)`.
- Pass `publications` list to the model (not `products` + `pricesByProductId`).

### `ProductController`
- Remove `ProductService`, `PriceService` deps. Inject `PublicationService`.
- Replace `productService.findById(id)` + `priceService.getCurrentPrice(id)` with `publicationService.getPublicationByProductId(id)`.
- Pass `publication` to the model (instead of separate `product` and `price`).

### `RentRequestController`
- Remove `ProductService`, `PriceService` deps. Inject `PublicationService`.
- Replace `productService.findById(...)` + `priceService.getCurrentPrice(...)` with `publicationService.getPublicationByProductId(...)`.

### `EditProductController`
- Remove `ProductService`, `PriceService` deps. Keep `PublicationService`.
- Replace `getProductOrThrow` with `getPublicationOrThrow` using `publicationService.getPublicationByProductId`.
- Replace `priceService.getPriceAt(id, LocalDate.now())` with `publication.getCurrentPrice()`.
- Replace `productService.updateStatus(...)` with `publicationService.updateStatus(...)`.

### `PublishProductController`
- Change `publication.getProduct().getId()` → `publication.getId()` (line 139).

---

## Phase 7 — Update validators (`webapp` module)

### `ExistingProductIdValidator`
- Replace `ProductService` with `PublicationService`.
- Replace `productService.findById(productId).isPresent()` with `publicationService.existsById(productId)`.

### `ProductSizeForCategoryValidator`
- Replace `ProductService` with `PublicationService`.
- `productService.validateSizeForCategory(...)` → `publicationService.validateSizeForCategory(...)`.

---

## Phase 8 — Update JSP views and tag files (`webapp` module)

### `WEB-INF/tags/product-card.tag`
- Change attribute type from `ar.edu.itba.paw.models.Product` to `ar.edu.itba.paw.models.Publication`.
- Rename parameter `product` → `publication` and update all `product.xxx` field references to `publication.xxx`.
- `price` attribute stays — callers pass `publication.currentPrice`.

### `WEB-INF/views/catalog/catalog.jsp`
- Change loop variable from `product` (with separate `pricesByProductId` map) to `publication`.
- Pass `publication` and `publication.currentPrice` to `<paw:product-card>`.
- Rename model attribute reference from `products` to `publications`.

### `WEB-INF/views/my-listings/products.jsp`
- Remove `<c:set var="product" value="${publication.product}" />` — use `publication` directly.
- Update `<c:url>` and `<paw:product-card>` calls accordingly.

### `WEB-INF/views/products/detail.jsp` and `WEB-INF/views/edit/index.jsp`
- Update to receive `publication` instead of separate `product` and `price` model attributes.
- Access fields via `publication.xxx` and `publication.currentPrice.xxx`.

---

## Phase 9 — Delete obsolete tests and add new ones

**Delete:**
- `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJdbcDaoTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java`
- `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java`
- `services/src/test/java/ar/edu/itba/paw/services/PriceServiceImplTest.java`

**Add:**
- `persistence/src/test/java/ar/edu/itba/paw/persistence/PublicationJdbcDaoTest.java`
  - Tests: `testCreatePublication`, `testFindByProductIdWhenExists`, `testFindByProductIdWhenNotExists`, `testFindByProvider`, `testFindByLocation`, `testUpdatePublicationFields`, `testUpdatePrice`, `testAddImages`, `testUpdateStatus`
- `services/src/test/java/ar/edu/itba/paw/services/PublicationServiceImplTest.java`
  - Tests for `createPublication`, `updatePublication`, `getPublicationByProductId`, `validateSizeForCategory`, `findByLocation`, etc.

---

## Verification

1. `mvn clean package` from project root — full build must pass.
2. `mvn test -pl persistence` — `PublicationJdbcDaoTest` must pass.
3. `mvn test -pl services` — `PublicationServiceImplTest` must pass.
4. `cd webapp && mvn jetty:run` — smoke test:
   - `/publish` → create a publication → verify redirect to `/products/{id}`.
  - `/catalog?location=...` → verify products and prices display correctly.
   - `/products/{id}` → verify product detail and price shown.
   - `/my-listings` → verify provider's publications listed with prices and status.
   - `/products/{id}/edit` → form pre-filled with current data, save works.
   - `/rent/manage?rentId=...` → price totals calculate correctly.
