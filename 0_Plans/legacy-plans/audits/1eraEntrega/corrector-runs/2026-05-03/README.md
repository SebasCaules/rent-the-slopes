# Corrector-eyes — 2026-05-03

> Pasada de la skill `/corrector-eyes` ejecutada en **5 sub-agentes paralelos** (uno por capa de la app).
> Modo: **TP1** (sin reglas específicas de Sprint 2).
> Fuentes consultadas: wiki `PAW_Obsidian/`, `PAW_Directives.md`, `docs/*.md`.

## Reporte principal

📄 [`consolidated.md`](consolidated.md) — totales por capa, top 10 a arreglar YA, estimación de descuento.

## Reportes por capa

| Capa | 🔴 GRAVES | 🟠 CÓDIGO | 🟡 ADV | Total | Reporte |
|---|:-:|:-:|:-:|:-:|---|
| models | 3 | 5 | 5 | 13 | [`by-layer/models.md`](by-layer/models.md) |
| persistence | 1 | 3 | 15 | 19 | [`by-layer/persistence.md`](by-layer/persistence.md) |
| services | 5 | 8 | 9 | 22 | [`by-layer/services.md`](by-layer/services.md) |
| webapp · backend | 8 | 12 | 15 | 35 | [`by-layer/webapp-backend.md`](by-layer/webapp-backend.md) |
| webapp · frontend | 4 | 12 | 9 | 25 | [`by-layer/webapp-frontend.md`](by-layer/webapp-frontend.md) |
| **TOTAL** | **21** | **40** | **53** | **114** | |

## Top 5 prioritarios (extracto de `consolidated.md`)

1. **Rotar y sacar la app-password de Gmail del repo** — `application.properties:15-17`. Riesgo real.
2. **`rememberme.key` débil + commiteada** — generar 32+ bytes random.
3. **Borrar `webapp/src/main/webapp/controller/ProductController.java`** — basura del WAR.
4. **Llenar `messages_es.properties`** — está vacío; todo el ES vive en el default.
5. **Ownership delegado al controller en `RentServiceImpl`** — agregar `userId` a las mutaciones.

## Estimación de descuento

| Estado | Descuento estimado sobre 10 |
|---|---|
| Si entregás así | **~3-5 pts** |
| Arreglando los 10 del Top 10 | **~1-2 pts** |
| Arreglando todos los GRAVES + CÓDIGO | **<1 pt (entrega limpia)** |
