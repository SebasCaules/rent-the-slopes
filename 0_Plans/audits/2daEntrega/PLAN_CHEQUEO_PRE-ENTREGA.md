# Plan de Chequeo Profundo SELLADO — Pre-entrega 2da Entrega (TP2)

> **Objetivo único:** que el corrector **no encuentre ningún error**. Chequeo de cada esquina, dividido en **secciones independientes** que se pueden correr en paralelo desde distintas cuentas de Claude Code, y una **sección final de consolidación**.
> **Branch:** `main` · **Proyecto:** `paw-2026a-10` · **Plan:** 2026-06-04
> **Ejecutor:** cada sección se corre con **`/implementation`**. No crea features: es un pipeline de auditoría → consolidación → fix → re-verificación → sello.

---

## 🧭 MODO DE EJECUCIÓN (cómo se reparte)

El plan tiene **4 secciones de descubrimiento independientes** (S1–S4) + **1 sección final** (S-FINAL).

- **Las secciones S1–S4 son 100% independientes entre sí:** cada una audita un scope distinto y escribe **su propio** archivo en `checkpoint/findings/`. No leen ni escriben el archivo de otra sección → se pueden correr **al mismo tiempo en cuentas/máquinas distintas** sin pisarse.
- **Cada invocación de `/implementation` corre UNA sección.** Al terminarla, escribe el marcador `ESTADO: COMPLETA` en su findings file y **te pregunta si querés continuar con la siguiente sección o si la está corriendo otra cuenta.** No avanza solo.
- **S-FINAL (consolidación) solo se corre cuando S1–S4 ya están corridas** (sus findings files, con `ESTADO: COMPLETA`, presentes en el repo). Reconcilia todo, produce la fix-list, aplica fixes, re-verifica y sella.

```
  cuenta A → /implementation S1 ─┐
  cuenta B → /implementation S2 ─┤  (en paralelo, cada una su findings file)
  cuenta C → /implementation S3 ─┤
  cuenta D → /implementation S4 ─┘
                                 ▼  (cuando los 4 findings/*.md están en el repo)
                cualquier cuenta → /implementation S-FINAL
                   = consolidación → fix → re-verificación adversarial → sello
```

> Si tenés una sola cuenta: corrés S1, te pregunta, decís "sí", corre S2, etc., y al final S-FINAL. El gate "¿continúo?" es el mismo en ambos modos.

---

## ⚙️ INSTRUCCIONES PARA `/implementation` (válidas para toda sección)

Vos sos el **orquestador de la sección que te toca**. Reglas:

1. **Leé primero** `0_Plans/audits/2daEntrega/checkpoint/CHARTER.md`. Toda decisión lo respeta.
2. **Identificá tu sección** (S1, S2, S3, S4 o S-FINAL) según lo que te pidió el usuario, y ejecutá **solo esa**.
3. **Tipo de agente:** todos los subagentes son **`overseer`** (`subagent_type: "overseer"` en la herramienta `Agent`). Sin excepción.
4. **Paralelización:** lanzá **todos los agentes de tu sección en un solo mensaje** (varias llamadas a `Agent` en el mismo bloque) para que corran en paralelo.
5. **Único escritor de TU findings file:** los agentes **devuelven** hallazgos como texto; **vos** escribís `checkpoint/findings/<TU-SECCIÓN>.md`. No toques el findings file de otra sección ni el `LEDGER.md` (eso es de S-FINAL).
6. **Read-only en descubrimiento:** en S1–S4 los agentes **no modifican código** (solo leen y devuelven). Editar es exclusivo de la fase de FIXES de S-FINAL.
7. **Marcador de fin:** al terminar tu sección, escribí al inicio de tu findings file `ESTADO: COMPLETA` + fecha. Eso es lo que S-FINAL chequea.
8. **Gate:** terminada tu sección, **NO sigas sola**. Preguntá al usuario: *"Sección X completa. ¿Continúo con la siguiente, o la corre otra cuenta?"* y esperá respuesta.

---

## 📁 Artefactos

