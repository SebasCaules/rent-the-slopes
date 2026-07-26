# 06 — Orquestación E2E de la migración frontend (Opus 5 orquestadores + Sonnet 5 workers)

> Escrito 2026-07-25 (Fable 5) sobre un scan verificado del repo (5 agentes, evidencia por archivo).
> Este doc NO reemplaza al runbook [05-execution-runbook.md](05-execution-runbook.md) — define **cómo ejecutarlo
> multi-sesión y multi-modelo**, y qué gaps hay que cerrar antes (Fase 0 de reconciliación).
> Registrado en [CATALOG.md](../../CATALOG.md).
>
> ---
>
> **⚠ Estado (2026-07-26): el tramo que describe este doc YA SE EJECUTÓ.** Las fases `F0`–`F7` están cerradas
> (36 pantallas + i18n + cache + tests, auditoría final en verde). Sirve como **plantilla del método** —
> jerarquía N0/N1/N2/N2v, ciclo build→verify adversarial, `CHECK-mock` vs `CHECK-real`, presupuestos en tokens —
> para re-instanciarlo en el tramo **backend**, no como plan a seguir al pie de la letra.
>
> Dos referencias de este doc quedaron obsoletas: **`EXEC_STATE.md`** — donde se lee como instrucción operativa
> ya fue reapuntado al maestro; donde queda es relato histórico de cómo se ejecutó (el estado ahora son los checkboxes de
> [`PLAN_MAESTRO.md`](../PLAN_MAESTRO.md); el archivo está en
> [`legacy-plans/rest-migration/final-superseded/`](../../legacy-plans/rest-migration/final-superseded/README-archivo.md))
> y el **branch `rest-migration`**, que ya no existe: se pusheó como `github/main` y todo el trabajo vive en `main`.
> Qué falta hacer y bajo qué reglas: [`PLAN_MAESTRO.md`](../PLAN_MAESTRO.md).

---

## 1. Estado verificado (2026-07-25)

| Área | Estado | Evidencia |
|---|---|---|
| Código de la migración (backend B0-B3 y frontend S-*) | **0% implementado.** Sin módulo `frontend/`, sin Jersey/JJWT en ningún pom, sin JAX-RS/DTOs, `web.xml` sigue con DispatcherServlet en `/`. Los ~12 commits "add endpoint..." tocaron solo `openapi.yaml`/docs (verificado con `git show --stat`). | `pom.xml`, `webapp/.../web.xml`, `git log` |
| Port React de los 54 tags | **Hecho y auditado en verde** (auditoría 2026-07-25 registrada en `.design-sync/NOTES.md`, 5 fixes aplicados). 54 `.tsx` 1:1 con los 54 `.tag`, `tsc` limpio, CSS real del repo sin forkear, `dist/` construido. | `.design-sync/rts-react/` |
| Naturaleza del port | **Design system presentacional, NO pantallas de producción**: cero fetch/axios/TanStack, cero react-router (links = prop `href` con default `'#'`), cero i18n runtime (defaults español embebidos como props), forms sin endpoints, cero tests. Es el "head start" de la capa visual. | `rts-react/src/`, `PORT_GUIDE.md` |
| Set de planes final (00-05) | Completo y hardened (2026-07-03): 141 pasos, 73 de frontend (S-A..S-E andamiaje + S-F0..S-F3 = 36 pantallas en 4 olas espejo + S-G/H/I/FIN). | [05](05-execution-runbook.md), [04](04-frontend-transfer-spec.md) |
| Reconciliación port ↔ runbook | **No existe.** Ningún doc del set (05/02/03/04) menciona `rts-react` (grep = 0 matches): el port (2026-07-24) es posterior al hardening (2026-07-03). El runbook ordena "(crear)" ~30 componentes que **ya existen con nombres idénticos** en el port. | 05 §S-F0.0/S-F1.0 vs `rts-react/src/components/` |
| Git hygiene | `.design-sync/` y `0_Plans/design-sync/` **untracked**; `.gitignore` modificado sin commit. Si se pierde el working tree se pierde el port (el remoto de claude.ai/design tiene el bundle, no los fuentes). No hay branch de la migración. | `git status`, `git branch -a` |

---

## 2. Gaps a cerrar ANTES de ejecutar (= Fase 0)

Una fila por gap. Todo esto es pre-condición del pipeline de §4; nada requiere backend.

