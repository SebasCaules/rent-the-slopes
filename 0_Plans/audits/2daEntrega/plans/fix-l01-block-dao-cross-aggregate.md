# Fix L-01 — `BlockJpaDao` cross-aggregate reads of `rents` table

**Audit finding:** H2-PERSISTENCE § L-01 (ALTO)
**Rule violated:** `docs/guidelines.md` — "Each table has exactly one DAO."
**Root cause:** Three `BlockJpaDao` methods navigate from `blocks` into the `rents` table via JPQL subqueries.

---

## Problem

`BlockJpaDao` contains three methods that read `rents`, a table owned by `RentDao`:

| Method | Offending query |
|---|---|
| `getBlocksByProduct` | `SELECT r.block FROM Rent r WHERE r.block.product.id = :productId AND r.status IN :statuses` |
| `findPauseBlocksByProduct` | `… AND NOT EXISTS (SELECT r FROM Rent r WHERE r.block = b)` |
| `findManualByProduct` | `… AND b.id NOT IN (SELECT r.block.id FROM Rent r)` |

---

## Design

### Circular-dependency caveat

`RentServiceImpl` already injects `BlockService` (to call `blockService.createBlock` when creating a rent).
Injecting `RentService` into `BlockServiceImpl` would create a cycle:

```
RentServiceImpl → BlockService → BlockServiceImpl → RentService → RentServiceImpl
```

Spring resolves this with `@Lazy` on the constructor parameter: Spring creates a CGLIB proxy for
`RentService` at construction time and resolves it on first actual use, by which point both beans are
fully initialized. This is the canonical Spring solution and does not violate any cátedra rule.

### Query ownership after the fix

| Query intent | New home |
|---|---|
| "Blocks with active rents for a product" | `RentDao.findBlocksByProductAndStatuses` |
| "All block IDs that appear in any rent for a product" | `RentDao.findRentedBlockIdsByProduct` |
| "Blocks for a product NOT in the given ID set" (pause blocks, manual blocks) | `BlockDao.findPauseBlocksByProduct(Long, Collection<Long>)` / `findManualByProduct(Long, Collection<Long>)` — pure `blocks`-table queries |

`BlockServiceImpl` orchestrates the two DAO calls via service interfaces:
1. Ask `RentService` for the rented block IDs.
2. Pass those IDs to `BlockDao` as an exclusion list.

`BlockService` public interface is **unchanged** — callers (controllers) are not touched.

---

## Step-by-step changes

### Step 1 — Add two methods to `RentDao` interface

File: `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java`

Add after existing methods:

```java
/** Returns blocks that are associated with rents of the given statuses for the product.
 *  Moved from BlockDao to respect the one-table-one-DAO rule. */
List<Block> findBlocksByProductAndStatuses(Long productId, Set<RentStatus> statuses);

/** Returns IDs of every block that appears in at least one rent for the product (any status).
 *  Used by BlockService to build the "blocks with no rent" exclusion list. */
List<Long> findRentedBlockIdsByProduct(Long productId);
```

Add the `Block` import (`ar.edu.itba.paw.models.Block`).

---

### Step 2 — Implement in `RentJpaDao`

File: `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java`

```java
@Override
public List<Block> findBlocksByProductAndStatuses(final Long productId, final Set<RentStatus> statuses) {
    return em.createQuery(
            "SELECT r.block FROM Rent r " +
            "WHERE r.block.product.id = :productId " +
            "AND r.status IN :statuses",
            Block.class)
            .setParameter("productId", productId)
            .setParameter("statuses", statuses)
            .getResultList();
}

@Override
public List<Long> findRentedBlockIdsByProduct(final Long productId) {
    return em.createQuery(
            "SELECT r.block.id FROM Rent r WHERE r.product.id = :productId",
            Long.class)
            .setParameter("productId", productId)
            .getResultList();
}
```

---

### Step 3 — Add two methods to `RentService` interface

File: `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java`

