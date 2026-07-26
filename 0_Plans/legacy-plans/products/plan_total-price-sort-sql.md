# Plan — Sort `TOTAL_PRICE` en el catálogo (en SQL)

> **Tipo:** Feature / Refactor · **Tópico:** `products/`
> **Estado:** ✅ **Implementado** — Fases 1 (DAO), 2 (service) y 3 (controller/vista) completas. `mvn clean package` verde.
> **Precede:** `plan_catalog-rent-total-in-sql.md` (ya implementado: `ProductDao.computeRentTotals` calcula el total por rango en SQL).
> **Supera a:** `analysis_total-price-sort-approaches.md` — ese análisis recomendaba la Opción A (sort en memoria); el código ya tomó el camino SQL (Opción B). El comentario en `ProductJpaDao.computeRentTotals` (líneas 329-337) declara explícitamente que su CTE es el esqueleto de este sort. El análisis quedó **desactualizado** y se conserva sólo como registro histórico.

---

## 1. Objetivo

Permitir ordenar el catálogo por **precio total del rango de fechas seleccionado** (`TOTAL_PRICE`), de forma mutuamente excluyente con el sort por **precio por día** (`PRICE`):

| Estado del catálogo | Sort de precio disponible | Sort de precio prohibido |
|---|---|---|
| **Sin** rango de fechas completo | `PRICE` (precio efectivo de hoy) | `TOTAL_PRICE` |
| **Con** rango de fechas completo (`dateFrom` **y** `dateTo`) | `TOTAL_PRICE` (suma del rango) | `PRICE` |

`TITLE`, `CONDITION` y `RATING` siguen disponibles en ambos estados, sin cambios.

En el dropdown de ordenamiento, la opción de precio se **intercambia dinámicamente** según haya o no rango de fechas. Si llega un `orderBy` inválido para el estado actual, se **normaliza** (no se rechaza con 500).

---

## 2. Estado actual del código (qué ya existe y qué falta)

| Pieza | Hoy | Falta para el sort |
|---|---|---|
| `CatalogOrderBy` (models) | Ya tiene `TOTAL_PRICE("total-price")`. | — (nada) |
| `CatalogController.SORT_OPTIONS` | Mapa **estático** con `title-*`, `condition-*`, `price-*`, `rating-*`. **No** incluye `total-price-*`. | Construir las opciones **por request** según el estado de fechas (swap `price` ↔ `total-price`). |
| `CatalogController` parseo de `orderBy` | `parseEnum(...)` acepta cualquier slug válido (incluido `total-price`) **sin** validar el estado. | Normalizar `orderBy` según haya o no rango. |
| `ProductServiceImpl.searchCatalog` | Con rango activo: pagina vía `findByCriteria` (que para `TOTAL_PRICE` cae en el `default` → ordena por título) y **después** calcula `computeRentTotals` sobre los ids de la página, sólo para mostrar. | Normalizar `orderBy`; cuando el orden es por total, **una sola** query ordena por total **y** devuelve el total de la página (se reusa para la card, sin volver a calcularlo). |
| `ProductJpaDao.buildOrderClause` | `switch` con `CONDITION/PRICE/RATING/TITLE`. **No** tiene `case TOTAL_PRICE` → cae en `default` (título). | **No se toca.** El orden por total **no** pasa por `findByCriteria`/`buildOrderClause`: el service desvía `TOTAL_PRICE` a un método dedicado (ver §3.2). |
| `ProductJpaDao.computeRentTotals` | CTE `days → ranked → totals` (PostgreSQL `generate_series` + `ROW_NUMBER() OVER`). Devuelve total + moneda por producto, para un set de ids dado. | Se mantiene para el caso "rango + orden NO-total" (título/rating/condición), que necesita el total sólo para mostrar las 12 cards. Su CTE se **comparte** con el método nuevo de orden por total. |
| `ProductJpaDao.loadProducts` (privado) | Hidrata productos con `JOIN FETCH` provider+location, preservando el orden de los ids. | Promover a método público del contrato (`findByIdsOrdered`) para hidratar la página ya ordenada por total. |
| i18n `catalog.sort.*` | Claves para `title/condition/price/rating` en `messages`, `_en`, `_fr` (`_es` existe, hereda). | Agregar `catalog.sort.total-price.asc/desc`. |
| JS del dropdown (`catalog.jsp`) | `e.target.value.split('-')` → espera **2** partes (`orderBy`, `direction`). | **Bug:** `total-price-asc`.split('-') = `['total','price','asc']` (3 partes) → el handler hace `return` y **nunca** envía el form. Hay que partir por el **último** guion. |

