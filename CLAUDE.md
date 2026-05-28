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
@docs/correcciones-cohorte.md
@0_Plans/CATALOG.md

## Devoluciones de la cátedra

`docs/correcciones-cohorte.md` (importado arriba) consolida **todos** los findings ya señalados:

- **§2 — Nuestras correcciones (Grupo 10):** TP1 oficial (nota 6) con cada finding nominado por la cátedra y dónde va el fix.
- **§3 — Otros grupos TP1:** patrones transversales castigados en 27+ grupos.
- **§4 — Otros grupos TP2:** trampas nuevas (Hibernate + JPA — `@Async` lazy, modelo 1+1, EAGER cascada) + reincidencias TP1→TP2.
- **§5 — Checklist negativo pre-entrega.**

**Reincidencia = penalización doble.** Cualquier finding del §2 que no esté arreglado antes del próximo TP cuesta más nota que en TP1. La skill `/good-practice` (alias `/gp`) consume este doc + los demás `docs/*.md` y devuelve un reporte categorizado.