```java
/** Returns blocks associated with rents of the given statuses for the product. */
List<Block> findBlocksByProductAndStatuses(Long productId, Set<RentStatus> statuses);

/** Returns IDs of all blocks that have at least one rent for the product (any status). */
List<Long> findRentedBlockIdsByProduct(Long productId);
```

Add import `ar.edu.itba.paw.models.Block`.

---

### Step 4 — Implement in `RentServiceImpl`

File: `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`

Both are pure delegation passthroughs:

```java
@Override
@Transactional(readOnly = true)
public List<Block> findBlocksByProductAndStatuses(final Long productId, final Set<RentStatus> statuses) {
    return rentDao.findBlocksByProductAndStatuses(productId, statuses);
}

@Override
@Transactional(readOnly = true)
public List<Long> findRentedBlockIdsByProduct(final Long productId) {
    return rentDao.findRentedBlockIdsByProduct(productId);
}
```

---

### Step 5 — Rewrite `BlockDao` interface

File: `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/BlockDao.java`

- **Remove** `List<Block> getBlocksByProduct(Long productId)` — now lives in `RentDao`.
- **Change** `findPauseBlocksByProduct` signature:
  ```java
  /** Blocks for this product that are NOT in {@code rentedBlockIds}, ordered by blockFrom. */
  List<Block> findPauseBlocksByProduct(Long productId, Collection<Long> rentedBlockIds);
  ```
- **Change** `findManualByProduct` signature:
  ```java
  /** Blocks for this product that are NOT in {@code rentedBlockIds}. */
  List<Block> findManualByProduct(Long productId, Collection<Long> rentedBlockIds);
  ```

Add import `java.util.Collection`.

---

### Step 6 — Rewrite `BlockJpaDao`

File: `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java`

**Remove** the `getBlocksByProduct` method entirely.

**Replace** `findPauseBlocksByProduct`:
```java
@Override
public List<Block> findPauseBlocksByProduct(final Long productId, final Collection<Long> rentedBlockIds) {
    if (rentedBlockIds == null || rentedBlockIds.isEmpty()) {
        return em.createQuery(
                "SELECT b FROM Block b WHERE b.product.id = :productId ORDER BY b.blockFrom ASC",
                Block.class)
                .setParameter("productId", productId)
                .getResultList();
    }
    return em.createQuery(
            "SELECT b FROM Block b WHERE b.product.id = :productId " +
            "AND b.id NOT IN :rentedBlockIds ORDER BY b.blockFrom ASC",
            Block.class)
            .setParameter("productId", productId)
            .setParameter("rentedBlockIds", rentedBlockIds)
            .getResultList();
}
```

**Replace** `findManualByProduct` (same pattern, no ORDER BY):
```java
@Override
public List<Block> findManualByProduct(final Long productId, final Collection<Long> rentedBlockIds) {
    if (rentedBlockIds == null || rentedBlockIds.isEmpty()) {
        return em.createQuery(
                "SELECT b FROM Block b WHERE b.product.id = :productId",
                Block.class)
                .setParameter("productId", productId)
                .getResultList();
    }
    return em.createQuery(
            "SELECT b FROM Block b WHERE b.product.id = :productId AND b.id NOT IN :rentedBlockIds",
            Block.class)
            .setParameter("productId", productId)
            .setParameter("rentedBlockIds", rentedBlockIds)
            .getResultList();
}
```

Remove `import ar.edu.itba.paw.models.enums.RentStatus` (no longer used in this class).

---

### Step 7 — Update `BlockServiceImpl`

File: `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java`

**Add field + `@Lazy` constructor injection:**

```java
private static final Set<RentStatus> ACTIVE_RENT_STATUSES = Collections.unmodifiableSet(
        EnumSet.of(RentStatus.PENDING, RentStatus.APPROVED,
                   RentStatus.PAYMENT_PENDING, RentStatus.PAYMENT_ACCEPTED));

private final BlockDao blockDao;
private final RentService rentService;

@Autowired
public BlockServiceImpl(final BlockDao blockDao, @Lazy final RentService rentService) {
    this.blockDao = blockDao;
    this.rentService = rentService;
}
```

