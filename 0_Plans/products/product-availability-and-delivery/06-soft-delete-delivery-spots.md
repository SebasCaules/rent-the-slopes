# 06 — Soft delete de delivery spots + unicidad por producto

> **Este plan fue dividido en sub-planes más chicos.** Ver la carpeta
> [`soft-delete/`](soft-delete/00-index.md).

El contenido (objetivo, decisión `id` subrogado, estrategia *insertar-siempre* + unicidad
en el form, algoritmo de reconcile, riesgos) vive ahora en el índice maestro
[`soft-delete/00-index.md`](soft-delete/00-index.md), y cada fase es un sub-plan implementable:

| # | Sub-plan |
|---|----------|
| 1 | [soft-delete/01-schema-active-column.md](soft-delete/01-schema-active-column.md) — V42: columna `active` (aditivo, sin `UNIQUE`) |
| 2 | [soft-delete/02-model.md](soft-delete/02-model.md) — `ProductDeliverySpot` + `Product` (`@Transient`) |
| 3 | [soft-delete/03-persistence-dao.md](soft-delete/03-persistence-dao.md) — `ProductDeliverySpotDao` + tests (sin migración, sin `UNIQUE`) |
| 4 | [soft-delete/04-service.md](soft-delete/04-service.md) — `ProductDeliverySpotService` reconcile insertar-siempre + integración |
| 5 | [soft-delete/05-form-validation.md](soft-delete/05-form-validation.md) — `@UniqueDeliverySpots` (única garantía de unicidad) + i18n |
| 6 | [soft-delete/06-controller-views.md](soft-delete/06-controller-views.md) — verificación wiring |
