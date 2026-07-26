# Catálogo de Planes — `0_Plans/`

> Índice de los planes **vigentes**, por **tópico** → **tipo**.
> Los planes de la app Spring MVC/JSP ya entregada están archivados en
> [`legacy-plans/`](legacy-plans/CATALOG-legacy.md) y no se actualizan más.
> Última actualización: **2026-07-25**.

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

> **Empezar por [`final/README.md`](rest-migration/final/README.md).** El set consolidado en
> [`final/`](rest-migration/final/README.md) es el vigente; el ejecutor entra por el runbook
> [`05`](rest-migration/final/05-execution-runbook.md) y el estado vivo del pipeline está en
> [`final/EXEC_STATE.md`](rest-migration/final/EXEC_STATE.md).
> El diseño previo (`plans/`, superseded 2026-07-02) quedó archivado en
> [`legacy-plans/rest-migration/plans/`](legacy-plans/rest-migration/plans/00-index.md).

### Operativa del repo

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_migracion-repo-github.md](rest-migration/plan_migracion-repo-github.md) | Doc (operativa) | **Migración del repo a GitHub** (ejecutada 2026-07-25, fases F-A→F-D): repo nuevo [`SebasCaules/rent-the-slopes`](https://github.com/SebasCaules/rent-the-slopes) con `main` = pipeline REST/SPA y `legacy-jsp` = app JSP congelada; `origin` sigue siendo el Bitbucket de la cátedra. Regla dura "Claude nunca commitea/pushea — entrega bloques bash copy-paste", manifiesto de purga FIN.1 (15 paths que mueren vs 9 que sobreviven) con previews `git rm -n`, y checklist final. Fases F-F/F-G pendientes hasta que cierre FIN.1 |

### `final/` — set consolidado (VIGENTE)

| Archivo | Tipo | Descripción |
|---|---|---|
| [README.md](rest-migration/final/README.md) | Doc (índice) | Entrada del set final: los docs, orden de trabajo (contrato → backend fases 0-2 → olas backend⇄front en espejo), corte mínimo, decisiones de trabajo tomadas |
| [EXEC_STATE.md](rest-migration/final/EXEC_STATE.md) | Doc (vivo) | **Estado vivo del pipeline**: qué olas/pasos están cerrados, decisiones N0-xx, gates verdes/rojos. Lo lee y actualiza toda sesión ejecutora |
| [00-decisiones-y-convenciones.md](rest-migration/final/00-decisiones-y-convenciones.md) | Doc (contrato/SSOT) | **El contrato.** URNs/verbos/códigos, HATEOAS `_links`, paginación `Link`+`X-Total-Count`, auth stateless (tokens en `X-Access/Refresh-Token`, refresh single-use, refresh-by-retry), reset token-temporal, reglas por recurso, cache+file-revving, errores, testing. Orden de autoridad de fuentes + las 14 preguntas cerradas |
| [01-backend-rest-api.md](rest-migration/final/01-backend-rest-api.md) | Feature/Doc | **Backend** teoría+pasos. Piezas reusables con refs reales (`ProductJpaDao` 1+1, 5 access handlers, 26 excepciones). Fase 0 infra Jersey 2.43 → Fase 1 JWT stateless → Fase 2 DTOs/HATEOAS/`ExceptionMapper`s/paginación/arco Bean-Validation → Fase 3 rollout en 5 olas. Checkpoints `curl` por fase |
| [02-react-spa.md](rest-migration/final/02-react-spa.md) | Feature | **⚠️ Degradado a referencia conceptual (2026-07-25, F0 · G-04): ante conflicto mandan 05/00/04.** SPA React escalonado: módulo Maven `frontend` + Vite → cliente Axios+TanStack → auth → routing/deep-linking → migración pantalla-por-pantalla → i18n → cache → tests Vitest |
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
