# AGENTS.md

## Project Overview

This is a Spring MVC rental marketplace web application built with Java 21. It follows a classic layered Maven multi-module architecture with a deliberate separation between **contracts** (interfaces) and **implementations** (classes):

- `persistence-contracts` defines DAO interfaces; `persistence` provides the JDBC implementations.
- `service-contracts` defines service interfaces; `services` provides the business logic implementations.
- Controllers in `webapp` depend only on service interfaces (from `service-contracts`), never on implementations directly.
- The `services` module depends only on persistence interfaces (from `persistence-contracts`), not on the concrete DAO classes.

This contract/implementation split enforces loose coupling and makes each layer independently testable (service tests mock DAOs via interfaces; persistence tests run against a real in-memory DB).

## Technologies

### Backend
- Java 21
- Spring MVC 5.3.33 (`spring-webmvc`, `spring-context`)
- Spring JDBC 5.3.33 (`spring-jdbc`, `JdbcTemplate`, `SimpleJdbcInsert`)
- Bean Validation 2.0 (`javax.validation`) + Hibernate Validator 6.2.4

### Database
- PostgreSQL (production) via `postgresql` 42.2.5 driver
- HSQLDB 2.3.1 (in-memory, tests only; uses `sql.syntax_pgs=true` for PostgreSQL compatibility)
- Every Flyway migration that changes database structure or constraints must also update `persistence/src/test/resources/schema.sql` so the HSQLDB test schema matches the final migrated schema.

### Frontend
- JSP views with JSTL 1.2
- Custom JSP tag files (`WEB-INF/tags/`)
- Static resources: CSS and assets served via Spring's resource handler

### Build Tool
- Maven (multi-module, parent POM at project root)
- Jetty Maven Plugin 9.x for local development server (port 8080)

### Server
- Jetty (development): `cd webapp && mvn jetty:run`
- Packaged as a `.war` for deployment

## Prerequisites

- Java 21
- Maven 3.x
- PostgreSQL running locally with:
  - Database: `paw`
  - User: `pawdbuser`
  - Password: `pawdbsecret`
  - URL: `jdbc:postgresql://localhost/paw`

## Build & Run Commands

All Maven commands must be run from the **project root** (`/Users/magaligonzalezporzio/paw-2026a-10`).

```bash
# Build entire project
mvn clean package

# Run the web application (Jetty, port 8080)
cd webapp && mvn jetty:run

# Run all tests
mvn test

# Run tests for a specific module
mvn test -pl persistence
mvn test -pl services

# Run a single test class
mvn test -pl persistence -Dtest=UserJdbcDaoTest
```

## Maven Module Structure

The root `pom.xml` declares all versions in `<dependencyManagement>`. Child modules inherit from it and do not re-declare versions.

| Module | Artifact | Purpose |
|--------|----------|---------|
| `models` | jar | Immutable domain objects and enums |
| `persistence-contracts` | jar | DAO interfaces |
| `persistence` | jar | JDBC DAO implementations (`JdbcTemplate`, `SimpleJdbcInsert`) |
| `service-contracts` | jar | Service interfaces |
| `services` | jar | Business logic implementations |
| `webapp` | war | Spring MVC controllers, JSP views, Spring config |

Dependency direction: `webapp` → `service-contracts` (compile) + `services` (runtime) → `persistence-contracts` (compile) + `persistence` (runtime) → `models`

### Dependency Management

Dependency versions are centralized in the root `pom.xml` under `<dependencyManagement>`. Child modules declare dependencies **without versions** — Maven resolves them from the parent BOM. When adding a new dependency:
1. Add it with its version to `<dependencyManagement>` in the root `pom.xml`.
2. Reference it without a version in the relevant child module's `pom.xml`.

## Architecture

### Configuration & Bootstrapping

Spring is bootstrapped via `web.xml` which registers an `AnnotationConfigWebApplicationContext` pointing to `WebConfig.java`. The `DispatcherServlet` handles all requests (`/`).