**Consecuencia hoy:** `?orderBy=total-price` no rompe (cae en título), pero nunca aparece en el dropdown y, si se fuerza por URL, no ordena por total. El sort está "cableado a medias".

---

## 3. Decisiones de diseño

### 3.1 Dónde vive la regla de exclusión `PRICE` ↔ `TOTAL_PRICE` (normalización/fallback)

**Regla:** dado un `orderBy` solicitado y si hay o no rango de fechas completo:

| `orderBy` solicitado | ¿Hay rango? | `orderBy` efectivo | Justificación |
|---|---|---|---|
| `PRICE` | **No** | `PRICE` | válido |
| `PRICE` | **Sí** | `TOTAL_PRICE` | en modo rango, el precio/día no se ofrece; el total es su equivalente natural — preserva la intención "ordenar por precio" y la `direction` |
| `TOTAL_PRICE` | **Sí** | `TOTAL_PRICE` | válido |
| `TOTAL_PRICE` | **No** | `PRICE` | simétrico: sin rango no hay total que sumar; se cae al precio/día |
| `TITLE`/`CONDITION`/`RATING`/`null` | cualquiera | igual (sin cambio) | válidos en ambos estados |

**Estrategia: normalización segura (swap), no rechazo.** Nunca 500, nunca página vacía. Se preserva la `direction`. Sólo cambia el enum de `orderBy`.

**Ubicación: el `ProductService`** (capa de negocio = única fuente de verdad). Se expone un método puro:

```java
// service-contracts: ProductService
CatalogOrderBy effectiveCatalogOrderBy(CatalogOrderBy requested, boolean hasDateRange);
```

- El **controller** lo llama sólo para presentación: calcular `currentOrderBy`/`sortOptions` que ve la vista (así el dropdown refleja el sort realmente aplicado). El `criteria` que envía al service puede conservar el `orderBy` crudo de la URL.
- `searchCatalog` lo aplica **internamente** también (defensa en profundidad): un caller directo del service no puede pedir `PRICE` con rango (que el DAO no puede satisfacer en una sola query) ni `TOTAL_PRICE` sin rango.

> **Por qué en el service y no en el controller/enum:** en TP1 la cátedra marcó como *error conceptual grave* que `CatalogController.parseCategoryFilters` usara `Category.usesSize()`/`Size.isValidForCategory` para armar el criterio de búsqueda ("es lógica de búsqueda → va en `CatalogService`"). Poner esta regla en el controller o como helper del enum llamado desde el controller repetiría ese finding. El controller **orquesta** (llama al service); la **decisión** vive en el service. Ver `docs/correcciones-cohorte.md` §2.1 y `docs/domain-and-layering.md`.

### 3.2 Cómo ordena el DAO por el total (una sola query, sin romper semántica de filtros)

El total del rango **no existe como columna** — se calcula con el CTE `generate_series`. Pero los filtros de catálogo (currency, price-range) están escritos contra `pr` = la **fila de precio efectivo de hoy** (`EFFECTIVE_PRICE_JOIN`). Si metiéramos la cláusula `WHERE` dentro del CTE (donde `pr` es cualquier precio solapado del rango, varias filas por producto), los filtros de `pr.amount`/`pr.currency` cambiarían de significado.

**El orden por total NO pasa por `findByCriteria`.** Se agrega un método dedicado:

```java
// persistence-contracts: ProductDao
Page<RentTotalSummary> findPagedRentTotalsByCriteria(CatalogCriteria criteria);
```

