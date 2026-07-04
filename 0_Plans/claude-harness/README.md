# claude-harness/ — qué se hizo y dónde está cada cosa

> Entrada de la carpeta. El 2026-07-03/04 se corrió una **meta-auditoría de las sesiones de Claude Code** (no del código del proyecto), se planificaron los fixes de fricción y se **ejecutó todo el plan**. Este doc resume las tres etapas y linkea cada archivo escrito.

---

## 1. La auditoría — [`AUDIT_friccion-sesiones-claude.md`](AUDIT_friccion-sesiones-claude.md)

Seis sub-agentes minaron **~113 transcripts** (jun 3 → jul 3: eras V5, V6/FIX-PLAN, crunch 2da entrega, post-V8, rest-migration, + el wiki PAW_Obsidian) buscando correcciones repetidas, interrupciones, rechazos de permisos y loops de errores. Resultado: **12 clusters de fricción** rankeados por costo real (C1 iteración visual a ciegas, C2 edits sin Read fresco, C3 keys i18n cojas, C4 sesiones paralelas pisándose, C5 "dame el comando, no lo corras", C6 formato de entregables re-enseñado, C7 "tests verdes ≠ la app anda", C8 overhead de orquestación, C9 cuota/modelo, C10 bugs re-tipeados, C11 pixel-driving de Google Docs, C12 hook con falsos positivos + skills muertas).

## 2. El plan — [`plan_harness-friction-fixes.md`](plan_harness-friction-fixes.md)

6 fases / 15 ítems, cada uno con archivos exactos, spec y done-test ejecutable. **Ejecutado completo el 2026-07-04** — todos los done-tests en verde.

## 3. La ejecución — archivo por archivo

### Script de chequeos determinísticos (F0 · cierra C3/C7) — en `.claude/scripts/`

- [`paw_checks.py`](../../.claude/scripts/paw_checks.py) — subcomandos `i18n` / `flyway` / `jsp` / `all`, exit 1 con detalle si hay problemas:
  - **i18n**: toda key del default debe estar en `_en` y `_fr` (`_es` hereda, convención del equipo); keys huérfanas en hijos también fallan.
  - **flyway**: versiones `V<nro>` duplicadas (el bug real del merge que rompió el boot) + warning si `schema.sql` de test quedó viejo.
  - **jsp**: balance de `c:if`/`c:forEach`/`c:choose`/`c:when`/`c:otherwise`/`form:form` (el 500 real por `</c:if>` desbalanceado). Cero falsos positivos sobre los ~100 JSPs actuales.

### Hooks (F1 · cierran C3/C5/C7/C12) — en `.claude/hooks/`, registrados en [`settings.local.json`](../../.claude/settings.local.json)

- [`i18n-parity-posttool.py`](../../.claude/hooks/i18n-parity-posttool.py) — PostToolUse sobre Edit/Write: al tocar un `messages*.properties` con keys cojas, inyecta el detalle al contexto al instante (con debounce de 10 s).
- [`commit-gate.py`](../../.claude/hooks/commit-gate.py) — PreToolUse sobre Bash: todo `git commit` corre `paw_checks.py all` primero; si falla, deniega con el detalle. Bypass explícito: `PAW_SKIP_SMOKE=1 git commit ...`.
- [`db-server-guard.py`](../../.claude/hooks/db-server-guard.py) — PreToolUse sobre Bash: bloquea `psql`/`pg_*`/`jetty:run` con el mensaje "el usuario ejecuta; emití el comando listo + preview antes de lo destructivo/outbound". Bypass: `PAW_ALLOW_DB=1`.
- [`skill-autolaunch.py`](../../.claude/hooks/skill-autolaunch.py) (editado) — guard negativo para prompts sobre el harness (sesiones/skills/hooks ya no disparan `/general-audit`), "audit" exige objeto de proyecto, split corrector→`/corrector-eyes` vs entrega→`/pre-delivery`, y trigger nuevo para `/wiki-sync` al terminar una feature.
- En [`settings.local.json`](../../.claude/settings.local.json) además: permissions nuevas (`ls`, `wc`, `jq`, `mvn package`, `mvn -q`, `python3 .claude/scripts/*`).

> ⚠️ Los hooks se cargan **al arrancar la sesión** — quedan activos a partir de la próxima.

### CLAUDE.md (F2 · cierra C1/C4/C5/C6/C7)

- [`CLAUDE.md`](../../CLAUDE.md) — sección nueva **"Reglas operativas de sesión (Claude Code)"**: BD/server/mails los ejecuta el usuario; verificación antes de declarar Done (visual renderizado, `target/` stale, tests≠boot, 4 bundles i18n); disciplina de Edits y sesiones paralelas; formato de entregables (commit 1 línea, índice+links, sin emojis para la cátedra, distros oficiales, planes a `0_Plans/`, budgets en tokens); adjudicaciones de auditoría.

