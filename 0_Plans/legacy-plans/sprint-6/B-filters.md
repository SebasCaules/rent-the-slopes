# Feature B — Filters (Sprint 5)

> Plan de planificación (overseer). **No** modifica `src/`. Rutas siempre absolutas en el repo.
> Endpoint único afectado: `GET /catalog` (`CatalogController`). Todo es **query param**, paginación **siempre en URL**, validación GET **a mano** en el controller (no `@Valid` salvo el form de fechas ya existente). Lógica de negocio (precio efectivo, normalización a USD, agregación de rating) **en el service/DAO**, nunca en JSP/controller.

## Resumen de stories

| ID | Título | Pts | Capas que toca | Estado actual |
|---|---|---|---|---|
| PAW20-221 | Prefill de fechas seleccionadas al navegar el catálogo | 5 | webapp (controller + JSP) | **Casi completo** — solo falta verificación/edge |
| PAW20-212 | Ordenar productos por rating | 3 | models (enum) → DAO → service → controller → JSP → i18n | Nuevo. **Depende de Feature F** (agregación rating) |
| PAW20-211 | Filtrar por rating mínimo | 5 | models (criteria) → DAO → service → controller → JSP → i18n | Nuevo. **Depende de Feature F** (agregación rating) |
| PAW20-206 | Ordenar por precio total al filtrar por fechas | 13 | models (enum existe) → DAO → service → controller → JSP → i18n | **Parcial** — enum `TOTAL_PRICE` existe pero el DAO lo ignora |
| PAW20-21 | Filtrar el catálogo por rango de precio | 3 | models (criteria) → DAO → service → controller → JSP → i18n | Nuevo |

### Hallazgo central de la exploración

El filtro de **rango de fechas** (`dateFrom`/`dateTo`) ya está **completamente implementado** end-to-end (criteria, `CatalogDateRangeForm`, controller, `NOT EXISTS blocks` en SQL, calendario en JSP, pill, total por card). Esto resuelve casi todo PAW20-221 y la *base* de PAW20-206 (cálculo de total por producto), pero el **sort por total NO funciona**: el valor `CatalogOrderBy.TOTAL_PRICE` existe pero `ProductJpaDao.buildOrderClause` no tiene `case TOTAL_PRICE` → cae en `default` y ordena por `p.title`.