que en **una sola** query (a) ordena por el total normalizado a USD, (b) pagina, y (c) **devuelve el total (en moneda propia) + moneda de cada producto de la página**. Ese mismo total es el que la card necesita mostrar, así que el service lo reusa directamente: **el total se computa una sola vez por request** (no se vuelve a llamar a `computeRentTotals` en este camino).

**Diseño SQL (aísla el total sólo al orden; reusa el `WHERE` para el filtrado/membership):**

```sql
WITH filtered AS (
    SELECT p.id
    FROM products p
    <EFFECTIVE_PRICE_JOIN>            -- mismo join que el resto de los sorts
    <WHERE de buildWhereClause>       -- mismos filtros + NOT EXISTS blocks del rango
),
days AS (
    SELECT CAST(generate_series(CAST(:from AS date), CAST(:to AS date), INTERVAL '1 day') AS date) AS day
),
ranked AS (
    SELECT f.id AS product_id, pr.amount, pr.currency,
           ROW_NUMBER() OVER (
               PARTITION BY f.id, d.day
               ORDER BY CASE WHEN pr.price_to IS NOT NULL THEN 1 ELSE 0 END DESC,
                        pr.inserted_at DESC, pr.id DESC) AS rn
    FROM filtered f
    CROSS JOIN days d
    JOIN prices pr ON pr.product_id = f.id
        AND pr.price_from <= d.day
        AND (pr.price_to IS NULL OR pr.price_to >= d.day)
),
totals AS (
    SELECT product_id, SUM(amount) AS total, MIN(currency) AS currency
    FROM ranked WHERE rn = 1 GROUP BY product_id
)
SELECT t.product_id, t.total, t.currency          -- ⇐ se devuelve el total para reusar en la card
FROM totals t
LEFT JOIN exchange_rates er ON er.from_currency = t.currency AND er.to_currency = 'USD'
ORDER BY t.total * COALESCE(er.rate, 1.0) <ASC|DESC>,   -- comparación cross-moneda en USD
         t.product_id ASC
LIMIT :pageSize OFFSET :offset
```

Puntos clave:
- **Se devuelve `(product_id, total, currency)`** de la página, no sólo el id. Esos son exactamente los campos de `RentTotalSummary` → la card se hidrata con el mismo resultado que ordenó. **No hay segunda query de total.**
- **Orden en USD** (`total * COALESCE(er.rate, 1.0)`) replicando lo que hace `PRICE`, para comparar entre monedas; pero el `SELECT` expone el **total en moneda propia** (lo que se muestra). `LEFT JOIN` + `COALESCE(...,1.0)` ⇒ si falta el rate, no se cae (factor 1.0).
- **`filtered` aplica el `WHERE` una sola vez** (reusa `buildWhereClause` + `ParamMap`), así que los filtros mantienen exactamente la semántica de los demás sorts y el CTE sólo calcula totales para los productos que matchean (acota el `CROSS JOIN days`).
- **Desempate `product_id ASC`** para orden determinístico (igual que `buildOrderClause` agrega `, p.id ASC`).
- El cuerpo `days/ranked/totals` usa **exactamente** la misma precedencia de precio efectivo que `Price.EFFECTIVE_ORDER` y `computeRentTotals` (`price_to NOT NULL DESC, inserted_at DESC, id DESC`). Para no duplicar, **extraer el fragmento a una constante/helper compartido** entre `computeRentTotals` y este método (single source of truth de la regla de precio efectivo en SQL).

**Hidratación de los productos de la página:** el método devuelve `Page<RentTotalSummary>` (ids ya ordenados por total). El service carga las entidades `Product` en ese orden con `JOIN FETCH` provider+location promoviendo el actual `loadProducts(ids)` privado a un método público del contrato (`findByIdsOrdered(List<Long>)`). `findByIds` existente **no sirve** acá (no preserva orden ni hace `JOIN FETCH` → rompería el orden y causaría N+1).

**Query de `COUNT` (totalCount): la misma que `findByCriteria`.** El `TOTAL_PRICE` sólo cambia el **orden**, no la **membresía**: el `WHERE` (incluido `NOT EXISTS blocks` del rango) y `buildPricesJoinForCount` son idénticos, y por invariante de dominio todo producto tiene precio en el rango. ⇒ `totalCount`/`totalPages` son **iguales** que para `PRICE`/`TITLE` con los mismos filtros, y estables al alternar el sort. No hay drift entre páginas.

