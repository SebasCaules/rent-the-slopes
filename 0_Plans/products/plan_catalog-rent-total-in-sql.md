# Plan — Mover el cálculo de `rentTotal` del catálogo a SQL (DAO)

> **Tipo:** Refactor · **Estado:** propuesto (sin implementar) · **Fecha:** 2026-06-04
> Relacionado: [`plan_total-price-sort-sql.md`](plan_total-price-sort-sql.md) (borrado en `3dfe3f97`; describía el sort completo — este plan es el **paso previo, más chico**) · [`plan_catalog-date-range-filter.md`](plan_catalog-date-range-filter.md) · [`plan_quote-endpoint.md`](../prices/plan_quote-endpoint.md)

---

## 1. Objetivo y alcance

### Qué hace hoy (`ProductServiceImpl.searchCatalog`, líneas 693-760)

1. `productDao.findByCriteria(normalized)` → `Page<Product>` **ya paginado en SQL**.
2. Si `dateFrom != null && dateTo != null` (rama date-active):
   - `priceService.findOverlappingPricesByProductIds(ids, dateFrom, dateTo)` → `Map<Long, List<Price>>` **solo de la página**.
   - loop Java: `computeRentPriceFromPrices(id, dateFrom, dateTo, prices)` → `RentPriceResult`.
   - cada total va a `CatalogItem.rentTotal`, que la card lee.

**Problema:** el total se calcula **después** de paginar. Sirve para mostrar, no para ordenar por precio total (`CatalogOrderBy.TOTAL_PRICE` hoy cae en el `default → p.title` de `buildOrderClause`, es decir, **no ordena de verdad**).

### Qué queremos (este plan)

Cuando hay filtro de rango de fechas, el cálculo de `rentTotal` por producto se hace **en SQL dentro del DAO** (un total por producto, equivalente exacto a `computeRentPriceFromPrices`), de modo que:

- **Ahora:** la card sigue mostrando el mismo total y moneda, pero calculados en la BD (1 query en vez de N+ materializaciones de `List<Price>` en Java).
- **Después (fuera de alcance):** ese mismo CTE se promueve a una versión criteria-scoped con `ORDER BY total` + `LIMIT/OFFSET` para ordenar **antes** de paginar.

### Fuera de alcance (NO implementar en este plan)

- El `ORDER BY total_usd` + paginación por total (el sort real de `TOTAL_PRICE`). Solo dejamos el camino preparado.
- Cualquier cambio de UI, controller, JSP, i18n.
- Migraciones Flyway / cambios de `schema.sql` (el cálculo es solo lectura sobre tablas existentes).

### Regla de negocio a preservar exactamente

Para cada producto y cada día del rango `[dateFrom, dateTo]` (ambos inclusive) se elige **un** precio efectivo con el orden de `Price.EFFECTIVE_ORDER` (`models/Price.java:31`):

1. Especial (`price_to IS NOT NULL`) le gana al default (`price_to IS NULL`).
2. Empate → `inserted_at` más reciente.
3. Empate → `id` más alto.

`rentTotal` = suma sobre los días del `amount` del precio efectivo de cada día. La **moneda** es la del primer precio efectivo (día más temprano del rango).

> **Invariante de dominio (dado):** SIEMPRE existe un precio efectivo para cada día de todo producto (todo producto tiene default `price_from` pasado, `price_to = NULL`). **No validar ausencia de precio** ni emitir `NoPriceForRentRangeException` en el path SQL.

---

## 2. Detalle clave: 3er desempate `id DESC` (bug latente a no replicar)

El helper actual `EFFECTIVE_PRICE_JOIN` (`ProductJpaDao.java:41-45`) ordena solo por
`CASE ... DESC, inserted_at DESC LIMIT 1` — **le falta el `id DESC`** de la regla 3.
Funciona hoy porque el catálogo usa "precio efectivo de HOY" y rara vez hay empate exacto de `inserted_at`.

El SQL nuevo **debe** incluir los tres niveles, idénticos a `Price.EFFECTIVE_ORDER`:

```sql
ROW_NUMBER() OVER (
  PARTITION BY pr.product_id, d.day
  ORDER BY CASE WHEN pr.price_to IS NOT NULL THEN 1 ELSE 0 END DESC,
           pr.inserted_at DESC,
           pr.id DESC
)
```

