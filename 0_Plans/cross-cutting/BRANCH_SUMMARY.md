# Branch Summary — `hibernate` vs `main`

> Generated: 2026-05-16
> Branch: `hibernate`
> Scope: 135 files changed, ~11 400 insertions, ~4 800 deletions

> ⚠️ **Snapshot histórico (2026-05-16) — no es el estado actual.** Documento de punto-en-el-tiempo
> del merge de la branch `hibernate`. Varios detalles ya evolucionaron y **no** deben tomarse como
> verdad presente: los `*JdbcDao` legacy ya no existen (no quedan `@Deprecated`, fueron eliminados);
> `Product.images` hoy es `@Transient` hidratado por el service (no `@ManyToMany`); `User.role` es un
> único `UserRole` vía `@Convert` (no `Set<UserRole>`). Para el estado verificado de la migración ver
> [`../audits/ad-hoc/hibernate-jpa-migration-audit.md`](../audits/ad-hoc/hibernate-jpa-migration-audit.md).

---

## 1. JPA/Hibernate Migration (full DAO layer)

All seven domain DAOs were migrated from `JdbcTemplate` / `SimpleJdbcInsert` to **JPA + Hibernate via `EntityManager`**. The old JDBC implementations are left in place but annotated `@Deprecated` / commented out, and are no longer wired by Spring.

| DAO | New implementation | Old implementation |
|---|---|---|
| `BlockDao` | `BlockJpaDao` ✅ | `BlockJdbcDao` (deprecated) |
| `FavoriteDao` | `FavoriteJpaDao` ✅ | `FavoriteJdbcDao` (replaced) |
| `ImageDao` | `ImageJpaDao` ✅ | `ImageJdbcDao` (deprecated) |
| `PriceDao` | `PriceJpaDao` ✅ | `PriceJdbcDao` (deprecated) |
| `ProductDao` | `ProductJpaDao` ✅ | `ProductJdbcDao` (deprecated) |
| `RentDao` | `RentJpaDao` ✅ | `RentJdbcDao` (deprecated) |
| `ReviewDao` | `ReviewJpaDao` ✅ | `ReviewJdbcDao` (deprecated) |
| `UserDao` | `UserJpaDao` ✅ | `UserJdbcDao` (removed) |

`ProductImagesJdbcDao` was kept as-is (images storage is separate from the entity graph).

### Spring JPA configuration

- `persistence.xml` + `LocalContainerEntityManagerFactoryBean` wired in `WebConfig`.
- `HibernateJpaTransactionManager` replaces the old `DataSourceTransactionManager`.
- `hbm2ddl.auto=validate` (schema is managed exclusively by Flyway).
- `open-in-view` filter added to `web.xml` to keep the Hibernate session open during view rendering.

---

## 2. Domain Model — JPA Annotations

All models in `models/` were annotated with JPA mappings. Key changes:

### `Product`
- All fields annotated (`@Id`, `@GeneratedValue`, `@Column`, `@ManyToOne`, `@ManyToMany`, `@Enumerated`).
- `providerId: Long` → `provider: User` (`@ManyToOne(fetch = LAZY)`).
- `images: List<Image>` mapped via `@ManyToMany` + `@JoinTable("product_images")` + `@OrderColumn`.
- `List<Price> prices` (@Transient, always 0-1 elements) **replaced** by three typed `@Transient` fields:
  - `Price effectivePrice` — the price effective on the requested date.
  - `Price defaultPrice` — the open-ended default price row.
  - `List<Price> effectiveSpecialPrices` — all non-expired special-range prices.
- New 15-parameter constructor for full hydration; JPA no-arg constructor added.

### `Price`
- All fields annotated.
- `productId: Long` → `product: Product` (`@ManyToOne(fetch = LAZY)`).
- `getProductId()` implemented as `product.getId()` for backward compat.
- `isSpecial()` derived: `priceTo != null`.
- `insertedAt: Instant` mapped with `@Column(name = "inserted_at")` + `@CreationTimestamp`.
- `EFFECTIVE_ORDER: Comparator<Price>` static constant: special > default, tie-break by `insertedAt DESC`.

### `Rent`
- `productId`, `blockId`, `renterId`, `paymentImageId` all converted to `@ManyToOne` references.
- `getProductId()`, `getRenterId()` etc. delegated to the referenced entity's `getId()`.

### `Review`
- `product_id` and `reviewer_id` columns dropped (see migration V23).
- `rent: Rent` is now the sole FK; product and reviewer are navigated through it.
- `getProductId()` and `getReviewerId()` delegated to `rent.getProductId()` / `rent.getRenterId()`.

### `Block`
- `productId: Long` → `product: Product` (`@ManyToOne`).

### `User`
- All fields annotated.
- `profilePictureId: Long` → `profilePicture: Image` (`@ManyToOne`).
- New update methods returning `User` (rather than `void`) from DAO.
- `UserRoleAttributeConverter` added for `Set<UserRole>` persistence.

