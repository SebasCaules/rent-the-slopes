# 0_Plans/ — Mapa de planes y auditorías

Carpeta canónica de **planes de implementación** y **auditorías** del proyecto Rent The Slopes (PAW 2026A-10).

## Cómo encontrar un plan

| Querés... | Mirá... |
|---|---|
| Todo el catálogo plano con descripciones | [`CATALOG.md`](CATALOG.md) |
| Planes por feature/tópico | Las topic folders (`auth/`, `prices/`, ...) |
| Auditorías de entrega o devoluciones del corrector | [`audits/`](audits/README.md) |
| La última pasada de `/corrector-eyes` | [`audits/1eraEntrega/corrector-runs/2026-05-03/`](audits/1eraEntrega/corrector-runs/2026-05-03/README.md) |

## Estructura

```
0_Plans/
├── README.md                          ← este archivo
├── CATALOG.md                         ← índice plano de TODOS los planes
├── plan_error-handling-refactor.md    ← refactor cross-capa (orphan)
│
├── auth/                              ← autenticación, roles
├── prices/                            ← precios, fluctuating prices
├── products/                          ← productos, imágenes, catálogo
├── rents/                             ← reservas, dashboard
├── reviews/                           ← reseñas
├── users/                             ← perfil, favoritos, paginación
├── ui-ux/                             ← UI/UX, dark mode, currency
├── tests/                             ← persistence + services tests
└── audits/                            ← dictámenes forenses + corrector-eyes
```

## Convenciones de naming

| Patrón | Tipo |
|---|---|
| `plan_<nombre>.md` | Plan de feature/refactor |
| `fix-<nombre>.md` | Bug fix post-implementación |
| `prompt_<nombre>.md` | Prompt reutilizable |
| `<NOMBRE_MAYUS>.md` | Documentación canónica |

## Reglas (de `CLAUDE.md` / `docs/guidelines.md`)

> **All implementation plans must be saved to `0_Plans/` in the project root before starting any feature work.** Use a descriptive filename. Never start implementing without a saved plan.