(El populator ya tiene un caso que ejercita el desempate por `inserted_at`: producto 20 tiene dos especiales que cubren `2030-01-10..2030-01-20` con `inserted_at` distinto → debe ganar el más reciente. Ver §7.)

---

## 3. Responsabilidades — quién hace qué después del refactor

| Capa | Antes | Después |
|---|---|---|
| **`ProductDao` / `ProductJpaDao`** | `findByCriteria` (página de productos, ya joinea `prices` para filtros/sort PRICE) | **+ método nuevo** que calcula el `rentTotal` por producto en SQL (CTE días × precios). Sigue siendo **solo lectura** sobre `prices`. |
| **`ProductServiceImpl.searchCatalog`** | loop Java con `computeRentPriceFromPrices` | rama date-active: llama al método nuevo del DAO y arma `CatalogItem` con `RentPriceResult(total, currency)`. Sin loop de cómputo. |
| **`PriceService` / `PriceDao`** | `findOverlappingPricesByProductIds` (único consumidor: `searchCatalog`) | **eliminado** (Checkpoint 6) — quedó sin uso en producción. `findOverlappingPrices` (single) se mantiene para `computeRentPrice`/quote. |
| **`computeRentPriceFromPrices`** | usado por `searchCatalog` **y** `computeRentPrice` (quote, single product) | se mantiene **intacto** — sigue siendo la fuente para el endpoint `/quote` (single product, necesita `segments`). El refactor NO lo toca. |

### Tensión de capas (anticipar finding de la cátedra)

"Cada tabla tiene un único DAO" aplica a **escrituras**. `ProductJpaDao` ya **lee/joinea** `prices` en `findByCriteria` (`EFFECTIVE_PRICE_JOIN`, filtro de moneda, price-range, sort PRICE). Agregar el cálculo de total ahí es consistente con ese precedente. `PriceDao` sigue siendo el **único escritor** de `prices`.

**Por qué en `ProductDao` y no en `PriceDao`:** el objetivo final es ordenar por total **antes** de paginar. El `ORDER BY total` + `LIMIT/OFFSET` tiene que vivir en la **misma query** que aplica el criteria y pagina — eso es `findByCriteria`, en `ProductDao`. Poner el total en `PriceDao` solo serviría para el path por-IDs (card) y obligaría a ordenar en memoria, que es justo lo que queremos evitar. Documentar este comentario en el método para que el reviewer entienda la decisión.

---

## 4. Diseño de la query (native — `generate_series` + `ROW_NUMBER() OVER (PARTITION BY …)`)

> **Excepción otorgada por la cátedra (2026-06-04).** El Checkpoint 0 (spike) probó que ni el CTE recursivo
> ni las window functions con `PARTITION BY` corren en HSQLDB 2.3.1 (la BD de tests). Se consultó a los
> profesores y **autorizaron explícitamente** usar `generate_series` + `ROW_NUMBER() OVER (PARTITION BY …)`
> (PostgreSQL-only) **y omitir el test de persistencia** de este método. Por eso este método es PostgreSQL-only
> a propósito y no tiene test en `ProductJpaDaoTest`. (Hallazgos del spike, como referencia histórica:
> `WITH RECURSIVE days` → "General error" en runtime en 2.3.1; `OVER (PARTITION BY …)` → `unexpected token: PARTITION`.)

### Enfoque

1. **`generate_series(from, to, INTERVAL '1 day')`** genera los días del rango en SQL.
2. Para cada `(producto, día)`, `ROW_NUMBER() OVER (PARTITION BY p.id, d.day ORDER BY …)` rankea los precios candidatos con el orden exacto de `Price.EFFECTIVE_ORDER` (incl. 3er nivel `id DESC` — ver §2); `rn = 1` es el efectivo del día.
3. `SUM(amount)` y `MIN(currency)` agrupando por producto.

