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
