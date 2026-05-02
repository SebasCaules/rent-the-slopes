# Plan: Pagination for my-listings, favorites, my-rents, my-products-rents

## Context

The catalog view already implements server-side pagination using `Page<T>`, `CatalogCriteria` (PAGE_SIZE=12), and a `<paw:pagination>` JSP tag. The four target views currently load all records into memory and render them as unbounded lists, which will cause performance and UX issues as data grows. This plan replicates the exact same pagination pattern across all four views.

---

## Existing reusable infrastructure

- **`Page<T>`** — `models/src/main/java/ar/edu/itba/paw/models/Page.java`  
  Generic page wrapper: `content`, `pageNumber`, `pageSize`, `totalCount`, `getTotalPages()`, `hasPreviousPage()`, `hasNextPage()`.
- **`<paw:pagination>`** — `webapp/src/main/webapp/WEB-INF/tags/pagination.tag`  
  Sliding-window pagination component. Attributes: `currentPage`, `totalPages`, `baseUrl`.  
  Usage: `<paw:pagination currentPage="${page.pageNumber}" totalPages="${page.totalPages}" baseUrl="${baseUrl}?${filterQueryString}" />`
- **`pagination.css`** — already included globally; no new CSS needed.
- **Offset formula** — `LIMIT ? OFFSET ?` with params `[pageSize, (pageNumber-1)*pageSize]`. Always paired with a separate `SELECT COUNT(*)` query.

**PAGE_SIZE = 12** for all four views (consistent with catalog).

---

## 1. my-listings

### Files to modify

| File | Change |
|------|--------|
| `persistence-contracts/.../ProductDao.java` | Add `Page<Product> findByProvider(Long providerId, int pageNumber, int pageSize)` |
| `persistence/.../ProductJdbcDao.java` | Implement: COUNT query + data query with `LIMIT ? OFFSET ?`, reuse existing `EFFECTIVE_PRICE_JOIN` and `mapProductForCatalog` |
| `service-contracts/.../ProductService.java` | Change `List<Product> getProductsByProvider(Long userId)` → `Page<Product> getProductsByProvider(Long userId, int pageNumber)` |
| `services/.../ProductServiceImpl.java` | Validate `pageNumber >= 1`, call paginated DAO, batch-load images via `productImageService.findByProductIds(ids)`, return `Page<Product>` |
| `webapp/.../controller/MyListingsController.java` | Add `@RequestParam(value = "page", defaultValue = "1") int pageNumber`, add `page` and `filterQueryString` to model (`filterQueryString` is empty string — no filters on this view) |
| `webapp/.../views/my-listings/products.jsp` | Replace `${fn:length(publications)}` counter with `${page.totalCount}`, add `<paw:pagination>` inside `<c:if test="${page.totalPages gt 1}">` |

### SQL skeleton (ProductJdbcDao)
```java
// Count
"SELECT COUNT(*) FROM products p WHERE p.provider_id = ? AND p.status != 'DELETED'"

// Data  
"SELECT p.*, pr.* FROM products p"
+ EFFECTIVE_PRICE_JOIN
+ " WHERE p.provider_id = ? AND p.status != 'DELETED'"
+ " ORDER BY p.id ASC LIMIT ? OFFSET ?"
```

---

## 2. favorites

The current flow fetches all favorite IDs as a `Set<Long>`, then batch-loads products. For pagination, the DAO must return ordered, paginated IDs.

### Files to modify

| File | Change |
|------|--------|
| `persistence-contracts/.../FavoriteDao.java` | Keep existing `Set<Long> findProductIdsByUser(Long userId)`. Add `Page<Long> findProductIdsByUser(Long userId, int pageNumber, int pageSize)` |
| `persistence/.../FavoriteJdbcDao.java` | Implement new method: `SELECT COUNT(*) FROM user_favorites WHERE user_id = ?` + `SELECT product_id FROM user_favorites WHERE user_id = ? ORDER BY product_id DESC LIMIT ? OFFSET ?` |
| `service-contracts/.../FavoriteService.java` | Change `List<Product> getFavorites(Long userId)` → `Page<Product> getFavorites(Long userId, int pageNumber)` |
| `services/.../FavoriteServiceImpl.java` | Validate page, call paginated DAO, batch-load products for that page's IDs, reconstruct `Page<Product>` with correct `totalCount` |
| `webapp/.../controller/FavoritesController.java` | Add `@RequestParam(value = "page", defaultValue = "1") int pageNumber`, add `page` to model |
| `webapp/.../views/favorites/favorites.jsp` | Replace `${fn:length(favorites)}` with `${page.totalCount}`, add `<paw:pagination>` inside `<c:if test="${page.totalPages gt 1}">` with `baseUrl="/favorites"` |

---

