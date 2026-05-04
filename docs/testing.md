## Testing Practices

### General

- All tests use **JUnit 5** (`junit-jupiter-api`).
- All tests follow **AAA structure**:
  1. `// 1. Arrange`
  2. `// 2. Exercise`
  3. `// 3. Assert`
- Naming: `test<MethodName>When<Condition>Returns<ExpectedOutcome>`
- e.g. `testFindByIdWhenUserExistsReturnsUser`, `testFindByIdWhenUserDoesNotExistReturnsEmptyOptional`
- Every test must be unitary: it exercises exactly one public method of the class under test. Do **not** call another method of the same DAO/service to prepare data or assert the result.

### Persistence Tests 

- Located in `persistence/src/test/`
-  Each test class is annotated with `@Transactional` + `@Rollback` so every test runs in isolation and leaves no state behind.
- Use **HSQLDB** in-memory database with `sql.syntax_pgs=true` (partial PostgreSQL syntax compatibility)
- `TestConfiguration.java` wires up the in-memory `DataSource`, a `DataSourceTransactionManager`, and a `DataSourceInitializer` that runs `schema.sql`
- Tests load this config with `@ExtendWith(SpringExtension.class)` + `@ContextConfiguration(classes = TestConfiguration.class)`
- Use `JdbcTestUtils.countRowsInTable(jdbcTemplate, "table")` to assert DB state

#### Class Setup
```java
@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class SomeDaoTest {
    @Autowired private SomeDao dao;
    @Autowired private DataSource dataSource;
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }
}
```

#### Test Structure (AAA)
Same three-step comment structure:
1. `// 1. Arrange` — declare input values as `final` constants using placeholder strings like `"[USERNAME]"` and `"[PASSWORD]"`; emails are the exception and must be lowercase real-looking values without brackets, e.g. `"new-user@example.com"`
2. `// 2. Exercise` — call the DAO method, store result in `final` variable
3. `// 3. Assert` — validate returned objects with `Assertions.*`; for persisted write state, use `JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, TABLE_CONSTANT, "condition")`

#### Unit Boundaries

- A persistence test must call only the DAO method being tested in the `Exercise` section.
- Do **not** use another method of the same DAO in `Arrange` or `Assert`. For example, `testUpdateAvailability` must not call `findById`, `getAvailabilityFrom`, or `getAvailabilityTo` to verify the update.
- When a DAO update method mutates multiple columns, every test for that method must assert all mutated columns itself. Do not split part of the assertion into a separate test that exercises the same DAO method.
- For write-method tests, assert persisted state with `JdbcTestUtils.countRowsInTableWhere(...)`.
- When a write-method test persists explicit values declared in `Arrange`, the `Assert` condition must compare the stored columns to those exact values; do not weaken the check to `IS NOT NULL` unless the method intentionally generates an unpredictable value.
- When a DAO method returns a complete collection or map, declare the full expected collection/map in `Arrange` and compare it exactly in `Assert`. Do not assert only `size()` plus `contains(...)`, because that can miss unexpected extra or missing values.
- When a DAO method returns a `Page`, assert both the pagination metadata and the page `content`. If the order is deterministic, declare the expected ordered content IDs/values in `Arrange` and compare them exactly to `result.getContent()`.
- Page sizes used by persistence tests must be declared as class constants and set to `private static final int PAGE_SIZE = 2;` for pagination tests. Reuse that constant in Arrange, Exercise, and Assert instead of hardcoding numeric page-size literals.
- Do **not** use `jdbcTemplate.queryForObject("SELECT ...")` in the `Assert` section of persistence tests. A persistence write assertion should be phrased as "there is exactly one row matching this persisted state".
- Table names used in `JdbcTestUtils` calls must be class constants, e.g. `private static final String USERS_TABLE = "users";`, and reused instead of hardcoding the table string repeatedly.
- Persistence tests that build SQL conditions with string literals must use a local helper equivalent to `private String sqlString(final String value) { return "'" + value.replace("'", "''") + "'"; }`; do not concatenate raw quoted values like `"status = '" + status + "'"`.
- If a value is passed to the method under test in `Exercise`, declare it in `Arrange`. This includes negative lookup values such as non-existent IDs, emails, verification tokens, and reset tokens; do not inline them in the method call.
- For each `findBy...` method that has positive and negative tests, keep the `WhenExists` test first and the `WhenNotExists` test immediately below it.
- Read-method tests (`find...`, `get...`, `search...`, etc.) must have every required row, token, status, timestamp, and relationship already prepared in `persistence/src/test/resources/populator.sql`.
- Do not mutate tables in the `Arrange` section of read-method tests. No `JdbcTemplate.update(...)`, inserts, or helper writes are allowed there.
- If a write-method test needs preconditions that are not in `populator.sql`, create them directly with `JdbcTemplate`, not through the DAO under test.

#### Pagination Tests