| Archivo | Lo escribe | Contenido |
|---|---|---|
| `checkpoint/CHARTER.md` | (fijo) | Directrices invariantes — toda sección lo lee |
| `checkpoint/findings/S1-verticales.md` | S1 | Hallazgos de las verticales V1–V4 |
| `checkpoint/findings/S2-horizontales.md` | S2 | Hallazgos de las horizontales H1–H3 |
| `checkpoint/findings/S3-controles.md` | S3 | Hallazgos de los controles C1–C3 |
| `checkpoint/findings/S4-seguridad.md` | S4 | Hallazgos de seguridad C4 |
| `checkpoint/LEDGER.md` | **S-FINAL** | Registro consolidado + estados de fix |

---

## 🧩 Plantilla de misión (para cada agente `overseer` de S1–S4)

> El orquestador sustituye `«SCOPE»` y `«FOCO»` por los de la tabla de su sección. El resto es fijo.

```
Sos un auditor overseer en un chequeo pre-entrega TP2 de paw-2026a-10 (branch main). MODO
READ-ONLY: no modifiques código, solo leé y devolvé hallazgos. MODO CIEGO: NO leas los findings
files de otras secciones ni el LEDGER — auditás desde cero (control anti-sesgo).

Leé y aplicá al pie de la letra 0_Plans/audits/2daEntrega/checkpoint/CHARTER.md (cruce de fuentes
docs/ + wiki PAW_Obsidian arrancando por wiki/index.md, verificación física de archivo:línea,
anti-alucinación, intentá REFUTAR cada hallazgo antes de aceptarlo).

TU SCOPE: «SCOPE».
TU FOCO: «FOCO».

No re-reportes lo ya cerrado en 0_Plans/audits/2daEntrega/ESTADO.md (salvo evidencia nueva de
regresión). Reincidencia TP1→TP2 sube la severidad un nivel.

DEVOLVÉ (no escribas archivos): una lista de hallazgos, uno por línea, formato exacto:
  Sev | archivo:línea | hallazgo (1 línea) | fuente (doc/wiki §) | fix concreto | confianza
Si tu scope está limpio: "SIN HALLAZGOS EN <scope>" + 2-3 líneas de qué verificaste. Conciso.
```

---

# SECCIÓN 1 — Verticales (raíz→punta por feature)

> **Escribe:** `checkpoint/findings/S1-verticales.md`. Lanzá los 4 agentes `overseer` en paralelo.

| Agente | «SCOPE» | «FOCO» |
|---|---|---|
| **V1** | auth + users + account-lifecycle (registro, login, reset, verificación email, admin-invite, perfil, favoritos, soft-delete) model→DAO→service→controller→JSP | reglas de negocio en controller, ownership, `@Transactional`, validación forms vs service, tokens single-use |
| **V2** | products + images + prices (publish/edit, catálogo, pickup overrides, delivery spots, stats, views, fluctuating prices) model→…→JSP | lógica de dominio fuera del service, N+1, precio efectivo, XSS en detalle/catálogo |
| **V3** | rents + reviews (lifecycle, dashboard, reminders/cron, review submission/reply/photos, ratings) model→…→JSP | máquina de estados, idempotencia cron, `@Async`+lazy, ownership, `@Formula` rating |
| **V4** | locations + moderation/reports + admin panel (alta location, aprobación, reports, audit log, deactivate/reactivate) model→…→JSP | `@PreAuthorize` declarativo, mensajes i18n en handlers, lógica en controller |

**Arrancar esta sección (pegar en la cuenta que la corre):**
```
/implementation Corré la SECCIÓN 1 (Verticales) de 0_Plans/audits/2daEntrega/PLAN_CHEQUEO_PRE-ENTREGA.md.
Seguí las INSTRUCCIONES PARA /implementation: lanzá V1-V4 como agentes overseer en paralelo, consolidá
sus hallazgos y escribí SOLO checkpoint/findings/S1-verticales.md con ESTADO: COMPLETA al final. Después preguntá.
```

---