`WebConfig` (`webapp/src/main/java/.../config/WebConfig.java`) is annotated with `@Configuration`, `@EnableWebMvc`, `@ComponentScan`, and `@PropertySource`. It defines all infrastructure beans:
- `ViewResolver` — resolves view names to `/WEB-INF/views/*.jsp`
- `DataSource` — reads `db.url`, `db.username`, `db.password` from `application.properties` via `@Value`
- `DataSourceInitializer` — runs `schema.sql` on startup to create/update tables
- `CommonsMultipartResolver` — handles file uploads (max 10 MB/file, 30 MB total)
- `MessageSource` — loads i18n messages from `classpath:i18n/messages`
- `LocalValidatorFactoryBean` — integrates Bean Validation with Spring MVC
- `PropertySourcesPlaceholderConfigurer` (static bean) — enables `@Value` resolution at startup

`@ComponentScan` covers `ar.edu.itba.paw.webapp.controller`, `ar.edu.itba.paw.services`, and `ar.edu.itba.paw.persistence` so all annotated beans in those packages are auto-detected.

### Coding Style

**Dependency Injection:** Constructor injection is preferred; field injection via `@Autowired` is also used. All service and DAO beans are Spring-managed (`@Service`, `@Repository`).

**Configuration:** Infrastructure is declared as `@Bean` methods inside `@Configuration` classes. There is no XML Spring config beyond `web.xml`.

**Persistence:** DAOs use `JdbcTemplate` for queries and `SimpleJdbcInsert` for inserts. The schema lives in `persistence/src/main/resources/schema.sql` and is applied automatically on each startup via `DataSourceInitializer`. There is no ORM.

**Models:** Domain objects are immutable — constructor-only, no setters. Enums define controlled vocabularies: `Location`, `Category`, `Gender`, `Size`, `Condition`, `Currency`, `RentStatus`.

**Enum conventions:** Every enum exposes a `getDisplayName()` method — use it whenever the value is shown in the UI. For persistence, use `.name()` directly: it matches exactly the text stored in the database, so no lowercasing or other transformation is needed.

**Views:** JSP files in `webapp/src/main/webapp/WEB-INF/views/`. Custom JSP tag files in `WEB-INF/tags/` (navbar, modals, product cards, etc.).

**File uploads:** Images are stored as binary blobs in the `images` table and served via `ImageController`.

## Testing Practices

### General

- All tests use **JUnit 5** (`junit-jupiter-api`).
- All tests follow **AAA structure**:
  1. `// 1. Arrange`
  2. `// 2. Exercise`
  3. `// 3. Assert`
- Naming: `test<MethodName>When<Condition>`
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
- Page sizes used by persistence tests must be declared as class constants, e.g. `private static final int PAGE_SIZE = 12;`, and reused in Arrange, Exercise, and Assert instead of hardcoding numeric page-size literals.
- Do **not** use `jdbcTemplate.queryForObject("SELECT ...")` in the `Assert` section of persistence tests. A persistence write assertion should be phrased as "there is exactly one row matching this persisted state".
- Table names used in `JdbcTestUtils` calls must be class constants, e.g. `private static final String USERS_TABLE = "users";`, and reused instead of hardcoding the table string repeatedly.
- Persistence tests that build SQL conditions with string literals must use a local helper equivalent to `private String sqlString(final String value) { return "'" + value.replace("'", "''") + "'"; }`; do not concatenate raw quoted values like `"status = '" + status + "'"`.
- If a value is passed to the method under test in `Exercise`, declare it in `Arrange`. This includes negative lookup values such as non-existent IDs, emails, verification tokens, and reset tokens; do not inline them in the method call.
- For each `findBy...` method that has positive and negative tests, keep the `WhenExists` test first and the `WhenNotExists` test immediately below it.
- Read-method tests (`find...`, `get...`, `search...`, etc.) must have every required row, token, status, timestamp, and relationship already prepared in `persistence/src/test/resources/populator.sql`.
- Do not mutate tables in the `Arrange` section of read-method tests. No `JdbcTemplate.update(...)`, inserts, or helper writes are allowed there.
- If a write-method test needs preconditions that are not in `populator.sql`, create them directly with `JdbcTemplate`, not through the DAO under test.

