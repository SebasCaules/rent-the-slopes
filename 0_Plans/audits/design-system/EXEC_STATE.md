# EXEC_STATE — Ejecución del plan de ataque de TODO_design-system.md

> Estado vivo de la ejecución end-to-end de los 20 hallazgos DS-01..DS-20.
> Plan: [`TODO_design-system.md`](TODO_design-system.md) · Método: workforce (olas verificadas).
> Iniciado: 2026-07-26 sobre `main` @ `d6738b13` (mismo commit del dictamen).

## Fase 0 — Reconciliación (2026-07-26)

- HEAD = `d6738b13` = commit auditado → drift nulo. Spot-check por grep de los 20 hallazgos: **todos vigentes**, cero gaps (no hay G-nn).
- Cambios sin commitear preexistentes (`MIGRATION.md`, `run.sh`, `frontend/index.html|main.tsx|navbar.css|package.json`, docs) **no tocan** ningún archivo de findings — se dejan intactos.
- Baseline de gates: typecheck ✓ + vitest ✓ (verde antes de empezar).

## Estado por hallazgo

| ID | Tramo | Estado | Notas |
|---|---|---|---|
| DS-13 | 0 | DONE | Button canónico en AdminReportsPage y MyProductReportsPage |
| DS-16 | 0 | DONE | AdminTabs usa NotificationDot variant="tab"; helper local borrado |
| DS-17 | 0 | DONE | useId + aria-labelledby en ProfilePhoto/ProfilePassword |
| DS-18 | 0 | DONE | useId en ReservationModal + test anti-colisión (query scoped a aria-modal) |
| DS-19 | 0 | DONE | role="alert" en publish-feedback de EditProductPage (5/5) |
| DS-20 | 0 | DONE | admin-header quitado de ReportRespondPage |
| DS-01 | 1 | DONE | ErrorPage con shell/H1/H2/P/Button + bi-* por JSP (413/500 danger); tests endurecidos |
| DS-09 | 2 | DONE | confirmVariant/submitting; Deactivate 138→104 y ManageRole 114→64 como wrappers; danger aplicado en 14 sitios |
| DS-03 | 2 | DONE | 16/16 modales sobre Modal.tsx único; 0 `modal fade`/`modal-backdrop` fuera del shell |
| DS-04 | 2 | DONE | Escape+backdrop en el shell; 4 sitios legacy static: IdentityConflict, PriceConflict, FeedbackModal staticBackdrop (Landing/Login), RentActionPanel result |
| DS-05 | 2 | DONE | scroll-lock + focus-in/restore + trap en Modal.tsx, heredado por los 16; cubierto por Modal.test.tsx |
| DS-02 | 3 | DONE | guard canónico en 11 listados + dashboards (contenido+tabCounts vía combine, cerrado por N0) + reviews de ProductDetail |
| DS-12 | 3 | DONE | cascada errorPageProps→ErrorPage→loadError en Profile/Publish/Onboarding |
| DS-06 | 3 | DONE | 20 toasts portados (10 profile, 3+invite admin-users, 4 report-detail) con textos verbatim de messages*.properties ×3 locales |
| DS-15 | 3 | DONE | InviteAdminForm y VerifyEmailSent → useToast; variante already cableada por N0 (GET previo al PATCH en useInviteAdmin) |
| DS-11 | 3 | DONE | PageLoading (role=status+aria-busy) en 15 detalles + rama loading en 10 listados + clave loading ×3 locales |
| DS-14 | cierre | DONE | omitido por el propio PLAN DE ATAQUE del dictamen (asigna 19/20), cazado por la auditoría final: 3 componentes con `to`>`href` (patrón BackLink/Button) + 9 call-sites |
| DS-10 | 4 | DONE | title opcional en AuthAlert; Register y Reactivate lo consumen; 0 auth-alert manual en routes, 4 call-sites |
| DS-07 | 4 | DONE | H4 en las 3 secciones; :399 → h3#rentReviewTitle.rent-review__title crudo; 0 text-hN a mano |
| DS-08 | 4 | DONE | hero rent-manage__hero/__title/__subtitle; banner rent-finalized (p, no H1 — un solo h1); reseña rent-review con aria-labelledby; +3 tests de no-regresión |
| — | Cierre | DONE | Auditoría final: 3 auditores horizontales + refutadores → 2 CONFIRMADOS (DS-14 omitido; 3 `!important` en admin.css contra docs/guidelines.md), ambos corregidos y re-verificados VERDE. Smoke visual en browser NO DISPONIBLE (extensión Chrome desconectada ×2) — fallback headless: ~20 clases de los fixes verificadas contra el CSS bundleado, 0 huérfanas |

## Decisiones N0-n

- **N0-1** — No se crea branch: el repo tiene regla "Claude nunca commitea/pushea" y el working
  tree ya tiene cambios del usuario. Se trabaja sobre `main` sin commits; al cerrar cada tramo se
  registra acá y al final se entregan los bloques de comandos de commit para el usuario.
- **N0-2** — DS-04/DS-05 se implementarán DENTRO de `Modal.tsx` desde su creación (no como pasada
  posterior sobre 14 shells): cada migración de modal los hereda gratis. Compatible con el orden
  del dictamen (DS-03 → DS-04/05) y evita doble pasada.
- **N0-3** — Ola 3 se descompone por **cluster de archivos**, no por hallazgo: cada vista recibe
  todos sus findings (DS-02/06/11/12/15) de un solo worker para garantizar ownership disjunto,
  incluidos los JSON de i18n (un namespace = un dueño).