# SECCIÓN 2 — Horizontales (por capa, cross-feature)

> **Escribe:** `checkpoint/findings/S2-horizontales.md`. Lanzá los 3 agentes `overseer` en paralelo.

| Agente | «SCOPE» | «FOCO» |
|---|---|---|
| **H1** | capa de persistencia entera (todos los `*JpaDao`/`*JdbcDao`, entidades JPA, migraciones Flyway, schema.sql test) | trampas TP2: EAGER en cascada, paginación 1+1, `.size()` sobre lazy, FK como `Long` pelado, precedencia OR/AND, paridad schema, `em.flush()` en tests |
| **H2** | config & build (`WebConfig`/`WebAuthConfig`/`web.xml`, todos los `pom.xml`, `logback*.xml`, `GlobalExceptionHandler`, application.properties.example) | versiones en poms hijos, scopes (`provided`/`test`/`runtime`), hsqldb scope, secrets/URLs hardcodeadas, logging prod (WARN/INFO), `@RequestMapping` sin `method` |
| **H3** | capa de tests entera (`persistence/src/test`, `services/src/test`, `populator.sql`, `schema.sql`) | `Mockito.verify`/`spy`/`AtomicReference`+`doAnswer`, tests no unitarios, write-tests sin assert de BD, `assertDoesNotThrow` vacío, invariantes del populator, happy+unhappy |

**Arrancar esta sección:**
```
/implementation Corré la SECCIÓN 2 (Horizontales) de 0_Plans/audits/2daEntrega/PLAN_CHEQUEO_PRE-ENTREGA.md.
Lanzá H1-H3 como agentes overseer en paralelo, consolidá y escribí SOLO checkpoint/findings/S2-horizontales.md
con ESTADO: COMPLETA. Después preguntá.
```

---

# SECCIÓN 3 — Controles focalizados (XSS / ownership / i18n)

> **Escribe:** `checkpoint/findings/S3-controles.md`. Lanzá los 3 agentes `overseer` en paralelo.

| Agente | «SCOPE» | «FOCO» |
|---|---|---|
| **C1** | TODOS los JSP/tags en `webapp/.../WEB-INF` | XSS: cada `${...}` crudo en HTML fuera de `c:out`/`c:url`/`spring:message`/`form:*`/`sec:*` |
| **C2** | TODO endpoint de controller que accede a recurso por ID | ownership: `@PreAuthorize` + access-handler en `webapp.auth`; ownership decidido en service o `if` manual en controller |
| **C3** | `messages*.properties` (es/en/fr) + uso en JSP | keys usadas sin definir, huérfanas, hardcodeados (incluí `alt`/`title`/`aria-label`), FR completo, `messages_es` presente |

**Arrancar esta sección:**
```
/implementation Corré la SECCIÓN 3 (Controles) de 0_Plans/audits/2daEntrega/PLAN_CHEQUEO_PRE-ENTREGA.md.
Lanzá C1-C3 como agentes overseer en paralelo, consolidá y escribí SOLO checkpoint/findings/S3-controles.md
con ESTADO: COMPLETA. Después preguntá.
```

---

# SECCIÓN 4 — Seguridad profunda

> **Escribe:** `checkpoint/findings/S4-seguridad.md`. Lanzá 1 agente `overseer` (o 2 si querés dividir auth vs datos).

| Agente | «SCOPE» | «FOCO» |
|---|---|---|
| **C4** | superficie de seguridad completa | Spring Security (orden matchers, CSRF, remember-me key externa/fuerte), file upload (tipo/tamaño/MIME), tokens (expiración/single-use), SQL/HQL injection, secrets en repo, PII en logs |

**Arrancar esta sección:**
```
/implementation Corré la SECCIÓN 4 (Seguridad) de 0_Plans/audits/2daEntrega/PLAN_CHEQUEO_PRE-ENTREGA.md.
Lanzá el agente overseer de seguridad (scope C4), consolidá y escribí SOLO checkpoint/findings/S4-seguridad.md
con ESTADO: COMPLETA. Después preguntá.
```

