# [A15/A17] Controllers no clampean `page > totalPages` — ALTA

> Severidad: **ALTA**. Tiempo: 30 min.

## Problema

`CatalogController:99,124` permite `page=999` y muestra empty state aunque haya productos. Idéntico patrón en `HistoryController`.

`docs/pagination-and-search.md` §"Query parameter validation (GET)" exige:
> *"Page out of range → clamp to nearest valid page (1 or `totalPages`)."*

V1 marcó este patrón para `CatalogController` y sigue abierto. `HistoryController` heredó el mismo bug.

## Fix

```java
// CatalogController
final int totalPages = productService.getPageCount(criteria);
if (page < 1) page = 1;
if (totalPages > 0 && page > totalPages) {
    page = totalPages;
    // opcional: redirect a la URL canónica
    return new ModelAndView("redirect:/catalog?...&page=" + totalPages);
}
```

`HistoryController` análogo.

## Archivos afectados

- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:99,124`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java`

## Verificación

| Acción | Pre-fix | Post-fix |
|---|---|---|
| `GET /catalog?page=999` con 12 productos (1 página) | empty state | redirect a `page=1` o renderea `page=1` |
| `GET /catalog?page=-1` | 500 / vacío | redirect a `page=1` |
| `GET /catalog?page=abc` | 400 / 500 | redirect a `page=1` |

## Justificación

- `docs/pagination-and-search.md` §"Query parameter validation (GET)"
- `docs/anti-patterns.md` §"`pag=-1` returns 500 (no clamp)"
- `wiki/concepts/pagination-search-filters.md`