```sql
WITH days AS (
    SELECT generate_series(CAST(:from AS date), CAST(:to AS date), INTERVAL '1 day')::date AS day
),
ranked AS (
    SELECT p.id AS product_id, pr.amount, pr.currency,
           ROW_NUMBER() OVER (
               PARTITION BY p.id, d.day
               ORDER BY CASE WHEN pr.price_to IS NOT NULL THEN 1 ELSE 0 END DESC,  -- especial > default
                        pr.inserted_at DESC,                                       -- más reciente
                        pr.id DESC                                                 -- id más alto
           ) AS rn
    FROM products p
    CROSS JOIN days d
    JOIN prices pr ON pr.product_id = p.id
                  AND pr.price_from <= d.day
                  AND (pr.price_to IS NULL OR pr.price_to >= d.day)
    WHERE p.id IN (:id0, :id1, …)                                                  -- ids de la página
)
SELECT product_id, SUM(amount) AS total, MIN(currency) AS currency
FROM ranked WHERE rn = 1 GROUP BY product_id
```

### Construcción en el DAO

- `:from` / `:to` bindeados como `LocalDate` (Hibernate → DATE). El `::date` cast normaliza el `timestamptz` que devuelve `generate_series`.
- `p.id IN (:id0, …)` con un placeholder por id de la página (igual que `findByCriteria` vecino) — `em.createNativeQuery` con named params.
- La partición es por **`(p.id, d.day)`**: un precio efectivo por producto **por día**.

### Notas de equivalencia con `computeRentPriceFromPrices`

- **`SUM(amount)`** sobre las filas `rn = 1` = `Σ días` del amount efectivo de cada día. En Java, `computeRentPriceFromPrices` hace `Σ segmentos (amount × días)`. Idénticos: cada día aporta el amount de su precio efectivo (300 = 100×3; 360 = 120×3).
- **Selección de precio efectivo:** `ROW_NUMBER` con `CASE special DESC, inserted_at DESC, id DESC` y `rn = 1` es exactamente `max(Price.EFFECTIVE_ORDER)`. (El spike validó el desempate por `inserted_at` con el producto 20 → 360, no 240.)
- **Moneda — `MIN(currency)`:** por invariante de dominio un producto activo tiene **una sola moneda**, así que `MIN(currency) == moneda del primer día efectivo`. Comentario justificándolo en el código.
- **Rango de días:** `generate_series(from, to, …)` inclusive = exactamente los días de `[from, to]`.
- **Predicado de solape:** `price_from <= day AND (price_to IS NULL OR price_to >= day)` = mismo filtro por día que el `.filter(...)` de Java.
- **Sin guard de ausencia:** por invariante, todo producto en `:ids` produce ≥1 fila `rn = 1` → una fila por producto. No hay `NoPriceForRentRangeException`.

### Cómo prepara el sort futuro

El esqueleto `days × products × ranked(ROW_NUMBER) → SUM GROUP BY` se promueve directo: reemplazar `WHERE p.id IN (:ids)` por el `WHERE` del criteria (reusando `buildWhereClause`), envolver con `LEFT JOIN exchange_rates` para `total * COALESCE(er.rate,1.0) AS usd_total`, y `ORDER BY usd_total <dir>, product_id ASC LIMIT ? OFFSET ?`. **Eso es el otro plan, no este.**

---

## 5. Tipo de retorno (DTO en `persistence-contracts`)

`RentPriceResult` vive en `service-contracts` y `persistence-contracts` **no puede** depender de él. Crear un DTO mínimo en persistencia:

```java
// persistence-contracts/.../dto/RentTotalSummary.java
package ar.edu.itba.paw.persistence.dto;   // crear paquete si no existe

import ar.edu.itba.paw.models.enums.Currency;
import java.math.BigDecimal;

public final class RentTotalSummary {
    private final long productId;
    private final BigDecimal total;
    private final Currency currency;

    public RentTotalSummary(final long productId, final BigDecimal total, final Currency currency) {
        this.productId = productId;
        this.total = total;
        this.currency = currency;
    }
    public long getProductId()    { return productId; }
    public BigDecimal getTotal()  { return total; }
    public Currency getCurrency() { return currency; }
}
```

(`Currency` está en `models`, que `persistence-contracts` ya importa. Verificar si ya existe un paquete `dto` en `persistence-contracts`; si no, crearlo.)

Firma nueva en el contrato:

```java
// persistence-contracts/.../ProductDao.java
/**
 * Calcula en SQL el total de alquiler por producto para el rango [from, to] (ambos inclusive),
 * eligiendo el precio efectivo de cada día con la misma precedencia que Price.EFFECTIVE_ORDER.
 * Devuelve un summary por cada id que tenga precios solapando el rango (por invariante de dominio,
 * todos los ids activos). Solo lectura sobre `prices`.
 */
Map<Long, RentTotalSummary> computeRentTotals(Collection<Long> productIds, LocalDate from, LocalDate to);
```

Devolver `Map<Long, RentTotalSummary>` (no `List`) para que el servicio haga lookup directo por id al armar los `CatalogItem` en orden de página.

---

## 6. Cambio en `ProductServiceImpl.searchCatalog` (rama date-active)

Reemplazar el bloque de líneas 740-756. **Antes:**

```java
final Map<Long, List<Price>> overlappingByProduct =
        priceService.findOverlappingPricesByProductIds(ids, dateFrom, dateTo);
final List<CatalogItem> items = new ArrayList<>();
for (final Product p : partialPage.getContent()) {
    final List<Price> prices = overlappingByProduct.getOrDefault(p.getId(), Collections.emptyList());
    final RentPriceResult rentTotal = computeRentPriceFromPrices(p.getId(), dateFrom, dateTo, prices);
    items.add(new CatalogItem(
            rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), null),
            rentTotal));
}
```

**Después:**

```java
final Map<Long, RentTotalSummary> totals =
        productDao.computeRentTotals(ids, dateFrom, dateTo);
final List<CatalogItem> items = new ArrayList<>();
for (final Product p : partialPage.getContent()) {
    final RentTotalSummary summary = totals.get(p.getId());
    // Invariante: siempre hay precio efectivo => summary != null. Si faltara, sería bug de datos.
    final RentPriceResult rentTotal =
            new RentPriceResult(summary.getTotal(), summary.getCurrency()); // segments vacíos
    items.add(new CatalogItem(
            rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), null),
            rentTotal));
}
```

- `RentPriceResult` tiene el constructor `(total, currency)` que deja `segments = emptyList()` (`RentPriceResult.java:22`). **La card no usa `segments`** (verificado: `product-card.tag` solo lee `rentTotal.total` y `rentTotal.currency.symbol`; los `segments` de `detail.jsp` vienen del endpoint `/quote`, no del catálogo). Por lo tanto, devolver segments vacíos **no rompe la card**.
- Mantener el comentario existente sobre `totalCount` (no se decrementa por página).
- `computeRentPriceFromPrices` y `findOverlappingPrices` (single) quedan intactos para `computeRentPrice`/quote.

### Conservar el comportamiento de la card (item 5)

- Card date-active: total + moneda salen ahora del DAO → mismos valores. ✓
- Card sin date filter (rama `!dateFilterActive`, líneas 727-738): **sin cambios**, sigue usando `getEffectivePricesMap` + `effectivePrice`, `rentTotal = null`. ✓
- `rebuild(...)`, `hydrateRatings(...)`, paginación y `totalCount`: sin cambios. ✓

---

## 7. Tests

### 7.1 Persistencia — `ProductJpaDaoTest` (método `computeRentTotals`)

> ❌ **SIN test de persistencia — exención otorgada por la cátedra.** `computeRentTotals` usa
> `generate_series` + `ROW_NUMBER() OVER (PARTITION BY …)`, que **no corren en HSQLDB 2.3.1** (probado en
> el Checkpoint 0). Los profesores autorizaron usar estas construcciones PostgreSQL-only **y no testear
> este método**. Por lo tanto **no se agregan** tests en `ProductJpaDaoTest` para él.
>
> Verificación manual hecha durante la implementación (smoke temporal, ya removido): producto 1 = 300 ARS
> (default ×3), producto 20 = 360 ARS (especial con `inserted_at` más reciente → valida el desempate). La
> cobertura del comportamiento observable del catálogo queda en el **service test** (§7.2), que mockea el DAO.

### 7.2 Servicio — `ProductServiceImplTest`

Actualizar el test existente de catálogo date-active (líneas ~915-943, `testSearchCatalog...` con `dateFrom/dateTo`):