**Rewrite `getBlocksByProduct`:**
```java
@Override
@Transactional(readOnly = true)
public List<Block> getBlocksByProduct(final Long productId) {
    return rentService.findBlocksByProductAndStatuses(productId, ACTIVE_RENT_STATUSES);
}
```

**Rewrite `findPauseBlocksByProduct`:**
```java
@Override
@Transactional(readOnly = true)
public List<Block> findPauseBlocksByProduct(final Long productId) {
    final List<Long> rentedIds = rentService.findRentedBlockIdsByProduct(productId);
    return blockDao.findPauseBlocksByProduct(productId, rentedIds);
}
```

**Rewrite `findManualByProduct`:**
```java
@Override
@Transactional(readOnly = true)
public List<Block> findManualByProduct(final Long productId) {
    final List<Long> rentedIds = rentService.findRentedBlockIdsByProduct(productId);
    return blockDao.findManualByProduct(productId, rentedIds);
}
```

**Rewrite `getBlockedDateRanges`:**
```java
@Override
@Transactional(readOnly = true)
public List<BlockedDateRange> getBlockedDateRanges(final Long productId) {
    final List<BlockedDateRange> ranges = rentService.findBlocksByProductAndStatuses(productId, ACTIVE_RENT_STATUSES).stream()
            .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
            .collect(Collectors.toList());
    final List<Long> rentedIds = rentService.findRentedBlockIdsByProduct(productId);
    blockDao.findManualByProduct(productId, rentedIds).stream()
            .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
            .forEach(ranges::add);
    return ranges;
}
```

**Rewrite `findManualBlockedRangesByProduct`** (delegate to the already-fixed `findManualByProduct`):
```java
@Override
@Transactional(readOnly = true)
public List<BlockedDateRange> findManualBlockedRangesByProduct(final Long productId) {
    return findManualByProduct(productId).stream()
            .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
            .collect(Collectors.toList());
}
```

Add required imports:
- `ar.edu.itba.paw.services.RentService`
- `ar.edu.itba.paw.models.enums.RentStatus`
- `java.util.EnumSet`, `java.util.Collections`, `java.util.Set`
- `org.springframework.context.annotation.Lazy`

---

### Step 8 — Update `BlockJpaDaoTest`

File: `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java`

**Remove** all `testGetBlocksByProductId*` tests — they now belong in `RentJpaDaoTest`.

**Update `findPauseBlocksByProduct` tests** to pass the `rentedBlockIds` parameter. Since both existing tests target product 23 (block 4, no rent) and product 1 (blocks all have rents), use the known IDs:

```java
@Test
public void testFindPauseBlocksByProductWhenPauseBlocksExistReturnsThem() {
    // 1. Arrange
    final Long productId = POPULATOR_PRODUCT_BLOCK_WITHOUT_RENT_ID; // product 23
    final List<Long> rentedBlockIds = Collections.emptyList(); // no rents on product 23
    final List<Long> expectedIds = List.of(POPULATOR_BLOCK_WITHOUT_RENT_ID); // block 4

    // 2. Exercise
    final List<Block> result = blockDao.findPauseBlocksByProduct(productId, rentedBlockIds);

    // 3. Assert
    Assertions.assertEquals(expectedIds, result.stream().map(Block::getId).toList());
}

@Test
public void testFindPauseBlocksByProductWhenOnlyRentBlocksExistReturnsEmpty() {
    // 1. Arrange
    final Long productId = POPULATOR_PRODUCT_ID; // product 1
    // blocks 1, 16, 17, 18 all have rents → pass them as excluded
    final List<Long> rentedBlockIds = List.of(
            POPULATOR_BLOCK_ID, 16L, 17L, 18L);

    // 2. Exercise
    final List<Block> result = blockDao.findPauseBlocksByProduct(productId, rentedBlockIds);

    // 3. Assert
    Assertions.assertTrue(result.isEmpty());
}
```

> **Note:** The test names and the constant `POPULATOR_BLOCK_ID = 1L` keep parity with the populator.
> Check `populator.sql` to confirm which block IDs belong to product 1 and have rents, and pass
> exactly those as `rentedBlockIds`. Adjust `16L, 17L, 18L` to match the actual populator data.

