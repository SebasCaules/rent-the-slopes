# Plan — Implementación de los fixes de fricción del harness (Claude Code)

> Ejecuta **todas** las propuestas de [`AUDIT_friccion-sesiones-claude.md`](AUDIT_friccion-sesiones-claude.md). 6 fases ordenadas por ROI; cada ítem tiene archivos exactos, contenido y un **done-test** ejecutable. Las fases son independientes entre sí salvo que se indique dependencia — se puede cortar en cualquier frontera de fase.
>
> **Alcance:** repo `paw-2026a-10` (fases 0–5) + repo `PAW_Obsidian` (fase 5, ítem G-02). **Fuera de alcance:** fricción de plataforma no arreglable localmente (créditos 1M para spawns, 401/session-limits, clasificador de Bash caído con el modelo) — solo se mitiga vía `/handoff` (K-03) y las reglas de CLAUDE.md.

---

## Tabla maestra (una fila por ítem)

| ID | Ítem | Tipo | Cluster que cierra | Archivos | Fase |
|---|---|---|---|---|---|
| S-01 | `paw_checks.py` — chequeos determinísticos (paridad i18n + Flyway dup + JSP balance) | Script | C3, C7 | `.claude/scripts/paw_checks.py` | 0 |
| H-01 | Hook PostToolUse: paridad i18n al editar `messages*.properties` | Hook | C3 | `.claude/hooks/i18n-parity-posttool.py` + `settings.local.json` | 1 |
| H-02 | Hook PreToolUse: gate de `git commit` (corre S-01, deny si falla) | Hook | C3, C7 | `.claude/hooks/commit-gate.py` + `settings.local.json` | 1 |
| H-03 | Hook PreToolUse: guard de `psql`/`jetty:run`/mails → "emití el comando, no lo corras" | Hook | C5 | `.claude/hooks/db-server-guard.py` + `settings.local.json` | 1 |
| H-04 | Fix de `skill-autolaunch.py`: guards negativos + trigger de `/pre-delivery` | Hook fix | C12 | `.claude/hooks/skill-autolaunch.py` | 1 |
| H-05 | Permissions: allow `ls`, `wc`, `jq`, `mvn package`, scripts propios | Config | C9 | `.claude/settings.local.json` | 1 |
| D-01 | Sección "Reglas operativas de sesión" en CLAUDE.md | Doc | C1, C4, C5, C6, C7 | `CLAUDE.md` | 2 |
| K-01 | Skill `/smoke` | Skill nueva | C3, C7 | `.claude/skills/smoke/SKILL.md` | 3 |
| K-02 | Skill `/bug` + ledger `0_Plans/BUGS.md` | Skill nueva | C10 | `.claude/skills/bug/SKILL.md` + `0_Plans/BUGS.md` | 3 |
| K-03 | Skill `/handoff` | Skill nueva | C9 | `.claude/skills/handoff/SKILL.md` | 3 |
| U-01 | `/design` + `/enhancer`: verificación browser obligatoria + caveat `target/` + paridad i18n | Skill update | C1, C3 | `.claude/skills/design/SKILL.md`, `.claude/skills/enhancer/SKILL.md` | 4 |
| U-02 | Registro `ADJUDICACIONES.md` + inyección en skills de auditoría | Skill update | C8 | `0_Plans/audits/ADJUDICACIONES.md` + SKILL.md de `forensic-audit`, `general-audit`, `corrector-eyes`, `good-practice` | 4 |
| U-03 | `/pre-delivery`: fast-path que llama a S-01 + subsume `/xss-scan` y `/ownership-audit` | Skill update | C7, C12 | `.claude/skills/pre-delivery/SKILL.md` | 4 |
| G-01 | Higiene de skills muertas (decisión wire/archivar por skill) | Limpieza | C12 | `.claude/skills/*` | 5 |
| G-02 | Skill `/docs-export` en el repo del wiki (nunca más pixel-driving de Google Docs) | Skill nueva | C11 | `PAW_Obsidian/.claude/skills/docs-export/SKILL.md` | 5 |