---

# SECCIÓN FINAL — Consolidación + Fix + Sello

> **Precondición dura:** se corre **solo** cuando existen, con `ESTADO: COMPLETA`, los 4 findings files: `S1-verticales.md`, `S2-horizontales.md`, `S3-controles.md`, `S4-seguridad.md`.
> **Escribe:** `checkpoint/LEDGER.md` + aplica fixes. Es la única sección que toca código.

### Paso 0 — Verificación de precondición
Antes de nada, chequeá que los 4 findings files existen y arrancan con `ESTADO: COMPLETA`. Si falta alguno o está incompleto → **parar** y reportar: *"Falta la SECCIÓN X (la está corriendo otra cuenta o no se pusheó). No consolido hasta tenerlas las 4."*

### Paso 1 — CONSOLIDACIÓN (orquestador, sin subagentes)
1. Leé los 4 findings files + `ESTADO.md`.
2. Volcá todo a `checkpoint/LEDGER.md` (filas `F-xx`, vos único escritor).
3. **Cruzá los 3 ángulos** (vertical S1 / horizontal S2 / focalizado S3+S4): por cada hallazgo, ¿lo vieron varios? → `COINCIDE` (alta confianza). ¿Solo uno cubriendo una zona que otro también cubría? → bandera de sesgo, re-verificalo vos directo.
4. **Re-verificá físicamente** cada `archivo:línea` (abrí el archivo) y la **fuente citada**. Lo que no se sostiene → `FALSO-POSITIVO`.
5. **Severidad final** calibrada a cátedra (reincidencia sube un nivel).
6. **Salida:** fix-list canónica ordenada por severidad (solo `ABIERTO`), cada ítem con fix concreto. Bitácora con nuevos / coincidencias / falsos-positivos.
7. **Gate:** preguntá al usuario *"Consolidación lista (N abiertos). ¿Aplico fixes?"*.

### Paso 2 — FIXES (overseer por cluster) — tras confirmación
Agrupá los `ABIERTO` + los **9 bajos** del `ESTADO.md` en **clusters por archivos disjuntos**. Un agente `overseer` por cluster; clusters con archivos solapados → secuenciales; disjuntos → paralelo (con `isolation: "worktree"` si corren a la vez).
> **9 bajos:** B-02 `.gitignore` (`*.iml`/`.vscode/`/`bin/`/`out/`), B-03 `AGENTS.md` vs `CLAUDE.md`, B-05 Jackson sin pom, B-06 `@PathVariable` sin nombre en `FavoritesController:45,56`, B-07 dead code `TotalPriceSummary` + `final` en interfaces DAO, B-10 `em.flush()` en `RentJpaDaoTest:108`/`BlockJpaDaoTest:73`/`ImageJpaDaoTest:46`, B-11 Jetty `<path>8080>`→`<httpConnector><port>`, B-12 `lenient()`×10.

Misión de fix (plantilla):
```
Sos un overseer aplicando fixes en paw-2026a-10. Aplicá checkpoint/CHARTER.md (respetá docs/ y
convenciones). Arreglá EXACTAMENTE estos hallazgos (nada fuera de su scope): «FILAS DEL LEDGER».
Por cada uno devolvé: fila | archivo:línea | qué cambiaste | por qué cierra el hallazgo. Si un fix
obliga a tocar tests/schema/i18n para no romper, hacelo y avisalo. NO declares verde el build.
```
Cuando devuelven: actualizá LEDGER (`ABIERTO`→`ARREGLADO`), marcá `ESTADO.md` (☐→☑), corré `mvn clean test`. Rojo → reasignás. **Gate:** *"Fixes aplicados, tests verdes. ¿Re-verifico?"*.

### Paso 3 — RE-VERIFICACIÓN ADVERSARIAL (overseer en paralelo) — tras confirmación
Cierra la cadena: el output de los fixes es el input que se rechequea.
- **N agentes adversariales** (uno por cluster): leen las filas `ARREGLADO` e **intentan probar que el fix está mal/incompleto/rompió otra cosa**. Default: mal hasta demostrar lo contrario.
- **1 agente paranoico fresco** (estilo `/corrector-eyes`): pasada de cero con TODOS los findings TP1+TP2 de `correcciones-cohorte.md`.

