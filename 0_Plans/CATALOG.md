# Catálogo de Planes — `0_Plans/`

> **Antes de entrar acá:** el mapa de qué archivo es LEGACY (Spring MVC/JSP) y qué es FINAL
> (API REST + SPA) vive en [`MIGRATION.md`](../MIGRATION.md) en la raíz del repo, junto al
> runner [`run.sh`](../run.sh). Este catálogo indexa los **planes**, no la estructura del código.
>
> Índice de los planes **vigentes**, por **tópico** → **tipo**.
> Los planes de la app Spring MVC/JSP ya entregada están archivados en
> [`legacy-plans/`](legacy-plans/CATALOG-legacy.md) y no se actualizan más.
> Última actualización: **2026-07-26**.

## Reglas para crear un plan

1. Nada en el root de `0_Plans/` salvo este `CATALOG.md` y [`BUGS.md`](BUGS.md); cada plan va en una carpeta de tópico.
2. Si ningún tópico encaja, crear carpeta nueva (lowercase, kebab-case) + su sección acá.
3. Naming: `plan_<slug>.md` (feature/refactor) · `fix-<slug>.md` (bug fix) · `prompt_<slug>.md` (prompt) · `<NOMBRE>.md` (doc).
4. **Carpetas vivas** (las únicas del root): `rest-migration/`, `audits/`, `design-sync/`, `claude-harness/`, `legacy-plans/` (archivo, solo lectura).
5. Tras crear el plan, registrarlo acá con tipo y una línea de descripción.
6. **Nada nuevo entra en `legacy-plans/`.** Esa carpeta está congelada; si un plan viejo necesita continuación, se escribe un plan nuevo bajo una carpeta viva que lo referencie.

> Citada en `CLAUDE.md` (`docs/guidelines.md`, "Implementation Plans").

### Dónde va un plan nuevo de la entrega final

| El plan trata de… | Va en |
|---|---|
| Backend REST (Jersey/JAX-RS), JWT, DTOs, ExceptionMappers, rollout de recursos | `rest-migration/` |
| SPA React (pantallas, routing, i18n, cache, tests), orquestación del pipeline | `rest-migration/` |
| Deploy, empaquetado del WAR, operativa del repo | `rest-migration/` |
| Fixes sugeridos que caen fuera del scope de un paso del runbook | [`design-sync/plan_hallazgos-app-desde-design-sync.md`](design-sync/plan_hallazgos-app-desde-design-sync.md) (tabla `S-nn`) |
| Un dictamen de auditoría nuevo | `audits/` (formato en [`audits/AUDIT_GUIDE.md`](audits/AUDIT_GUIDE.md)) |
| Un bug reportado por el usuario | [`BUGS.md`](BUGS.md) (skill `/bug`) |
| Tooling de Claude Code / reglas de sesión | `claude-harness/` |

Si aparece un tópico que ninguna de esas cubre (p. ej. `deploy/`), crear la carpeta y agregar su sección acá en el mismo cambio.

---

## `rest-migration/` — Entrega final: migración a API REST + SPA

> **Empezar por [`PLAN_MAESTRO.md`](rest-migration/PLAN_MAESTRO.md).** Es el checklist único de todo lo que
> falta (95 pasos en 5 tramos) + las guidelines duras inline + el estado verificado; los docs de
> [`final/`](rest-migration/final/05-execution-runbook.md) son su material de referencia (contrato `00`,
> endpoints `01 §5`, pantallas `04`, texto literal de cada paso `05`).
> Absorbidos por el maestro y archivados en
> [`legacy-plans/rest-migration/final-superseded/`](legacy-plans/rest-migration/final-superseded/README-archivo.md):
> `final/README.md` (índice del set), `final/EXEC_STATE.md` (estado vivo) y `final/02-react-spa.md`.
> El diseño previo (`plans/`, superseded 2026-07-02) quedó archivado en
> [`legacy-plans/rest-migration/plans/`](legacy-plans/rest-migration/plans/00-index.md).

### El plan maestro

| Archivo | Tipo | Descripción |
|---|---|---|
| [PLAN_MAESTRO.md](rest-migration/PLAN_MAESTRO.md) | **Doc (índice ejecutable)** | **La entrada de la entrega final.** Consolida los 12 docs de `rest-migration/` en un checklist único: estado real verificado contra el código (backend 0 %, SPA completa con 1058 tests), guidelines duras del contrato (R1–R47) y de capas inline, los 95 pasos pendientes en 5 tramos (A backend infra · B rollout por ola · C desbloqueo del frontend + `CHECK-real` · D purga FIN.1 · E despliegue), 14 agujeros que ningún doc cubría, la deuda `S-nn` abierta, los gates con comandos, el histórico de los 78 pasos cerrados, las decisiones N0/D-nn y 15 conflictos detectados entre docs |

### `final/` — material de referencia del maestro (VIGENTE)

