# Plan: Refactor Publication → Product (Model, Persistence, Service, Tests)

> **Note:** Save a copy of this plan to `0_Plans/publication_fixes.md` at the start of implementation.

## Context

The codebase uses the name `Publication` for what is conceptually a `Product`. This refactor renames it throughout all layers and splits the monolithic `PublicationJdbcDao` (which handles products, prices, and images) into three focused DAOs — one per table. The service layer is similarly split so each sub-service owns its table's write operations, and the `ProductService` orchestrates them.

---

## Phase 1 — Rename the Model

### File rename
- `models/src/main/java/ar/edu/itba/paw/models/Publication.java` → `Product.java`

### Class rename
- `public class Publication` → `public class Product`
- All constructors, references, and Javadoc updated to say `Product`

### Cascading reference updates (all files that import/use `Publication`)
Everywhere `Publication` appears as a type, variable, or import, replace with `Product`. Key locations:
- `models/ar/edu/itba/paw/models/Rent.java` — field `Publication product` → `Product product`
- `service-contracts/ar/edu/itba/paw/services/dto/RentManageView.java` — field type
- `service-contracts/ar/edu/itba/paw/services/FavoriteService.java` — return type `List<Publication>` → `List<Product>`
- All controller files (ProductController, PublishProductController, EditProductController, CatalogController, MyListingsController, FavoritesController)
- All validator files (ExistingProductIdValidator, NotSelfProviderValidator, ProductSizeForCategoryValidator)
- `webapp/auth/RentAccessHandler.java`

---

## Phase 2 — Persistence Layer Refactor

### 2a. Rename PublicationDao → ProductDao

**File:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PublicationDao.java` → `ProductDao.java`

**Method changes** (rename Publication→Product in method names, remove price/image write operations):
| Old method | New method / action |
|---|---|
| `createPublication(...)` | `createProduct(...)` — inserts only into `products` table, returns `Product` (no prices/images) |
| `findByProductId(Long)` | `findById(Long)` — returns `Product` with no prices/images (shells assembled by service) |
| `findByProvider(Long)` | keep, returns list of shell Products |
| `findByLocation(Location)` | keep |
| `updateProduct(...)` | keep (only touches `products` table) |
| `updatePrice(...)` | **removed** → moves to `PriceDao` |
| `addImages(...)` | **removed** → moves to `ProductImageDao` |
| `updateStatus(...)` | keep |
| `existsById(Long)` | keep |
| `findByIds(Collection<Long>)` | keep — does JOIN with prices for current price; images assembled by service |
| `findByCriteria(CatalogCriteria)` | keep — does JOIN with prices (needed for ordering); images assembled by service via `ProductImageService.findByProductIds()` |

### 2b. Rename PublicationJdbcDao → ProductJdbcDao

**File:** `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java` → `ProductJdbcDao.java`

**Changes:**
- Implements `ProductDao`
- Remove `pricesInsert` (SimpleJdbcInsert) — moves to `PriceJdbcDao`
- `createProduct(...)` — INSERT into `products` only; returns `Product` shell
- Remove `updatePrice(...)` method body
- Remove `addImages(...)` method body
- Remove private helper `queryPrices(productId)` — equivalent moves to `PriceJdbcDao`
- Remove private helper `queryImages(productId)` — equivalent moves to `ProductImagesJdbcDao`
- Remove private helper `queryImageRefsBatch(productIds)` — equivalent moves to `ProductImagesJdbcDao`
- Keep `findByCriteria`, `findByIds`, `findByProvider`, `findByLocation`, `existsById`, `updateProduct`, `updateStatus`
- `findByCriteria` returns `Page<Product>` with prices populated from the SQL JOIN (needed for price ordering), but images empty — service adds images via `ProductImageService`
- `findById` returns shell `Product` (no prices, no images) — service assembles

### 2c. New: PriceDao interface

**File:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PriceDao.java`

```java
Price createPrice(Long productId, BigDecimal amount, Currency currency);
void updatePrice(Long productId, BigDecimal amount, Currency currency);
List<Price> findByProductId(Long productId);          // all historical prices ordered by date
Optional<Price> findCurrentByProductId(Long productId); // current price (date between from/to)
List<Price> findCurrentByProductIds(Collection<Long> productIds); // batch, for findByIds
```

### 2d. New: PriceJdbcDao implementation

**File:** `persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java`

- Implements `PriceDao`
- Uses `SimpleJdbcInsert` for `prices` table
- `createPrice` — INSERT with `price_from=TODAY`, `price_to=9999-12-31`
- `updatePrice` — closes current price (UPDATE `price_to=TODAY`), then inserts new price row (same as old `PublicationJdbcDao.updatePrice`)
- `findByProductId` — `SELECT * FROM prices WHERE product_id = ? ORDER BY price_from` (was `queryPrices`)
- `findCurrentByProductId` — `SELECT * FROM prices WHERE product_id = ? AND price_from <= CURRENT_DATE AND price_to > CURRENT_DATE`
- `findCurrentByProductIds` — batch version for multiple product IDs