Misión adversarial (plantilla):
```
Sos un overseer escéptico. Aplicá checkpoint/CHARTER.md. READ-ONLY. Default: el fix está MAL hasta
demostrar lo contrario. Por cada fila ARREGLADO de tu cluster («FILAS»): abrí el código, intentá
refutar que quedó cerrado (¿sigue el patrón?, ¿se movió?, ¿rompió otra cosa?, ¿hay test que lo cubra?).
DEVOLVÉ por fila: VERIFICADO-OK (con evidencia) o REABIERTO (archivo:línea + por qué). No escribas archivos.
```
Actualizá LEDGER: `ARREGLADO`→`RE-VERIFICADO-OK` o `→REABIERTO`; nuevos del paranoico → `ABIERTO`. **Si hay `REABIERTO`/nuevos → volvé al Paso 2.**

### Paso 4 — DIFF + SELLO (orquestador)
1. 1 agente `overseer` sobre `git diff` del branch: ¿los fixes metieron XSS / lógica en controller / `Mockito.verify` / N+1 / falta `@Transactional` / ownership en service / magic strings? Lo que salga → LEDGER `ABIERTO` → Paso 2.
2. `mvn clean compile` + `mvn clean test` verdes (rojo → Paso 2).
3. **Definition of Done** del CHARTER: ¿toda fila `RE-VERIFICADO-OK` o `FALSO-POSITIVO`? ¿cero `ABIERTO`/`REABIERTO`/`EN-FIX`?
4. Si sí + build verde → escribí en la bitácora del LEDGER **`SELLADO YYYY-MM-DD`** + resumen. Si no → listá bloqueantes y volvé al Paso 2.

**Arrancar la sección final:**
```
/implementation Corré la SECCIÓN FINAL (Consolidación) de 0_Plans/audits/2daEntrega/PLAN_CHEQUEO_PRE-ENTREGA.md.
Verificá primero que los 4 findings files (S1-S4) están con ESTADO: COMPLETA; si falta alguno, pará.
Después consolidá en checkpoint/LEDGER.md, y seguí Paso 1→4 (con gates de confirmación) hasta el SELLO.
```

---

## ✅ Checklist global

- [ ] **S1** Verticales → `findings/S1-verticales.md` `ESTADO: COMPLETA`
- [ ] **S2** Horizontales → `findings/S2-horizontales.md` `ESTADO: COMPLETA`
- [ ] **S3** Controles → `findings/S3-controles.md` `ESTADO: COMPLETA`
- [ ] **S4** Seguridad → `findings/S4-seguridad.md` `ESTADO: COMPLETA`
- [ ] **S-FINAL · P1** Consolidación → `LEDGER.md` + fix-list canónica
- [ ] **S-FINAL · P2** Fixes + 9 bajos → `ARREGLADO` + `ESTADO.md` ☑ + tests verdes
- [ ] **S-FINAL · P3** Adversarial + paranoico → `RE-VERIFICADO-OK` (si reabre → P2)
- [ ] **S-FINAL · P4** Diff + `mvn` + DoD → **SELLADO**

---

## Por qué esto no cae en sesgo de confirmación

- S1–S4 atacan el código desde **tres ángulos** (vertical, horizontal, focalizado) **a ciegas** entre sí: ningún agente ve los hallazgos de otra sección. Coincidencias entre ángulos = confianza; divergencias = la señal más alta.
- La **consolidación** obliga a justificar con evidencia por qué un ángulo vio algo que otro no — nada por inercia.
- La **re-verificación adversarial** ataca los fixes en vez de confiar en ellos, + una pasada paranoica fresca.
- El **CHARTER** fuerza, en toda sección: cita de fuente (docs/ + wiki), lectura física de la línea, e intento de refutación antes de aceptar un hallazgo.
