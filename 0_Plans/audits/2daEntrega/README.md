# 2da Entrega — Auditorías

Estado de la auditoría de la 2da entrega de **Rent The Slopes**.

## Empezá por acá

**→ [`ESTADO.md`](ESTADO.md)** — el audit general: todos los hallazgos **pendientes** (3 altos · 34 medios · 13 bajos) + registro de los 15 cerrados. Es la fuente única del estado.

## Estructura

```
2daEntrega/
├── README.md         ← este archivo
├── ESTADO.md         ← AUDIT GENERAL — qué falta y qué se cerró (fuente única)
├── plans/            ← planes paso-a-paso de fixes pendientes que tienen plan propio
│   └── plan_A14_product-images-ownership.md
└── archive/          ← histórico (dictámenes de las 4 pasadas V1–V4)
    ├── V1_TODO_2daEntrega.md … V4_TODO_2daEntrega.md   ← dictámenes forenses por pasada
    ├── V2_reverificacion-vs-codigo-actual.md           ← re-verificación V2 vs código
    ├── V3_inventario.md                                ← inventario V3
    └── plans-closed/                                   ← planes de fixes ya cerrados (prefijo de versión)
```

## Notas

- Las 4 pasadas de auditoría (V1–V4) fueron **colapsadas** en una sola fuente viva (`ESTADO.md`). Los dictámenes originales viven en `archive/` y conservan el detalle forense por hallazgo (vector de ataque, código, justificación).
- Los `raw-agent-outputs/` (dumps intermedios de los agentes auditores de cada pasada) se eliminaron por ruido. Son recuperables desde el historial de git si hicieran falta.
- Convención de IDs y severidades: ver [`../AUDIT_GUIDE.md`](../AUDIT_GUIDE.md).