### Skills nuevas (F3 · cierran C3/C7/C9/C10) — en `.claude/skills/`

- [`/smoke`](../../.claude/skills/smoke/SKILL.md) — sanidad en <2 min (`paw_checks.py all` + `mvn -q -pl webapp -am test-compile`). Solo reporta, no arregla.
- [`/bug`](../../.claude/skills/bug/SKILL.md) — ledger en [`BUGS.md`](../BUGS.md); registra síntoma verbatim + intentos fallidos, detecta re-reportes (el mismo bug llegó a tipearse 3-4 veces).
- [`/handoff`](../../.claude/skills/handoff/SKILL.md) — cierre de sesión con `HANDOFF_<fecha>.md` (estado + gotchas + prompt de reanudación auto-contenido). Codifica el handoff manual que funcionó en el crunch de junio.

### Skills actualizadas (F4 · cierran C1/C8)

- [`/design`](../../.claude/skills/design/SKILL.md) y [`/enhancer`](../../.claude/skills/enhancer/SKILL.md) — sección "Verificación obligatoria antes de Done": mirar el renderizado en localhost con browser (o declarar "NO VERIFICADO"), aviso de `target/` stale de entrada, regla anti-loop ("sigue mal" ×2 → inspeccionar el DOM/CSS computado real, no re-editar a ciegas), paridad i18n si se agregaron keys. Se eliminó la línea que delegaba la validación visual al usuario (causa raíz del cluster C1).
- [`ADJUDICACIONES.md`](../audits/ADJUDICACIONES.md) (en `0_Plans/audits/`) — **registro nuevo** de falsos positivos ya cerrados (CSRF disabled deliberado, `_es` vacío por herencia, A-SEC1/M-R1 descartados, los 13 STALE de V7) + reglas de reporte (completitud por grep, todo finding con archivo:línea). Inyectado como paso obligatorio en:
  - [`/forensic-audit`](../../.claude/skills/forensic-audit/SKILL.md) (+ edge-cases incluidos de fábrica en la primera corrida),
  - [`/general-audit`](../../.claude/skills/general-audit/SKILL.md) (+ cruce con `ESTADO.md` para IDs conocidos),
  - [`/corrector-eyes`](../../.claude/skills/corrector-eyes/SKILL.md),
  - [`/good-practice`](../../.claude/skills/good-practice/SKILL.md).
- [`/pre-delivery`](../../.claude/skills/pre-delivery/SKILL.md) — **Bloque 0 fast-path** (paw_checks + test-compile en <2 min, siempre primero); absorbe los checks de las ex `/xss-scan` y `/ownership-audit`; y se corrigió una regla stale que pedía "ownership centralizado en services" contra el patrón declarativo `@PreAuthorize` vigente de `docs/security.md`.

### Higiene + wiki (F5 · cierran C11/C12)

- `.claude/skills-archived/` — archivadas fuera del root de discovery: `xss-scan`, `ownership-audit` (absorbidas por `/pre-delivery`), `security-overseer` (redundante con `/corrector-eyes`), `sprint-status` (sprints terminados). Quedan **17 skills activas**.
- [`README.md`](../../.claude/skills/README.md) (de `.claude/skills/`) — actualizado: tablas por categoría, sección nueva "Sesión & sanidad", workflows (`/smoke → /deliver → /corrector`), listas de portabilidad y footer con los 4 hooks.
- `/docs-export` — `SKILL.md` en el repo del wiki (`~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/.claude/skills/docs-export/`): convierte un .md de findings en un artefacto de **un solo paste** para Google Docs, con placeholder `(sin asignar)` por ítem. Prohibición dura de manipular Docs vivos por GUI (2 sesiones abandonadas y un ítem corrompido en junio).

### Registro

- [`CATALOG.md`](../CATALOG.md) — sección `claude-harness/` nueva con todos los docs de esta carpeta + `BUGS.md`.
- Memoria del proyecto (`~/.claude/projects/.../memory/project_session_friction_audit.md`) — actualizada con el estado "implementado" para que las próximas sesiones sepan qué tooling existe.

---

## Inventario — archivo · tipo de elemento · para qué sirve

> Este mismo inventario (con instrucciones de instalación) viaja en el **zip para el equipo**:
> `~/Desktop/Claude_Harness_PAW_2026AG10.zip` → `LEEME.md` + `claude/` (skills, hooks, script) + `settings-fragment.json`.