- **Antes** mockeaba `priceService.findOverlappingPricesByProductIds(...)` → `Map<Long,List<Price>>` y dependía de `computeRentPriceFromPrices`.
- **Después** mockea `productDao.computeRentTotals(List.of(PRODUCT_ID), dateFrom, dateTo)` → `Map.of(PRODUCT_ID, new RentTotalSummary(PRODUCT_ID, BigDecimal.valueOf(300), Currency.ARS))`.
- Assert: `rentTotal.getTotal()` compara `300`, `getCurrency()` = `ARS`. **Quitar** el assert sobre `getSegments().size()` (ahora es vacío por diseño; la card no los usa). Sin `Mockito.verify`.
- También mockear `productDao.findByCriteria(...)` y `productImageService.findByProductIds(...)` como ya se hace.

Tests sin date filter (rama `!dateFilterActive`): **sin cambios**.

`computeRentPrice` tests (líneas 1138+): **sin cambios** (no tocamos ese método).

---

## 8. Pasos / checkpoints (chicos y testeables)

### Checkpoint 0 — Spike de dialecto (bloqueante) ✅ HECHO
Spike ejecutado en `ProductJpaDaoTest` (`jdbcTemplate.queryForMap`, ya removido). Resultado:
- ❌ **CTE recursivo** (`WITH RECURSIVE days`) → "General error" en runtime (roto en HSQLDB 2.3.1).
- ❌ **`ROW_NUMBER() OVER (PARTITION BY …)`** → `unexpected token: PARTITION` (no soportado).
- ✅ **Días en Java → `VALUES(…)` inline + subquery correlacionada** → corre en 2.3.1.
**Decisión (revisada):** tras consultar a la cátedra, se otorgó **excepción** para usar `generate_series` +
`ROW_NUMBER() OVER (PARTITION BY …)` (PostgreSQL-only) y **omitir el test de persistencia**. Se adopta ese
diseño (§4). El enfoque inline-VALUES queda como fallback documentado si la excepción se revirtiera.

### Checkpoint 1 — DTO + contrato ✅ HECHO
- Creado `RentTotalSummary` en `persistence-contracts/.../dto/`.
- Agregada firma `computeRentTotals(...)` a `ProductDao`.

### Checkpoint 2 — Implementación en `ProductJpaDao` ✅ HECHO
- `computeRentTotals` implementado con el SQL de §4: `WITH days AS (SELECT generate_series(...)::date)`,
  `ranked AS (... ROW_NUMBER() OVER (PARTITION BY p.id, d.day ORDER BY <EFFECTIVE_ORDER>))`,
  `SELECT ... WHERE rn = 1 GROUP BY product_id` con `SUM(amount)`/`MIN(currency)`. Named params `:from`/`:to`
  (`LocalDate` → DATE) y `:idN` para el `IN`. **PostgreSQL-only a propósito** (excepción de la cátedra).
- Guard `ids` null/vacío → `Collections.emptyMap()` sin tocar la BD.
- Verificado con smoke temporal (ya removido) — no reproducible en CI HSQLDB por la excepción. Suite
  `persistence` 378/378 verde (nada ejercita el método en HSQLDB).

### Checkpoint 3 — Tests de persistencia ❌ OMITIDO (excepción de la cátedra)
- No se agregan tests de `computeRentTotals` en `ProductJpaDaoTest`: usa `generate_series` + window function,
  imposible de correr en HSQLDB 2.3.1. La cátedra eximió este método del test de persistencia.
- La cobertura observable queda en el service test (§7.2, mockea el DAO) — Checkpoint 4.