Archivos reales clave verificados:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java`
- `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java` (3 constructores, `PAGE_SIZE = 12`)
- `models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java` (`TITLE, CONDITION, PRICE, TOTAL_PRICE`)
- `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java` (`searchCatalog`, líneas 558-618)
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java` (`findByCriteria` 260-286, `buildOrderClause` 320-344, `buildWhereClause` 346-389, `EFFECTIVE_PRICE_JOIN` 35-39, `buildPriceJoinIfNeeded` 314-318)
- `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp` (filter form, sort dropdown, cards, pagination params)
- `webapp/src/main/webapp/WEB-INF/tags/{filter-section,filter-checkbox,product-card,calendar,dropdown,search-bar}.tag`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/CatalogItem.java`
- `service-contracts/.../ReviewService.java` (`Optional<Double> getAverageRating(Long productId)` — **single product, sin batch**)
- `persistence-contracts/.../ReviewDao.java` (`findAverageRatingByProductId(Long)` — **single product, sin batch**)
- Schema: `exchange_rates` (from/to/rate), `prices` (price_from/price_to/inserted_at/amount/currency), `blocks` (block_from/to/product_id), `reviews` (rent_id/rating SMALLINT 1-5). Última migración: `V35`. **Próxima sería V36.**

### Orden de implementación recomendado (por riesgo y dependencias)

1. **PAW20-221** (verificación + cierre — barato, casi hecho).
2. **PAW20-206** (sort TOTAL_PRICE en SQL — sin dependencia externa; reusa toda la infra de fechas ya existente).
3. **PAW20-21** (price range — sin dependencia externa).
4. **PAW20-212 / PAW20-211** (rating — ⚠️ **bloqueadas por Feature F**: necesitan la agregación batch de rating promedio por producto).

---

## PAW20-221 (5 pts) — "As a renter I want my selected rental dates to remain prefilled when navigating the catalog"

### Análisis

**Ya implementado** (verificado en código):
- `CatalogDateRangeForm` (`webapp/.../form/CatalogDateRangeForm.java`) con `@FutureOrPresentDate` + `@ValidDateRange` + `@DateTimeFormat(ISO.DATE)`.
- `CatalogController.catalog` recibe el form `@Valid`, normaliza (ambos seteados o ninguno; si solo uno → descarta el filtro silenciosamente; si `BindingResult` tiene errores → descarta y loggea WARN, expone `dateRangeErrors` al modelo).
- `CatalogCriteria` lleva `dateFrom`/`dateTo`; se exponen como `${criteria.dateFrom}` / `${criteria.dateTo}`.
- `catalog.jsp` ya **prefiltra** el calendario con `startValue="${criteria.dateFrom}" endValue="${criteria.dateTo}"` (líneas 74-79), arma la **pill** del rango, y la **paginación** preserva `dateFrom`/`dateTo` vía `<c:param>` (líneas 290-295).
- El plan previo [`0_Plans/products/plan_catalog-date-range-filter.md`](../products/plan_catalog-date-range-filter.md) cubre todo esto (pasos 1-8).

**Lo que falta / a verificar para cerrar la story** (la story es estrictamente "que las fechas queden prefilled al navegar"):
1. **Búsqueda (`search-bar`) NO preserva las fechas.** En `catalog.jsp` (líneas ~165-188) la barra de búsqueda inyecta hidden inputs para location/category/gender/condition/currency/size, **pero no para `dateFrom`/`dateTo`**. ⇒ Si el usuario tiene un rango activo y escribe en el buscador, **pierde las fechas**. Esto es exactamente el bug que la story pide evitar (y un anti-patrón explícito de `docs/pagination-and-search.md`: "Filter form deletes the search query when submitted" — aquí es la búsqueda la que borra el filtro de fechas).
2. **El sort dropdown** se submitea con el form de filtros (hidden `orderBy`/`direction`), que **sí** incluye el calendario, así que ahí las fechas se preservan. Verificar igual.
3. Confirmar que al **cambiar una fecha** la página resetea a 1 (regla de estado: cambiar filtro → page=1). Hoy el JS hace `form.submit()` del filter-form que **no** incluye `page` → Spring usa `defaultValue="1"`. OK, pero **dejarlo documentado/verificado**.

### Alternativas

- **A (RECOMENDADA, conservadora):** En el `<paw:search-bar>` de `catalog.jsp`, agregar dos `<c:if>` con `<input type="hidden" name="dateFrom"/>` y `name="dateTo"` (igual al patrón ya usado para los otros filtros). Cero cambios de backend. Cierra el único gap real.
- **B:** Mover toda la preservación de estado a un único `<form>` que englobe búsqueda + filtros + sort. Más limpio conceptualmente pero es un refactor grande del JSP fuera del alcance de 5 pts; riesgo de romper el calendario/JS existente. **Descartada.**
- **C:** Persistir el rango en sesión. Viola "paginación/estado siempre en la URL" (`docs/pagination-and-search.md`). **Descartada.**

### Archivos a tocar (alternativa A)

- `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp` — dentro de `<paw:search-bar>`: agregar `<c:if test="${not empty criteria.dateFrom}"><input type="hidden" name="dateFrom" value="${criteria.dateFrom}"/></c:if>` y análogo para `dateTo`.

### Modelo / schema / migración

Ninguno.

### i18n

Ninguna clave nueva (ya existen `filter.label.dateRange`, `catalog.dateRange.pill`, `catalog.day.singular/plural` en es/en/fr).

### Tests

- Sin tests automatizados nuevos (es un fix de plumbing en JSP; no hay lógica). Cubrir con **verificación manual**.

### Riesgos y dependencias

- Sin dependencias. Riesgo: bajo. Único cuidado: no duplicar el `dateFrom`/`dateTo` en formularios que ya los llevan (el filter-form ya los tiene vía calendario).

### Verificación manual

1. `GET /catalog` → seleccionar rango en el calendario → submit → URL con `dateFrom=...&dateTo=...`, calendario prefilled, pill visible.
2. Con rango activo, **escribir en el buscador** y enviar → la URL **conserva** `dateFrom`/`dateTo`, el calendario sigue prefilled. (Hoy esto falla — debe pasar tras el fix).
3. Con rango activo, cambiar de página → fechas preservadas.
4. Con rango activo, cambiar otro filtro → fechas preservadas, `page=1`.
5. Recargar (F5) cualquiera de esos estados → mismo estado (las fechas vienen de la URL).

### Estimación: **S** (solo si el resto del date-filter ya está mergeado; el grueso ya existe).

---

## PAW20-206 (13 pts) — "As a renter I want to sort products by total rental price when filtering by dates"

### Análisis

**Lo que ya existe:**
- `CatalogOrderBy.TOTAL_PRICE("total-price")` (enum, ya definido).
- El **cálculo del total por producto** ya ocurre en `ProductServiceImpl.searchCatalog` cuando el filtro de fechas está activo: `priceService.findOverlappingPricesByProductIds(ids, from, to)` + `computeRentPriceFromPrices(...)` → hidrata `CatalogItem.rentTotal` (líneas 598-617). La card ya muestra el total (`product-card.tag` atributos `rentTotal`/`rentDays`).
- Normalización a USD vía `exchange_rates` ya se usa para el sort por `PRICE` (`buildOrderClause` case PRICE: `pr.amount * COALESCE(er.rate, 1.0)`, con el join de `buildPriceJoinIfNeeded`).

**El gap real:** `buildOrderClause` (`ProductJpaDao.java:320-344`) **no tiene `case TOTAL_PRICE`** → ordena por título. Además `searchCatalog` ordena/pagina **siempre** vía `productDao.findByCriteria` (que pagina en SQL) y **luego** computa el total solo para los 12 IDs de la página → es **imposible** ordenar por total con la arquitectura actual, porque el total se calcula después de paginar. Para ordenar por total hay que computar el total **dentro** del query (o traer todos los matching y ordenar en memoria — prohibido por `docs/pagination-and-search.md`: "Listing all 1000 records and filtering in Java").

Existe un plan previo dedicado: [`0_Plans/products/plan_total-price-sort-sql.md`](../products/plan_total-price-sort-sql.md). **Está vigente y describe exactamente la solución correcta** (mover el cómputo del total + `ORDER BY` a SQL con un CTE que suma el precio efectivo por día del rango, normaliza a USD y pagina). **Verificación:** ese plan asume un `searchCatalogByTotalPrice` con sort en memoria que en el código actual **no existe** (el `searchCatalog` actual nunca ordena por total). Por lo tanto su sección "Antes (actual)" está desactualizada, pero su **"Después (target)" y las queries B1/B2 siguen siendo el approach correcto**. Este plan reconcilia: el target es el mismo, el punto de partida es "el sort no existe", no "el sort está en memoria".

### Por qué TOTAL_PRICE debe ir en SQL (y no en memoria)

El total de un alquiler = suma, por cada día del rango `[from, to]`, del precio efectivo de ese día (los precios fluctúan por rango — `prices.price_from`/`price_to`). Ordenar por eso requiere conocer el total de **todos** los productos matching antes de paginar. Hacerlo en Java implica traer todos los IDs + todos sus precios (N+1 y carga masiva → anti-patrón cátedra). En SQL es un CTE que recorre los días y suma.

### Alternativas

- **B1 — `generate_series` (PostgreSQL nativo).** Query corta y legible. **Problema:** `generate_series` no existe en HSQLDB → los tests de persistencia del método romperían (habría que `@Disabled`). Tradeoff: tests del DAO no corren en CI local (HSQLDB).
- **B2 — CTE recursivo `WITH RECURSIVE days(...)` (RECOMENDADA).** SQL estándar, soportado por HSQLDB 2.3.x y PostgreSQL. `INTERVAL '1' DAY`, `ROW_NUMBER() OVER (PARTITION BY ... ORDER BY ...)`, `CAST(? AS DATE)` son estándar y corren en ambos. ⇒ Los tests de persistencia (8 escenarios de paginación) corren sin cambios. **Recomendada** por paridad de tests, alineada con la recomendación del plan previo.
- **C — sort en memoria sobre todos los matching.** Prohibido por la cátedra. **Descartada.**

### Diseño recomendado (B2)

Nuevo método DAO que devuelve la **página ya ordenada por total normalizado a USD**, evitando recomputar el total en el service:

- DTO `TotalPriceSummary { long productId; BigDecimal total; Currency currency; }` en `persistence-contracts/.../dto/`.
- `ProductDao.findByCriteriaSortedByTotalPrice(CatalogCriteria) → Page<TotalPriceSummary>`.
- Impl en `ProductJpaDao`: CTE recursivo `days` × `JOIN prices` (precio efectivo por día con `ROW_NUMBER`), `SUM` por producto, `LEFT JOIN exchange_rates` para `usd_total`, `ORDER BY usd_total <dir>, product_id ASC`, `LIMIT/OFFSET`. Reusa `buildWhereClause(criteria, params)` para el WHERE (que **ya** incluye el `NOT EXISTS blocks` cuando hay fechas + status ACTIVE + provider enabled + location/category/gender/condition/currency/search). Query de count separada con el mismo CTE (`SELECT COUNT(*) FROM normalized`), o `COUNT(*) OVER ()` en una sola query (ver §Nota count del plan previo).

En `ProductServiceImpl.searchCatalog`, agregar una **rama** (simétrica a las dos actuales):

```
si dateFilterActive && orderBy == TOTAL_PRICE:
    summaryPage = productDao.findByCriteriaSortedByTotalPrice(normalized)   // Page<TotalPriceSummary>, paginado en SQL
    pageIds = summaryPage IDs
    products = productDao.findByIds(pageIds)             // 1+1: entidades
    imagesMap = productImageService.findByProductIds(pageIds)
    para cada id: CatalogItem(rebuild(product, images, null),
                              RentPriceResult(summary.total, summary.currency, emptyList()))
    return Page<CatalogItem>(items, ..., summaryPage.totalCount)