### 3.3 Una sola query de total por request (resumen)

| Estado | Quién ordena | Quién provee el total de la card | ¿Cuántas veces se computa el total? |
|---|---|---|---|
| Sin rango | `findByCriteria` (precio de hoy / título / etc.) | — (no hay total de rango) | 0 |
| Rango + orden **no-total** (título/condición/rating) | `findByCriteria` | `computeRentTotals(idsDeLaPágina)` | 1 (sólo para mostrar las 12) |
| Rango + orden **total** | `findPagedRentTotalsByCriteria` | **el mismo resultado** que ordenó | **1** (ordena y muestra con la misma query) |

En ningún camino el total se computa dos veces.

> **PostgreSQL-only, sin test de persistencia HSQLDB.** `generate_series` + window functions no existen en HSQLDB 2.3.1. La cátedra ya concedió la excepción para `computeRentTotals` (no testear esa query en HSQLDB). Esta rama hereda la misma excepción: **no** se agrega un test de persistencia que ejecute la rama `TOTAL_PRICE`. Los tests existentes de `findByCriteria` (TITLE/PRICE/etc. en HSQLDB) **no tocan** esta rama (ningún test pasa `TOTAL_PRICE` + rango), así que siguen verdes.

### 3.4 Dropdown dinámico (vista)

`SORT_OPTIONS` deja de ser una constante estática y se arma **por request**:
- Siempre: `title-asc/desc`, `condition-asc/desc`, `rating-desc/asc`.
- Si **no** hay rango: agregar `price-asc/desc` (y **no** `total-price-*`).
- Si **sí** hay rango: agregar `total-price-asc/desc` (y **no** `price-*`).

Así la exclusión mutua queda garantizada también en la UI: nunca se muestran las dos opciones de precio juntas.

---

## 4. Fases

> Cada fase **compila** y deja **todos los tests en verde**. El orden es bottom-up (persistencia → servicio → web) para que cada capa tenga su soporte antes de cablearse.

### Fase 1 — DAO: ordenar por total del rango en una sola query (módulo `persistence`) ✅ IMPLEMENTADA

**Cambios en `persistence-contracts/ProductDao`:**
1. Agregar `Page<RentTotalSummary> findPagedRentTotalsByCriteria(CatalogCriteria criteria)`.
2. Agregar `List<Product> findByIdsOrdered(List<Long> ids)` (hidratación order-preserving con `JOIN FETCH` provider+location) — promoción del actual `loadProducts` privado. Documentar la diferencia con `findByIds` (este preserva orden y hace fetch; aquél no).

**Cambios en `ProductJpaDao`:**
1. Extraer el fragmento SQL `days/ranked/totals` (precedencia de precio efectivo por día) a una constante/helper privada reutilizada por `computeRentTotals` **y** `findPagedRentTotalsByCriteria` — sin cambiar el comportamiento de `computeRentTotals`.
2. Implementar `findPagedRentTotalsByCriteria` (query única de §3.2):
   - `COUNT` reusando **exactamente** `buildPricesJoinForCount(criteria)` + `buildWhereClause(criteria, params)` (misma membership/totalCount que `findByCriteria`) + el mismo clamp de página (`lastPage`/`pageNumber`).
   - Query de página: CTE `filtered` (reusa `buildWhereClause`+`EFFECTIVE_PRICE_JOIN`) → `days/ranked/totals` → `SELECT product_id, total, currency ... ORDER BY total*COALESCE(er.rate,1.0) <dir>, product_id ASC LIMIT/OFFSET`. Bindear `:from`/`:to`/`:pageSize`/`:offset` además de los params del `ParamMap`.
   - Mapear cada row a `RentTotalSummary(productId, total, Currency.valueOf(currency))` preservando el orden del `ORDER BY`. Devolver `Page<RentTotalSummary>(content, pageNumber, pageSize, total)`.
