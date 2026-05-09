# CLAUDE.md

## Project Overview

This is a Spring MVC rental marketplace web application built with Java 21. It follows a classic layered Maven multi-module architecture with a deliberate separation between **contracts** (interfaces) and **implementations** (classes):

- `persistence-contracts` defines DAO interfaces; `persistence` provides the JDBC implementations.
- `service-contracts` defines service interfaces; `services` provides the business logic implementations.
- Controllers in `webapp` depend only on service interfaces (from `service-contracts`), never on implementations directly.
- The `services` module depends only on persistence interfaces (from `persistence-contracts`), not on the concrete DAO classes.

This contract/implementation split enforces loose coupling and makes each layer independently testable (service tests mock DAOs via interfaces; persistence tests run against a real in-memory DB).

@docs/setup.md
@docs/architecture.md
@docs/testing.md
@docs/domain-and-layering.md
@docs/forms-and-validation.md
@docs/guidelines.md
@docs/logging.md
@docs/views-and-jsp.md
@docs/security.md
@docs/pagination-and-search.md
@docs/anti-patterns.md
@0_Plans/CATALOG.md