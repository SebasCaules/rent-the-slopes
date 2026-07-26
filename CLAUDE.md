# CLAUDE.md

## Project Overview

This is a Spring MVC rental marketplace web application built with Java 21. It follows a classic layered Maven multi-module architecture with a deliberate separation between **contracts** (interfaces) and **implementations** (classes):

- `persistence-contracts` defines DAO interfaces; `persistence` provides the JDBC implementations.
- `service-contracts` defines service interfaces; `services` provides the business logic implementations.
- Controllers in `webapp` depend only on service interfaces (from `service-contracts`), never on implementations directly.
- The `services` module depends only on persistence interfaces (from `persistence-contracts`), not on the concrete DAO classes.

This contract/implementation split enforces loose coupling and makes each layer independently testable (service tests mock DAOs via interfaces; persistence tests run against a real in-memory DB).

**El proyecto está migrando a API REST + SPA React.** Antes de tocar cualquier archivo de `webapp/`,
consultar `MIGRATION.md` (importado abajo): dice, path por path, qué es LEGACY (Spring MVC/JSP, muere
en el paso FIN.1), qué es FINAL (la entrega) y qué es COMPARTIDO. **Nada nuevo entra a
`controller/`, `form/`, `views/` ni `tags/`** — el código nuevo va a `webapp/.../api/` o a `frontend/`.
Los `docs/*.md` de abajo describen convenciones que siguen vigentes para el dominio; las secciones
específicas de JSP/MVC aplican solo al legacy congelado.

@MIGRATION.md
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

## Reglas operativas de sesión (Claude Code)

> Derivadas de la meta-auditoría de sesiones (`0_Plans/claude-harness/AUDIT_friccion-sesiones-claude.md`).
> Los hooks del proyecto (`.claude/hooks/`) refuerzan varias de estas reglas automáticamente.

### BD, server y mails — el usuario ejecuta

- NUNCA correr `psql`, `mvn jetty:run` ni enviar mails. Emitir el comando listo para
  copiar/pegar. Antes de cualquier comando destructivo u outbound (mails), dar
  primero el comando de PREVIEW (qué filas / qué destinatarios).
- NUNCA manipular credenciales/roles en la BD dev para reproducir un bug
  (sobrescribir passwords, insertar admins, forjar hashes). Para reproducir como
  otro usuario: pedir al usuario que se loguee él, o sembrar datos NO sensibles
  con rollback documentado (con autorización explícita: prefijo `PAW_ALLOW_DB=1`).

### Verificación antes de declarar "Done"

- Cambio visual (CSS/JSP): verificar en la página renderizada (localhost:8080)
  antes de cerrar. Si no hay browser disponible, decirlo explícitamente y marcar
  el fix como no verificado. Recordar: Jetty sirve `webapp/target/` — un cambio
  puede no verse hasta rebuild; avisarlo de entrada, no después del reclamo.
- "Que todo ande" ≠ `mvn test`: HSQLDB no ejercita Flyway ni PostgreSQL. Tras un
  merge o cambio en `db/migration/`: chequear versiones duplicadas y que el
  contexto Spring bootee. Queries nativas: alias en toda expresión (`EXTRACT`...)
  — HSQLDB perdona, PostgreSQL no.
- Toda key i18n nueva va en LOS CUATRO bundles en el mismo edit; correr
  `python3 .claude/scripts/paw_checks.py i18n` antes de cerrar (una key faltante
  = JasperException en runtime, ya pasó 2 veces).

### Disciplina de Edits y sesiones paralelas

- Releer (Read) todo archivo compartido inmediatamente antes del primer Edit si
  hubo sub-agentes, compactación o pasó tiempo — sobre todo `i18n/messages*` y
  docs vivos. Tras un join de fan-out paralelo, asumir snapshots stale.
- Este repo suele tener sesiones concurrentes. Ante "File has been modified
  since read": otra sesión editó — releer y reaplicar, jamás revertir cambios
  ajenos. Para trabajo paralelo multi-archivo, preferir worktree.

### Formato de entregables (docs/reportes/planes)

- Commits: UNA línea breve (+ trailer requerido). Sin body.
- Reportes largos: índice breve + archivos por tema; tabla con UNA fila por
  finding; link clickeable a todo archivo mencionado.
- Sin emojis en documentos para la cátedra ("que no parezca IA").
- Herramienta conocida pedida (Swagger UI, etc.) → distribución oficial, nunca
  una página hand-rolled equivalente.
- "Armá un plan / lista de fixes" = persistir el .md en `0_Plans/<topic>/` y
  registrarlo en CATALOG.md — no solo presentarlo en el chat.
- Presupuestos de orquestación se expresan en TOKENS (% del budget), no en minutos.
- Ante duda de formato: preguntar, no asumir.
- Bugs reportados por el usuario: registrarlos/buscarlos en `0_Plans/BUGS.md`
  (skill `/bug`) — un bug se describe una sola vez.

### Auditorías — adjudicaciones vigentes

- Todo prompt de sub-agente auditor incluye el registro de falsos positivos ya
  cerrados: `0_Plans/audits/ADJUDICACIONES.md` (CSRF disabled → docs/security.md;
  descartados de ESTADO.md). No re-litigar lo adjudicado.
- Afirmaciones de completitud ("los ~70 endpoints") se verifican con grep contra
  el código, nunca condensando resúmenes de agentes.