3. Convertir `loadProducts` en el método público `findByIdsOrdered` (mismo cuerpo: `JOIN FETCH` + reordenar por la lista de ids). `findByCriteria` lo sigue usando.
4. `findByCriteria`, `buildOrderClause`, query de `COUNT`: **sin cambios**. `TOTAL_PRICE` nunca llega a `findByCriteria` (el service lo desvía), así que `buildOrderClause` no necesita `case TOTAL_PRICE` — basta un comentario aclarando que esa rama se sirve por `findPagedRentTotalsByCriteria`.

**Compatibilidad / tests:**
- `findPagedRentTotalsByCriteria` es PostgreSQL-only (`generate_series` + window): **no** se agrega test HSQLDB (misma excepción cátedra que `computeRentTotals`, §3.2).
- `findByIdsOrdered` es código ya existente (`loadProducts`) promovido; ya se ejercita vía `findByCriteria`. Opcional: un test directo en HSQLDB que verifique el orden preservado.
- Verificar que `ProductJpaDaoTest` (cubre `findByCriteria` con `TITLE`/`PRICE` en HSQLDB) **sigue pasando** sin cambios.
- Comando: `mvn test -pl persistence`.

**Resultado de la fase:** el DAO sabe ordenar por total y devolver el total de la página en una sola query; nadie lo usa aún (el service todavía no desvía ni el controller ofrece la opción). Comportamiento observable del catálogo: **idéntico** al actual.

---

### Fase 2 — Servicio: regla de exclusión + cableado del orden (módulo `services`) ✅ IMPLEMENTADA

**Cambios:**
1. `service-contracts/ProductService`: agregar `CatalogOrderBy effectiveCatalogOrderBy(CatalogOrderBy requested, boolean hasDateRange)`.
2. `services/ProductServiceImpl`: implementar la regla de §3.1 (swap `PRICE`↔`TOTAL_PRICE`; el resto y `null` pasan igual).
3. En `searchCatalog`, al armar el `CatalogCriteria normalized`, calcular `orderBy` efectivo:
   ```java
   final boolean dateFilterActive = dateFrom != null && dateTo != null; // ya existe
   final CatalogOrderBy effectiveOrderBy = effectiveCatalogOrderBy(raw.getOrderBy(), dateFilterActive);
   // ...usar effectiveOrderBy en .orderBy(...)
   ```
4. Reestructurar la rama con rango activo en tres caminos, computando el total **una sola vez** (§3.3):
   ```java
   if (!dateFilterActive) {
       // ... rama actual (precio de hoy / título / etc.) — SIN cambios ...
   } else if (effectiveOrderBy == CatalogOrderBy.TOTAL_PRICE) {
       // UNA query ordena por total y devuelve el total de la página
       final Page<RentTotalSummary> totalsPage = productDao.findPagedRentTotalsByCriteria(normalized);
       final List<Long> ids = totalsPage.getContent().stream()
               .map(RentTotalSummary::getProductId).collect(Collectors.toList());
       final List<Product> products = productDao.findByIdsOrdered(ids);       // orden + JOIN FETCH
       final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);
       // build CatalogItems: rentTotal = new RentPriceResult(summary.getTotal(), summary.getCurrency())
       //   reusando totalsPage — NO se llama a computeRentTotals
       // return new Page<>(items, totalsPage.getPageNumber(), totalsPage.getPageSize(), totalsPage.getTotalCount());
   } else {
       // rango + orden NO-total (título/condición/rating): rama actual
       // findByCriteria + computeRentTotals(idsDeLaPágina) — SIN cambios (1 cómputo, sólo para mostrar)
   }
   ```
   Así: `TOTAL_PRICE` con rango ordena y muestra con la **misma** query; `PRICE` con rango se normaliza a `TOTAL_PRICE`; `TOTAL_PRICE` sin rango se degrada a `PRICE` (no entra a esta rama). En ningún camino se computa el total dos veces.