- **N0-4** — Contrato de `Modal.tsx` (Ola 2): sin portal (DS-05 no lo exige y el mount inline es
  el patrón vigente); `null` cuando `!open`; fragment `modal + backdrop`; `dismissible` default
  `true` (Escape + click-backdrop); `staticBackdrop` de FeedbackModal pasa a implicar
  `dismissible={false}` además de ocultar la X (recupera la semántica perdida, DS-04).
  `ConfirmModal`/`FeedbackModal` se migran junto con la creación de `Modal.tsx` (misma unidad,
  son los presets); los 10 shells restantes migran en pipeline aparte.
- **N0-5** — Las olas corren estrictamente secuenciales aunque algunos archivos no colisionen:
  los verificadores usan `git diff` para detectar ediciones fuera de ownership y dos olas
  concurrentes generarían falsos positivos.
- **N0-6** — Fixes de integración post-verify de la Ola 2a (aplicados por N0): `tabIndex={-1}` en
  `.modal-content` (el fallback de foco era no-op), slot `header?: ReactNode` para el markup
  custom de AdminReportsListModal, `closeLabel` requerido sin default hardcodeado (§2.1
  correcciones-cohorte), `staticBackdrop` en el result-modal de RentActionPanel (paridad con
  rent-action-panel.tag:727: static + sin X). El default de `.modal-content` en variant header
  queda pelado: los 4 shells que usan `border-0 shadow-lg rounded-4` lo pasan por
  `contentClassName` (instrucción explícita a los migradores de la Ola 2b).
- **N0-7** — Adjudicado (queda, documentado): el body de la variante feedback pasó de `<p>` a
  `<div>` — corrige nesting HTML inválido con el textarea de DeactivateUserModal; CSS-safe
  (`.feedback-modal__body` no tiene selectores calificados por tag). Hallazgo colateral del
  builder DS-09: MyListingsPage usa iconTone success para "pausar" mientras Admin* lo trata como
  danger — inconsistencia preexistente FUERA del set del dictamen → va a la tabla S-nn al cierre.

### Deuda S-nn detectada en Olas 2-3 (para registrar al cierre)

- CSS muerto tras migrar ReportProductModal: `.report-modal__body`/`__icon`/`__footer` (admin.css:2799-2830).
- Inconsistencia preexistente: MyListingsPage trata "pausar" como success mientras Admin* lo trata danger (iconTone).
- MyProductReportsPage: PageLoading anidado dentro de un `section-secondary` existente (section dentro de section) — funcional, semántica mejorable.
- ReplicateProductPage: su loading perdió `text-center` al adoptar PageLoading (uniformidad deliberada con las otras 14).

## Bitácora de olas

| Ola | Tramo | Estado | Gates |
|---|---|---|---|
| 0 | Tramo 0 (DS-13/16/17/18/19/20) | DONE | verify VERDE; typecheck ✓; suite 1018/1018 ✓ |
| 1 | Tramo 1 (DS-01) | DONE | verify VERDE; +22 tests; smoke visual pendiente para el cierre |
| 2 | Tramo 2 (DS-09→03→04/05) | DONE | 2b: 3 unidades VERDE directo, share-forgot y report-pickup VERDE tras fix, static-pair ROJO×2 resuelto por N0 (bodyClassName en variant header); typecheck ✓ suite 1047/1047 ✓ |
| 3 | Tramo 3 (DS-02/12/06/15/11) | DONE | 7 clusters VERDE directo, detalle-resto VERDE tras fix; typecheck ✓ check:i18n ✓ suite 1055/1055 ✓ + 2 integraciones N0 (tabCounts isError, invite already) |
| 4 | Tramo 4 (DS-10/07/08) | DONE | ambas VERDE directo (verify rent-manage: Opus); typecheck ✓ suite 1058/1058 ✓ lint ✓ (11 warnings preexistentes fuera de las olas) build ✓ |
| Cierre | Auditoría final + fixes + gates | DONE | typecheck ✓ · lint (11 warnings preexistentes, 0 nuevos) ✓ · check:i18n ×3 ✓ · vitest 1058/1058 (122 files) ✓ · build ✓ · 0 `!important` |

## Veredicto final

**CERRADO 2026-07-26 — 20/20 hallazgos ejecutados y verificados adversarialmente.**

- 5 olas (Tramo 0..4) + cierre; cada unidad con build → verify adversarial → fix → re-verify; 3 ROJOs
  resueltos por N0 a mano (static-pair, bodyClassName header, contentBaseClassName sin `!important`).
- La auditoría final (cumplimiento nominal DS-01..20 · regresiones sobre el diff completo · calidad de
  gates y tests nuevos) confirmó 2 desvíos — DS-14 nunca asignado a tramo por el propio dictamen, y los
  3 `!important` de la migración de ReportProductModal — ambos corregidos y re-verificados.
- Gates finales: typecheck ✓ · oxlint 0 warnings nuevos ✓ · paridad i18n es/en/fr ✓ · **1058 tests
  verdes en 122 archivos** (baseline 996/119: +62 tests, +3 archivos: Modal, PageLoading, y los
  endurecidos de ErrorPage/RentManage/Reservation) · build Vite ✓ · 0 `!important` en `rts/`.
- Deuda registrada: S-27..S-30 en `plan_hallazgos-app-desde-design-sync.md`.
- **Pendiente para el usuario:** verificación visual en browser de los hallazgos con delta de píxeles
  (DS-01 error pages, DS-07/08 RentManage en light+dark, DS-10 auth alerts, DS-20 8px del header) —
  `./run.sh demo` + navegar; la extensión de Chrome no estuvo disponible en esta sesión.
- Los commits los ejecuta el usuario (regla del repo) — bloques entregados en el resumen de sesión.