| Archivo | Tipo de elemento | Para qué sirve |
|---|---|---|
| [`paw_checks.py`](../../.claude/scripts/paw_checks.py) | Script (lo usan hooks y skills) | Checks determinísticos: paridad i18n de los 4 bundles, versiones Flyway duplicadas, balance JSTL en JSPs |
| [`skill-autolaunch.py`](../../.claude/hooks/skill-autolaunch.py) | Hook `UserPromptSubmit` | Sugiere la skill correcta según el prompt, con guards anti-falso-positivo |
| [`i18n-parity-posttool.py`](../../.claude/hooks/i18n-parity-posttool.py) | Hook `PostToolUse` (Edit/Write) | Marca en el mismo turno las keys i18n cojas al editar un bundle |
| [`commit-gate.py`](../../.claude/hooks/commit-gate.py) | Hook `PreToolUse` (Bash) | Corre los checks antes de todo `git commit`; bloquea con detalle si fallan (bypass `PAW_SKIP_SMOKE=1`) |
| [`db-server-guard.py`](../../.claude/hooks/db-server-guard.py) | Hook `PreToolUse` (Bash) | Bloquea `psql`/`pg_*`/`jetty:run` — Claude emite el comando, el usuario ejecuta (bypass `PAW_ALLOW_DB=1`) |
| [`settings.local.json`](../../.claude/settings.local.json) | Config del harness | Registra los 4 hooks + allowlist de permisos |
| [`smoke`](../../.claude/skills/smoke/SKILL.md) | Skill (`/smoke`) | Sanidad en <2 min (checks + test-compile); solo reporta |
| [`bug`](../../.claude/skills/bug/SKILL.md) | Skill (`/bug`) | Ledger de bugs en [`BUGS.md`](../BUGS.md); detecta re-reportes |
| [`handoff`](../../.claude/skills/handoff/SKILL.md) | Skill (`/handoff`) | Cierre de sesión con prompt de reanudación auto-contenido |
| [`pre-delivery`](../../.claude/skills/pre-delivery/SKILL.md) | Skill (`/deliver`) | Checklist completo pre-entrega; arranca con Bloque 0 de smoke; absorbe XSS + ownership |
| [`design`](../../.claude/skills/design/SKILL.md) · [`enhancer`](../../.claude/skills/enhancer/SKILL.md) | Skills (`/design`, `/enhance`) | UI nueva / retoque estético — ahora con verificación browser obligatoria y regla anti-loop |
| [`forensic-audit`](../../.claude/skills/forensic-audit/SKILL.md) · [`general-audit`](../../.claude/skills/general-audit/SKILL.md) · [`corrector-eyes`](../../.claude/skills/corrector-eyes/SKILL.md) · [`good-practice`](../../.claude/skills/good-practice/SKILL.md) | Skills de auditoría | Auditorías/chequeos — ahora inyectan [`ADJUDICACIONES.md`](../audits/ADJUDICACIONES.md) y verifican conteos por grep |
| [`ADJUDICACIONES.md`](../audits/ADJUDICACIONES.md) | Doc vivo (repo) | Falsos positivos ya cerrados que ninguna auditoría debe re-flagear |
| [`BUGS.md`](../BUGS.md) | Doc vivo (repo) | Ledger de bugs — un bug se describe una sola vez |
| [`CLAUDE.md`](../../CLAUDE.md) §Reglas operativas | Instrucciones de proyecto | Las reglas de sesión que respaldan todo lo anterior |
| `skills-archived/` | Skills archivadas | `xss-scan`, `ownership-audit`, `security-overseer`, `sprint-status` — fuera de discovery, disponibles como material de porteo |
| `docs-export` | Skill (`/docs-export`, en el wiki) | Export de findings a Google Docs en un solo paste — nunca por GUI |

## Cómo interactuar con lo nuevo (chuleta)

| Situación | Qué pasa / qué hacer |
|---|---|
| Editás un bundle i18n y falta una key | El hook te lo dice en el mismo turno; completala antes de seguir |
| `git commit` con checks rotos | Deny con detalle; arreglar, o `PAW_SKIP_SMOKE=1 git commit ...` si el usuario lo pide igual |
| Claude intenta correr `psql`/`jetty:run` | Deny + emite el comando listo; autorización explícita = `PAW_ALLOW_DB=1` |
| Antes de commit/push/entrega | `/smoke` (<2 min) · pre-entrega completa: `/smoke → /deliver → /corrector` |
| El usuario reporta un bug | Buscar primero en [`BUGS.md`](../BUGS.md); registrar con `/bug` |
| Se acaba el budget / session limit | `/handoff` → prompt de reanudación listo para la sesión nueva |
| Pasar un fix-plan al Google Doc del equipo | `/docs-export` (en el repo del wiki) — nunca por GUI |