## 3. my-rents & my-products-rents (shared template `rents-list.jsp`)

The current in-memory status filtering must be pushed to SQL so that pagination counts are correct. The sidebar counts (`countByStatusForRenter/Provider`) are already separate queries and remain unchanged.

### Files to modify

| File | Change |
|------|--------|
| `persistence-contracts/.../RentDao.java` | Update `List<Rent> getRentsAsRenter(Long renterId)` → `Page<Rent> getRentsAsRenter(Long renterId, Set<RentStatus> statusFilter, int pageNumber, int pageSize)`. Same for `getRentsAsProvider`. |
| `persistence/.../RentJdbcDao.java` | Implement: build optional `AND status IN (...)` WHERE clause, `SELECT COUNT(*)` + data query with `LIMIT ? OFFSET ?`, return `Page<Rent>` |
| `service-contracts/.../RentService.java` | Update `List<RentData> getRenterRents(Long renterId, Set<RentStatus> filter)` → `Page<RentData> getRenterRents(Long renterId, Set<RentStatus> filter, int pageNumber)`. Same for `getProviderRents`. |
| `services/.../RentServiceImpl.java` | Remove in-memory status filtering. Validate page. Call paginated DAO with `PAGE_SIZE=12`. Batch-load user names from `Page.getContent()`. Return `Page<RentData>`. |
| `webapp/.../controller/DashboardController.java` | Add `@RequestParam(value = "page", defaultValue = "1") int pageNumber` to both `myRents()` and `myProductRents()`. Update `buildView()` signature to accept `pageNumber` and `Function<Set<RentStatus>, Page<RentData>>`. Build `filterQueryString` from active `filterParam` values (e.g. `filter=pending&filter=approved`). Add `page` and `filterQueryString` to model. Counter values now come from `page.totalCount`. |
| `webapp/.../views/dashboard/rents-list.jsp` | Update counters to use `${page.totalCount}` instead of list length. Add `<paw:pagination>` inside `<c:if test="${page.totalPages gt 1}">` with `baseUrl="${currentUrl}?${filterQueryString}"`. |

### Filter query string for rents
`DashboardController.buildView()` builds the filter query string from the active filters:
```java
String filterQueryString = (selectedStatuses.isEmpty()) ? "" :
    selectedStatuses.stream()
        .map(s -> "filter=" + s.name().toLowerCase())
        .collect(Collectors.joining("&"));
```
Pagination links will be: `/dashboard/my-rents?filter=pending&page=2`.

---

## 4. Tests to add

### Persistence tests
- `ProductJdbcDaoTest`: `testFindByProviderWhenFirstPage`, `testFindByProviderWhenSecondPage`, `testFindByProviderWhenEmpty`
- `FavoriteJdbcDaoTest`: `testFindProductIdsByUserPaginatedWhenFirstPage`, `testFindProductIdsByUserPaginatedWhenEmpty`
- `RentJdbcDaoTest`: `testGetRentsAsRenterPaginatedWhenFirstPage`, `testGetRentsAsRenterPaginatedWithStatusFilter`, `testGetRentsAsProviderPaginated`

### Service tests
- `ProductServiceImplTest`: `testGetProductsByProviderWhenFirstPage`, `testGetProductsByProviderWhenPageNormalized`
- `FavoriteServiceImplTest`: `testGetFavoritesWhenPaginated`
- `RentServiceImplTest`: `testGetRenterRentsWhenPaginated`, `testGetProviderRentsWhenPaginated`

All tests follow AAA structure, persistence tests use `@Transactional @Rollback` + HSQLDB, service tests use Mockito.

---

## Critical files

- `models/.../Page.java` — reuse as-is
- `webapp/.../tags/pagination.tag` — reuse as-is  
- `persistence/.../ProductJdbcDao.java` — reference `EFFECTIVE_PRICE_JOIN`, `mapProductForCatalog`, `buildWhereClause` patterns
- `persistence/.../RentJdbcDao.java` — reference existing join/map patterns for `Rent`
- `persistence/.../FavoriteJdbcDao.java` — simple `user_favorites` table queries

---

## Verification

1. `mvn test -pl persistence` — all new DAO tests pass
2. `mvn test -pl services` — all new service tests pass
3. `cd webapp && mvn jetty:run` then:
   - `/my-listings?page=1` — shows 12 listings, pagination appears when >12
   - `/favorites?page=1` — shows 12 favorites, pagination appears when >12
   - `/dashboard/my-rents?page=2` — shows page 2 of all rents
   - `/dashboard/my-rents?filter=pending&page=1` — filters + pagination work together
   - `/dashboard/my-products-rents?filter=approved&page=2` — same for provider view
4. Verify filter preservation: clicking a pagination link retains active status filters in URL