### 2e. New: ProductImageDao interface

**File:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java`

```java
void addImages(Long productId, List<Image> images);      // Image objects already created by ImageService
List<Image> findByProductId(Long productId);             // images for one product, ordered by position
Map<Long, List<Image>> findByProductIds(Collection<Long> productIds); // batch (was queryImageRefsBatch)
```

### 2f. New: ProductImagesJdbcDao implementation

**File:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java`

- Implements `ProductImageDao`
- `addImages` — gets max position, then inserts into `product_images` (was `PublicationJdbcDao.addImages`)
- `findByProductId` — `SELECT image_id, position FROM product_images WHERE product_id = ? ORDER BY position` joined with `images`
- `findByProductIds` — batch query (was `queryImageRefsBatch`); returns `Map<Long, List<Image>>` keyed by productId

---

## Phase 3 — Service Layer Refactor

### 3a. Rename PublicationService → ProductService

**File:** `service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java` → `ProductService.java`

**Method renames:**
| Old | New |
|---|---|
| `getPublicationByProductId(long)` | `getProductById(long)` |
| `getOwnedPublication(long, Long)` | `getOwnedProduct(long, Long)` |
| `getPublicationsByProvider(Long)` | `getProductsByProvider(Long)` |
| `createPublication(...)` | `createProduct(...)` |
| `updateProduct(...)` | keep |
| `findByLocation(Location)` | keep |
| `updateStatus(...)` | keep |
| `validateSizeForCategory(...)` | keep |
| `existsById(Long)` | keep |
| `searchCatalog(CatalogCriteria)` | keep |

### 3b. Rename PublicationServiceImpl → ProductServiceImpl

**File:** `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java` → `ProductServiceImpl.java`

**Dependency changes:**
- Remove direct `PublicationDao` usage for price/image writes
- Inject `PriceService priceService` (new)
- Inject `ProductImageService productImageService` (new)
- **Remove** `ImageService imageService` — `ProductImageService` now owns that responsibility

**`createProduct(...)` flow:**
1. `Product shell = productDao.createProduct(...)` — INSERT into products
2. `priceService.createPrice(shell.getId(), amount, currency)` — INSERT into prices
3. `productImageService.addImages(shell.getId(), List<byte[]> imageBytes)` — ProductImageService converts bytes → Images via ImageService, then inserts into product_images
4. Return assembled `Product` (fetch full via `getProductById`)

**`updateProduct(...)` flow:**
1. Validate ownership via `getOwnedProduct()`
2. `productDao.updateProduct(...)` — UPDATE products
3. If price changed: `priceService.updatePrice(productId, amount, currency)`
4. If new images provided: `productImageService.addImages(productId, List<byte[]> imageBytes)`
5. Return updated product via `getProductById(productId)`

**`getProductById(long)` flow (service-level assembly):**
1. `Product shell = productDao.findById(productId)` — throws ResourceNotFoundException if absent
2. `List<Price> prices = priceService.findByProductId(productId)`
3. `List<Image> images = productImageService.findByProductId(productId)`
4. Return `new Product(shell.getId(), shell.getProviderId(), ..., images, prices)`

**`getProductsByProvider(Long)` flow:**
1. `List<Product> shells = productDao.findByProvider(providerId)`
2. For each shell: assemble via PriceService + ProductImageService (or batch if needed)

**`searchCatalog(CatalogCriteria)` flow:**
1. Normalize criteria (unchanged logic)
2. `Page<Product> page = productDao.findByCriteria(criteria)` — products have prices from JOIN, no images
3. `List<Long> ids = page.getContent().stream().map(Product::getId).toList()`
4. `Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids)`
5. Reassemble each product with its images; return `Page<Product>`

### 3c. New: PriceService interface

**File:** `service-contracts/src/main/java/ar/edu/itba/paw/services/PriceService.java`

```java
Price createPrice(Long productId, BigDecimal amount, Currency currency);
void updatePrice(Long productId, BigDecimal amount, Currency currency);
List<Price> findByProductId(Long productId);
```

### 3d. New: PriceServiceImpl

**File:** `services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java`

- Injects `PriceDao priceDao`
- Delegates all methods directly to DAO

### 3e. New: ProductImageService interface

**File:** `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java`

```java
void addImages(Long productId, List<byte[]> imageBytes);   // converts bytes→Images, then inserts
List<Image> findByProductId(Long productId);
Map<Long, List<Image>> findByProductIds(Collection<Long> productIds);
```

### 3f. New: ProductImageServiceImpl

**File:** `services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java`

- Injects `ProductImageDao productImageDao`
- Injects `ImageService imageService`
- `addImages(productId, imageBytes)`:
  1. For each `byte[]`: call `imageService.createImage(bytes)` → `Image`
  2. Call `productImageDao.addImages(productId, images)`
- `findByProductId` and `findByProductIds`: delegate directly to DAO

---

## Phase 4 — Update Controllers, Validators, Auth

All references to `PublicationService` → `ProductService`, `Publication` type → `Product` type, and renamed method calls:

| File | Changes |
|---|---|
| `ProductController.java` | `publicationService.getPublicationByProductId` → `productService.getProductById` |
| `PublishProductController.java` | `publicationService.createPublication` → `productService.createProduct` |
| `EditProductController.java` | `getOwnedPublication` → `getOwnedProduct`, `updateProduct` unchanged |
| `CatalogController.java` | `publicationService.searchCatalog` → `productService.searchCatalog` |
| `MyListingsController.java` | `publicationService.getPublicationsByProvider` → `productService.getProductsByProvider` |
| `ExistingProductIdValidator.java` | `publicationService.existsById` → `productService.existsById` |
| `NotSelfProviderValidator.java` | `publicationService.getPublicationByProductId` → `productService.getProductById` |
| `ProductSizeForCategoryValidator.java` | `publicationService.validateSizeForCategory` → `productService.validateSizeForCategory` |
| `RentAccessHandler.java` | `publicationService.getPublicationByProductId` → `productService.getProductById` |

---

## Phase 5 — Update Tests

### Persistence tests

**Rename:** `PublicationJdbcDaoTest.java` → `ProductJdbcDaoTest.java`
- All test method names and helpers updated
- Helper `insertProduct(...)` unchanged (tests the products table)
- Remove test coverage for `updatePrice` and `addImages` (those move to new test classes)

**New:** `PriceJdbcDaoTest.java`
- Tests: `createPrice`, `updatePrice`, `findByProductId`, `findCurrentByProductId`
- Uses HSQLDB + `@Transactional` + `@Rollback`

**New:** `ProductImagesJdbcDaoTest.java`
- Tests: `addImages`, `findByProductId`, `findByProductIds` (batch)
- Uses HSQLDB + `@Transactional` + `@Rollback`

### Service tests

**Rename:** `PublicationServiceImplTest.java` → `ProductServiceImplTest.java`
- `@Mock PublicationDao publicationDao` → `@Mock ProductDao productDao`
- Add `@Mock PriceService priceService`
- Add `@Mock ProductImageService productImageService`
- `@InjectMocks PublicationServiceImpl` → `@InjectMocks ProductServiceImpl`
- Update test assertions for new orchestration flow (verify PriceService/ProductImageService calls via Assertions, not Mockito.verify)

**New:** `PriceServiceImplTest.java`
- `@Mock PriceDao priceDao`
- `@InjectMocks PriceServiceImpl priceService`
- Tests: createPrice, updatePrice, findByProductId

**New:** `ProductImageServiceImplTest.java`
- `@Mock ProductImageDao productImageDao`
- `@InjectMocks ProductImageServiceImpl productImageService`
- Tests: addImages, findByProductId, findByProductIds

---

## Critical Files

| File | Action |
|---|---|
| `models/.../models/Publication.java` | Rename to `Product.java` |
| `persistence-contracts/.../PublicationDao.java` | Rename to `ProductDao.java`, remove price/image write methods |
| `persistence-contracts/.../PriceDao.java` | **CREATE** |
| `persistence-contracts/.../ProductImageDao.java` | **CREATE** |
| `persistence/.../PublicationJdbcDao.java` | Rename to `ProductJdbcDao.java`, remove price/image logic |
| `persistence/.../PriceJdbcDao.java` | **CREATE** |
| `persistence/.../ProductImagesJdbcDao.java` | **CREATE** |
| `service-contracts/.../PublicationService.java` | Rename to `ProductService.java`, rename methods |
| `service-contracts/.../PriceService.java` | **CREATE** |
| `service-contracts/.../ProductImageService.java` | **CREATE** |
| `services/.../PublicationServiceImpl.java` | Rename to `ProductServiceImpl.java`, inject PriceService + ProductImageService |
| `services/.../PriceServiceImpl.java` | **CREATE** |
| `services/.../ProductImageServiceImpl.java` | **CREATE** |
| `persistence/.../test/PublicationJdbcDaoTest.java` | Rename to `ProductJdbcDaoTest.java` |
| `persistence/.../test/PriceJdbcDaoTest.java` | **CREATE** |
| `persistence/.../test/ProductImagesJdbcDaoTest.java` | **CREATE** |
| `services/.../test/PublicationServiceImplTest.java` | Rename to `ProductServiceImplTest.java` |
| `services/.../test/PriceServiceImplTest.java` | **CREATE** |
| `services/.../test/ProductImageServiceImplTest.java` | **CREATE** |
| All controllers, validators, auth | Update imports and method names |

---

## Verification

1. `mvn clean package` — full build passes with no compilation errors
2. `mvn test -pl persistence` — all DAO tests pass (ProductJdbcDaoTest, PriceJdbcDaoTest, ProductImagesJdbcDaoTest)
3. `mvn test -pl services` — all service tests pass
4. `cd webapp && mvn jetty:run` — app starts; manually test:
   - Catalog page loads with products and prices
   - Product detail page shows images and price history
   - Publish product form creates a product
   - Edit product form updates product, triggers new price row on change
   - My Listings shows user's products