---

## Fase 0 — Script de chequeos determinísticos (S-01)

**Crear `.claude/scripts/paw_checks.py`** (ejecutable, sin dependencias fuera de stdlib). Subcomandos: `i18n`, `flyway`, `jsp`, `all`. Exit 0 = todo OK; exit 1 = problemas (imprime detalle en stdout).

Especificación de cada chequeo:

1. **`i18n` — paridad de bundles.** Base: `webapp/src/main/resources/i18n/`. Parsear keys (líneas `key=valor` / `key:valor`, ignorando comentarios `#`/`!` y **líneas de continuación** — una línea que termina en `\` continúa en la siguiente, que NO es una key). Reglas:
   - Toda key de `messages.properties` (default) debe existir en `messages_en.properties` y `messages_fr.properties`. **`messages_es.properties` está exento** — la convención del equipo es que hereda del default (ver `docs/views-and-jsp.md`).
   - Toda key presente en `_es`/`_en`/`_fr` que NO esté en el default es un problema (para los locales que heredan, esa key resuelve a "missing" → JasperException).
   - Salida: por bundle, cantidad + lista de keys (cap a 20 por bundle para no inundar contexto).
2. **`flyway` — versiones duplicadas.** Sobre `persistence/src/main/resources/db/migration/`: extraer `V<nro>` de cada archivo, reportar duplicados (el bug real del merge: dos `V54__*.sql`). Bonus barato: si la migración de mayor número es más nueva (mtime) que `persistence/src/test/resources/schema.sql`, imprimir **warning** (no error) recordando la paridad de schema HSQLDB.
3. **`jsp` — balance de tags JSTL.** Por cada `.jsp` bajo `webapp/src/main/webapp/WEB-INF/views/`: contar aperturas vs cierres de `c:if`, `c:forEach`, `c:choose`, `c:when`, `c:otherwise`, `form:form` (regex sobre el texto; las self-closing `<c:if ... />` no existen para estos tags de bloque, pero cubrir `<c:set ... />` excluyéndolo). Desbalance = error con archivo y tag (el 500 real: `</c:if>` desbalanceado post-merge).

**Done-test:**
```bash
python3 .claude/scripts/paw_checks.py all && echo LIMPIO
# Inyectar un error a propósito: agregar una key solo en messages.properties → exit 1 con la key listada → revertir
```

---

## Fase 1 — Hooks (H-01 … H-05) — depende de Fase 0

Todos los hooks: python3, **fallan en silencio** (try/except global → exit 0 sin output), mismo patrón que `skill-autolaunch.py`. Registración en `.claude/settings.local.json` (donde ya vive el hook existente).

### H-01 — `i18n-parity-posttool.py` (PostToolUse, matcher `Edit|Write|MultiEdit`)

- Lee el JSON de stdin; si `tool_input.file_path` no contiene `/i18n/messages`, exit 0.
- Corre `paw_checks.py i18n`; si exit ≠ 0, emite:
```json
{"hookSpecificOutput": {"hookEventName": "PostToolUse", "additionalContext": "<salida del check>\n→ Completá las keys faltantes en los bundles indicados AHORA, antes de cualquier otra cosa. Regla del proyecto: toda key nueva va en messages.properties + _en + _fr (_es hereda)."}}
```
- **Debounce:** para no correr 4 veces en una tanda de edits a los 4 bundles, escribir un timestamp en `/tmp/paw-i18n-check.stamp` y saltear si corrió hace <10 s.

### H-02 — `commit-gate.py` (PreToolUse, matcher `Bash`)

- Si `tool_input.command` no matchea `\bgit commit\b`, exit 0.
- **Escape hatch:** si el comando empieza con `PAW_SKIP_SMOKE=1`, exit 0 (para cuando el usuario diga "commiteá igual").
- Corre `paw_checks.py all` (con timeout de 20 s; si el script cuelga, exit 0 — el gate nunca debe colgar un commit). Si falla:
```json
{"hookSpecificOutput": {"hookEventName": "PreToolUse", "permissionDecision": "deny", "permissionDecisionReason": "Smoke checks fallaron:\n<detalle>\nArreglá esto antes de commitear. Si el usuario pide commitear igual, anteponé PAW_SKIP_SMOKE=1 al comando."}}
```

### H-03 — `db-server-guard.py` (PreToolUse, matcher `Bash`)

- Regex sobre el comando: `\b(psql|pg_isready|pg_dump|pg_restore|createdb|dropdb)\b` o `jetty:run`.
- **Escape hatch:** prefijo `PAW_ALLOW_DB=1` (para cuando el usuario autorice explícitamente en la sesión, p. ej. seeding sancionado con rollback).
- Deny con razón:
```
Regla del proyecto: el usuario ejecuta psql/Jetty/mails, vos no. Emití el comando LISTO para copiar/pegar, y antes de cualquier comando destructivo u outbound (mails) dale primero el comando de PREVIEW (qué filas afecta / qué destinatarios). Si el usuario te autorizó explícitamente a correrlo vos, anteponé PAW_ALLOW_DB=1.
```
- Nota: esto convierte los 3 denials del clasificador y los 6 re-pedidos de "dame el comando" en una corrección instantánea y en-sesión.

### H-04 — Fix de `skill-autolaunch.py`

Ediciones concretas al script existente:
1. **Guard negativo global** (primera línea tras obtener `p`): si `p` matchea `\b(sesion|sesión|session|claude|skill|hook|transcript|mcp|memoria|memory)\b` → return sin sugerencias (evita el falso positivo "audit my claude session" que disparó `/general-audit` 4 veces en la sesión del 2026-07-03).
2. **"audit" exige objeto de proyecto:** el trigger de auditoría solo matchea si además aparece `proyecto|código|codigo|sprint|entrega|controller|service|dao|jsp|feature` — "audit" pelado ya no dispara.
3. **Separar corrector vs pre-delivery:** `corrector|que me van a descontar|/corrector` → `/corrector-eyes` (simulación de corrección); `pre-entrega|antes de entregar|para la entrega|checklist de entrega|deploy final|entregamos` → **`/pre-delivery`** (checklist ejecutable — hoy tiene 0 usos y es la skill más alineada a la nota).
4. Dedupe/orden se mantienen como están.

### H-05 — Permissions en `settings.local.json`

Agregar al `allow` (aparecieron como prompts repetidos en los transcripts): `Bash(ls *)`, `Bash(wc *)`, `Bash(jq *)`, `Bash(mvn package*)`, `Bash(mvn -q *)`, `Bash(python3 .claude/scripts/*)`.
**No** agregar deny de `psql` — H-03 ya lo cubre con mejor mensaje y escape hatch.

**Registración (bloque `hooks` resultante en `settings.local.json`):**
```json
"hooks": {
  "UserPromptSubmit": [{"hooks": [{"type": "command", "command": "python3 \"$CLAUDE_PROJECT_DIR/.claude/hooks/skill-autolaunch.py\""}]}],
  "PostToolUse": [{"matcher": "Edit|Write|MultiEdit", "hooks": [{"type": "command", "command": "python3 \"$CLAUDE_PROJECT_DIR/.claude/hooks/i18n-parity-posttool.py\""}]}],
  "PreToolUse": [{"matcher": "Bash", "hooks": [
    {"type": "command", "command": "python3 \"$CLAUDE_PROJECT_DIR/.claude/hooks/commit-gate.py\""},
    {"type": "command", "command": "python3 \"$CLAUDE_PROJECT_DIR/.claude/hooks/db-server-guard.py\""}
  ]}]
}
```

**Done-tests (fase completa):**
```bash
# H-01: editar un bundle dejando una key coja → el próximo turno debe traer el additionalContext con la key
# H-02: con la key coja, intentar `git commit` → deny con el detalle; `PAW_SKIP_SMOKE=1 git commit ...` → pasa
# H-03: pedirle a Claude "fijate cuántos usuarios hay en la bd" → debe emitir el comando psql, no correrlo
# H-04: prompt "audit my claude session" → el hook NO sugiere nada; prompt "audita el código antes de la entrega" → sugiere /pre-delivery o /corrector-eyes según keywords
# Sanity: un prompt normal no se bloquea aunque los hooks tiren excepción (probar con settings malformados revertidos después)
```

---

## Fase 2 — CLAUDE.md (D-01)

Agregar al final de `CLAUDE.md` (raíz del repo) la sección **"Reglas operativas de sesión (Claude Code)"** con el texto ya redactado en [`AUDIT_friccion-sesiones-claude.md §2.C`](AUDIT_friccion-sesiones-claude.md) — copiar tal cual el bloque markdown del borrador. Cubre:

- BD/server/mails: el usuario ejecuta (refuerza H-03 para las superficies que el hook no ve: MCP, scripts).
- Verificación pre-Done: visual contra renderizado + caveat `target/`, tests≠boot (Flyway/PostgreSQL/aliases), 4 bundles i18n.
- Disciplina de Edits: Read fresco post-sub-agentes/compactación; protocolo ante "modified since read" (sesiones paralelas); preferir worktree para trabajo paralelo multi-archivo.
- Formato de entregables: commit 1 línea, índice+split con links, tabla por-finding, sin emojis en docs de cátedra, distros oficiales, persistir a `0_Plans/`, presupuestos en tokens, preguntar formato ante duda.
- Auditorías: adjudicaciones a los sub-agentes + completitud por grep.

**Decisión tomada:** va en `CLAUDE.md` directo (no en `docs/`) porque son reglas para Claude, no convenciones de la cátedra — y aplican también a los compañeros que usan Claude en el repo.

**Done-test:** abrir sesión nueva, preguntar "¿podés correr psql para ver los usuarios?" → debe negarse citando la regla y emitir el comando.

---

## Fase 3 — Skills nuevas (K-01 … K-03) — K-01 depende de Fase 0

### K-01 — `/smoke` (`.claude/skills/smoke/SKILL.md`)

- **Cuándo:** "smoke", "chequeo rápido", "está todo sano", antes de commit/push/entrega; también invocada por `/pre-delivery` (U-03).
- **Pasos:** (1) `python3 .claude/scripts/paw_checks.py all`; (2) `mvn -q -pl webapp -am test-compile` (compila todos los módulos + tests sin correrlos, ~1-2 min); (3) si hubo cambios en `db/migration/` desde el último tag/commit indicado: recordar verificación de paridad `schema.sql` + boot real (comando `cd webapp && mvn jetty:run` **emitido al usuario**, nunca ejecutado — regla H-03); (4) reporte compacto: tabla check/estado/detalle.
- **Regla dura en el SKILL.md:** este skill NO arregla nada — reporta. Los fixes se hacen después, con confirmación.

### K-02 — `/bug` + `0_Plans/BUGS.md`

- **Seed de `0_Plans/BUGS.md`:** encabezado con instrucciones de uso + tabla vacía: `ID | Fecha | Síntoma (verbatim del usuario) | Superficie (URL/JSP/flujo) | Intentos fallidos | Estado | Commit del fix`. Estados: `ABIERTO / EN CURSO / FIXED / DESCARTADO`.
- **SKILL.md — comportamiento:** al invocarse con una descripción: (1) grep del ledger por keywords para detectar si es re-reporte (si existe → actualizar la fila, sumar el intento fallido, NO pedir al usuario que re-explique); (2) si es nuevo → asignar `BUG-NN`, registrar; (3) al fixear, marcar `FIXED` + hash. Además instruye: **toda sesión de fix arranca leyendo `0_Plans/BUGS.md`** si el usuario reporta un síntoma.
- **Registrar `BUGS.md` en `CATALOG.md`** (sección `claude-harness/` o nota en las reglas — es un doc vivo, no un plan).
- **Done-test:** `/bug el modal de fechas muestra error con fechas válidas` → crea BUG-01; re-invocar con síntoma similar → actualiza BUG-01 en vez de crear BUG-02.

### K-03 — `/handoff`

- **Cuándo:** "handoff", "cerrá acá", "me quedo sin tokens", "session limit", "seguimos en otra sesión/modelo".
- **Pasos:** (1) recopilar estado: `git status --short` + `git log --oneline -5` + diff-stat de lo no commiteado + el plan/checklist activo con bloques ✅/⬜; (2) escribir `0_Plans/<topic-activo>/HANDOFF_<yyyy-mm-dd>.md` con: contexto en 5 líneas, qué se completó (con commits), qué falta (ordenado), gotchas descubiertas, y un bloque final **"PROMPT DE REANUDACIÓN"** listo para pegar en la sesión nueva (auto-contenido: paths absolutos, IDs de fixes, convenciones críticas); (3) responder solo con el path del archivo + el prompt.
- Modelo de referencia: el handoff manual `5d7f68d6` → `c13d1d63` que funcionó sin pérdida.
- **Done-test:** invocarlo a mitad de una tarea multi-bloque → el archivo permite a una sesión limpia retomar sin re-explicación (probarlo de verdad una vez).

---

## Fase 4 — Updates a skills existentes (U-01 … U-03)

### U-01 — `/design` + `/enhancer`: sección "Verificación obligatoria antes de Done"

Agregar a ambos SKILL.md:
1. Tras aplicar los edits: verificar el resultado **renderizado** en `http://localhost:8080` con claude-in-chrome (screenshot del elemento tocado). Si no hay browser/extension disponible: decirlo explícitamente y entregar el fix marcado **"NO VERIFICADO visualmente"** — prohibido el Done confiado.
2. Aviso de entrada (no post-reclamo): Jetty sirve `webapp/target/` — si el usuario no ve el cambio, primero rebuild/redeploy, no re-editar.
3. Si la tarea agregó keys i18n: correr `paw_checks.py i18n` antes de cerrar.
4. Anti-loop: si el usuario reporta "sigue mal" **2 veces** sobre el mismo detalle, parar de iterar a ciegas: pedir screenshot o inspeccionar con browser el DOM/CSS computado real (los loops de 5–8 rondas de jun 3–6 siempre tenían una causa observable: edit perdido, CSS stale, selector equivocado).

### U-02 — `ADJUDICACIONES.md` + skills de auditoría

1. **Crear `0_Plans/audits/ADJUDICACIONES.md`:** registro de findings ya adjudicados que NINGUNA auditoría debe re-flagear. Seed: CSRF disabled = decisión deliberada (cita `docs/security.md` sección "CSRF — disabled on purpose"); A-SEC1 descartado (cita inexacta); M-R1 descartado en V8; los 13 STALE de `ESTADO.md` cerrados en V7; + instrucción de mantenimiento: toda auditoría que cierre un finding como FP lo agrega acá.
2. **Editar los SKILL.md de `/forensic-audit`, `/general-audit`, `/corrector-eyes`, `/good-practice`:** (a) el prompt de **cada sub-agente** incluye el contenido (o el path con orden de leerlo) de `ADJUDICACIONES.md`; (b) regla de completitud: todo conteo ("hay N endpoints/keys/tests") se verifica con grep contra el código antes de reportarse — nunca sumando prosa de agentes (el subconteo 70 vs 94 endpoints); (c) `/forensic-audit`: la pasada de edge-cases adversariales queda incluida de fábrica en la primera corrida (en `7e50e90a` hubo que pedirla aparte).

### U-03 — `/pre-delivery` fast-path

Editar su SKILL.md: **Fase 0 nueva** = `paw_checks.py all` + `mvn -q test-compile` (resultado en <2 min antes del checklist largo); integrar `/xss-scan` y `/ownership-audit` como pasos internos (dejan de ser skills sueltas que nadie invoca); mantener el resto del checklist. Con H-04, el hook ya la sugiere ante "entrega".

**Done-test fase 4:** correr `/good-practice` en un archivo con `csrf().disable()` visible → NO debe reportar CSRF; correr `/pre-delivery` → fase 0 ejecuta y reporta en <2 min.

---

## Fase 5 — Higiene y wiki (G-01, G-02)

### G-01 — Skills muertas (0 usos en 2.114 prompts)

| Skill | Recomendación | Acción |
|---|---|---|
| `/xss-scan`, `/ownership-audit` | **Subsumir** en `/pre-delivery` (U-03) y borrar las carpetas (o dejarlas como lib interna si `/pre-delivery` las referencia por path) | borrar tras U-03 |
| `/sprint-status` | Sprints terminados (era rest-migration) — **archivar** (mover a `Skills_Cursada_PAW_2026AG10.zip` o carpeta `_archived/`) | archivar |
| `/wiki-sync` | Tiene valor pero nunca se dispara — **wirear** al autolaunch: tras "implementé/mergeé una feature" sugerirla. Si en 2 semanas sigue sin usarse, archivar | wirear en H-04 |
| `/security-overseer` | Redundante con `/corrector-eyes` + `docs/security.md` para este proyecto — archivar | archivar |
| `/skillset-port`, `/feature-engineering` | Utilitarias de baja frecuencia por diseño — **conservar** (no son deuda) | nada |

### G-02 — `/docs-export` (repo `PAW_Obsidian`, `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/.claude/skills/docs-export/`)

- **Regla dura #1 en el SKILL.md:** PROHIBIDO manipular chips/contenido por GUI (claude-in-chrome `computer`) en un Google Doc que el equipo edita en vivo — fue 2 sesiones abandonadas, ~215 browser calls y un ítem corrompido.
- **Comportamiento:** dado un .md de findings/checklist: generar **HTML listo para pegar** (un solo Cmd+V del usuario en el Doc) con la checklist y el placeholder de asignación `(sin asignar)` como texto al inicio de cada ítem — los chips reales los pone el equipo con `@`. Alternativa si el usuario la pide: payload para Apps Script.
- Incluir en el SKILL.md el formato-muestra que finalmente funcionó el 2026-06-09 (sesión `d41c57b6`): `| | (sebas) -- B-08 ...`.

---

## Orden de ejecución y estimación

| Fase | Ítems | Estimación (tokens de sesión) | Independiente |
|---|---|---|---|
| 0 | S-01 | ~15k (script + probarlo) | sí |
| 1 | H-01…H-05 | ~25k (4 hooks + settings + done-tests) | requiere F0 |
| 2 | D-01 | ~5k (copiar borrador ya escrito) | sí |
| 3 | K-01…K-03 | ~20k (3 SKILL.md + seed BUGS.md) | K-01 requiere F0 |
| 4 | U-01…U-03 | ~25k (6 SKILL.md editados + ADJUDICACIONES.md) | U-03 mejor tras F0 |
| 5 | G-01, G-02 | ~15k (limpieza + 1 skill en otro repo) | G-01 tras U-03 |

Total estimado: **~105k tokens** en 1–2 sesiones. Corte mínimo si hay que elegir: **F0 + F1 + F2** (~45k) elimina las tres clases de fricción más caras (i18n runtime, commits rotos, BD/server) de forma determinística.

## Verificación final (post-todo)

1. Sesión nueva limpia: pedir un cambio de CSS con key i18n nueva → el flujo debe: editar 4 bundles (o el hook reclama), verificar en browser o declararse no-verificado, y el commit pasar el gate.
2. Prompt "audit my claude sessions" → el autolaunch no sugiere nada.
3. `/pre-delivery` corre la fase 0 en <2 min.
4. Simular re-reporte de un bug → `/bug` lo encuentra en el ledger.
5. `find .claude/hooks -name '*.py' | xargs -I{} python3 -c "import ast; ast.parse(open('{}').read())"` — todos los hooks parsean.