| Archivo | Tipo | Descripción |
|---|---|---|
| [00-decisiones-y-convenciones.md](rest-migration/final/00-decisiones-y-convenciones.md) | Doc (contrato/SSOT) | **El contrato.** URNs/verbos/códigos, HATEOAS `_links`, paginación `Link`+`X-Total-Count`, auth stateless (tokens en `X-Access/Refresh-Token`, refresh single-use, refresh-by-retry), reset token-temporal, reglas por recurso, cache+file-revving, errores, testing. Orden de autoridad de fuentes + las 14 preguntas cerradas |
| [01-backend-rest-api.md](rest-migration/final/01-backend-rest-api.md) | Feature/Doc | **Backend** teoría+pasos. Piezas reusables con refs reales (`ProductJpaDao` 1+1, 5 access handlers, 26 excepciones). Fase 0 infra Jersey 2.43 → Fase 1 JWT stateless → Fase 2 DTOs/HATEOAS/`ExceptionMapper`s/paginación/arco Bean-Validation → Fase 3 rollout en 5 olas. Checkpoints `curl` por fase |
| [03-frontend-design-system.md](rest-migration/final/03-frontend-design-system.md) | Doc (SSOT) | **Design system del front verificado contra el código**: tokens light+dark de `colors.css`, los 54 tags → componentes React con props, patrones JS/UX de paridad, i18n (1774 claves ×3 locales), a11y, y fix-list de 28 ítems |
| [04-frontend-transfer-spec.md](rest-migration/final/04-frontend-transfer-spec.md) | Doc (spec) | **Transfer spec JSP→React pantalla por pantalla** (36 pantallas en 5 verticales): ruta, guard, componentes, endpoints, estado-en-URL, forms→`ErrorDto`, i18n, paridad no obvia, tests. + 12 estándares React duros + 27 decisiones D-01..D-27 |
| [05-execution-runbook.md](rest-migration/final/05-execution-runbook.md) | Runbook | **El punto de entrada del ejecutor: 141 pasos atómicos** en 4 partes (B0-B2 infra/JWT/mappers · B3.0-B3.3 rollout por ola · S-A-S-E andamiaje SPA · S-F0-FIN pantallas+i18n+cache+tests), cada paso con toca/qué-hacer/done-test ejecutable/dependencias/rollback |
| [06-orquestacion-frontend-e2e.md](rest-migration/final/06-orquestacion-frontend-e2e.md) | Doc (orquestación) | **Cómo ejecutar el tramo frontend multi-sesión/multi-modelo**: jerarquía orquestador/workers/verificador adversarial, pipeline F0-F7 mock-first (MSW, gates CHECK-mock/CHECK-real), presupuestos en tokens, protocolo de autofeed (`EXEC_STATE.md` + `/handoff`) y esqueleto de Workflow por ola |
| [_ANEXO-endpoints-inventory.md](rest-migration/final/_ANEXO-endpoints-inventory.md) | Doc (anexo) | Inventario de los endpoints HTTP reales (controllers Spring MVC + Spring Security) cruzado fila-por-fila contra la tabla de rollout de `01 §5` |
| [_ANEXO-reconciliacion-port.md](rest-migration/final/_ANEXO-reconciliacion-port.md) | Doc (anexo) | Reconciliación del port React de los 54 tags (`.design-sync/rts-react/`) contra el runbook — gap G-01 de la Fase 0 |

### `swagger-ui/` — spec y viewer (VIGENTE)

| Archivo | Tipo | Descripción |
|---|---|---|
| [openapi.yaml](rest-migration/swagger-ui/openapi.yaml) | Doc (spec) | **Spec OpenAPI 3.0 fiel al contrato** `final/00` + `final/01 §5`: 30 paths · 49 operaciones · 35 schemas, cobertura 77/77 endpoints verificada por script. **Insumo vivo** de las fixtures MSW del frontend (`frontend/src/test/msw/`) |
| [index.html](rest-migration/swagger-ui/index.html) | Doc (viewer) | Distribución oficial de Swagger UI (`swagger-ui-dist@5.17.14`) apuntada a `openapi.yaml`. Levantarlo con [`run-swagger.sh`](rest-migration/run-swagger.sh), o servir la carpeta padre y abrir `http://localhost:9090/swagger-ui/` |

---

## `audits/` — Auditorías

> Solo lo **canónico y vigente**. Los dictámenes de TP1/TP2 y las auditorías ad-hoc están en
> [`legacy-plans/audits/`](legacy-plans/CATALOG-legacy.md).