| ID | Gap | Fix |
|---|---|---|
| G-01 | El runbook manda crear desde cero componentes que ya existen en el port (universos paralelos). | Escribir **anexo de reconciliación** por componente: los pasos S-F0.0/S-F1.0/S-F2.0/S-F3.0 pasan de "(crear)" a "(adaptar desde `rts-react`)", con el delta exacto por componente: props de texto → `useTranslation`, `href` string → `<Link>` de react-router, forms → wiring `ErrorDto`, enums propios → `domain.ts` (D-01), ThemeToggle + localStorage (`rts-theme`), calendarios con variante floating-portal, RentStatusBadge con fallback. |
| G-02 | El port está untracked — riesgo de pérdida total. | Commitear fuentes de `.design-sync/` (components, previews, config, NOTES, conventions, PORT_GUIDE) + `.gitignore` + `0_Plans/design-sync/`. |
| G-03 | No hay branch/worktree de la migración y el repo tiene sesiones concurrentes. | Crear branch `rest-migration` desde `main`; todo el pipeline vive ahí; merges a `main` por ola cerrada. |
| G-04 | [02-react-spa.md](../../legacy-plans/rest-migration/final-superseded/02-react-spa.md) quedó stale vs 05 (base Vite fija vs condicional D-27, `/locations/request` en ola distinta, storage semi-abierto, tabla de pantallas incompleta, sin FIN). | Degradar 02 a "referencia conceptual" con banner al tope ("ante conflicto manda 05"), o parchear los 4 puntos. Recomendado: banner (barato, sin riesgo de nueva divergencia). |
| G-05 | Inconsistencia interna de 05: `ErrorPage` se crea en S-E.4 (`routes/`) y de nuevo en S-F0.8 (`components/`). | Parche a 05: S-F0.8 referencia el de S-E.4; un solo path. |
| G-06 | Discrepancia de contrato abierta en 04 V4: accept-payment usa `{status: ACTIVE}` pero `RentStatus` no tiene `ACTIVE` (es `PAYMENT_ACCEPTED`). | Cerrarla en 00/01 §5 + 04 antes de la Ola 2 (no bloquea Olas 0-1). |
| G-07 | Archivos fantasma: `_CHANGELOG-fable5.md`, `_ANEXO-endpoints-inventory.md` y `SESSION_fable5-hardening.md` están referenciados por README y CATALOG pero **no existen** ni en working tree ni en git history. | Quitar las referencias o reconstruir el anexo de endpoints (el único con valor operativo: cruza los 96 endpoints contra 01 §5). |
| G-08 | Fix-list del front 03 §8 (28 ítems FX) + 10 hallazgos de design-sync sin destino. | Triage de una sola pasada: (a) mueren solos con la SPA (la mayoría — son del JSP: char-counter duplicado, `__pcNavInit`, CSS muerto); (b) ya resueltos en el port (A-01 RentActionPanel, D-26 Manrope); (c) deben portarse a la SPA (FX que tocan CSS compartido, p.ej. tokens `--btn-*` duplicados). Solo (c) genera pasos nuevos. **A-01 sigue vivo en `webapp/` mientras el JSP siga sirviendo la demo** — decidir si se arregla en JSP o se asume. |
| G-09 | Tail declarado del README: regenerar `openapi.yaml` fiel al contrato final (el actual es del contrato superseded). | Regenerar desde 01 §5 — insumo directo de los mocks MSW de §4 (las fixtures se derivan del spec). |

---

## 3. Jerarquía de modelos

| Nivel | Modelo | Rol | Herramientas |
|---|---|---|---|
| N0 — Arquitecto | **Fable 5** (sesión puntual) | Fase 0 (reconciliación, parches a docs, triage G-08), resolución de conflictos de contrato, auditoría final F7. No escribe código de features. | Workflow (scans/verify), Edit sobre docs |
| N1 — Orquestador de ola | **Opus 5** (una sesión por fase/ola) | Ejecuta su tramo del runbook con el **Workflow tool**: descompone en workers, integra los worktrees, corre los done-tests y el CHECK de ola, mantiene `EXEC_STATE.md`, commitea, genera el handoff. No implementa pantallas a mano salvo integración fina. | Workflow, Bash (build/test), Edit |
| N2 — Worker | **Sonnet 5** (subagentes del Workflow, `{model:'sonnet'}`) | Unidad mecánica bien especificada: adaptar UN componente del port, implementar UNA pantalla contra 04 + mocks, escribir tests Vitest de UNA pieza, migrar UN namespace de i18n. Prompt autocontenido con refs exactas (04 §pantalla, 03 §4 componente, contrato 00 §regla). | El toolset del subagente |
| N2v — Verificador | **Sonnet 5 `effort:'high'`** (o Fable en pantallas críticas: catálogo, rent manage, auth) | Adversarial por pantalla: los 12 estándares de 04 §1 (estado-en-URL, ErrorDto por campo, paginación solo por `Link`, cero texto hardcodeado, dark-ready, sin axios directo), + `tsc` + tests verdes. Veredicto estructurado; el orquestador no cierra un paso con veredicto rojo. | Read/Grep/Bash |