**Tests (`services/src/test`, Mockito):**
- `effectiveCatalogOrderBy` tiene branching → se testea (per `docs/testing.md` "test services only when they have business logic"). Cubrir los 5 casos de la tabla §3.1, asertando el **valor de retorno** (sin `verify`):
  - `PRICE` + sin rango → `PRICE`
  - `PRICE` + con rango → `TOTAL_PRICE`
  - `TOTAL_PRICE` + con rango → `TOTAL_PRICE`
  - `TOTAL_PRICE` + sin rango → `PRICE`
  - `TITLE`/`RATING`/`null` + ambos estados → sin cambio
- Test del nuevo camino `TOTAL_PRICE` de `searchCatalog`: mockear `productDao.findPagedRentTotalsByCriteria(...)` (devuelve un `Page<RentTotalSummary>` ordenado), `productDao.findByIdsOrdered(...)` y `productImageService.findByProductIds(...)`; asertar el `Page<CatalogItem>` de retorno (orden de los items + `rentTotal` tomado de las summaries). Sin `verify` — se asertan los valores de retorno.
- Los tests existentes de `searchCatalog` (rama sin rango y rama rango+no-total) deben seguir verdes (aserción sobre el `Page<CatalogItem>` de retorno, no sobre args del mock).
- Comando: `mvn test -pl services`.

**Resultado de la fase:** el catálogo ya ordena correctamente por total cuando el `orderBy` efectivo es `TOTAL_PRICE`, pero la opción **todavía no se ofrece** en el dropdown (sólo accesible forzando `?orderBy=total-price` con un rango). Estado coherente y testeado.

---

### Fase 3 — Controller + vista + i18n (módulo `webapp`) ✅ IMPLEMENTADA

**Cambios en `CatalogController`:**
1. Reemplazar la constante estática `SORT_OPTIONS` por un builder **por estado** (§3.4): `buildSortOptions(boolean hasDateRange)` que incluye `price-*` **o** `total-price-*` según corresponda (más los fijos title/condition/rating).
2. Calcular el `orderBy` efectivo vía el service **sólo para la vista**, para que refleje el sort aplicado:
   ```java
   final boolean hasDateRange = dateFrom != null && dateTo != null;
   final CatalogOrderBy effectiveOrderBy = productService.effectiveCatalogOrderBy(orderBy, hasDateRange);
   // currentOrderBy = effectiveOrderBy != null ? effectiveOrderBy.getSlug() : DEFAULT_ORDER_BY_SLUG
   // sortOptions    = buildSortOptions(hasDateRange)
   ```
   El `criteria` se sigue construyendo con el `orderBy` crudo de la URL. La normalización real del criterio vive en `ProductService.searchCatalog`, que es la fuente de verdad. El controller no decide qué sort aplicar; sólo le pregunta al service cuál será el efectivo para renderizar `currentOrderBy` y el `<select>` de forma consistente.

**i18n** (`messages.properties`, `_en`, `_fr`; `_es` hereda):
```properties
catalog.sort.total-price.asc=Precio total (menor a mayor)
catalog.sort.total-price.desc=Precio total (mayor a menor)
```
(EN: "Total price (low to high)/(high to low)"; FR: "Prix total (croissant)/(décroissant)").
El mapa de opciones asocia la **clave** `total-price-asc` → **código de mensaje** `catalog.sort.total-price.asc` (la clave usa el slug con guion; el code usa puntos, igual que `price-asc`→`catalog.sort.price.asc`).

**Fix del JS del dropdown** (`catalog.jsp`, ~línea 509): partir por el **último** guion, no por el primero, porque `total-price` contiene un guion:
```js
var v = e.target.value;
var i = v.lastIndexOf('-');
if (i < 0) return;
document.getElementById('hidden-orderBy').value   = v.substring(0, i); // "total-price" | "price" | "title" ...
document.getElementById('hidden-direction').value = v.substring(i + 1); // "asc" | "desc"
submitForm();
```
> Sin este fix, seleccionar "Precio total" nunca dispara el submit (el `split('-')` da 3 partes y el handler hace `return`).

**Tests:** `webapp` no tiene tests (por convención del proyecto, `docs/testing.md`). "Todos los tests pasan" se cumple trivialmente; validar con build completo.
- Comando: `mvn clean package` (compila webapp + corre tests de `persistence`/`services`).