**Add `findManualByProduct` tests** (currently untested):

```java
@Test
public void testFindManualByProductWhenManualBlocksExistReturnsThem() {
    // 1. Arrange
    final Long productId = POPULATOR_PRODUCT_BLOCK_WITHOUT_RENT_ID; // product 23, block 4 has no rent
    final List<Long> rentedBlockIds = Collections.emptyList();
    final List<Long> expectedIds = List.of(POPULATOR_BLOCK_WITHOUT_RENT_ID);

    // 2. Exercise
    final List<Block> result = blockDao.findManualByProduct(productId, rentedBlockIds);

    // 3. Assert
    Assertions.assertEquals(expectedIds, result.stream().map(Block::getId).toList());
}

@Test
public void testFindManualByProductWhenAllBlocksAreRentedReturnsEmpty() {
    // 1. Arrange
    final Long productId = POPULATOR_PRODUCT_ID;
    final List<Long> rentedBlockIds = List.of(POPULATOR_BLOCK_ID, 16L, 17L, 18L);

    // 2. Exercise
    final List<Block> result = blockDao.findManualByProduct(productId, rentedBlockIds);

    // 3. Assert
    Assertions.assertTrue(result.isEmpty());
}
```

---

### Step 9 — Add tests to `RentJpaDaoTest`

File: `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java`

Add constants for the same fixture IDs used in the former `BlockJpaDaoTest`:
```java
private static final Long PRODUCT_WITH_PAUSE_BLOCK = 23L;
private static final Long PAUSE_BLOCK_ID = 4L;
private static final Long PRODUCT_WITH_PENDING_RENT = 1L;
private static final Long PENDING_RENT_BLOCK_ID = 1L;
private static final Long PRODUCT_WITH_PAYMENT_PENDING_RENT = 24L;
private static final Long PRODUCT_WITH_PAYMENT_ACCEPTED_RENT = 25L;
private static final Long PRODUCT_WITH_APPROVED_RENT = 34L;
```

**Tests for `findBlocksByProductAndStatuses`** (moved / adapted from former `BlockJpaDaoTest`):

```java
@Test
public void testFindBlocksByProductAndStatusesWhenNoActiveRentReturnsEmpty() { ... }

@Test
public void testFindBlocksByProductAndStatusesWhenBlockHasPendingRentReturnsBlock() { ... }

@Test
public void testFindBlocksByProductAndStatusesWhenBlockHasPaymentPendingRentReturnsBlock() { ... }

@Test
public void testFindBlocksByProductAndStatusesWhenBlockHasPaymentAcceptedRentReturnsBlock() { ... }

@Test
public void testFindBlocksByProductAndStatusesWhenBlockHasApprovedRentReturnsBlock() { ... }

@Test
public void testFindBlocksByProductAndStatusesWhenBlockHasRejectedRentReturnsEmpty() { ... }

@Test
public void testFindBlocksByProductAndStatusesWhenBlockHasCancelledRentReturnsEmpty() { ... }
```

Each test mirrors the removed `BlockJpaDaoTest` counterpart, calling `rentDao.findBlocksByProductAndStatuses(productId, ACTIVE_STATUSES)` where `ACTIVE_STATUSES = Set.of(PENDING, APPROVED, PAYMENT_PENDING, PAYMENT_ACCEPTED)`.

**Tests for `findRentedBlockIdsByProduct`:**

```java
@Test
public void testFindRentedBlockIdsByProductWhenRentsExistReturnsIds() {
    // 1. Arrange — product 1 has blocks 1 (PENDING), 16, 17, 18 all with rents
    final Long productId = PRODUCT_WITH_PENDING_RENT;

    // 2. Exercise
    final List<Long> result = rentDao.findRentedBlockIdsByProduct(productId);

    // 3. Assert — must contain at least PENDING_RENT_BLOCK_ID
    Assertions.assertFalse(result.isEmpty());
    Assertions.assertTrue(result.contains(PENDING_RENT_BLOCK_ID));
}

@Test
public void testFindRentedBlockIdsByProductWhenNoRentsReturnsEmpty() {
    // 1. Arrange — product 23 has only a manual pause block (block 4), no rents
    final Long productId = PRODUCT_WITH_PAUSE_BLOCK;

    // 2. Exercise
    final List<Long> result = rentDao.findRentedBlockIdsByProduct(productId);

    // 3. Assert
    Assertions.assertTrue(result.isEmpty());
}
```

