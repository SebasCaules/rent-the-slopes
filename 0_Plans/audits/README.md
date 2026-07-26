# audits/ — Auditorías del proyecto

Acá vive todo lo que es **revisión** del código (no implementación): dictámenes forenses, pasadas de `/corrector-eyes`, audits one-off.

> **Archivado 2026-07-25.** Las auditorías de TP1/TP2 y las ad-hoc de la app JSP se movieron a
> [`../legacy-plans/audits/`](../legacy-plans/audits/). En esta carpeta quedan solo los documentos
> **vigentes** (`ADJUDICACIONES.md`, `AUDIT_GUIDE.md`, este README) y es donde van los **dictámenes
> nuevos** de la migración REST + SPA.

## Vigente

| Archivo | Para qué |
|---|---|
| [`ADJUDICACIONES.md`](ADJUDICACIONES.md) | **Registro de falsos positivos ya cerrados.** Todo prompt de sub-agente auditor lo incluye para no re-litigar lo adjudicado. Citado por `CLAUDE.md` |
| [`AUDIT_GUIDE.md`](AUDIT_GUIDE.md) | **Cómo escribir** un dictamen / changelog: formato, severidades, IDs. Obligatorio para toda auditoría nueva |

## Archivado — dónde encontrar lo viejo

| Querés... | Mirá... |
|---|---|
| El estado de la **2da entrega** (pendientes + cerrados) | [`../legacy-plans/audits/2daEntrega/ESTADO.md`](../legacy-plans/audits/2daEntrega/ESTADO.md) |
| El estado completo de la **1era entrega** (versiones V1 → V3) | [`../legacy-plans/audits/1eraEntrega/`](../legacy-plans/audits/1eraEntrega/README.md) |
| La **última pasada de corrector-eyes** | [`../legacy-plans/audits/1eraEntrega/corrector-runs/2026-05-03/`](../legacy-plans/audits/1eraEntrega/corrector-runs/2026-05-03/README.md) |
| Auditorías one-off (un commit puntual, refactor aislado, scan focalizado) | [`../legacy-plans/audits/ad-hoc/`](../legacy-plans/audits/ad-hoc/README.md) |
| Prompts reutilizables para invocar agentes auditores | [`../legacy-plans/audits/prompts/`](../legacy-plans/audits/prompts/) |

```
0_Plans/
├── audits/                        ← VIGENTE (esta carpeta)
│   ├── README.md
│   ├── ADJUDICACIONES.md          ← falsos positivos cerrados
│   ├── AUDIT_GUIDE.md             ← guía canónica (formato, severidades, IDs)
│   └── <entrega-final>/           ← dictámenes NUEVOS van acá
│
└── legacy-plans/audits/           ← ARCHIVO (congelado)
    ├── 2daEntrega/                ← ESTADO.md, plans/, archive/
    ├── 1eraEntrega/               ← V1–V3, directives.md, corrector-runs/
    ├── ad-hoc/                    ← auditorías one-off
    └── prompts/                   ← prompts reutilizables
```

> **Nota sobre 2daEntrega:** las 4 pasadas (V1–V4) fueron colapsadas en `ESTADO.md`. Los dictámenes originales quedan en `archive/`; los `raw-agent-outputs/` intermedios se eliminaron (recuperables vía git). Esto se aparta de la regla "versiones inmutables" de `AUDIT_GUIDE.md` §1, por decisión explícita de consolidar.

## Convenciones (de `AUDIT_GUIDE.md`)

- **Una "versión" (`V1`, `V2`, …) es una pasada de auditoría independiente**. Las versiones previas no se editan: son histórico inmutable.
- Cada versión tiene un `TODO_<entrega>.md` (dictamen) y eventualmente un `CHANGELOG.md` (post-fix).
- Hallazgos se identifican por prefijo: `S` (seguridad), `L` (layering), `A` (atomicidad), `M` (modelo), `V` (vistas), `T` (testing), `B` (build), `C` (calidad), `I` (i18n).
- Severidades: **CRÍTICA · ALTA · MEDIA · BAJA** (formato dictamen) / **🔴 GRAVES · 🟠 CÓDIGO · 🟡 ADVERTENCIAS · 🔵 SPRINT** (formato `/corrector-eyes`).

## Cuándo va dónde

| Tipo de auditoría | Va en... |
|---|---|
| Pasada exhaustiva pre-entrega (DICTAMEN) de la entrega final | `audits/<entrega>/V<N>/` con sub-carpetas `critica/`, `alta/`, `media-baja/`, `meta/` |
| Pasada de `/corrector-eyes` (formato GRAVES/CÓDIGO/ADVERTENCIAS) | `audits/<entrega>/corrector-runs/<YYYY-MM-DD>/` |
| Audit de un commit, refactor aislado, scan focalizado | `audits/ad-hoc/` (crear la carpeta al primer uso) |
| Fix **sugerido** que sale de una auditoría y no entra en el scope del paso | [`../design-sync/plan_hallazgos-app-desde-design-sync.md`](../design-sync/plan_hallazgos-app-desde-design-sync.md), tabla `S-nn` |