| Archivo | Tipo | Descripción |
|---|---|---|
| [design-system/TODO_design-system.md](audits/design-system/TODO_design-system.md) | Dictamen (vigente) | **Auditoría de estandarización del design system en la SPA** (2026-07-26): ¿usan las 39 vistas y los 92 componentes los componentes canónicos del catálogo (`H1..H4`/`P`, `PageHeader`, `EmptyState`, `Button`, familia de modales)? 6 ejes auditados en paralelo + verificación adversarial. **20 hallazgos DS-01..DS-20** (6 ALTOS) + plan de ataque en 5 tramos ordenado por riesgo de regresión visual. Los 2 candidatos refutados por fidelidad de port están en su §Apéndice C y en `ADJUDICACIONES.md` |
| [design-system/EXEC_STATE.md](audits/design-system/EXEC_STATE.md) | Doc (bitácora) | **Ejecución del dictamen DS (2026-07-26, CERRADA):** 20/20 hallazgos en 5 olas verificadas + auditoría final adversarial; decisiones N0-1..N0-7, gates (1058 tests, i18n ×3, build) y deuda S-27..S-30 derivada |
| [ADJUDICACIONES.md](audits/ADJUDICACIONES.md) | Doc (vivo) | **Registro de falsos positivos ya cerrados.** Todo prompt de sub-agente auditor debe incluirlo para no re-litigar lo adjudicado (p. ej. CSRF disabled → `docs/security.md`). Citado por `CLAUDE.md` |
| [AUDIT_GUIDE.md](audits/AUDIT_GUIDE.md) | Doc (canónico) | Guía de cómo escribir un dictamen / changelog. Formato obligatorio para toda auditoría nueva |
| [README.md](audits/README.md) | Doc (índice) | Cómo navegar las auditorías (vigentes y archivadas) |

---

## `design-sync/` — Design system y fixes sugeridos

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_hallazgos-app-desde-design-sync.md](design-sync/plan_hallazgos-app-desde-design-sync.md) | Bug Fix (backlog, **vivo**) | **Destino único de los fixes sugeridos.** Los 10 hallazgos del design-sync (A-01..A-10) + la tabla acumulativa `S-nn` de lo que van encontrando los verificadores del pipeline REST/SPA (F0-F7). Cada ítem con evidencia `archivo:línea`, fix propuesto y orden sugerido. **Regla: un fix sugerido va acá, nunca disperso en otro doc** |
| [HANDOFF_2026-07-24_revision-fable5.md](design-sync/HANDOFF_2026-07-24_revision-fable5.md) | Doc (handoff) | Handover de la revisión del port React de los 54 tags en `.design-sync/rts-react/`: corte Fable/Opus, checklist A→G, 8 adjudicaciones a no re-litigar y prompt de reanudación |

---

## `claude-harness/` — Tooling de Claude Code (meta)

| Archivo | Tipo | Descripción |
|---|---|---|
| [README.md](claude-harness/README.md) | Doc (índice) | Entrada de la carpeta: las 3 etapas (auditoría → plan → ejecución 2026-07-04) y cada archivo escrito (script de checks, 4 hooks, CLAUDE.md, skills) + chuleta de uso (bypasses `PAW_SKIP_SMOKE=1`/`PAW_ALLOW_DB=1`, flujos `/smoke`/`/bug`/`/handoff`) |
| [AUDIT_friccion-sesiones-claude.md](claude-harness/AUDIT_friccion-sesiones-claude.md) | Doc (auditoría) | Meta-auditoría de ~113 sesiones de Claude Code: 12 clusters de fricción rankeados con evidencia + propuestas. Origen de la sección "Reglas operativas de sesión" de `CLAUDE.md` |
| [plan_harness-friction-fixes.md](claude-harness/plan_harness-friction-fixes.md) | Feature (tooling) | Implementación de todo lo del audit: 6 fases / 15 ítems. **✅ Ejecutado (2026-07-04)** |

---

## Root — docs vivos

| Archivo | Tipo | Descripción |
|---|---|---|
| [BUGS.md](BUGS.md) | Doc (vivo) | Ledger de bugs reportados (mantenido por la skill `/bug`): síntoma verbatim, superficie, intentos fallidos, estado. Un bug se describe una sola vez; toda sesión de fix lo consulta primero |

---

## `legacy-plans/` — Archivo (congelado)

> [`legacy-plans/CATALOG-legacy.md`](legacy-plans/CATALOG-legacy.md) — índice histórico completo.

Planes de la app Spring MVC/JSP ya entregada (rama `legacy-jsp`). Se conservan por trazabilidad y
para la defensa; **no se actualizan ni reciben planes nuevos**.

| Carpeta | Contenido |
|---|---|
| `audits/{1eraEntrega,2daEntrega,ad-hoc,prompts}/` | Dictámenes TP1/TP2, auditorías ad-hoc, prompts de auditoría |
| `products/` · `rents/` · `reviews/` · `prices/` · `users/` · `auth/` · `locations/` · `moderation/` | Planes de feature por dominio |
| `persistence/` · `cross-cutting/` · `tests/` | Migraciones JPA/Hibernate, refactors cross-módulo, convenciones de testing |
| `ui-ux/` · `sprint-6/` · `demo-prep/` | UI/UX, el sprint 6 agrupado por feature, preparación de demo + dossier |
| `rest-migration/plans/` | Diseño previo de la migración REST (superseded 2026-07-02 por `final/`) |
