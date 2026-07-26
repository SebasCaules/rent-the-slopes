# ADJUDICACIONES — falsos positivos y findings ya cerrados (NO re-flagear)

> Registro vivo que **toda** auditoría (`/forensic-audit`, `/general-audit`, `/corrector-eyes`, `/good-practice`) debe inyectar en el prompt de **cada sub-agente** antes de lanzarlo, y consultar antes de reportar. Un finding listado acá que reaparezca en un dictamen es ruido que el equipo ya pagó por adjudicar — re-litigarlo cuesta una pasada entera de verificación (pasó con CSRF en la sesión del 2026-06-07).
>
> **Mantenimiento:** toda auditoría que cierre un finding como falso positivo / decisión deliberada lo AGREGA acá en el mismo cierre, con la fuente que lo respalda.

## Decisiones deliberadas (no son vulnerabilidades ni deuda)

| Tema | Decisión | Fuente autoritativa |
|---|---|---|
| **CSRF disabled** (`WebAuthConfig` → `.csrf(AbstractHttpConfigurer::disable)`) | Deliberado — es el patrón mostrado por la cátedra y decisión firme del equipo; el deploy de `pawserver` corre así. Cualquier "habilitar CSRF" es **falso positivo**, cerrarlo citando la fuente | `docs/security.md` §"CSRF — disabled on purpose (NOT a finding)" |
| **Locale default en español** con `messages_es.properties` vacío | Convención del equipo — `_es` hereda del default; no es "i18n incompleta" | `docs/views-and-jsp.md` §"Reglas de i18n" |
| **`admin.bootstrap.email`** re-promueve en cada startup | Comportamiento conocido y documentado, con regla operacional de vaciarlo post-deploy — no re-flagear como bug, solo verificar que la property esté vacía en prod | `docs/setup.md` §"Admin bootstrap" |

## Findings descartados en dictámenes previos

| ID | Qué decía | Por qué se descartó | Dónde |
|---|---|---|---|
| A-SEC1 | "CSRF disabled → habilitar" (audit admin-panel, severidad ALTA) | Citación inexacta: `correcciones-cohorte.md` no menciona CSRF; contradice la decisión deliberada de arriba | `docs/security.md` (nota histórica) · `0_Plans/legacy-plans/audits/ad-hoc/admin-panel-and-deactivation-audit.md` |
| M-R1 | (rents) | Descartado explícitamente en V8 | `0_Plans/legacy-plans/audits/2daEntrega/V8/TODO_2daEntrega.md` |
| 13 ítems "abiertos" de ESTADO.md | Pendientes heredados V1→V4 | Los 13 verificados **STALE** en V7 (ya no aplicaban al código actual) | `0_Plans/legacy-plans/audits/2daEntrega/V7/TODO_2daEntrega.md` |
| M-04 | `RentJpaDao.findByProduct` sin JOIN FETCH | Falso positivo (relación to-one, no dispara N+1) | `0_Plans/persistence/fix-m04-rent-findbyproduct-join-fetch.md` |
| (DS, retirado) | `admin-report-section__title` alterna `<h2>`/`<h3>` entre pantallas de reportes de la SPA | **Fidelidad de port**: la incoherencia existe idéntica en el JSP y ningún original usaba `<paw:hN>`, así que el markup crudo en React es paridad correcta (`my-listings/product-reports.jsp:93,151` usan `<h3>` y `:221` `<h2>`; `report-respond.jsp` y `admin/report-detail.jsp` usan `<h2>`). El salto de nivel h1→h3 se registró como deuda oportunista en la tabla `S-nn`, no como hallazgo | `0_Plans/audits/design-system/TODO_design-system.md` §Apéndice C |
| (DS, retirado) | "Resetear contraseña" usa `<Button>` en una rama del ternario y `<button>` crudo en la otra (`AdminUsersPage`) | **Fidelidad de port**: el `<c:choose>` de `admin/users.jsp:418-441` tiene la misma asimetría | `0_Plans/audits/design-system/TODO_design-system.md` §Apéndice C |

## Cerrados con fix aplicado (verificar contra ESTADO antes de re-reportar)

- El estado consolidado de TODOS los findings de la 2da entrega (cerrados + pendientes reales) vive en [`0_Plans/legacy-plans/audits/2daEntrega/ESTADO.md`](../legacy-plans/audits/2daEntrega/ESTADO.md) — cruzar contra ese doc antes de reportar cualquier finding con ID conocido (S1, F-xx, H-xx, M-xx...). Reportar como "nuevo" algo que ESTADO lista como cerrado exige mostrar evidencia de regresión (el commit que lo re-introdujo), no solo el patrón en el código.

## Reglas de reporte que acompañan a este registro

1. **Completitud por grep, no por prosa:** toda afirmación de conteo ("hay N endpoints/keys/tests/DAOs") se verifica con grep/find contra el código antes de escribirse. En la sesión del 2026-06-23 los inventarios condensados de agentes dijeron ~70 endpoints; el recuento real contra código dio 94+ (12 operaciones se habían caído del spec).
2. **Todo finding con archivo:línea** clickeable — sin cita no entra al dictamen.