**Resultado de la fase:** feature completa. El dropdown intercambia `Precio (día)` ↔ `Precio total` según el rango; seleccionar "Precio total" ordena por el total del rango; un `orderBy` inválido para el estado se normaliza sin error.

---

## 5. Verificación end-to-end (manual, post-Fase 3)

1. **Sin rango**, dropdown muestra `Precio (menor/mayor)` y **no** `Precio total`. Ordenar por precio funciona.
2. **Con rango** (`dateFrom`+`dateTo`), dropdown muestra `Precio total (menor/mayor)` y **no** `Precio (día)`. Ordenar por total respeta el monto del rango (verificar con productos de precio especial dentro del rango y monedas distintas → comparación en USD).
3. **URL crafting:** `?orderBy=total-price` **sin** rango → cae a `PRICE`, sin 500, dropdown coherente. `?orderBy=price` **con** rango → cae a `TOTAL_PRICE`.
4. **Paginación:** cambiar de página con `TOTAL_PRICE` mantiene el orden y `totalCount`/`totalPages` estables entre páginas.
5. **Preservación de estado:** cambiar el sort preserva filtros + rango + búsqueda (hidden inputs ya existentes); cambiar filtro/búsqueda resetea a página 1 sin perder el rango.

---

## 6. Checklist de buenas prácticas (cátedra)

- [ ] Cero lógica de negocio en el controller: la regla `PRICE↔TOTAL_PRICE` vive en `ProductService` (no en el controller ni en el enum llamado desde el controller). Evita reincidir el finding TP1 de `parseCategoryFilters`.
- [ ] `@Transactional(readOnly = true)` ya presente en `searchCatalog` (read) — no se agrega `@Transactional` nuevo.
- [ ] `LIKE` sigue escapando `%`/`_` (sin cambios en `buildWhereClause`).
- [ ] Sin N+1: el sort vive en SQL (1 query de ids paginados), patrón 1+1 intacto (`findByIdsOrdered` con `JOIN FETCH`).
- [ ] El total del rango se computa **una sola vez** por request: ordenar por total reusa el resultado para la card (no hay segunda llamada a `computeRentTotals` en ese camino).
- [ ] Paréntesis explícitos en el SQL del CTE (sin ambigüedad `AND`/`OR`).
- [ ] Precio efectivo en SQL = `Price.EFFECTIVE_ORDER` (misma precedencia), extraído a un único lugar compartido con `computeRentTotals`.
- [ ] i18n completo: `total-price.asc/desc` en `messages`/`_en`/`_fr`; `_es` hereda.
- [ ] `<c:out>`/`fn:escapeXml` ya aplicados en el markup del dropdown (sin texto de usuario nuevo).
- [ ] Sin test HSQLDB para la query PostgreSQL-only (excepción cátedra documentada, igual que `computeRentTotals`).
- [ ] Tests de servicio sobre `effectiveCatalogOrderBy` asertando retorno (sin `Mockito.verify`/`spy`).
- [ ] Normalización segura de query param inválido (no 500) — alineado con `docs/pagination-and-search.md`.

---

## 7. Archivos tocados (resumen)

| Fase | Módulo | Archivo |
|---|---|---|
| 1 | persistence-contracts | `ProductDao.java` (`findPagedRentTotalsByCriteria`, `findByIdsOrdered`) |
| 1 | persistence | `ProductJpaDao.java` (impl del método nuevo + CTE compartido; `loadProducts`→`findByIdsOrdered`) |
| 2 | service-contracts | `ProductService.java` (`effectiveCatalogOrderBy`) |
| 2 | services | `ProductServiceImpl.java` (impl + uso en `searchCatalog`) |
| 2 | services (test) | `ProductServiceImplTest.java` (5 casos de `effectiveCatalogOrderBy`) |
| 3 | webapp | `CatalogController.java` (sort options dinámicos + orderBy efectivo) |
| 3 | webapp | `catalog.jsp` (fix `split` por último guion) |
| 3 | webapp | `i18n/messages.properties`, `messages_en.properties`, `messages_fr.properties` |

Sin migraciones Flyway, sin cambios de schema, sin tocar `models` (el enum ya tiene `TOTAL_PRICE`).