- To keep pagination tests simple and avoid inflating `populator.sql`, use `private static final int PAGE_SIZE = 2;` in pagination tests.
- For each paginated DAO method, cover these 8 scenarios:
  1. First page, no filters, no matches: returns empty content.
  2. First page, no filters, with matches: returns matching content.
  3. Second page, no filters, with matches and total matches greater than `PAGE_SIZE`: returns remaining content.
  4. Second page, no filters, with matches but total matches less than or equal to `PAGE_SIZE`: returns empty content.
  5. First page, with filters, no matches: returns empty content.
  6. First page, with filters, with matches: returns matching content.
  7. Second page, with filters, with matches and total filtered matches greater than `PAGE_SIZE`: returns remaining filtered content.
  8. Second page, with filters, with matches but total filtered matches less than or equal to `PAGE_SIZE`: returns empty content.
- In every pagination scenario, assert all pagination metadata (`pageNumber`, `pageSize`, `totalCount`) and exact ordered content IDs.

#### Read Operations (find, get, search, etc.)

- Tests for read-only methods **MUST NOT insert or update data manually**.
- These tests must rely exclusively on the dataset defined in `populator.sql`, which must already contain all required records and column values for the read scenario.

#### Populator Domain Fixtures

- Every product inserted in `persistence/src/test/resources/populator.sql` must have at least one default price row in the same file.
- A default price row has `price_from` before the current date and `price_to = NULL`. Prefer a stable old date such as `2020-01-01`.
- Do not add fixtures for impossible product states such as "product without price", "product with only special prices", or "product with only expired prices".
- If a DAO test needs a negative lookup with no price rows, use a non-existent product ID instead of creating an invalid product fixture.

##### Rationale

- Avoids data duplication across tests  
- Ensures consistency and predictability  
- Uses a known and controlled dataset  
- Leverages automatic reset via `@Transactional` + `@Rollback`  

##### Rules

- The `Arrange` section should be empty or limited to declaring inputs that reference existing data
- Do not use helpers like `insertUser()` or `insertActiveProductWithDefaults()` in read tests
- Do not use `JdbcTemplate.update(...)`, manual inserts, or any other table mutation in read tests
- All IDs must correspond to records defined in `populator.sql`
- Define constants in the test class that match those IDs

##### Incorrect Example

```java
@Test
public void testFindByProviderPaginatedWhenFirstPage() {
    // 1. Arrange — 13 active products; page 1 of size 12 should return 12
    final Long userId = insertUser();
    for (int i = 0; i < 13; i++) {
        insertActiveProductWithDefaults(userId);
    }

    // 2. Exercise
    final Page<Product> result = productDao.findByProvider(userId, 1, 12);

    // 3. Assert
    Assertions.assertEquals(13L, result.getTotalCount());
    Assertions.assertEquals(12, result.getContent().size());
    Assertions.assertEquals(1, result.getPageNumber());
    Assertions.assertEquals(12, result.getPageSize());
}
```

##### Correct Approach
Use a provider and products already defined in populator.sql
Ensure that dataset already covers pagination scenarios (e.g., > pageSize items)

```java
@Test
public void testFindByProviderPaginatedWhenFirstPage() {
    // 1. Arrange
    // No inserts — using data from populator.sql

    final long providerId = PROVIDER_ID_WITH_MANY_PRODUCTS;

    // 2. Exercise
    final Page<Product> result = productDao.findByProvider(providerId, 1, 12);

    // 3. Assert
    Assertions.assertEquals(EXPECTED_TOTAL_PRODUCTS, result.getTotalCount());
    Assertions.assertEquals(12, result.getContent().size());
    Assertions.assertEquals(1, result.getPageNumber());
    Assertions.assertEquals(12, result.getPageSize());
}
```


### Service Tests

- Located in `services/src/test/`
- Use **Mockito** (`mockito-core`, `mockito-junit-jupiter`) to mock DAO interfaces (no Spring context)
- `@InjectMocks` for the class under test
- `@Mock` for every dependency

```java
@ExtendWith(MockitoExtension.class)
public class SomeServiceTest {
    @Mock private SomeDao someDao;
    @InjectMocks private SomeServiceImpl someService;
    // ...
}
```

#### Test Structure (AAA)
Every test must follow this exact three-step comment structure:
1. `// 1. Arrange` — set up mocks with `Mockito.when(...).thenReturn(...)`
2. `// 2. Exercise` — call the method under test, store result in `final` variable
3. `// 3. Assert` — validate with `Assertions.*`

#### Rules
- **No `Mockito.verify`** — behavior is validated exclusively through `Assertions.*`
- All result variables must be `final`
- Use `Mockito.anyString()` / `Mockito.anyLong()` etc. for wildcard argument matching
- Mocks that should return a specific value use `thenReturn(value)`; mocks that should return empty use `thenReturn(Optional.empty())`
