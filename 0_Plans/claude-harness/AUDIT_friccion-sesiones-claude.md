# Auditoría de fricción — sesiones de Claude Code (2026-06-03 → 2026-07-03)

> Meta-auditoría de **~105 sesiones** del repo (`paw-2026a-10`, 92 transcripts / 190 MB) + **8 sesiones** del wiki (`PAW-Obsidian`, incl. una de 44 MB), minadas por 6 sub-agentes en paralelo (uno por era: V5 jun 3–6 · V6/FIX-PLAN jun 7–8 · crunch 2da entrega jun 9–10 AM · post-V8 jun 10 PM · rest-migration jun 19–jul 3 · wiki). Señales extraídas: prompts humanos, correcciones repetidas, interrupciones, rechazos de permisos, loops de errores de tools, spawns de sub-agentes, compactaciones.
>
> Datos de uso: 2.114 prompts en el proyecto. Skills más usadas: `/frontend-design` (107), `/good-practice` (52), `/design` (44), `/implementation` (18). Skills **nunca o casi nunca** usadas: `/pre-delivery` (0), `/xss-scan` (0), `/ownership-audit` (0), `/sprint-status` (0), `/wiki-sync` (0), `/security-overseer` (0). Juggling manual de modelo/budget: `/model` ×54, `/effort` ×19, `/rate-limit-options` ×16, `/usage` ×15.

---

## 1. Clusters de fricción (rankeados por costo real)

| # | Cluster | Costo observado | Evidencia clave |
|---|---|---|---|
| C1 | **Cambios visuales sin verificar → loops ciegos de iteración** | ~10 sesiones multi-ronda; peor caso 8 rondas + agotamiento de contexto | `d57c052e` (modal onboarding, ~8 rondas: "seguis sin aprovechar todo el horizontal"), `1f405868` (timeline, 5 rondas, el usuario terminó re-arquitecturando él), `b53ec35c` ("se sigue viendo mal" tras un Done confiado), modal de fechas reportado **4×** (jun 10) |
| C2 | **`File has not been read yet` / stale-read en Edits — ~40+ ocurrencias** | Peor caso 10 fallos consecutivos; concentrado en `i18n/messages*.properties` y docs vivos (TESTING.md, dictámenes) | `c199b7bd` (10 seguidos), `54a89b20` (9 seguidos post fan-out paralelo), 10/18 sesiones del 7–8 jun. Causa: el parent edita tras exploración de sub-agentes o compactación sin re-Read |
| C3 | **Claves i18n incompletas → páginas rotas en runtime** | 2 JasperException en deploy (jun 10) pese a memoria `feedback_i18n_french` | `manage.step3.panel.cancelled_title` faltante, `cbu.own` solo en bundle default. `/i18n-sync` existía y no se corrió |
| C4 | **Sesiones concurrentes pisándose el working tree** | Edits perdidos, "changes reverted", compile break cruzado, re-auditoría post-crash | Jun 10: 4 sesiones solapadas (`ae5c695c`: "my first edit had been lost"; `sanitizeInternalPath` roto por otra sesión). Jun 23: colisión en `wiki/index.md` entre dos `/orquesta` paralelos |
| C5 | **"Dame el comando, no lo corras vos" — repetido ≥6× + 3 denials del clasificador** | 3 rechazos de permisos, 1 jetty matado, 4 re-pedidos del comando listo | `11b331bd` ("dame el comando listo" ×4), `4dbcfb72` (preview antes de mandar mails lo tuvo que pedir el usuario), 3 denials por improvisar **manipulación de credenciales** en la BD dev para reproducir bugs de UI (`0dcc69a1`, `d25e00bd`, `58faebf6`) |
| C6 | **Formato de entregables re-enseñado sesión tras sesión** | Rondas de rework en dossier, fix-lists, spec Swagger | Links a archivos ("agregale link a todo archivo"), índice + split por tema, tabla por-finding ("la tabla debe ser de cada fix en particular"), sin emojis / "que no parezca IA" (×2), **usar la distro oficial** y no una página inventada (Swagger, dicho 2×), commits de una línea (memoria existente, igual violada), planes a `0_Plans/` (ExitPlanMode rechazado 2× por esto) |
| C7 | **"Tests verdes ≠ la app anda"** | 5+ fallos de runtime pegados por el usuario post-"Done" | Flyway `version 54` duplicada tras merge (`95bc83b2`), `EXTRACT` sin alias que solo PostgreSQL rechaza (`8c654f76`, 1 AM), `SessionRegistry` bean faltante rompe el boot (`b3e5a9f2`), JSP 500 por `</c:if>` desbalanceado post-merge-fix (`53179a8f`) |
| C8 | **Overhead de orquestación de sub-agentes** | 12 spawns muertos por créditos 1M, ~14 re-spawns duplicados post-cuota, sobre-generación → trim, re-flag de falsos positivos ya adjudicados | `b86983b0` (12/23 spawns DOA), `10c28809` (ola rechazada por cuota → re-spawn duplicado 2 h después), sub-agente re-flageó CSRF ya cerrado en docs (`f957d345`), inventario de endpoints subcontado (~70 vs 94 reales) hasta que el usuario exigió recuento contra código |
| C9 | **Cuota/modelo/infra: triage manual constante** | Session-limit en pleno fan-out; clasificador de Bash caído 17 min con el modelo; 401 + re-paste de prompts; checklist de 81 ítems re-pegada 4× como ancla de contexto | `5d7f68d6` → handoff a Opus con prompt de reanudación (funcionó — patrón a codificar), "pero no lo pienses en término de minutos si no en término de tokens" (`da8e69c3`) |
| C10 | **Bugs re-tipeados por falta de ledger** | El mismo bug descripto 3–4× en sesiones distintas | Admin-staleness tipeado 3× (`de1ed456`, `01b1ffa2`, `389560ac`), modal de fechas 4×, spec del chip de asignación del Google Doc 3× (wiki, 2 sesiones abandonadas) |
| C11 | **Automatizar Google Docs por GUI (wiki)** | ~215 browser calls, 2 sesiones abandonadas, corrupción de un ítem en doc vivo | La generación del contenido tomó minutos; 95% del costo fue pixel-driving de chips. Éxito recién al 3er intento con formato de muestra + modelo 1M |
| C12 | **Hook de auto-launch con falsos positivos + skills muertas** | El hook sugiere `/general-audit` ante cualquier "audit" (disparó mal en esta misma sesión, 4×); 6 skills mantenidas con 0 usos | `skill-autolaunch.py` matchea keywords pelados; `/pre-delivery` — la skill más alineada a la nota — jamás se invocó |