### Checkpoint 4 — Wire en el servicio ✅ HECHO
- Rama date-active de `searchCatalog` ahora llama `productDao.computeRentTotals(ids, dateFrom, dateTo)` y arma cada `CatalogItem` con `new RentPriceResult(summary.getTotal(), summary.getCurrency())` (segments vacíos; la card no los usa). Eliminado el loop con `findOverlappingPricesByProductIds` + `computeRentPriceFromPrices`.
- Import `RentTotalSummary` agregado. `computeRentPriceFromPrices` y `findOverlappingPrices` (single) intactos para `computeRentPrice`/quote.
- Service test `testSearchCatalogWhenDateFilterActiveComputesRentTotal` ahora mockea `productDao.computeRentTotals(...)` → `RentTotalSummary(PRODUCT_ID, 300, ARS)`; quitado el assert de `getSegments()`. Sin `Mockito.verify`.
- `mvn test` (todo) verde: **persistence 378, services 391, BUILD SUCCESS**.
- Nota: `priceService.findOverlappingPricesByProductIds` quedó sin uso en producción → Checkpoint 6.

### Checkpoint 5 — Verificación funcional (manual / opcional)
- `cd webapp && mvn jetty:run`, abrir catálogo con `?dateFrom=...&dateTo=...`, confirmar que las cards muestran el mismo total/moneda que antes del refactor (comparar contra `main`).

### Checkpoint 6 — Limpieza ✅ HECHO (opción (a) — borrado)
- `findOverlappingPricesByProductIds` (variante bulk) eliminada de `PriceService`, `PriceServiceImpl`, `PriceDao` y `PriceJpaDao` — quedó sin uso en producción tras el Checkpoint 4. La variante single `findOverlappingPrices` se mantiene (la usa `computeRentPrice`/quote).
- Borrados sus 2 tests en `PriceJpaDaoTest` (`...WhenSomeOverlapReturnsGroupedMap`, `...WhenNoneExistReturnsEmptyMap`) + constante huérfana `NON_EXISTENT_PRODUCT_ID` e imports `Map`/`Collection` ahora sin uso. (El service no tenía test propio — era passthrough.)
- Imports `Map` huérfanos limpiados también en `PriceDao` y `PriceJpaDao`.
- `mvn test` verde: persistence 376 (−2 por los tests borrados), services 391, **BUILD SUCCESS**. Cero referencias residuales al método.

---

## 9. Archivos a tocar

| Archivo | Cambio |
|---|---|
| `persistence-contracts/.../dto/RentTotalSummary.java` | **nuevo** DTO (`productId`, `total`, `currency`) |
| `persistence-contracts/.../ProductDao.java` | **+** `Map<Long,RentTotalSummary> computeRentTotals(...)` |
| `persistence/.../ProductJpaDao.java` | **impl** SQL `generate_series` + `ROW_NUMBER() OVER (PARTITION BY p.id, d.day)` (PostgreSQL-only, excepción cátedra) |
| `services/.../ProductServiceImpl.java` | rama date-active de `searchCatalog` usa el DAO; import nuevo |
| ~~`persistence/src/test/.../ProductJpaDaoTest.java`~~ | **sin cambios** — método eximido de test de persistencia (excepción cátedra) |
| `services/src/test/.../ProductServiceImplTest.java` | actualizar test catálogo date-active (mock + asserts; quitar assert de segments) |

**No requiere:** Flyway, `schema.sql`, cambios de contrato en `ProductService`, controller, JSP, i18n.

---

## 10. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| HSQLDB no soporta `generate_series` / window functions → método sin test de persistencia | Excepción explícita de la cátedra (2026-06-04). Cobertura observable vía service test (mockea el DAO). Verificación manual hecha (300/360) |
| Query PostgreSQL-only (no portable a HSQLDB) | Aceptado: prod es PostgreSQL. El método no se ejecuta nunca en HSQLDB (ningún test lo invoca), así que la suite `persistence` sigue verde |
| Desalineación con `Price.EFFECTIVE_ORDER` (falta `id DESC`) | §2: `ROW_NUMBER` incluye los 3 niveles; smoke confirmó 360 vía `inserted_at` |
| Moneda incorrecta si un producto mezclara monedas | Invariante de dominio (una moneda por producto); `MIN(currency)` + comentario justificando |
| Romper la card al perder `segments` | Verificado: card no usa segments; service test ajustado |
| `totalCount` drift entre páginas | Sin cambios: se mantiene el `totalCount` del DAO tal cual (comentario existente) |
| Tabla `prices` leída por `ProductDao` (capa) | §3: precedente existente (`EFFECTIVE_PRICE_JOIN`); `PriceDao` sigue siendo único escritor; comentar la decisión |