#### Read Operations (find, get, search, etc.)

- Tests for read-only methods **MUST NOT insert or update data manually**.
- These tests must rely exclusively on the dataset defined in `populator.sql`, which must already contain all required records and column values for the read scenario.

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


## Domain Invariants

These business rules are enforced **once**, at the publish/edit form level. Every layer above (services, DAOs, controllers) trusts them and must NOT re-check or write defensive code for the cases they rule out. When writing tests, do not construct fixtures that violate these invariants — they cannot occur in production.

| Invariant | Where it's enforced | Implication |
|---|---|---|
| Every `Product` always has a current `Price`. | Publish/edit forms always create a price row. | DAO/service/test code never has to handle a publication without a price. Don't write tests for "publication without price" — it's an impossible state. |
| If a `Category` admits size (`Category.usesSize()` → `CLOTHING` or `FOOTWEAR`), the size is **mandatory** and never `null`. | `validateSizeForCategory` in `ProductServiceImpl`, called from the form. | DAO/test fixtures for clothing/footwear products must always include a non-null size. `JACKET` with `size=null` is an impossible state. |
| If a `Category` does NOT admit size (`ACCESSORIES`, `EQUIPMENT`), the size is **always** `null`. | Same validation as above. | Helmet/goggles/skis with a non-null size is an impossible state. |

Rule of thumb: if the publish form rejects it, no other layer needs to handle it. Do not add fallbacks, null checks, or test cases for states that the form makes unreachable.

## Layering Rules

### Controllers

Controllers must only orchestrate the HTTP flow:

- receive request parameters or validated forms;
- call services;
- choose the view or redirect;
- add already-computed data to the model.

Controllers must NOT contain business logic. Any rule about prices, rents, users, permissions, publication states, date ranges, or domain decisions belongs in the service layer.

Bad examples in controllers:
- deciding which price is effective for a date;
- selecting the default price;
- deduplicating special prices;
- checking whether a rent can be created;
- validating category/size compatibility;

Controllers must not perform complex data transformations.

They must not:
- filter collections;
- sort domain data;
- deduplicate entities;
- resolve conflicts.

These transformations belong to the service layer.

### Services

All business logic belongs in services.

A service may directly inject only its corresponding DAO. If it needs data managed by another DAO, it must depend on the service responsible for that DAO instead of injecting the DAO directly.

Example:

```java
public class ProductServiceImpl {
    private final ProductDao productDao;
    private final PriceService priceService; // OK

    // Do NOT inject PriceDao here directly.
}
```

This keeps DAO ownership clear and prevents services from bypassing each other’s business rules.

### Views (JSP) & JavaScript

Views and JavaScript must NOT contain business logic.

They are only responsible for:
- rendering data already computed by the server;
- simple UI transformations (formatting, filtering already resolved data).

They must NOT:
- decide which price applies;
- resolve conflicts between domain entities;
- apply fallback rules;
- infer business decisions from raw data.

All such logic must be resolved in the service layer before reaching the view.

### Single Source of Truth

Every business rule must have a single authoritative implementation.

The same rule must NOT be duplicated across:
- controllers;
- services;
- JSP/JavaScript;
- validators.

If multiple layers need the same rule, it must live in the service layer and be reused.

### DTOs / View Models

DTOs and view models are data carriers only.
DTOs must be fully ready to be consumed by the view.
Views should not need to interpret or resolve DTO data.

They must NOT:
- contain business logic;
- compute values;
- apply rules;
- depend on services or DAOs.

All computations must be done before constructing the DTO.

### Transactions

Transactions must be defined at the service layer, not in DAOs or controllers.

A service method represents a complete business operation and must:
- start and end the transaction;
- ensure consistency across multiple DAOs.

DAOs must not manage transactions.
Controllers must not manage transactions.

### Rule of Thumb

If a piece of code answers a business question, it belongs in the service layer.

## Forms & Validation

### Where to validate