**Dato transversal:** casi no hay interrupciones ni rechazos "de desacuerdo" — la fricción se expresa como **prompts correctivos repetidos** y **loops de errores de tools**. O sea: es automatizable.

---

## 2. Propuestas

### A. Nuevas skills

| Skill | Qué hace | Cluster |
|---|---|---|
| **`/smoke`** (nueva, barata) | Script determinístico post-cambio: (1) paridad de keys entre los 4 bundles i18n, (2) versiones Flyway duplicadas (`ls db/migration \| grep -oE '^V[0-9]+' \| sort \| uniq -d`), (3) `mvn -q test-compile -pl webapp`, (4) balance de tags JSTL en JSPs tocados. Corre en segundos, sin agentes. Invocable a mano y desde el hook pre-commit (ver B2) | C3, C7 |
| **`/handoff`** (nueva) | Codifica el patrón que ya funcionó (`5d7f68d6`→`c13d1d63`): al pegar un session-limit o quedarse sin budget, escribe `0_Plans/<tema>/HANDOFF.md` con estado, bloques completados/pendientes y el prompt exacto de reanudación. Evita re-pegar checklists de 81 ítems como ancla | C9 |
| **`/bug`** (nueva, mínima) | Ledger de bugs: agrega entrada estructurada (síntoma, dónde, intentos fallidos, estado) a `0_Plans/BUGS.md` y lo lee al inicio de sesiones de fix. Un bug se describe **una vez** | C10 |
| **`/docs-export`** (nueva, en el wiki) | Reemplaza el pixel-driving de Google Docs: genera HTML listo para pegar (checklist + placeholders de asignación) o payload para Apps Script. Prohibición explícita de manipular chips por GUI en docs vivos | C11 |
| **Actualizar `/design` + `/enhancer`** | Paso final obligatorio: verificar contra `localhost:8080` renderizado (claude-in-chrome) antes de declarar Done; si no hay browser, decirlo y marcar el fix como *no verificado*. Además: advertencia de `target/` viejo servido por Jetty + correr paridad i18n si se agregaron keys | C1, C3 |
| **Actualizar `/forensic-audit`, `/general-audit`, `/corrector-eyes`** | (1) Inyectar en cada prompt de sub-agente el **registro de adjudicaciones** (CSRF-disabled es FP → `docs/security.md`; descartados de `ESTADO.md`) para no re-litigar. (2) La pasada de edge-cases va incluida de fábrica (en `7e50e90a` hubo que pedirla aparte). (3) Los conteos de completitud (endpoints, keys, tests) se verifican **contra código con grep**, nunca condensando prosa de agentes | C8 |

### B. Automatizaciones (hooks / settings)