### `Image`
- Annotated as `@Entity(name = "images")` with `@Lob` bytes.

---

## 3. Schema Migrations

| Migration | Change |
|---|---|
| `V20__widen_block_ids_to_bigint.sql` | Widen `blocks.id` PK + FK to `BIGINT` |
| `V21__rollback_widen_block_ids_to_bigint.sql` | Rollback script for V20 (kept for safety) |
| `V22__widen_all_ids_to_bigint.sql` | Widen **all** PKs, FKs, and sequences to `BIGINT` across every table |
| `V23__remove_redundant_reviews_columns.sql` | Drop `reviews.product_id` and `reviews.reviewer_id` (now navigated via `rent`) |

`schema.sql` (HSQLDB test schema) updated to match.

---

## 4. Product-Price Hydration Refactor

Replaced the pattern of fetching `List<Price>` separately in each controller with a service-layer hydration approach.

### Before
```java
// Controller did 2–3 separate price queries:
mav.addObject("currentPrice", priceService.getCurrentPrice(product));
mav.addObject("productDefaultAmount", defaultAmount(product));   // private helper
mav.addObject("productSpecialPricesJson", specialPricesJson(product)); // Jackson serialization
```

### After
```java
// Service hydrates all three fields in one pass:
final Product product = productService.getProductDetail(id);
// product.getEffectivePrice()       — ready
// product.getDefaultPrice()         — ready
// product.getEffectiveSpecialPrices() — ready
```

### Key service methods

- `PriceService.getPriceBundle(Long productId, LocalDate at)` — returns `ProductPriceBundle` (effective + default + specials) from one `findAllCurrentPrices` DAO call, all selection in Java.
- `PriceService.getEffectivePricesMap(Collection<Long>, LocalDate)` — batch prices for catalog listing (single `WHERE product_id IN (...)` query, winner-per-product selected in Java using `EFFECTIVE_ORDER`).
- `ProductServiceImpl.getProductDetail(Long id)` — calls `getPriceBundle` and hydrates the product's `@Transient` price fields.

### Removed dead code

After the refactor, the following had zero external callers and were deleted:

| Removed | Where |
|---|---|
| `PriceService.findCurrentByProductId(Long)` | `service-contracts` + `PriceServiceImpl` |
| `PriceService.getSpecialPriceViews(Long)` | `service-contracts` + `PriceServiceImpl` |
| `PriceService.hasMultiplePriceSegments(Long, LocalDate, LocalDate)` | `service-contracts` + `PriceServiceImpl` |
| `PriceDao.findCurrentByProductId(Long)` | `persistence-contracts` + `PriceJpaDao` |
| `PriceDao.findCurrentByProductIds(Collection<Long>)` | `persistence-contracts` + `PriceJpaDao` |

### JSP inline JSON

`detail.jsp` now builds the special-prices JSON array inline using `<c:set>` + `<c:forEach>` instead of a Jackson-serialized model attribute:

```jsp
<c:set var="specialPricesJson">
  [<c:forEach var="sp" items="${publication.effectiveSpecialPrices}" varStatus="loop">
    <c:if test="${not loop.first}">,</c:if>
    {"from":"${sp.priceFrom}","to":"${sp.priceTo}","amount":"${sp.amount}"}
  </c:forEach>]
</c:set>
```

All price references in `detail.jsp` now read from `${publication.effectivePrice.*}` and `${publication.defaultPrice.*}`.

---

## 5. Service / API Signature Refactors

Method signatures across services and DAOs were aligned to accept IDs rather than domain objects (or vice versa), following the project's convention that **public DAO/service methods receive IDs; constructors receive domain objects**.

| Service / DAO | What changed |
|---|---|
| `PriceService.getCurrentPrice` | `Product` → `Long productId` |
| `PriceService.getEffectivePriceAt` | `Product` → `Long productId` |
| `BlockService.getBlockedDateRanges` | now accepts `Long productId` |
| `BlockService.createBlock` | `Long productId` (was `Product`) |
| `RentService.createRent` / `findBy*` | all now accept IDs only |
| `EmailService` methods | signatures cleaned to pass `rentId`, `userId` + `Locale` rather than whole entities |
| `ReviewService.save` | no longer takes redundant `productId` / `reviewerId` params |
| `UserService` update methods | now return `User` instead of `void` |

---

## 6. Admin Feature

- `AdminController` extended with user management and product management endpoints.
- `UserService.inviteAdmin(Long actorId, String email, Locale)` — sends an invitation email to promote a user to admin.
- `UserService.promoteToAdmin(Long userId)` — promotes user and sends notification email.
- `AdminInviteResult` enum added (result type for invite flow).
- `InviteAdminForm` form class added with `@Email` + `@NotBlank` validation.
- `EmailServiceImpl.sendAdminInvite` / `sendAdminPromoted` — new email templates.
- `admin-invite.html` email template added.
- `admin/users.jsp` and `admin/products.jsp` views updated.
- i18n keys for admin flows added to `messages.properties` and `messages_en.properties`.

