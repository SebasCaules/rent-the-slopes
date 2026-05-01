# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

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
1. `// 1. Arrange` — declare input values as `final` constants using placeholder strings like `"[USERNAME]"`, `"[EMAIL]"`, `"[PASSWORD]"`
2. `// 2. Exercise` — call the DAO method, store result in `final` variable
3. `// 3. Assert` — validate with `Assertions.*` the returned object and `JdbcTestUtils.countRowsInTable(jdbcTemplate, "table_name")` to verify actual database state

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
| Every `Publication` always has a current `Price`. | Publish/edit forms always create a price row. | DAO/service/test code never has to handle a publication without a price. Don't write tests for "publication without price" — it's an impossible state. |
| If a `Category` admits size (`Category.usesSize()` → `CLOTHING` or `FOOTWEAR`), the size is **mandatory** and never `null`. | `validateSizeForCategory` in `PublicationServiceImpl`, called from the form. | DAO/test fixtures for clothing/footwear products must always include a non-null size. `JACKET` with `size=null` is an impossible state. |
| If a `Category` does NOT admit size (`ACCESSORIES`, `EQUIPMENT`), the size is **always** `null`. | Same validation as above. | Helmet/goggles/skis with a non-null size is an impossible state. |

Rule of thumb: if the publish form rejects it, no other layer needs to handle it. Do not add fallbacks, null checks, or test cases for states that the form makes unreachable.

## Forms & Validation

### Where to validate

All input validation belongs in **Form classes**. Controllers must never contain validation logic. Use standard `javax.validation` annotations wherever possible (`@NotBlank`, `@Email`, `@Size`, etc.).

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

## Implementation Plans

All implementation plans must be saved to `0_Plans/` in the project root before starting any feature work. Use a descriptive filename that reflects the feature, e.g. `0_Plans/plan_rental-request-flow.md` or `0_Plans/plan_user-profile-page.md`. Never start implementing without a saved plan.

## Logging

The app uses **SLF4J + Logback** (config in `webapp/src/main/resources/logback.xml`). Default level for `ar.edu.itba.*` is `INFO`; override in dev with `-Dar.edu.itba.log.level=DEBUG`.

### When to add a logger

Every new `*ServiceImpl` method that mutates state, transitions a state machine, sends an email, issues a token, or rejects a business rule **must** include a log line. Pure read methods (`findById`, `getX`, etc.) generally do not need logs unless they implement non-trivial logic worth tracing.

Declare the logger as:

```java
private static final Logger LOGGER = LoggerFactory.getLogger(MyServiceImpl.class);
```

### Log levels

Pick the level by **what the event means**, not by how interesting it feels:

| Level | Use for |
|---|---|
| `INFO` | Successful mutations, state transitions, scheduled jobs starting/finishing, emails sent, tokens issued. The default for "something happened that an admin would want to see in the file." |
| `WARN` | Business rules rejected (ownership violation, invalid state transition, validation failure, cooldown hit). The operation didn't crash but it didn't proceed either. |
| `ERROR` | Unexpected failures with stack trace (`LOGGER.error("...", e)`). Especially important inside `@Async` methods where exceptions otherwise vanish. |
| `DEBUG` | Verbose tracing only useful in dev. Keep these rare — most events should be `INFO` or above. |

### What NEVER to log (PII)

The following must **never** appear in any log message, even partially:

- User name, surname, address
- CBU
- Verification or password-reset tokens (or any fragment of them)
- Passwords (raw or hashed)

What **is** allowed:

- Identifiers: `userId`, `productId`, `rentId`, `blockId`, `imageId`
- User email (decided as acceptable for this project)
- Enum values (`RentStatus`, `Category`, `ProductStatus`, etc.)
- Booleans / counts / amounts / currency codes

### Message format

Use SLF4J parameterized logging — never string concatenation.

```java
// Good
LOGGER.info("Rent transitioned rentId={} {} -> {}", rentId, expected, next);

// Bad
LOGGER.info("Rent transitioned rentId=" + rentId + " " + expected + " -> " + next);
```

Conventional shape: a short verb-led summary, then `key=value` pairs for the relevant identifiers.

### Async methods

Methods annotated `@Async` swallow exceptions silently. Wrap the risky call in `try/catch (RuntimeException e)` and log at `ERROR` with the exception so SMTP/IO failures stay visible.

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