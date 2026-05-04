# 1era Entrega (TP1) — Auditorías

Todas las pasadas de auditoría sobre el estado del proyecto para la primera entrega.

## Versiones (pasadas independientes)

| Versión | Tipo | Reporte principal |
|---|---|---|
| **V1** | Dictamen forense original | [`V1/meta/TODO_1eraEntrega.md`](V1/meta/TODO_1eraEntrega.md) |
| **V2** | Re-auditoría overseer | [`V2/TODO_1eraEntrega.md`](V2/TODO_1eraEntrega.md) |
| **V3** | Re-auditoría + análisis dinámico | [`V3/TODO_1eraEntrega.md`](V3/TODO_1eraEntrega.md) |
| **corrector-runs** | Pasadas de `/corrector-eyes` por fecha | [`corrector-runs/`](corrector-runs/) |

## Pasadas de `/corrector-eyes`

| Fecha | Hallazgos | Reporte |
|---|---|---|
| **2026-05-03** | 21 graves · 40 código · 53 advertencias (114 total) | [`corrector-runs/2026-05-03/consolidated.md`](corrector-runs/2026-05-03/consolidated.md) |

## Documentos de contexto

- [`directives.md`](directives.md) — directivas del corrector para la 1era entrega (qué evalúa).

## Estructura por versión

```
V1/
├── critica/        ← 6 hallazgos críticos (IDOR, Open Redirect, CSRF, ...)
├── alta/           ← 9 hallazgos altos (lógica en controllers, XSS en JS, ...)
├── media-baja/     ← 19 hallazgos medios/bajos
└── meta/           ← TODO global, RESUMEN_FIXES, análisis de warnings

V2/
├── TODO_1eraEntrega.md
└── CHANGELOG.md

V3/
├── TODO_1eraEntrega.md
├── critica/  alta/  dynamic/

corrector-runs/<YYYY-MM-DD>/
├── README.md
├── consolidated.md
└── by-layer/
    ├── models.md
    ├── persistence.md
    ├── services.md
    ├── webapp-backend.md
    └── webapp-frontend.md
```

## Diferencias entre formatos

| | DICTAMEN (V1-V3) | corrector-runs |
|---|---|---|
| Severidades | CRÍTICA / ALTA / MEDIA / BAJA | 🔴 GRAVES / 🟠 CÓDIGO / 🟡 ADVERTENCIAS |
| IDs | `S1`, `L2`, `M3`, ... | sin IDs (ordinales por capa) |
| Detalle | Plan completo por hallazgo | Resumen + cita de fuente |
| Cuándo | Pre-entrega exhaustiva | Stress-test rápido / chequeo recurrente |
| Formato | Ver [`../AUDIT_GUIDE.md`](../AUDIT_GUIDE.md) | Skill `/corrector-eyes` |
