# [A1] `searchCatalog` corrompe `totalCount` con filtro de fechas (filtrado en Java post-paginación) — ALTA

> Auditor: General Audit V5. Severidad: **ALTA** (Paginación / Layering). Tiempo estimado: 2–3 h.
> Dependencias: ninguna (toca `ProductServiceImpl` + `ProductJpaDao`).

---

## 1. ANÁLISIS DE FALLA

Cuando el catálogo recibe un rango de fechas (`dateFrom`/`dateTo`), `ProductServiceImpl.searchCatalog` pagina en SQL y **después**, en Java, excluye de la página los productos que no tienen precio para ese rango (`catch NoPriceForRentRangeException`, `excluded++`), devolviendo `totalCount = partialPage.getTotalCount() - excluded`.

Dos fallas encadenadas:

1. **`totalCount` mezcla escalas.** `partialPage.getTotalCount()` es el total **global** (todas las páginas); `excluded` cuenta solo las exclusiones de **la página actual**. Restar uno del otro da un total que no corresponde a ninguna realidad: `totalPages` mal calculado, el contador de resultados miente, y páginas intermedias pueden quedar con menos items de los esperados o vacías. Es exactamente la clase de bug de paginación que la cátedra marca ("cambiar un filtro deja al usuario en una página vacía").

2. **Filtrado en memoria post-paginación.** La condición "tiene precio para `[from,to]`" se evalúa en Java sobre la página ya traída, no en el `WHERE`. `docs/pagination-and-search.md` lo prohíbe explícitamente ("Listing all records and filtering in Java instead of in SQL").

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:686-703`:
```java
int excluded = 0;
for (final Product p : partialPage.getContent()) {
    final List<Price> prices = overlappingByProduct.getOrDefault(p.getId(), Collections.emptyList());
    try {
        final RentPriceResult rentTotal = computeRentPriceFromPrices(p.getId(), dateFrom, dateTo, prices);
        items.add(new CatalogItem(rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), null), rentTotal));
    } catch (final NoPriceForRentRangeException e) {
        LOGGER.warn("Excluding product from catalog: no price for range productId={} ...", p.getId(), ...);
        excluded++;
    }
}
return new Page<>(items, partialPage.getPageNumber(), partialPage.getPageSize(),
        partialPage.getTotalCount() - excluded);
```

`ProductJpaDao` ya construye el `WHERE` dinámico en `buildWhereClause` y pagina con el modelo 1+1 (query de IDs + `JOIN FETCH`). El predicado de disponibilidad de precio por rango debe sumarse ahí.

## 3. OBJETIVOS DE INTERVENCIÓN

- `ProductJpaDao.buildWhereClause` / query de IDs — agregar el predicado "existe un `Price` que cubre `[dateFrom,dateTo]`" como subquery correlacionado (`EXISTS (SELECT 1 FROM Price pr WHERE pr.product = p AND pr.priceFrom <= :dateTo AND (pr.priceTo IS NULL OR pr.priceTo >= :dateFrom))`), solo cuando hay rango de fechas.
- `ProductServiceImpl.searchCatalog` — al venir la página ya filtrada de SQL, calcular el total del rango con el mismo `WHERE` (el `COUNT` ya lo refleja); eliminar el loop de exclusión y la resta `- excluded`.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Predicado de precio-por-rango en SQL

`ProductJpaDao` — agregar al `WHERE` (solo si `dateFrom != null && dateTo != null`) el `EXISTS` correlacionado sobre `prices`, y pasar `dateFrom`/`dateTo` como parámetros tanto en la query de IDs como en el `COUNT`.

### Paso 4.2 — Simplificar el service

`ProductServiceImpl.searchCatalog`
ANTES: loop con `try/catch` + `excluded` + `getTotalCount() - excluded`.
DESPUÉS: construir `items` directo de `partialPage.getContent()` (ya filtrada en SQL), computar el `rentTotal` por producto, y devolver `new Page<>(items, pageNumber, pageSize, partialPage.getTotalCount())` (el count ya es el correcto del `WHERE`).

> Nota: `computeRentPriceFromPrices` ya no debería tirar `NoPriceForRentRangeException` para los productos de la página, porque el `EXISTS` garantizó que tienen precio en el rango. Si por seguridad se mantiene el `try/catch`, NO restar del total.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
mvn -q -pl persistence -am test    # tests de ProductJpaDao (paginación con rango)
mvn -q -pl services -am test
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Catálogo con rango de fechas donde N productos no tienen precio en el rango | `totalCount` global − excluidos de pág. 1; páginas inconsistentes | `totalCount` = productos con precio en el rango; páginas consistentes |
| 2 | Ir a la última página con rango activo | puede quedar vacía | items correctos |

### 5.3 Tests a agregar (persistencia — `ProductJpaDaoTest`)
- Escenarios de paginación con rango de fechas (los 8 del template `docs/testing.md §Pagination Tests`), asertando `totalCount` y `content` IDs exactos: productos sin precio en el rango **no** cuentan ni en `totalCount` ni en la página.

## 6. RIESGOS Y EDGE CASES

- El `EXISTS` debe respetar la semántica de precios fluctuantes (`price_to` nullable = vigente; ver `prices/plan_replace-is-special-with-nullable-price-to.md`). Reusar la condición de solape ya usada en `findOverlappingPricesByProductIds`.
- Mantener el orden (`CatalogOrderBy`) y el resto del `WHERE` (status ACTIVE, provider.enabled, filtros) intactos.
- El sort `TOTAL_PRICE` con fechas (si está activo) depende del precio del rango: verificar que sigue funcionando con el nuevo `WHERE`.

## 7. DEFINICIÓN DE HECHO

- [ ] Predicado de precio-por-rango en el `WHERE` de `ProductJpaDao` (IDs + COUNT).
- [ ] `searchCatalog` sin loop de exclusión ni resta `- excluded`; `totalCount` = count del SQL.
- [ ] Tests de paginación con rango (8 escenarios) con `totalCount` + content IDs exactos.
- [ ] `mvn clean test` pasa.