Reglas de routing: los workers **nunca** deciden contrato — si una spec es ambigua devuelven BLOCKED con la pregunta y el orquestador la resuelve (o la escala a N0 vía `EXEC_STATE`). Presupuestos se expresan en **tokens**, no en tiempo.

---

## 4. Pipeline por fases

Dependencia dura: el frontend E2E real necesita backend B0-B3 (auth JWT + endpoints por ola). Para no bloquear:
**modo mock-first** — cada pantalla se desarrolla y testea contra **MSW** con fixtures derivadas del OpenAPI regenerado (G-09).
Cada ola tiene dos gates: `CHECK-mock` (todo verde contra MSW; cierra la ola frontend) y `CHECK-real` (smoke contra la API
real cuando B3.n exista; puede correr sesiones después). Compatible con el "modo intercalado" del README: si el backend
va adelantado, `CHECK-real` es inmediato.

| Fase | Sesión | Alcance (pasos del runbook) | Depende de | Presupuesto (tokens, orden de magnitud) |
|---|---|---|---|---|
| F0 Reconciliación | Fable 5 | G-01..G-09 (§2). Produce: anexo de reconciliación, parches a 05/02, commit del port, branch, `EXEC_STATE.md` inicial, OpenAPI regenerado. | — | ~1.5M |
| F1 Andamiaje | Opus 5 | S-A (módulo Maven) → S-B (Vite + colors.css + Manrope) → S-C (axios + TanStack + parseLinkHeader) → S-D (auth cliente, contra MSW si no hay B3.0) → S-E (routing + web.xml). Mayormente secuencial; workers Sonnet para piezas independientes (parser Link + tests, interceptor refresh-by-retry + tests, scaffold i18next, fixtures MSW desde OpenAPI). Incluye **integrar `rts-react` al build Vite** (mover `src/components/` al módulo, un import de `styles.css`). | F0 (+ B0 para el CHECK del WAR) | ~2M |
| F2 Ola 0 | Opus 5 | S-F0.* — 9 pantallas auth/perfil/errores/admin-users + componentes de ola adaptados del port. | F1 | ~2.5M |
| F3 Ola 1 | Opus 5 | S-F1.* — 13 rutas: landing, catálogo (caso canónico estado-en-URL), detalle, publish/edit/replicate, my-listings, favorites, history, statistics, pauses, locations/request. La ola más pesada — puede partirse en dos sesiones (F3a catálogo+detalle, F3b provider). | F2 | ~3.5M |
| F4 Ola 2 | Opus 5 | S-F2.* — dashboards renter/provider, rent manage (RentActionPanel, la pantalla de estado más grande), review. Requiere G-06 cerrado. | F3 | ~2M |
| F5 Ola 3 | Opus 5 | S-F3.* — 10 pantallas admin/moderación + my-listings reports. | F4 | ~2.5M |
| F6 Transversales | Opus 5 | S-G (migración de ~1210 claves i18n ×3 locales — workers por namespace: admin. 370, manage. 194, enum. 93...; 6 claves `choice` → `_one/_other`), S-H cache/file-revving, S-I tests transversales, FIN.1 purga de JSP/tags/controllers MVC (solo si las 4 olas + backend completos). | F5 | ~2M |
| F7 Auditoría final | Fable 5 | Pasada adversarial global: 12 estándares sobre TODAS las pantallas, paridad visual vs JSP (screenshots lado a lado), `/gp` + corrector-eyes adaptado a SPA, cierre de `EXEC_STATE`. | F6 | ~1.5M |

Total estimado: **~17-18M tokens** en 8-10 sesiones. Las fases backend (B0-B3, Partes I-II del runbook) corren con la
misma jerarquía en sesiones paralelas propias (mismo `EXEC_STATE.md`, prefijo B-*) — fuera del alcance de este doc.

---

## 5. Autofeed entre sesiones (protocolo de handoff)

La memoria persistente del pipeline son **dos archivos + git**, no el contexto de ninguna sesión:

