# Plan de Chequeo Profundo SELLADO — Pre-entrega 2da Entrega (TP2)

> **Objetivo único:** que el corrector **no encuentre ningún error**. Chequeo de cada esquina, en cadena verificada, con controles independientes anti-sesgo.
> **Branch:** `main` · **Proyecto:** `paw-2026a-10` · **Plan:** 2026-06-04
> **Ejecutor:** este plan se corre con **`/implementation`**. No crea features: es un **pipeline de auditoría → fix → re-verificación → sello**, ejecutado en **olas de agentes `overseer` paralelizados**.

---

## ⚙️ INSTRUCCIONES PARA `/implementation` (leer primero)

Vos sos el **orquestador**. Tu trabajo es ejecutar las olas en orden, lanzando subagentes y consolidando resultados. Reglas de orquestación:

1. **Antes de todo:** leé `0_Plans/audits/2daEntrega/checkpoint/CHARTER.md` y `LEDGER.md`. Toda decisión respeta el CHARTER.
2. **Tipo de agente:** TODOS los subagentes que lances son del tipo **`overseer`** (`subagent_type: "overseer"` en la herramienta `Agent`). Sin excepción.
3. **Paralelización:** dentro de una ola de descubrimiento/re-verificación, lanzá **todos los agentes de esa ola en un solo mensaje** (múltiples llamadas a `Agent` en el mismo bloque) para que corran en paralelo. El harness limita la concurrencia solo; vos mandalos todos juntos.
4. **Único escritor del LEDGER:** los agentes **devuelven** sus hallazgos como texto (formato de fila del CHARTER). **Vos** —y solo vos— escribís/actualizás `checkpoint/LEDGER.md` después de que la ola completa devolvió. Nada de escrituras concurrentes.
5. **Gates entre olas:** una ola no arranca hasta que cerraste la anterior en el LEDGER (filas + bitácora). El pipeline es secuencial **entre** olas, paralelo **dentro** de cada ola.
6. **Read-only en auditoría:** en las olas A y D los agentes **no tocan código** (solo leen y devuelven). Editar es exclusivo de la ola C (FIXES).
7. **Loop de sello:** si la ola D (adversarial), E (diff) o F (gate) deja algo `REABIERTO`/❌ → volvés a la ola C. El plan no termina hasta el SELLO.

```
OLA A (descubrimiento, ~11 overseer en paralelo, ciegos)
   ├─ verticales V1..V4   ├─ horizontales H1..H3   └─ controles C1..C4
                          │ (todos DEVUELVEN hallazgos; el orquestador escribe el LEDGER)
                          ▼
OLA B  RECONCILIACIÓN (orquestador: cruza V/H/C, dedup, fix-list canónica)
                          ▼
OLA C  FIXES (overseer por cluster; el orquestador actualiza LEDGER + ESTADO.md)
                          ▼
OLA D  RE-VERIFICACIÓN ADVERSARIAL (overseer en paralelo: rompen los fixes) ──REABIERTO──┐
                          ▼                                                              │
OLA E  RE-CHECK DEL DIFF (1 overseer sobre git diff) ──grave──────────────────────────► OLA C
                          ▼
OLA F  COMPUERTA (orquestador: mvn + DoD) ──❌──► OLA C
                          └─ ✅ ─► SELLADO
```

**Por qué esto no cae en sesgo de confirmación:** la OLA A ataca el código desde **tres ángulos distintos a la vez** (vertical por feature, horizontal por capa, focalizado por categoría) y **ningún agente ve los hallazgos de los otros** (no leen el LEDGER; lo escribe el orquestador en la OLA B). Coincidencias entre ángulos dan confianza; divergencias son la señal más alta. La OLA D **ataca los fixes** en vez de confiar en ellos.

---

## Plantilla de misión (la usás para cada agente `overseer` de la OLA A)

> Sustituí `«SCOPE»` y `«FOCO»` por los de la tabla. El resto es fijo.