1. **Hook PostToolUse — paridad i18n** (el mayor ROI): al detectar Edit/Write sobre `i18n/messages*.properties`, correr un script python que diffea keys entre los 4 bundles e inyecte al contexto las faltantes. Determinístico, 0 tokens, mata el C3 de raíz.
2. **Hook PreToolUse — gate de `git commit`**: interceptar `Bash(git commit*)` y correr el script de `/smoke` (paridad i18n + Flyway dup). Si falla, devolver `deny` con el detalle. Es el chokepoint exacto donde C3 y C7 se escapaban.
3. **Hook PreToolUse — "comandos, no ejecución"**: interceptar `Bash(psql*)`, `Bash(*jetty:run*)` y cualquier envío de mails → `deny` con mensaje "el usuario ejecuta esto; emití el comando listo para copiar, con un preview/dry-run antes de todo lo destructivo u outbound". Codifica C5 para que el modelo aprenda *en sesión* sin quemar un rechazo manual.
4. **Arreglar `skill-autolaunch.py`** (C12): (a) guard negativo — no disparar si el prompt menciona `sesion|session|claude|skill|hook|transcript`; (b) "audit" solo matchea con objeto de proyecto ("proyecto", "código", "sprint", nombre de feature); (c) agregar triggers para las skills muertas en su momento correcto: "entrega|entregar mañana|deploy final" → `/pre-delivery`; sesión que tocó ≥3 JSPs → sugerir `/xss-scan` al cierre.
5. **Permissions**: agregar `Bash(mvn package*)`, `Bash(ls *)`, `Bash(wc *)`, `Bash(jq *)` al allow (aparecieron como prompts repetidos); considerar `deny` explícito para `Bash(psql *)` como refuerzo del punto 3.

### C. Fixes a CLAUDE.md (sección nueva propuesta: "Reglas operativas de sesión")

Borrador listo para pegar:

```markdown
## Reglas operativas de sesión (Claude Code)

### BD, server y mails — el usuario ejecuta
- NUNCA correr `psql`, `mvn jetty:run` ni enviar mails. Emitir el comando listo para
  copiar/pegar. Antes de cualquier comando destructivo u outbound (mails), dar
  primero el comando de PREVIEW (qué filas / qué destinatarios).
- NUNCA manipular credenciales/roles en la BD dev para reproducir un bug
  (sobrescribir passwords, insertar admins, forjar hashes). Para reproducir como
  otro usuario: pedir al usuario que se loguee él, o sembrar datos NO sensibles
  con rollback documentado.

### Verificación antes de declarar "Done"
- Cambio visual (CSS/JSP): verificar en la página renderizada (localhost:8080)
  antes de cerrar. Si no hay browser disponible, decirlo explícitamente y marcar
  el fix como no verificado. Recordar: Jetty sirve `webapp/target/` — un cambio
  puede no verse hasta rebuild; avisarlo de entrada, no después del reclamo.
- "Que todo ande" ≠ `mvn test`: HSQLDB no ejercita Flyway ni PostgreSQL. Tras un
  merge o cambio en `db/migration/`: chequear versiones duplicadas y que el
  contexto Spring bootee. Queries nativas: alias en toda expresión (`EXTRACT`...)
  — HSQLDB perdona, PostgreSQL no.
- Toda key i18n nueva va en LOS CUATRO bundles en el mismo edit; correr la
  verificación de paridad antes de cerrar (una key faltante = JasperException
  en runtime, ya pasó 2 veces).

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

### Auditorías — adjudicaciones vigentes
- Todo prompt de sub-agente auditor incluye el registro de falsos positivos ya
  cerrados (CSRF disabled → docs/security.md; descartados de ESTADO.md).
- Afirmaciones de completitud ("los ~70 endpoints") se verifican con grep contra
  el código, nunca condensando resúmenes de agentes.
```

### D. Higiene de skills y memoria

- **Skills muertas**: `/sprint-status`, `/wiki-sync`, `/security-overseer`, `/skillset-port`, `/feature-engineering` → decidir: borrar o wirearlas al hook (D-4 arriba). `/xss-scan` y `/ownership-audit` ya están subsumidas por `/corrector-eyes`/`/gp` — o se disparan automáticas pre-entrega o son peso muerto.
- **`/pre-delivery` es la skill de mayor valor jamás usada** — exactamente los fallos de C7 (boot, Flyway, i18n) son lo que debería atrapar. Conectarla al trigger "entrega" del hook y aligerarla para que correrla no dé pereza (que llame a `/smoke`).
- **Memorias que existen pero no alcanzan** (`feedback_commit_messages`, `feedback_i18n_french`, `feedback_plans_location`): la evidencia muestra que la memoria sola no garantiza cumplimiento — promover las tres a CLAUDE.md (sección C) y/o a hooks (B1, B2), que son deterministas.

---

## 3. Quick wins priorizados

1. **Hook de paridad i18n + gate de commit** (B1+B2) — elimina la clase de bug más cara en runtime; determinístico.
2. **Sección "Reglas operativas" en CLAUDE.md** (C) — 15 minutos, cubre C1/C4/C5/C6/C7.
3. **Fix del `skill-autolaunch.py`** (B4) — corta falsos positivos y por fin activa `/pre-delivery`.
4. **`/smoke`** — el checklist ejecutable que C7 pedía a gritos.
5. **`/bug` ledger** — un archivo, cero infra, mata el re-tipeo de bugs.
6. **Paso de verificación browser en `/design`+`/enhancer`** — ataca el time-sink #1 (C1).
7. **`/handoff`** + adjudicaciones en skills de auditoría — pulido de orquestación.