1. **El registro de estado** (hoy: los checkboxes de [`PLAN_MAESTRO.md`](../PLAN_MAESTRO.md); en su momento `EXEC_STATE.md`) — una entrada por paso del runbook:
   `| paso | estado (TODO/DOING/DONE/BLOCKED) | commit | notas/bloqueo |`.
   Toda sesión lo lee ANTES de tocar nada y lo actualiza al cerrar cada paso (no al final de la sesión: si la sesión
   muere, el estado queda fiel). Los BLOCKED llevan la pregunta exacta y quién la resuelve (N1 u N0).
2. **`HANDOFF_<fase>_<fecha>.md`** — al cerrar una fase (o al ~80% del presupuesto de tokens), el orquestador corre la
   skill `/handoff`: estado exacto, commits, gotchas descubiertos, y el **prompt de reanudación autocontenido** para la
   sesión siguiente.
3. **Git**: un commit (una línea) por paso done-testeado. Nunca cerrar sesión con trabajo sin commitear en el branch.

Plantilla del prompt de reanudación (lo único que se pega en la sesión Opus nueva):

```
Sos el orquestador (Opus 5) de la fase <FN> de la migración frontend de Rent The Slopes.
1. Leé 0_Plans/rest-migration/PLAN_MAESTRO.md y 06-orquestacion-frontend-e2e.md (§3-6).
2. Tu alcance EXCLUSIVO: los pasos <S-X.*> del runbook 05 marcados TODO/DOING. No toques pasos de otras fases.
3. Ejecutá con el Workflow tool según el esqueleto de 06 §6: workers Sonnet 5 por componente/pantalla con
   worktree isolation, verificador adversarial por pantalla, done-test del runbook antes de marcar DONE.
4. Workers no deciden contrato: BLOCKED → resolvés vos con 00/04, o lo anotás en el PLAN_MAESTRO para N0.
5. Presupuesto: <N>M tokens. Al 80% o al terminar: actualizá el PLAN_MAESTRO, commiteá (mensajes de una línea),
   corré /handoff apuntando a la fase siguiente.
Contexto previo: HANDOFF_<fase-anterior>.md.
```

El "autofeed" es exactamente esto: cada sesión produce el prompt que arranca la siguiente, y el estado nunca vive
solo en un contexto. Cualquier modelo (Opus, Fable, incluso una sesión manual) puede retomar leyendo esos dos archivos.

---

## 6. Workflow canónico de una ola (esqueleto para el orquestador N1)

```js
// Sesión Opus 5 — Ola N. Workers Sonnet 5, verificación adversarial, sin barreras innecesarias.
phase('Componentes')            // paso S-FN.0: adaptar del port SOLO los componentes de esta ola
await parallel(COMPONENTES.map(c => () =>
  agent(adaptarPrompt(c),      // delta del anexo G-01: i18n, Link, ErrorDto, domain.ts
        { model: 'sonnet', isolation: 'worktree', label: `adapt:${c}`, phase: 'Componentes' })))
// integración de worktrees + tsc + commit — lo hace el orquestador, no un worker

const res = await pipeline(PANTALLAS, // una pantalla avanza a verify sin esperar a las demás
  p => agent(pantallaPrompt(p),       // 04 §pantalla + 12 estándares + fixtures MSW + tests Vitest
             { model: 'sonnet', isolation: 'worktree', label: `build:${p.ruta}`, phase: 'Pantallas' }),
  (r, p) => agent(verifyPrompt(p),    // adversarial: intenta REFUTAR el cumplimiento de los 12 estándares
             { model: 'sonnet', effort: 'high', label: `verify:${p.ruta}`, phase: 'Verify', schema: VERDICT }))

// rojas → segunda vuelta con el veredicto como input; verdes → integrar, done-test, PLAN_MAESTRO, commit
// cierre: CHECK-mock de la ola (build + tests + smoke manual de rutas) → /handoff
```

Reglas fijas: máx. 2 vueltas de fix por pantalla (a la 3ra es BLOCKED para el orquestador); el verificador nunca es
quien construyó; los done-tests del runbook son la definición de DONE, no el veredicto del worker.

---

## 7. Criterios de cierre del pipeline

- Las 36 pantallas en verde contra MSW + `CHECK-real` de cada ola contra la API real.
- `mvn clean package` produce el WAR con la SPA (assets hasheados) — R46 del contrato.
- Tests Vitest obligatorios verdes (R45) + suite backend intacta.
- El registro de estado sin pasos pendientes en S-*; FIN.1 (purga JSP) ejecutado solo con backend completo.
- Auditoría F7 sin hallazgos altos abiertos.