```
Sos un auditor overseer en un chequeo pre-entrega TP2 de paw-2026a-10 (branch main). MODO
READ-ONLY: no modifiques código, solo leé y devolvé hallazgos. MODO CIEGO: NO leas
checkpoint/LEDGER.md — auditás desde cero (control anti-sesgo).

Leé y aplicá al pie de la letra 0_Plans/audits/2daEntrega/checkpoint/CHARTER.md (9+1 reglas:
cruce de fuentes docs/ + wiki PAW_Obsidian, verificación física de archivo:línea, anti-alucinación,
intentá REFUTAR cada hallazgo antes de aceptarlo).

TU SCOPE: «SCOPE».
TU FOCO: «FOCO».

No re-reportes lo ya cerrado en 0_Plans/audits/2daEntrega/ESTADO.md (salvo evidencia nueva de
regresión). Reincidencia TP1→TP2 sube la severidad un nivel.

DEVOLVÉ (no escribas el LEDGER): una lista de hallazgos, uno por línea, en este formato exacto:
  Sev | archivo:línea | hallazgo (1 línea) | fuente (doc/wiki §) | fix concreto | confianza
Si tu scope está limpio, devolvé exactamente: "SIN HALLAZGOS EN <scope>" + 2-3 líneas de qué
verificaste para respaldarlo. Sé conciso; nada de prosa de relleno.
```

### OLA A — los ~11 agentes (lanzar TODOS en paralelo, en un solo mensaje)

| Agente | Ángulo | «SCOPE» | «FOCO» |
|---|---|---|---|
| **V1** | vertical | auth + users + account-lifecycle (registro, login, reset, verificación email, admin-invite, perfil, favoritos, soft-delete) raíz→punta (model→DAO→service→controller→JSP) | reglas de negocio en controller, ownership, `@Transactional`, validación en forms vs service, tokens single-use |
| **V2** | vertical | products + images + prices (publish/edit, catálogo, pickup overrides, delivery spots, stats, views, fluctuating prices) raíz→punta | lógica de dominio fuera del service, N+1, precio efectivo, XSS en detalle/catálogo |
| **V3** | vertical | rents + reviews (lifecycle, dashboard, reminders/cron, review submission/reply/photos, ratings) raíz→punta | máquina de estados, idempotencia cron, `@Async`+lazy, ownership, `@Formula` rating |
| **V4** | vertical | locations + moderation/reports + admin panel (alta location, aprobación, reports, audit log, deactivate/reactivate) raíz→punta | `@PreAuthorize` declarativo, mensajes i18n en handlers, lógica en controller |
| **H1** | horizontal | capa de persistencia entera (todos los `*JpaDao`/`*JdbcDao`, entidades JPA, migraciones Flyway, schema.sql test) | trampas TP2: EAGER en cascada, paginación 1+1, `.size()` sobre lazy, FK como `Long` pelado, precedencia OR/AND, paridad schema, `em.flush()` en tests |
| **H2** | horizontal | config & build (`WebConfig`/`WebAuthConfig`/`web.xml`, todos los `pom.xml`, `logback*.xml`, `GlobalExceptionHandler`, application.properties.example) | versiones en poms hijos, scopes (`provided`/`test`/`runtime`), hsqldb scope, secrets/URLs hardcodeadas, logging prod (WARN/INFO), `@RequestMapping` sin `method` |
| **H3** | horizontal | capa de tests entera (`persistence/src/test`, `services/src/test`, `populator.sql`, `schema.sql`) | `Mockito.verify`/`spy`/`AtomicReference`+`doAnswer`, tests no unitarios, write-tests sin assert de BD, `assertDoesNotThrow` vacío, invariantes del populator, happy+unhappy |
| **C1** | control | TODOS los JSP/tags en `webapp/.../WEB-INF` | XSS: cada `${...}` crudo en HTML fuera de `c:out`/`c:url`/`spring:message`/`form:*`/`sec:*` |
| **C2** | control | TODO endpoint de controller que accede a recurso por ID | ownership: `@PreAuthorize` + access-handler en `webapp.auth`; marcá decisiones de ownership en service o `if` manual en controller |
| **C3** | control | `messages*.properties` (es/en/fr) + uso en JSP | keys usadas sin definir, huérfanas, hardcodeados (incluí `alt`/`title`/`aria-label`), FR completo, `messages_es` presente |
| **C4** | control | superficie de seguridad completa | Spring Security (orden matchers, CSRF, remember-me key externa/fuerte), file upload (tipo/tamaño/MIME), tokens (expiración/single-use), SQL/HQL injection, secrets en repo, PII en logs |