---

### Step 10 — Update `BlockServiceImplTest`

File: `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java`

Add mock field:
```java
@Mock
private RentService rentService;
```

`@InjectMocks` will automatically inject `rentService` via the two-arg constructor.

**Update `testGetBlocksByProductWhenSomeBlocksExistThenReturnsList`:**
```java
Mockito.when(rentService.findBlocksByProductAndStatuses(
        Mockito.eq(productId), Mockito.anySet())).thenReturn(List.of(b1, b2));

final List<Block> result = blockService.getBlocksByProduct(productId);
```

**Update `testGetBlocksByProductWhenNoBlocksThenReturnsEmptyList`:**
```java
Mockito.when(rentService.findBlocksByProductAndStatuses(
        Mockito.eq(productId), Mockito.anySet())).thenReturn(Collections.emptyList());
```

**Remove** `Mockito.when(blockDao.getBlocksByProduct(...))` stubs (the method no longer exists on `BlockDao`).

**Add `testFindPauseBlocksByProductWhenNoRentsThenReturnsAllBlocks`:**
```java
@Test
public void testFindPauseBlocksByProductWhenNoRentsThenReturnsAllBlocks() {
    // 1. Arrange
    final Long productId = 42L;
    final Product product = Mockito.mock(Product.class);
    final Block b = new Block(1L, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7), product);
    Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(Collections.emptyList());
    Mockito.when(blockDao.findPauseBlocksByProduct(Mockito.eq(productId), Mockito.anyList()))
           .thenReturn(List.of(b));

    // 2. Exercise
    final List<Block> result = blockService.findPauseBlocksByProduct(productId);

    // 3. Assert
    Assertions.assertEquals(List.of(1L), result.stream().map(Block::getId).toList());
}
```

---

## Files changed (summary)

| File | Change |
|---|---|
| `persistence-contracts/.../RentDao.java` | +2 methods: `findBlocksByProductAndStatuses`, `findRentedBlockIdsByProduct` |
| `persistence/.../RentJpaDao.java` | +2 implementations |
| `service-contracts/.../RentService.java` | +2 methods |
| `services/.../RentServiceImpl.java` | +2 `@Transactional(readOnly=true)` passthroughs |
| `persistence-contracts/.../BlockDao.java` | Remove `getBlocksByProduct`; change signatures of `findPauseBlocksByProduct` and `findManualByProduct` to accept `Collection<Long> rentedBlockIds` |
| `persistence/.../BlockJpaDao.java` | Remove `getBlocksByProduct`; rewrite 2 methods to query `blocks` table only |
| `services/.../BlockServiceImpl.java` | Inject `@Lazy RentService`; add `ACTIVE_RENT_STATUSES` constant; rewrite `getBlocksByProduct`, `findPauseBlocksByProduct`, `findManualByProduct`, `getBlockedDateRanges`, `findManualBlockedRangesByProduct` |
| `persistence/test/.../BlockJpaDaoTest.java` | Remove 10 `getBlocksByProduct` tests; update 2 `findPauseBlocksByProduct` tests; add 2 `findManualByProduct` tests |
| `persistence/test/.../RentJpaDaoTest.java` | Add 7 `findBlocksByProductAndStatuses` tests + 2 `findRentedBlockIdsByProduct` tests |
| `services/test/.../BlockServiceImplTest.java` | Add `@Mock RentService`; update `getBlocksByProduct` stubs; add `findPauseBlocksByProduct` test |

## Verification

```bash
mvn test -pl persistence   # BlockJpaDaoTest + RentJpaDaoTest pass
mvn test -pl services      # BlockServiceImplTest passes
mvn clean package          # full build green (no compilation errors from removed methods)
```
