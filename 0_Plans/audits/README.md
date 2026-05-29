# audits/ — Auditorías del proyecto

Acá vive todo lo que es **revisión** del código (no implementación): dictámenes forenses, pasadas de `/corrector-eyes`, audits one-off.

## Cómo encontrar una auditoría

| Querés... | Mirá... |
|---|---|
| El estado de la **2da entrega** (pendientes + cerrados) — **activo** | [`2daEntrega/ESTADO.md`](2daEntrega/ESTADO.md) |
| El estado completo de la **1era entrega** (versiones V1 → V3) | [`1eraEntrega/`](1eraEntrega/README.md) |
| La **última pasada de corrector-eyes** | [`1eraEntrega/corrector-runs/2026-05-03/`](1eraEntrega/corrector-runs/2026-05-03/README.md) |
| Auditorías one-off (un commit puntual, refactor aislado, scan focalizado) | [`ad-hoc/`](ad-hoc/README.md) |
| Prompts reutilizables para invocar agentes auditores | [`prompts/`](prompts/README.md) |
| **Cómo escribir** un dictamen / changelog (formato canónico) | [`AUDIT_GUIDE.md`](AUDIT_GUIDE.md) |

## Estructura

```
audits/
├── README.md                  ← este archivo
├── AUDIT_GUIDE.md             ← guía canónica (formato, severidades, IDs)
│
├── 2daEntrega/                ← auditorías de la 2da entrega (ACTIVA)
│   ├── README.md
│   ├── ESTADO.md              ← AUDIT GENERAL: pendientes + cerrados (fuente única)
│   ├── plans/                 ← planes paso-a-paso de fixes pendientes
│   └── archive/               ← dictámenes V1–V4 colapsados + planes cerrados
│
├── 1eraEntrega/               ← auditorías de la 1era entrega (cerrada)
│   ├── README.md
│   ├── directives.md          ← directivas del corrector para TP1
│   ├── V1/                    ← dictamen forense original
│   ├── V2/                    ← re-auditoría overseer
│   ├── V3/                    ← re-auditoría + análisis dinámico
│   └── corrector-runs/        ← pasadas de /corrector-eyes (por fecha)
│       └── 2026-05-03/
│
├── ad-hoc/                    ← auditorías one-off (commits, refactors, descartadas)
│
└── prompts/                   ← prompts reutilizables
```

> **Nota sobre 2daEntrega:** las 4 pasadas (V1–V4) fueron colapsadas en `ESTADO.md` (fuente viva). Los dictámenes originales quedan en `archive/`; los `raw-agent-outputs/` intermedios se eliminaron (recuperables vía git). Esto se aparta de la regla "versiones inmutables" de `AUDIT_GUIDE.md` §1, por decisión explícita de consolidar.

## Convenciones (de `AUDIT_GUIDE.md`)

- **Una "versión" (`V1`, `V2`, …) es una pasada de auditoría independiente**. Las versiones previas no se editan: son histórico inmutable.
- Cada versión tiene un `TODO_<entrega>.md` (dictamen) y eventualmente un `CHANGELOG.md` (post-fix).
- Hallazgos se identifican por prefijo: `S` (seguridad), `L` (layering), `A` (atomicidad), `M` (modelo), `V` (vistas), `T` (testing), `B` (build), `C` (calidad), `I` (i18n).
- Severidades: **CRÍTICA · ALTA · MEDIA · BAJA** (formato dictamen) / **🔴 GRAVES · 🟠 CÓDIGO · 🟡 ADVERTENCIAS · 🔵 SPRINT** (formato `/corrector-eyes`).

## Cuándo va dónde

| Tipo de auditoría | Va en... |
|---|---|
| Pasada exhaustiva pre-entrega (DICTAMEN) | `<entrega>/V<N>/` con sub-carpetas `critica/`, `alta/`, `media-baja/`, `meta/` |
| Pasada de `/corrector-eyes` (formato GRAVES/CÓDIGO/ADVERTENCIAS) | `<entrega>/corrector-runs/<YYYY-MM-DD>/` |
| Audit de un commit, refactor aislado, scan focalizado | `ad-hoc/` |
| Audit que se descartó (input wrong, scope wrong) | `ad-hoc/` con sufijo `-DISCARDED` |
