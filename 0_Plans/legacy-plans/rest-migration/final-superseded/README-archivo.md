# Archivo — docs de `rest-migration/final/` absorbidos por el PLAN MAESTRO

> Archivados el **2026-07-26**, al consolidar los 12 documentos de `0_Plans/rest-migration/` en
> [`PLAN_MAESTRO.md`](../../../rest-migration/PLAN_MAESTRO.md).
> **No se actualizan más.** Se conservan por trazabilidad y para la defensa.

| Archivo | Qué era | Por qué se archivó | Dónde vive ahora |
|---|---|---|---|
| [`README.md`](README.md) | Índice del set `final/`: los 7+2 docs con su rol, el orden de trabajo (ejecutor entra por `05`; backend y SPA en olas espejo), el corte mínimo (olas 0–3) y las decisiones de trabajo | Su función es exactamente la del plan maestro. Además arrastraba 3 afirmaciones desactualizadas: "rollout en 5 olas" (son 4), "~96 endpoints" sin la aclaración de que colapsan en 76 URNs, y la fix-list `03 §8` descrita como "no aplicada" cuando G-08 ya la había triageado | `PLAN_MAESTRO.md` §16 (mapa de docs) y §0 (orden de trabajo) |
| [`EXEC_STATE.md`](EXEC_STATE.md) | Estado vivo del pipeline: una fila por paso del runbook (`TODO`/`DOING`/`DONE`/`BLOCKED` + commit), los 9 gaps de Fase 0 y las decisiones `N0-1..N0-10` | El estado pasó a ser los **checkboxes del plan maestro**: un solo registro que actualizar. Mantener los dos garantizaba drift (de hecho ya tenía dos cardinalidades de tests distintas dentro del mismo archivo) | `PLAN_MAESTRO.md` §14 (histórico tildado con commits) y §15 (decisiones N0) |
| [`02-react-spa.md`](02-react-spa.md) | Teoría del andamiaje SPA en fases A–I (build, cliente API, auth, routing, pantallas, i18n, cache, tests) | Ya estaba degradado a "referencia conceptual" (gap G-04, 2026-07-25) porque `05` lo supera paso por paso. Es 100 % redundante con `05`/`00`/`04` y tiene 4 puntos stale: `base` de Vite fija (contra `D-27`), `/locations/request` en otra ola, storage de tokens semi-abierto, y su tabla de pantallas no cubre los pasos `FIN` | Lo único no duplicado es su bloque **"Stack"** (por qué React+Vite y no NextJS: el server de la cátedra solo tiene Tomcat) — recogido en `PLAN_MAESTRO.md` §17 como material de defensa |

## Advertencia de lectura

Los tres describen el estado del proyecto al **2026-07-25**. Contra el código real del 2026-07-26 tienen
al menos estas discrepancias, todas ya saldadas en el maestro (§18):

- La rama de trabajo **`rest-migration` no existe**: se pusheó como `github/main`. Todo el trabajo está en `main`.
- Los tests del frontend son **1058 en 122 archivos**, no 996/119 ni 993/119.
- `frontend.node.version` es **v22.12.0**, no v20.11.0.
- El paso `S-B.4b` está hecho (`70029e40`) aunque no tenga fila en la tabla de `EXEC_STATE.md`.

Para cualquier decisión, usar [`PLAN_MAESTRO.md`](../../../rest-migration/PLAN_MAESTRO.md).