> **Concurrencia:** mandá las 11 llamadas a `Agent` en el mismo bloque. El harness encola las que excedan el límite y las corre a medida que liberan slot.

---

## OLA B — RECONCILIACIÓN (orquestador, sin subagentes)

Cuando los 11 devolvieron, vos hacés la convergencia:

1. **Consolidá** todos los hallazgos devueltos en `checkpoint/LEDGER.md` (filas `F<ola>-<n>`, vos como único escritor).
2. **Cruzá los tres ángulos:** para cada hallazgo, ¿lo vieron varios (V/H/C)? Marcá `COINCIDE` (alta confianza) vs `SOLO-1-ÁNGULO` (revisar). Lo que un ángulo encontró y otro que cubría la misma zona **no** → bandera de sesgo: re-verificalo vos directo.
3. **Re-verificá físicamente** cada `archivo:línea` (abrí el archivo) y la **fuente citada** (que la regla exista y diga eso). Lo que no se sostiene → `FALSO-POSITIVO`.
4. **Severidad final** calibrada a cátedra (reincidencia sube un nivel).
5. **Salida:** fix-list canónica ordenada por severidad (solo `ABIERTO`), cada ítem con fix concreto. Cerrá la bitácora con: nuevos / coincidencias / falsos-positivos / solo-1-ángulo.

Si quedan **0 `ABIERTO`** → saltás la OLA C y vas directo a la D (re-verificación igual corre, como control).

---

## OLA C — FIXES (overseer por cluster)

Agrupá los `ABIERTO` + los **9 bajos** del `ESTADO.md` en **clusters por archivos disjuntos**. Lanzá un agente `overseer` por cluster; **clusters que tocan archivos solapados van secuenciales**, los disjuntos en paralelo (con `isolation: "worktree"` si corren a la vez sobre el repo).

**9 bajos a cerrar:** B-02 `.gitignore` (`*.iml`/`.vscode/`/`bin/`/`out/`), B-03 `AGENTS.md` vs `CLAUDE.md`, B-05 Jackson sin pom, B-06 `@PathVariable` sin nombre en `FavoritesController:45,56`, B-07 dead code `dto/TotalPriceSummary` + `final` en interfaces DAO, B-10 `em.flush()` en `RentJpaDaoTest:108`/`BlockJpaDaoTest:73`/`ImageJpaDaoTest:46`, B-11 Jetty `<path>8080>` → `<httpConnector><port>`, B-12 `Mockito.lenient()`×10.

**Misión de cada agente de fix (plantilla):**
```
Sos un overseer aplicando fixes en paw-2026a-10. Aplicá 0_Plans/audits/2daEntrega/checkpoint/
CHARTER.md (respetá docs/ y convenciones del proyecto). Arreglá EXACTAMENTE estos hallazgos
(no toques nada fuera de su scope): «LISTA DE FILAS DEL LEDGER». Por cada uno, dejá el código
corregido y devolvé: fila | archivo:línea | qué cambiaste | por qué cierra el hallazgo. Si un fix
te obliga a tocar tests/schema/i18n para no romper, hacelo y avisalo. NO declares verde el build:
de eso se encarga el orquestador.
```

Cuando los agentes devuelven: vos actualizás el LEDGER (`ABIERTO`→`ARREGLADO` con archivo del cambio), marcás `ESTADO.md` (☐→☑), y corrés `mvn clean test`. Si rojo → reasignás el fix roto.

---

## OLA D — RE-VERIFICACIÓN ADVERSARIAL (overseer en paralelo)

Cierra la cadena: el output de los fixes es el input que se rechequea. Lanzá en paralelo:

- **N agentes adversariales** (uno por cluster de fixes): leen las filas `ARREGLADO` de su cluster en el LEDGER e **intentan probar que el fix está incompleto, mal hecho o introdujo otro problema**.
- **1 agente paranoico fresco** (modo `/corrector-eyes`): pasada de cero aplicando TODOS los findings TP1+TP2 de `correcciones-cohorte.md`, por si algo se escapó a los 3 ángulos de la OLA A.

**Misión adversarial (plantilla):**
```
Sos un overseer escéptico. Aplicá checkpoint/CHARTER.md. READ-ONLY. Default: el fix está MAL hasta
que demuestres lo contrario. Para cada fila ARREGLADO de tu cluster («FILAS»): abrí el código,
intentá refutar que el hallazgo quedó cerrado (¿sigue el patrón?, ¿se movió?, ¿el fix rompió otra
cosa?, ¿hay tests que lo cubran?). DEVOLVÉ por fila: VERIFICADO-OK (con la evidencia) o REABIERTO
(con archivo:línea + por qué). No escribas el LEDGER.
```

El orquestador actualiza el LEDGER: `ARREGLADO`→`RE-VERIFICADO-OK` o `→REABIERTO`. Hallazgos nuevos del paranoico → filas `FD-xx ABIERTO`. **Si hay `REABIERTO` o nuevos `ABIERTO` → volver a la OLA C.**

---

## OLA E — RE-CHECK DEL DIFF (1 overseer)

Garantiza que los fixes no metieron errores graves nuevos.
```
Sos un overseer. Aplicá checkpoint/CHARTER.md. READ-ONLY. Corré `git diff` del branch y revisá
SOLO lo modificado en esta sesión: ¿se introdujo XSS, lógica en controller, Mockito.verify, N+1,
falta de @Transactional, ownership en service, magic strings? DEVOLVÉ hallazgos (formato de fila)
o "DIFF LIMPIO" con qué verificaste.
```
El orquestador vuelca a `FE-xx`. Si hay graves → volver a la OLA C.

---

## OLA F — COMPUERTA FINAL / SELLO (orquestador)

1. `mvn clean compile` y `mvn clean test` → ambos verdes (si rojo, archivo:línea y → OLA C).
2. Verificá la **Definition of Done** del CHARTER contra el LEDGER: ¿toda fila en `RE-VERIFICADO-OK` o `FALSO-POSITIVO`? ¿cero `ABIERTO`/`REABIERTO`/`EN-FIX`?
3. Si sí + build verde → escribí en la bitácora del LEDGER: **`SELLADO YYYY-MM-DD`** y reportá el resumen. Si no → listá los bloqueantes y volvé a la OLA C.

---

## Checklist de ejecución (orden estricto)

- [ ] **Pre** Orquestador leyó CHARTER + LEDGER; `mvn clean test` baseline verde
- [ ] **A** 11 overseer en paralelo (V1-4, H1-3, C1-4) → devuelven hallazgos
- [ ] **B** Reconciliación → LEDGER consolidado + fix-list canónica
- [ ] **C** Fixes por cluster (overseer) + 9 bajos → `ARREGLADO` + `ESTADO.md` ☑ + tests verdes
- [ ] **D** Adversarial + paranoico → `RE-VERIFICADO-OK` / `REABIERTO` (si reabre → OLA C)
- [ ] **E** Re-check del diff (overseer) → limpio (si grave → OLA C)
- [ ] **F** Compuerta: `mvn` verde + DoD cumplida → **SELLADO** (o loop a C)

---

## Cómo arrancarlo

```
/implementation Ejecutá 0_Plans/audits/2daEntrega/PLAN_CHEQUEO_PRE-ENTREGA.md. Seguí las
"INSTRUCCIONES PARA /implementation": sos el orquestador, lanzás olas de agentes overseer en
paralelo, sos el único que escribe checkpoint/LEDGER.md, y no terminás hasta el SELLO.
Empezá por el baseline (mvn clean test) y la OLA A.
```
