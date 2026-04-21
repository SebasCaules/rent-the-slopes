# AGENTS.md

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

**Views:** JSP files in `webapp/src/main/webapp/WEB-INF/views/`. Custom JSP tag files in `WEB-INF/tags/` (navbar, modals, product cards, etc.).

**File uploads:** Images are stored as binary blobs in the `images` table and served via `ImageController`.

## Testing Practices

### General

All tests use **JUnit 5** (`junit-jupiter-api`). Each test class is annotated with `@Transactional` + `@Rollback` so every test runs in isolation and leaves no state behind.

### Persistence Testing

- Located in `persistence/src/test/`
- Use **HSQLDB** in-memory database with `sql.syntax_pgs=true` (partial PostgreSQL syntax compatibility)
- `TestConfiguration.java` wires up the in-memory `DataSource`, a `DataSourceTransactionManager`, and a `DataSourceInitializer` that runs `schema.sql`
- Tests load this config with `@ExtendWith(SpringExtension.class)` + `@ContextConfiguration(classes = TestConfiguration.class)`
- Use `JdbcTestUtils.countRowsInTable(jdbcTemplate, "table")` to assert DB state

```java
@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class SomeDaoTest {
    @Autowired private SomeDao dao;
    @Autowired private DataSource dataSource;
    // ...
}
```

### Service Testing

- Located in `services/src/test/`
- Use **Mockito** (`mockito-core`, `mockito-junit-jupiter`) to mock DAO interfaces
- No Spring context is loaded — tests are plain JUnit 5 + Mockito
- DAOs are injected as mocks; service implementations are instantiated directly

```java
@ExtendWith(MockitoExtension.class)
public class SomeServiceTest {
    @Mock private SomeDao someDao;
    @InjectMocks private SomeServiceImpl someService;
    // ...
}
```

## Implementation Plans

All implementation plans must be saved to `0_Plans/` in the project root before starting any feature work. Use a descriptive filename that reflects the feature, e.g. `0_Plans/plan_rental-request-flow.md` or `0_Plans/plan_user-profile-page.md`. Never start implementing without a saved plan.