---

## 7. Test Suite

### Persistence tests
All test classes renamed from `*JdbcDaoTest` → `*JpaDaoTest` and updated to work with the JPA implementation:
- `BlockJpaDaoTest`, `FavoriteJpaDaoTest`, `ImageJpaDaoTest`, `PriceJpaDaoTest`, `ProductJpaDaoTest`, `RentJpaDaoTest`, `ReviewJpaDaoTest`, `UserJpaDaoTest`, `ProductImagesJpaDaoTest`.
- `TestConfiguration` updated to configure `LocalContainerEntityManagerFactoryBean` + JPA transaction manager.
- `schema.sql` updated to match all Flyway migrations.
- `populator.sql` adjusted to keep all existing fixtures valid after V22/V23.
- 10 tests removed from `PriceJpaDaoTest` for the two deleted DAO methods (`findCurrentByProductId`, `findCurrentByProductIds`).

### Service tests
- `RentServiceImplTest` fully overhauled (1823+ line diff) — updated to 15-param `Product` constructor and new service method signatures.
- `UserServiceImplTest` updated to reflect new `void` → `User` return types on update methods.
- `PriceServiceImplTest` updated to reflect removed methods and new `Long productId` signatures.
- `ReviewServiceImplTest` updated for new `Review` constructor (no more explicit `productId` / `reviewerId`).
- `BlockServiceImplTest`, `FavoriteServiceImplTest`, `ProductServiceImplTest`, `EmailServiceImplTest`, `ImageServiceImplTest`, `ProductImageServiceImplTest` — minor signature-alignment updates.

---

## 8. Documentation

New or significantly expanded docs under `docs/`:

| File | Content |
|---|---|
| `docs/hibernate-migration.md` | Full guide to the JDBC → JPA migration, entity mapping rules, JPQL guidelines, N+1 patterns, test configuration |
| `docs/anti-patterns.md` | Compiled list of cátedra-penalized anti-patterns from TP1 feedback (249 lines) |
| `docs/architecture.md` | Updated to describe JPA/Hibernate persistence layer and `@Transient` price hydration pattern |
| `docs/testing.md` | Expanded with JPA test setup, `TestConfiguration` wiring, and updated persistence test rules |
| `docs/forms-and-validation.md` | Added (170 lines) — custom validators, cross-field validation, date binding |
| `docs/logging.md` | Added (186 lines) — levels, rolling appender, async pitfalls, SLF4J conventions |
| `docs/pagination-and-search.md` | Added (152 lines) — state rules, hidden-field pattern, clamp logic |
| `docs/security.md` | Added (182 lines) — ownership checks, `SecurityContextHolder` placement, `<sec:authorize>` |
| `docs/views-and-jsp.md` | Added (211 lines) — `<c:out>` XSS rules, `<c:url>`, i18n, `<sec:authorize>` |
| `CLAUDE.md` | Updated to `@docs/` all new files |

---

## 9. Plans Added (`0_Plans/`)

| Plan | Topic | Description |
|---|---|---|
| `persistence/plan_migracion-block-hibernate.md` | persistence | Block DAO migration notes + fix for `hbm2ddl INTEGER↔BIGINT` mismatch |
| `persistence/plan_migracion-favorite-hibernate.md` | persistence | Favorite DAO migration (ManyToMany lazy, native SQL writes) |
| `persistence/plan_migracion-rent-hibernate.md` | persistence | Rent DAO migration; 1+1 query pattern for paginated methods |
| `persistence/plan_migracion-block-product-ref.md` | persistence | `Long productId` → `Product product` in Block across all layers |
| `prices/plan_product-price-hydration-refactor.md` | prices | Replace `List<Price> prices` @Transient with 3 typed fields; eliminate controller price queries |
| `reviews/plan_review-rent-association-refactor.md` | reviews | Replace `productId`+`reviewer`+`rentId` params with `Rent rent` in Review |
| `cross-cutting/plan_domain-object-params-refactor.md` | cross-cutting | Systematic refactor of all FK params to domain objects in DAOs/services |

---

## Summary of impact

| Area | Before | After |
|---|---|---|
| Persistence | All JDBC (`JdbcTemplate`) | All JPA/Hibernate (`EntityManager`) |
| ID types | Mixed `int`/`long`/`Integer`/`Long` | All `Long` (BIGINT in DB) |
| Price access in controllers | 2–3 separate `mav.addObject` calls | Zero — all via `product.getEffectivePrice()` etc. |
| Reviews FK structure | `product_id` + `reviewer_id` + `rent_id` | `rent_id` only (product + reviewer navigated transitively) |
| Service update methods | `void` | Return updated `User` / entity |
| Test infrastructure | HSQLDB + JdbcTemplate only | HSQLDB + JPA EntityManager (`LocalContainerEntityManagerFactoryBean`) |