```

Sin `NoPriceForRentRangeException`: el CTE solo incluye productos con al menos un precio solapando el rango. Total y currency vienen del DAO (no se relanza `findOverlappingPricesByProductIds`).

### Controller — mapeo de estados inválidos

`CatalogController` debe evitar combinaciones inválidas (regla "filtro inválido → ignorar", sin 500):
- `orderBy == TOTAL_PRICE` **sin** filtro de fechas activo → reemplazar por `PRICE` (preservando `direction`). Si no, el usuario ve un sort "por total" que no tiene sentido sin rango.
- `orderBy == PRICE` **con** filtro de fechas activo → opcionalmente reemplazar por `TOTAL_PRICE` (decisión de UX — ver ❓). El plan previo lo hacía automático; el equipo debe confirmar si quiere ese swap automático o dejar ambas opciones visibles.

### JSP — sort dropdown

`SORT_OPTIONS` hoy es `private static final` (sin `total-price`). Dos opciones:
- **(RECOMENDADA)** Construir `sortOptions` **dinámicamente** en el controller según `dateFilterActive`: si activo, **agregar** (o reemplazar `price-*` por) `total-price-asc`/`total-price-desc`. Pasar el map al modelo (el JSP ya itera `${sortOptions}` en `<paw:dropdown>`). Sin tocar el JSP.
- Alternativa: dejar ambas siempre visibles y deshabilitar "Precio total" cuando no hay fechas (más ruido visual). Ver ❓.

### Archivos a tocar

- `models/.../enums/CatalogOrderBy.java` — ya tiene `TOTAL_PRICE`. **Sin cambios** (verificar `tryFromSlug` lo resuelve — sí, es genérico).
- `persistence-contracts/.../dto/TotalPriceSummary.java` — **nuevo**.
- `persistence-contracts/.../ProductDao.java` — `+ Page<TotalPriceSummary> findByCriteriaSortedByTotalPrice(CatalogCriteria)`.
- `persistence/.../ProductJpaDao.java` — impl B2 (CTE recursivo). Reusar `buildWhereClause`.
- `services/.../ProductServiceImpl.java` — rama TOTAL_PRICE en `searchCatalog`.
- `webapp/.../controller/CatalogController.java` — mapeo PRICE↔TOTAL_PRICE + `sortOptions` dinámico.
- `webapp/.../i18n/messages.properties` + `_en` + `_fr` — `catalog.sort.totalPrice.asc/.desc` (+ `_es` vacío hereda).
- Tests: `ProductJpaDaoTest`, `ProductServiceImplTest`.

### Modelo / schema / migración

Ninguno. **Sin Flyway, sin `schema.sql`.** (`exchange_rates`, `prices`, `blocks` ya existen.)

### i18n (nuevas claves — es default + en + fr)

| Clave | es (`messages.properties`) | en (`messages_en.properties`) | fr (`messages_fr.properties`) |
|---|---|---|---|
| `catalog.sort.totalPrice.asc` | Precio total (menor a mayor) | Total price (low to high) | Prix total (croissant) |
| `catalog.sort.totalPrice.desc` | Precio total (mayor a menor) | Total price (high to low) | Prix total (décroissant) |

`messages_es.properties` queda vacío (hereda del default) — convención del equipo.

### Tests (según `docs/testing.md`)

**Persistencia — `ProductJpaDaoTest` (HSQLDB + `populator.sql`, `PAGE_SIZE = 2`)**, los 8 escenarios de paginación para `findByCriteriaSortedByTotalPrice` + edge cases del total:
1. Primera página, sin filtros extra (solo fechas), sin matches → content vacío, totalCount 0.
2. Primera página, con matches → IDs ordenados ASC por total normalizado USD (declarar IDs esperados exactos).
3. Segunda página, total > PAGE_SIZE → slice restante.
4. Segunda página, total ≤ PAGE_SIZE → vacío.
5. Primera página con filtro (ej. `location`), sin matches → vacío.
6. Primera página con filtro, con matches → IDs filtrados ordenados.
7. Segunda página con filtro, total filtrado > PAGE_SIZE → resto.
8. Segunda página con filtro, total filtrado ≤ PAGE_SIZE → vacío.
9. `direction = DESC` invierte el orden (IDs exactos).
10. Producto con `block` solapando el rango → excluido (reusa el `NOT EXISTS` ya testeado).
11. Productos en monedas distintas (ARS vs USD) → el orden lo determina el **total normalizado a USD** (no el nominal). Requiere fixtures de `prices` en ≥2 monedas + `exchange_rates` (ya en populator/schema).

Asserts: metadata completa (`pageNumber`, `pageSize`, `totalCount`) + `getContent()` IDs en orden exacto (`docs/testing.md` §Pagination). Si `populator.sql` no cubre el escenario multi-moneda, agregar fixtures mínimos (todo producto con su default price — invariante).

**Servicio — `ProductServiceImplTest` (Mockito, sin `verify`/`spy`)**:
- `testSearchCatalogWhenOrderByTotalPriceAndDateFilterReturnsItemsWithTotalFromDao` — mock `findByCriteriaSortedByTotalPrice` → `Page<TotalPriceSummary>`; mock `findByIds` + `findByProductIds`; assert que cada `CatalogItem.rentTotal` trae el `total`/`currency` del summary y el orden se preserva.
- `testSearchCatalogWhenOrderByTotalPriceAndNoMatchesReturnsEmptyPage`.
- `testSearchCatalogWhenOrderByTotalPriceWithoutDateFilterDoesNotUseTotalPricePath` — sin fechas, no se invoca el path de total (assert sobre el contenido devuelto, no `verify`).

**Controller** — no se testea (orquestación). El mapeo PRICE↔TOTAL_PRICE es trivial pero, si se quiere cobertura, podría extraerse a un método puro en el service y testearse ahí (ver ❓).

### Riesgos y dependencias

- Sin dependencia con otras features.
- **Riesgo medio:** complejidad del CTE en HSQLDB. Mitigado eligiendo B2 (SQL estándar). Validar `WITH RECURSIVE` + `ROW_NUMBER() OVER` + `INTERVAL` en HSQLDB 2.3.1 al implementar (el plan previo afirma compatibilidad).
- **Riesgo bajo:** precedencia `OR`/`AND` en el WHERE reusado — `buildWhereClause` ya envuelve el bloque de categorías en `(...)`; revisar que al inyectarlo dentro del CTE no haya ambigüedad (anti-patrón TP2: precedencia sin paréntesis).
- N+1: el patrón 1+1 (IDs paginados → `findByIds` con `JOIN FETCH`) ya está en `loadProducts`; reusarlo.

### Verificación manual

1. Aplicar rango de fechas → el dropdown muestra "Precio total ↑/↓".
2. Ordenar por total ASC → productos ordenados por costo real del viaje (normalizado USD entre monedas).
3. DESC → orden invertido.
4. Paginar → orden y fechas preservados; `page=2` trae el slice correcto.
5. Quitar fechas → el sort vuelve a "Precio por día" (o se deshabilita "Precio total", según decisión de UX).
6. URL manual `?orderBy=total-price` sin fechas → no 500, cae a `PRICE`.
7. Logs sin `ERROR`. Con `-Dar.edu.itba.log.level=DEBUG` confirmar: 1 query CTE (data) + 1 count + `findByIds` + images. Sin N+1.

### Estimación: **L** (CTE + rama service + dropdown dinámico + 11 tests DAO).

---

## PAW20-21 (3 pts) — "As a renter I want to filter the catalog items by price range"

### Análisis

Filtrar por **precio efectivo por día** (el precio "actual" que ya muestra la card cuando no hay filtro de fechas — el `EFFECTIVE_PRICE_JOIN` alias `pr` ya está en `findByCriteria`). El usuario ingresa `priceMin` y/o `priceMax`. Como el catálogo mezcla monedas, hay que decidir **en qué moneda compara** el usuario (ver ❓): lo natural y consistente con el sort por PRICE es **normalizar a USD** (igual que `buildOrderClause` PRICE). Pero un usuario que piensa "menos de $5000 ARS" espera filtrar en ARS. Recomendación conservadora abajo.

`CatalogCriteria` no tiene campos de precio. Hay que agregar `priceMin`/`priceMax` (BigDecimal nullable).

### Alternativas (semántica del rango)

- **A (RECOMENDADA) — rango en USD normalizado.** Coherente con el sort por PRICE (ya normaliza a USD). El front muestra el rango "en USD" (o etiqueta neutra). Una sola comparación: `pr.amount * COALESCE(er.rate,1.0) BETWEEN ? AND ?`. Reusa el `LEFT JOIN exchange_rates er` que hoy solo se agrega para sort PRICE → habría que agregarlo también cuando hay filtro de precio. Simple, sin ambigüedad multi-moneda.
- **B — rango en la moneda nominal del producto** (`pr.amount BETWEEN ? AND ?`, sin normalizar). Más intuitivo si se combina con el filtro de moneda (`currency`), pero confuso si hay varias monedas en el listado (mezcla peras y manzanas). Útil solo si la UI fuerza elegir una moneda primero.
- **C — slider/inputs con conversión en JS.** Lógica de negocio en JS → prohibido. **Descartada.**

**Recomendada: A.** Si el equipo prefiere intuición monetaria, B condicionado a un `currency` seleccionado (ver ❓).

### Validación (GET, a mano en el controller)

- `priceMin`/`priceMax` como `@RequestParam(required=false) BigDecimal` (o String + parse defensivo para no 500 con basura — preferible String→parse, devolviendo `null` si no parsea, igual que los slugs).
- Reglas de clamp/ignore (sin 500): negativos → ignorar ese bound; `min > max` → swap o ignorar ambos (recomendado: ignorar ambos, consistente con `normalizeDateFilter`); no numérico → ignorar.
- Solo `min` o solo `max` → válido (rango abierto por un lado).

### Archivos a tocar

- `models/.../CatalogCriteria.java` — `+ BigDecimal priceMin, BigDecimal priceMax` en los **constructores existentes** (no agregar overloads nuevos sin necesidad) + getters. ⚠️ **Romperá todos los call sites de `new CatalogCriteria(...)`** (controller + ~30 usos en `ProductJpaDaoTest` y `ProductServiceImplTest`). Hay que actualizar todos pasando `null, null` en las nuevas posiciones. **Tarea mecánica pero amplia** — `grep -rn "new CatalogCriteria("`.
- `persistence/.../ProductJpaDao.java` — en `buildWhereClause`: si `priceMin != null` / `priceMax != null`, agregar condición sobre `pr.amount * COALESCE(er.rate,1.0)` (alternativa A). Asegurar el `LEFT JOIN exchange_rates er` también para el count (`buildPricesJoinForCount`) y el data query cuando hay filtro de precio (hoy ese join solo se agrega para sort PRICE).
- `services/.../ProductServiceImpl.java` — propagar `priceMin`/`priceMax` al construir el `normalized` criteria en `searchCatalog`. Sin lógica nueva (la normalización vive en el DAO/SQL).
- `webapp/.../controller/CatalogController.java` — recibir+validar `priceMin`/`priceMax`, ponerlos en el criteria, y **preservarlos** en search-bar hidden inputs + pagination `<c:param>` (igual que los demás filtros).
- `webapp/.../views/catalog/catalog.jsp` — nueva `<paw:filter-section title="${filterLabelPriceRange}" sectionId="priceRange" expanded="${not empty criteria.priceMin or not empty criteria.priceMax}">` con dos `<input type="number" name="priceMin">` / `name="priceMax"` (no checkbox; el form se submitea on change/blur). Preservar en pagination params. Pill opcional de rango de precio.
- `webapp/.../i18n/` — claves nuevas (abajo).

### Modelo / schema / migración

Ninguno. Filtra sobre tablas existentes (`prices` + `exchange_rates`).

### i18n (es default + en + fr)

| Clave | es | en | fr |
|---|---|---|---|
| `filter.label.priceRange` | Rango de precio | Price range | Fourchette de prix |
| `filter.priceRange.min` | Mínimo | Min | Min |
| `filter.priceRange.max` | Máximo | Max | Max |
| `filter.priceRange.placeholder.min` | Desde | From | À partir de |
| `filter.priceRange.placeholder.max` | Hasta | To | Jusqu'à |

(Si se agrega pill: `catalog.priceRange.pill` con `{0}`/`{1}`.) `messages_es.properties` vacío hereda.

### Tests

**Persistencia — `ProductJpaDaoTest`** (read tests, datos de `populator.sql`, sin inserts en Arrange):
- `testFindByCriteriaWhenPriceMinFiltersOutCheaper` — solo productos con precio efectivo (USD-normalizado) ≥ min.
- `testFindByCriteriaWhenPriceMaxFiltersOutExpensive`.
- `testFindByCriteriaWhenPriceRangeBothBounds` — `min ≤ x ≤ max`.
- `testFindByCriteriaWhenPriceRangeMixedCurrenciesComparesNormalizedUsd` — un producto ARS y uno USD; el rango (en USD) incluye/excluye según el normalizado, no el nominal.
- Asserts: IDs exactos esperados (declarados en Arrange) + metadata.

**Servicio** — no hay lógica nueva (passthrough del criteria al DAO) → **no se testea** (regla `docs/testing.md`: si el service solo plumbea al DAO, testear el DAO). Si la validación/clamp de `min/max` se mueve a un helper del service (recomendable para testearla sin Spring), testear ese helper: swap/ignore, negativos, no-numérico.

**Controller** — verificación manual; clamp `pag=-1`/basura no debe 500.

### Riesgos y dependencias

- Sin dependencia externa.
- **Riesgo medio:** cambiar la firma de `CatalogCriteria` toca ~30 call sites de tests. Hacerlo junto con PAW20-211 (que también extiende criteria) para un solo barrido. **Coordinar el orden con PAW20-211** para no reescribir los mismos tests dos veces.
- Decisión de moneda (A vs B) impacta UX y mensajes — **resolver con el equipo antes de implementar** (ver ❓).

### Verificación manual

1. Ingresar `priceMin` → solo productos ≥ ese precio.
2. `priceMax` → solo ≤.
3. Ambos → rango.
4. Con monedas mezcladas → el rango compara normalizado a USD (verificar un ARS y un USD).
5. `priceMin > priceMax` / negativos / texto → no 500, filtro ignorado.
6. Combinar con location/category/search/page → todos preservados, `page=1` al cambiar el precio.

### Estimación: **M** (criteria + SQL + JSP + el barrido de call sites de tests).

---

## PAW20-212 (3 pts) — "As a renter I want to sort products by rating"

### ⚠️ DEPENDENCIA BLOQUEANTE — Feature F (PAW20-213)

PAW20-212 y PAW20-211 **requieren la agregación batch del rating promedio por producto** disponible en la capa de datos del catálogo. Hoy **solo existe** `ReviewDao.findAverageRatingByProductId(Long)` (1 producto) y `ReviewService.getAverageRating(Long)` — **no hay batch** (`findAverageRatingByProductIds(Collection<Long>)`) ni la columna/JOIN de rating en `findByCriteria`. Llamar al método single-product en un loop por cada card del catálogo es **N+1** (anti-patrón cátedra). La story PAW20-213 (Feature F: "avg rating en cards") es la que planifica esa agregación. **Este plan asume esa agregación como dependencia y NO la replanifica.** Lo que se decida en Feature F (un JOIN agregado en `findByCriteria` que devuelve el avg, o un batch `findAverageRatingByProductIds`) condiciona cómo se implementa el sort.

### Análisis

Ordenar por rating promedio. Para **ordenar en SQL** (obligatorio para paginar correctamente), la query de `findByCriteria` necesita un `LEFT JOIN`/subquery agregado sobre `reviews` que dé el avg por producto, y un `ORDER BY` por ese avg. Productos **sin reseñas** → avg `NULL`; decidir si van al final (recomendado: `NULLS LAST` o `COALESCE(avg, -1)` para ASC/`COALESCE(avg, 999)` según dirección) — ver ❓.

`reviews` se relaciona a `products` vía `rents` (`reviews.rent_id → rents.id → rents.product_id`). El avg por producto es `AVG(r.rating)` sobre `reviews r JOIN rents rt ON r.rent_id = rt.id WHERE rt.product_id = p.id`.

### Alternativas

- **A (RECOMENDADA) — `ORDER BY` con subquery/JOIN agregado en `findByCriteria`.** Agregar en `buildOrderClause` un `case RATING` que ordene por `(SELECT AVG(rating) FROM reviews r JOIN rents rt ON r.rent_id=rt.id WHERE rt.product_id=p.id)` con manejo de NULL. Es la misma forma que el sort por PRICE/CONDITION (todo en SQL, paginación intacta). **Recomendada.** Se apoya en la agregación que defina Feature F (idealmente Feature F ya agrega ese subquery/JOIN como columna; el sort solo lo referencia).
- **B — sort en memoria sobre la página.** No respeta el orden global (solo reordena 12). Inútil. **Descartada.**
- **C — campo `@Formula` en `Product` (avg rating derivado).** Patrón TP2 recomendado para contadores derivados; lo decide Feature F. Si Feature F lo implementa así, el sort puede ordenar por una columna derivada. **Depende de Feature F.**

### Archivos a tocar

- `models/.../enums/CatalogOrderBy.java` — `+ RATING("rating")`.
- `persistence/.../ProductJpaDao.java` — `buildOrderClause`: `case RATING` con el AVG agregado + NULL handling. (Si Feature F ya expone el avg como columna/derivado, referenciarlo en vez de duplicar el subquery — **single source of truth**.)
- `webapp/.../controller/CatalogController.java` — `SORT_OPTIONS` (estático o el dinámico de PAW20-206): `+ rating-asc`, `rating-desc`.
- `webapp/.../i18n/` — claves de sort (abajo).
- Tests: `ProductJpaDaoTest`.

### Modelo / schema / migración

Ninguno propio. (Cualquier columna/derivado de rating lo introduce Feature F.) ⚠️ **Coordinar:** si Feature F NO agrega la agregación, PAW20-212 está bloqueada.

### i18n (es + en + fr)

| Clave | es | en | fr |
|---|---|---|---|
| `catalog.sort.rating.asc` | Calificación (menor a mayor) | Rating (low to high) | Note (croissant) |
| `catalog.sort.rating.desc` | Calificación (mayor a menor) | Rating (high to low) | Note (décroissant) |

### Tests (`ProductJpaDaoTest`)

- `testFindByCriteriaWhenOrderByRatingDescReturnsHighestRatedFirst` — IDs exactos en orden por avg DESC.
- `testFindByCriteriaWhenOrderByRatingAscReturnsLowestFirst`.
- `testFindByCriteriaWhenOrderByRatingPlacesUnratedProductsLast` (o first, según decisión) — producto sin reseñas va donde corresponde.
- Requiere fixtures en `populator.sql`: productos con reseñas de distinto promedio (`reviews` colgando de `rents` completados). Si no existen, agregarlos (con sus `rents` y `reviews`). Coordinar con Feature F para no duplicar fixtures.
- 8 escenarios de paginación con `PAGE_SIZE = 2` si el método se cubre como paginado.

**Servicio** — passthrough del orderBy → no se testea (lógica vive en SQL).

### Riesgos y dependencias

- ⚠️ **Bloqueada por Feature F (PAW20-213).** Si Feature F no entrega la agregación, no avanzar; o coordinar para implementar la agregación una sola vez (preferible que la posea Feature F / `ReviewDao`-`ReviewService`, no `ProductDao` directo — regla "cada tabla un DAO": `reviews` es de `ReviewDao`).
- **Single source of truth:** el cálculo del avg rating debe vivir en **un solo lugar** (lo de Feature F). El sort lo **reusa**, no lo reimplementa. Si `ProductJpaDao.findByCriteria` necesita el avg para ordenar, idealmente lo trae del mismo subquery/JOIN que Feature F use para mostrarlo en la card — evitar dos SQL distintos para el mismo número.

### Verificación manual

1. Dropdown muestra "Calificación ↑/↓".
2. Ordenar DESC → mejor calificados primero.
3. Productos sin reseñas → al final (o donde se decida), sin romper paginación.
4. Combinar con filtros/búsqueda/fechas → preservados.

### Estimación: **S–M** (chico si Feature F entrega la agregación; el sort en sí es un `case` + opciones de dropdown + tests).

---

## PAW20-211 (5 pts) — "As a renter I want to filter the catalog by minimum rating"

### ⚠️ DEPENDENCIA BLOQUEANTE — Feature F (PAW20-213)

Misma dependencia que PAW20-212: necesita la agregación de avg rating por producto en la capa de datos para poder filtrar en SQL. **Asumida como dependencia, no replanificada aquí.**

### Análisis

Filtro `minRating` (ej. "4 estrellas o más"). En SQL: `HAVING AVG(rating) >= ?` o un `WHERE (SELECT AVG(...)) >= ?` sobre el subquery agregado. Productos sin reseñas → avg `NULL` → ¿quedan fuera al pedir un mínimo? Sí: `NULL >= 4` es falso → excluidos. Decisión razonable y consistente (ver ❓). El valor `minRating` es discreto (1-5) → conviene un set de opciones (radio/checkbox "4+", "3+", etc.) más que input libre.

`CatalogCriteria` necesita `Integer minRating` (nullable). ⚠️ Otra vez extiende los constructores → **coordinar con PAW20-21** para un solo barrido de call sites.

### Alternativas

- **A (RECOMENDADA) — `WHERE` sobre el avg agregado** (subquery/JOIN que provee Feature F): `... >= ?`. Filtra en SQL, paginación correcta. Opciones de UI: "4★ o más", "3★ o más", "2★ o más", "1★ o más" (un solo valor a la vez → radio o checkboxes que mapean a un único `minRating`).
- **B — filtrar en memoria** post-paginación. Anti-patrón. **Descartada.**

### Validación (GET, a mano)

- `minRating` `@RequestParam(required=false)`: parsear a `Integer`; si no está en `[1,5]` → ignorar el filtro (no 500). Reusar el patrón de `parseEnum`/clamp.

### Archivos a tocar

- `models/.../CatalogCriteria.java` — `+ Integer minRating` en constructores + getter. (Coordinar el cambio de firma con PAW20-21.)
- `persistence/.../ProductJpaDao.java` — `buildWhereClause`: si `minRating != null`, agregar `AND (SELECT AVG(...) ...) >= ?` (o referenciar el agregado de Feature F). Aplicar también al count.
- `services/.../ProductServiceImpl.java` — propagar `minRating` al `normalized` criteria.
- `webapp/.../controller/CatalogController.java` — recibir+validar `minRating`, ponerlo en criteria, preservarlo en search-bar hidden + pagination params.
- `webapp/.../views/catalog/catalog.jsp` — `<paw:filter-section title="${filterLabelMinRating}" sectionId="minRating" ...>` con opciones "N★ o más" (radios/checkbox mapeando a `minRating`). Preservar en pagination.
- `webapp/.../i18n/` — claves (abajo).
- Tests: `ProductJpaDaoTest`.

### Modelo / schema / migración

Ninguno propio (depende del agregado de Feature F).

### i18n (es + en + fr)

| Clave | es | en | fr |
|---|---|---|---|
| `filter.label.minRating` | Calificación mínima | Minimum rating | Note minimale |
| `filter.minRating.option` | {0}★ o más | {0}★ or more | {0}★ ou plus |

(`{0}` = nota; usar `<spring:message arguments=...>` por opción.)

### Tests (`ProductJpaDaoTest`)

- `testFindByCriteriaWhenMinRatingFiltersOutLowerRated` — solo productos con avg ≥ min.
- `testFindByCriteriaWhenMinRatingExcludesUnratedProducts` — producto sin reseñas no aparece con `minRating` activo.
- `testFindByCriteriaWhenMinRatingCombinedWithOtherFilters` — interacción con location/category.
- 8 escenarios de paginación (`PAGE_SIZE=2`) si se cubre como paginado: con y sin filtro de rating, IDs exactos + metadata.
- Fixtures de `reviews`/`rents` en `populator.sql` (coordinar con PAW20-212 y Feature F).

**Servicio** — passthrough → no se testea (salvo el clamp de `minRating`, si se mueve a helper).

### Riesgos y dependencias

- ⚠️ **Bloqueada por Feature F.** Misma single-source-of-truth: el filtro reusa el agregado de Feature F, no reimplementa el AVG.
- **Coordinar el cambio de firma de `CatalogCriteria` con PAW20-21** (price range) — ambos extienden el criteria; hacerlo en un solo PR de "extender criteria" evita reescribir los ~30 call sites de tests dos veces.

### Verificación manual

1. Sección "Calificación mínima" con opciones N★+.
2. Elegir "4★ o más" → solo productos con avg ≥ 4; sin reseñas excluidos.
3. Combinar con sort por rating (PAW20-212) → coherente.
4. Combinar con otros filtros/búsqueda/fechas/page → preservados, `page=1` al cambiar el rating.
5. `minRating=9` / texto → ignorado, no 500.

### Estimación: **M** (criteria + SQL + JSP + tests; depende de Feature F).

---

## Dependencias cruzadas y orden sugerido de PRs

1. **PR-0 (prerequisito externo):** Feature F / PAW20-213 entrega la agregación de avg rating por producto (`ReviewDao.findAverageRatingByProductIds` o JOIN/subquery/`@Formula`). **Bloquea PAW20-211 y PAW20-212.**
2. **PR-1:** PAW20-221 (fix search-bar preserva fechas). Independiente, barato.
3. **PR-2:** PAW20-206 (sort TOTAL_PRICE en SQL). Independiente.
4. **PR-3 (criteria extension):** PAW20-21 + PAW20-211 juntos — un solo cambio de firma de `CatalogCriteria` (`priceMin`/`priceMax`/`minRating`) + barrido único de call sites de tests. PAW20-211 espera a PR-0.
5. **PR-4:** PAW20-212 (sort rating). Espera a PR-0.

## Anti-patrones a vigilar (cátedra)

- Validación GET a mano, **clamp nunca 500** (`pag=-1`, `priceMin>max`, `minRating=9`, basura).
- **Todo en SQL/JPQL** — nada de ordenar/filtrar 1000 registros en Java (especialmente TOTAL_PRICE y rating).
- Patrón **1+1** para paginar con relaciones (ya en `loadProducts`); evitar N+1 (rating single-product en loop = N+1).
- **Single source of truth** del avg rating (Feature F) y del cálculo de total (service/DAO) — no duplicar en JSP/controller.
- Precedencia `OR`/`AND` con **paréntesis explícitos** en el WHERE (TP2).
- JSP: `<c:out>` / `<c:url>` / `<spring:message>`; sin scriptlets; `messages_es.properties` existe (vacío hereda); i18n **es/en/fr** completo.
- Filtros/sort como **query params**; estado preservado entre los tres formularios (búsqueda/filtros/paginación).
- Tests: sin `Mockito.verify`/`spy`; persistencia con `JdbcTestUtils`/asserts exactos de `Page`; `PAGE_SIZE = 2`; reads sin inserts en Arrange (usar `populator.sql`).

## ❓ Preguntas para el equipo

1. **PAW20-21 (price range):** ¿el rango se interpreta en **USD normalizado** (coherente con el sort por PRICE) o en la **moneda nominal** del producto (más intuitivo pero confuso con monedas mezcladas, requeriría forzar un `currency` seleccionado)? Recomendación: USD normalizado.
2. **PAW20-206 (sort total):** cuando hay fechas activas, ¿el dropdown debe **reemplazar** "Precio por día" por "Precio total" (swap automático, como el plan previo), o mostrar **ambas** opciones? Y si llega `orderBy=price` con fechas activas por URL vieja, ¿swap automático a `total-price`?
3. **PAW20-212 / PAW20-211 (rating):** productos **sin reseñas** → en el sort por rating, ¿van al **final** siempre, o según dirección (NULLS LAST)? En el filtro `minRating`, ¿se **excluyen** siempre (asumido) o hay un caso "incluir sin reseña"?
4. **Feature F (dependencia):** ¿cómo expone Feature F el avg rating? ¿`@Formula` derivado en `Product`, un batch `ReviewDao.findAverageRatingByProductIds`, o un JOIN agregado dentro de `ProductJpaDao.findByCriteria`? La forma elegida define si el sort/filtro lo **referencian** (single source of truth) o necesitan su propio subquery.
5. **PAW20-211:** ¿el `minRating` es un set discreto de opciones ("4+","3+","2+","1+") o un valor libre 1-5? (Recomendado: discreto, radios.)
6. **CatalogCriteria:** ¿OK extender los **constructores existentes** (rompe ~30 call sites de tests, barrido mecánico) en un único PR de "extensión de criteria", en vez de seguir agregando overloads? Recomendado: extender existentes en un solo PR.