All input validation belongs in **Form classes**. Use standard `javax.validation` annotations wherever possible (`@NotBlank`, `@Email`, `@Size`, etc.).

Rules enforced by form validation must not be revalidated in controllers.

Controllers must rely on @Valid and must not duplicate validation logic.

Services may assume that input coming from forms is already validated.

However, when a business rule is critical for domain consistency, the method to validate it must live in the service layer and be used only by validators. 

| Concern                           | Location                             |
| --------------------------------- | ------------------------------------ |
| Simple field validation           | Bean Validation annotations on forms |
| Cross-field validation            | Custom class-level validators        |
| Validation requiring DB access    | Custom validator calling a service   |
| Business rules used by validators | Service methods                      |


### Custom validators

Custom validator classes live in `webapp/validation/`. Use subdirectories `webapp/validation/annotations` and `webapp/validation/validators` to keep them organised as the project grows.

### Validators that need database access

If a validator must look up data (e.g. checking whether a `productId` exists), inject a **Service** into the validator — never inject a DAO directly.

### Business-rule validation

When validation encodes a business rule (e.g. size/category compatibility), the logic belongs in the **Service** as a dedicated method (e.g. `validateSizeForCategory`). The custom validator calls that service method:

```java
productService.validateSizeForCategory(size, category);
```

The service does **not** need to re-validate these rules — anything that reaches the service is assumed to have already passed form validation.

### Cross-field validation

When a constraint spans more than one field, declare the annotation at **class level** on the form:

```java
@ProductSizeForCategory
public class PublishProductForm { ... }
```

In the validator, bind the error to a specific field so it renders next to the right input in the UI:

```java
context.buildConstraintViolationWithTemplate(message)
       .addPropertyNode("size")
       .addConstraintViolation();
```

### Summary

| Concern | Where it lives |
|---------|---------------|
| Simple constraints | Standard `javax.validation` annotations on form fields |
| Complex constraints | Custom validator in `webapp/validation/` |
| Business logic | Service method called by the validator |
| DB lookups | Via Service (never direct DAO) |
| Cross-field rules | Class-level annotation on the form |
| Controllers | Orchestrate only — no validation |

## Data Access & Performance

Avoid N+1 query patterns.

Do not:
- fetch entities in a loop calling the DAO multiple times;
- load related data lazily via repeated queries.

Prefer:
- fetching all required data in a single query;
- joining necessary tables;
- returning fully usable data for the use case.

Controllers and services must be aware of query efficiency.

## Error Handling

Controllers must not use try-catch for business errors.

All exceptions must be handled via:
- @ControllerAdvice
- centralized exception handlers

Services throw domain exceptions.
Controllers do not handle them directly.

## Implementation Plans

All implementation plans must be saved to `0_Plans/` in the project root before starting any feature work. Use a descriptive filename that reflects the feature, e.g. `0_Plans/plan_rental-request-flow.md` or `0_Plans/plan_user-profile-page.md`. Never start implementing without a saved plan.

## CSS Guidelines

### Do NOT use `!important`
- Avoid using `!important` in CSS under any circumstances.
- It breaks the natural cascade and makes styles hard to override and maintain.

### Do NOT write CSS inside JSP files
- Do not include `<style>` tags or inline CSS inside JSPs.
- All styles must live in dedicated CSS files (e.g., `/css/components.css`, `/css/colors.css`).

### Preferred approach
- Use Bootstrap utility classes whenever possible.
- If custom styling is needed, define reusable classes in CSS files.
- Keep separation of concerns:
  - JSP → structure & content
  - CSS → styling

## Code Style Guidelines

### Access Modifiers

- Do not omit access modifiers (`public`, `private`, `protected`).
- Every class, method, and field must explicitly declare its visibility.
- Visibility must be intentional and consistent with usage:
  - Use `private` by default.
  - Use `public` only when the element is part of the external API.
  - Avoid package-private unless there is a clear and justified reason.

- Example:
  - DAOs should NOT be package-private if they are used by services.
  - Services should expose only the methods needed by controllers.
