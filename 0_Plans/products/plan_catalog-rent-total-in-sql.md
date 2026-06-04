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
| **`PriceService` / `PriceDao`** | `findOverlappingPricesByProductIds` (único consumidor: `searchCatalog`) | queda **sin uso en producción** (sigue habiendo tests). Decisión de borrarlo: checkpoint opcional final, no bloqueante. |
| **`computeRentPriceFromPrices`** | usado por `searchCatalog` **y** `computeRentPrice` (quote, single product) | se mantiene **intacto** — sigue siendo la fuente para el endpoint `/quote` (single product, necesita `segments`). El refactor NO lo toca. |

### Tensión de capas (anticipar finding de la cátedra)

"Cada tabla tiene un único DAO" aplica a **escrituras**. `ProductJpaDao` ya **lee/joinea** `prices` en `findByCriteria` (`EFFECTIVE_PRICE_JOIN`, filtro de moneda, price-range, sort PRICE). Agregar el cálculo de total ahí es consistente con ese precedente. `PriceDao` sigue siendo el **único escritor** de `prices`.

**Por qué en `ProductDao` y no en `PriceDao`:** el objetivo final es ordenar por total **antes** de paginar. El `ORDER BY total` + `LIMIT/OFFSET` tiene que vivir en la **misma query** que aplica el criteria y pagina — eso es `findByCriteria`, en `ProductDao`. Poner el total en `PriceDao` solo serviría para el path por-IDs (card) y obligaría a ordenar en memoria, que es justo lo que queremos evitar. Documentar este comentario en el método para que el reviewer entienda la decisión.

---

## 4. Diseño de la query (native — días en Java + `VALUES` inline + subquery correlacionada)

> **⚠️ Cambio respecto del plan original tras el Checkpoint 0 (spike ejecutado en HSQLDB 2.3.1).**
> El diseño con **CTE recursivo** + **`ROW_NUMBER() OVER (PARTITION BY …)`** **NO es viable** en la BD de tests:
> - `WITH RECURSIVE days(...)` → **"General error" en runtime** (recursive CTE roto en HSQLDB 2.3.1; arreglado recién en 2.3.4+). Falla hasta un simple `SELECT COUNT(*) FROM days`.
> - `ROW_NUMBER() OVER (PARTITION BY …)` → **`unexpected token: PARTITION`** (window functions con partición no soportadas en 2.3.1).
> - `generate_series` → PostgreSQL-only, descartado de entrada.
>
> El codebase ya evita window functions por esta razón: `EFFECTIVE_PRICE_JOIN` usa una **subquery correlacionada `pr.id = (SELECT … ORDER BY … LIMIT 1)`**. Adoptamos el mismo patrón.

### Enfoque confirmado (probado: 300 single, 300 multi-producto, 360 desempate `inserted_at`)

1. **Enumerar los días del rango `[from, to]` en Java** (mera secuencia de calendario — NO es lógica de negocio) y pasarlos como tabla **inline `VALUES(...)`** de `DATE`, un parámetro por día.
2. Para cada `(producto, día)`, elegir el precio efectivo con una **subquery correlacionada** idéntica en orden a `Price.EFFECTIVE_ORDER` (incluyendo el 3er nivel `id DESC` — ver §2).
3. `SUM(amount)` y `MIN(currency)` agrupando por producto.

```sql
SELECT p.id AS product_id,
       SUM(pr.amount) AS total,
       MIN(pr.currency) AS currency
FROM products p
CROSS JOIN (VALUES (CAST(? AS DATE)), (CAST(? AS DATE)), … ) AS d(day)   -- un ? por día (Java)
JOIN prices pr ON pr.id = (
    SELECT p2.id FROM prices p2
     WHERE p2.product_id = p.id
       AND p2.price_from <= d.day
       AND (p2.price_to IS NULL OR p2.price_to >= d.day)
     ORDER BY CASE WHEN p2.price_to IS NOT NULL THEN 1 ELSE 0 END DESC,  -- especial > default
              p2.inserted_at DESC,                                       -- más reciente
              p2.id DESC                                                 -- id más alto
     LIMIT 1)
WHERE p.id IN (?, ?, …)                                                  -- ids de la página
GROUP BY p.id
```

> **Importante (probado en spike):** la subquery correlacionada **debe** referenciar `d.day` de una tabla **inline `VALUES`** (o cualquier tabla no-recursiva). Si `d.day` viene de un CTE recursivo, HSQLDB 2.3.1 tira "General error". Por eso los días se enumeran en Java.

### Forma del parámetro / construcción en el DAO

- Construir el fragmento `(VALUES (CAST(? AS DATE)), …)` dinámicamente con `numDays` placeholders y bindear cada día (`java.sql.Date.valueOf(localDate)`), iterando `from..to` inclusive.
- `p.id IN (?, …)` con un placeholder por id de la página (igual que ya se hace en otros métodos).
- Total de parámetros = `numDays + numIds`. Acotado: el filtro de fechas del catálogo cubre duraciones de alquiler razonables (días/semanas); incluso 365 días + 12 ids está muy por debajo de cualquier límite JDBC. Si se quisiera blindar, cap del rango en el form/validador (fuera de alcance).
- Reusar `em.createNativeQuery(...)` con parámetros **posicionales** (`?1, ?2, …`) o un helper de binding; mantener el estilo del método `findByCriteria` vecino.

### Notas de equivalencia con `computeRentPriceFromPrices`

- **`SUM(amount)`** sobre los días efectivos = `Σ días` del amount efectivo de cada día. En Java, `computeRentPriceFromPrices` hace `Σ segmentos (amount × días)`. Idénticos: cada día aporta el amount de su precio efectivo; sumar por segmento o día a día da el mismo número (verificado: 300 = 100×3; 360 = 120×3).
- **Selección de precio efectivo:** la subquery correlacionada (`CASE special DESC, inserted_at DESC, id DESC LIMIT 1`) es exactamente `max(Price.EFFECTIVE_ORDER)`. El spike confirmó el desempate por `inserted_at` con el producto 20 (gana el especial insertado más tarde → 360, no 240).
- **Moneda — `MIN(currency)`:** la regla exacta es "moneda del primer precio efectivo (día más temprano)". Por invariante de dominio, un producto activo tiene **una sola moneda** (el default la define; los especiales la heredan en `createProduct`/`updateProduct`), así que `MIN(currency) == moneda del primer día`. Dejar **un comentario** justificando el `MIN` con esta invariante.
- **Rango de días:** enumeración `from..to` inclusive = exactamente los días de `[from, to]`, igual que los breakpoints clampeados de Java.
- **Predicado de solape:** `price_from <= day AND (price_to IS NULL OR price_to >= day)` = mismo filtro por día que el `.filter(...)` de Java.
- **Sin guard de ausencia:** por invariante, todo producto en `:ids` produce ≥1 fila → una fila por producto en el resultado. No hay `NoPriceForRentRangeException`.

### Por qué ID-scoped ahora (y cómo prepara el sort)

El núcleo reusable es: **inline-VALUES días × `products` × subquery correlacionada → `SUM` GROUP BY producto**. La versión ID-scoped:
- es **testeable de forma aislada** contra el populator (pasás IDs explícitos),
- produce **exactamente** el `total`/`currency` que hoy calcula Java (verificable 1:1),
- usa solo construcciones que el spike ya validó en HSQLDB 2.3.1.

Para el sort futuro, el mismo esqueleto se promueve: reemplazar `WHERE p.id IN (:ids)` por el `WHERE` del criteria (reusando `buildWhereClause`), envolver con `LEFT JOIN exchange_rates` para `total * COALESCE(er.rate,1.0) AS usd_total`, y `ORDER BY usd_total <dir>, p.id ASC LIMIT ? OFFSET ?`. **Eso es el otro plan, no este.** Acá dejamos el fragmento SQL (inline-VALUES + subquery correlacionada) extraído en un `private static String`/helper reutilizable.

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

### 7.1 Persistencia — `ProductJpaDaoTest` (nuevo método `computeRentTotals`)

Tests unitarios contra el populator (sin mutar tablas; solo lectura). Usar IDs explícitos del populator y declarar constantes. Casos:

1. **`testComputeRentTotalsWhenDefaultOnlyPriceReturnsAmountTimesDays`**
   Producto 1 (default 100 ARS, `2020-01-01..NULL`), rango p.ej. `2026-06-01..2026-06-03` (3 días) → total `300`, currency `ARS`. (Refleja el assert del service test actual.)

2. **`testComputeRentTotalsWhenSpecialCoversRangePicksSpecial`**
   Producto 17 (default id18 @50 + especial id19 @80 `2030-01-10..2030-01-20`), rango `2030-01-10..2030-01-12` (3 días) → especial gana al default → total `240` ARS.

3. **`testComputeRentTotalsWhenTwoSpecialsSameRangePicksMostRecentInsertedAt`**
   Producto 20: especial id25 @80 (`inserted_at 2025-01-01`) y especial id26 @120 (`inserted_at 2025-06-01`), ambos `2030-01-10..2030-01-20`. Rango `2030-01-10..2030-01-20` (11 días) → gana id26 por `inserted_at` más reciente → total `1320` ARS. **Este test valida el desempate de la regla 2** (y, junto con el §2, por qué el `id DESC` debe estar).

4. **`testComputeRentTotalsWhenRangeSpansSpecialAndDefaultSumsPerDay`**
   Producto 17, rango que arranca antes del especial y entra en él (p.ej. `2030-01-08..2030-01-11`): días 8-9 default @50, días 10-11 especial @80 → total `2*50 + 2*80 = 260` ARS. Valida el `SUM` día-a-día mezclando segmentos.

5. **`testComputeRentTotalsWhenMultipleIdsReturnsSummaryPerProduct`**
   `ids = [1, 2]` (100 ARS / 50 USD), rango de N días → mapa con 2 entradas, cada una con su moneda. Valida partición por producto y que la moneda no se "filtre" entre productos.

6. **(opcional) `testComputeRentTotalsWhenEmptyIdsReturnsEmptyMap`** — guard de `ids` vacío (early-return en el DAO, sin tocar la BD).

Convenciones (`docs/testing.md`): AAA, constantes para IDs/tablas, comparación exacta de la colección/mapa, `final` en resultados. **No** usar otro método del DAO para preparar/verificar. Como es un read-test, **todo sale del populator** (no insertar en Arrange). Los fixtures 17/18/20/21 ya existen y cubren los escenarios — no agregar fixtures nuevos salvo que falte un rango "limpio" para el caso 1 (verificar que `2026-06-*` no choque con blocks; si choca, elegir otro rango futuro sin block).

> ✅ **Checkpoint 0 ya confirmó el dialecto** (spike ejecutado): el enfoque inline-VALUES + subquery correlacionada corre en HSQLDB 2.3.1 y los casos 1/3/5 ya se validaron a mano en el spike (300, 360, multi-producto). Estos tests formalizan esa verificación contra el método real.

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
- ✅ **Días en Java → `VALUES(…)` inline + subquery correlacionada de precio efectivo + `GROUP BY` + `SUM`** → corre y da los valores correctos (300 single, 300 multi-producto con GROUP BY, 360 desempate `inserted_at` producto 20).
**Decisión:** adoptar el enfoque inline-VALUES + subquery correlacionada de §4. El diseño original (CTE recursivo / window) queda descartado y documentado.

### Checkpoint 1 — DTO + contrato ✅ HECHO
- Creado `RentTotalSummary` en `persistence-contracts/.../dto/`.
- Agregada firma `computeRentTotals(...)` a `ProductDao`.
- `ProductJpaDao` implementa un stub que tira `UnsupportedOperationException` (placeholder de Checkpoint 2) para mantener verde el resto del build.

### Checkpoint 2 — Implementación en `ProductJpaDao`
- Implementar `computeRentTotals` con el SQL de §4 (inline-VALUES días + subquery correlacionada + `GROUP BY` + `SUM`).
- Extraer el fragmento SQL reutilizable (inline-VALUES + subquery correlacionada) a un `private static String`/helper (preparación para el sort futuro; comentar la intención).
- Guard `ids` vacío → `Collections.emptyMap()` sin tocar la BD.
- `mvn test -pl persistence` compila.

### Checkpoint 3 — Tests de persistencia
- Escribir los casos 1-6 de §7.1.
- `mvn test -pl persistence -Dtest=ProductJpaDaoTest` verde.
- **Verificación de equivalencia:** confirmar que los totales del SQL coinciden con lo que daba `computeRentPriceFromPrices` para los mismos fixtures/rangos (el caso 1 ya replica el `300 ARS` del service test).

### Checkpoint 4 — Wire en el servicio
- Cambiar la rama date-active de `searchCatalog` (§6).
- Actualizar el import (`RentTotalSummary`) y dejar `computeRentPriceFromPrices`/`findOverlappingPrices` intactos.
- Actualizar el service test (§7.2).
- `mvn test` (todo) verde.

### Checkpoint 5 — Verificación funcional (manual / opcional)
- `cd webapp && mvn jetty:run`, abrir catálogo con `?dateFrom=...&dateTo=...`, confirmar que las cards muestran el mismo total/moneda que antes del refactor (comparar contra `main`).

### Checkpoint 6 — Limpieza (opcional, no bloqueante)
- `findOverlappingPricesByProductIds` quedó sin uso en producción. Decidir:
  - **(a)** borrarlo de `PriceService` + `PriceServiceImpl` + `PriceDao` + `PriceJpaDao` + sus tests, o
  - **(b)** dejarlo (lo reusa el sort futuro si se prefiere otra estrategia).
- Recomendación: **(b) dejarlo por ahora** — minimiza blast radius y el plan del sort puede decidir. Si se borra, hacerlo en commit separado.

---

## 9. Archivos a tocar

| Archivo | Cambio |
|---|---|
| `persistence-contracts/.../dto/RentTotalSummary.java` | **nuevo** DTO (`productId`, `total`, `currency`) |
| `persistence-contracts/.../ProductDao.java` | **+** `Map<Long,RentTotalSummary> computeRentTotals(...)` |
| `persistence/.../ProductJpaDao.java` | **impl** SQL (inline-VALUES días + subquery correlacionada); extraer fragmento a `private static String` |
| `services/.../ProductServiceImpl.java` | rama date-active de `searchCatalog` usa el DAO; import nuevo |
| `persistence/src/test/.../ProductJpaDaoTest.java` | **+** 5-6 tests de `computeRentTotals` |
| `services/src/test/.../ProductServiceImplTest.java` | actualizar test catálogo date-active (mock + asserts; quitar assert de segments) |

**No requiere:** Flyway, `schema.sql`, cambios de contrato en `ProductService`, controller, JSP, i18n.

---

## 10. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| HSQLDB no soporta CTE recursivo / window functions | ✅ Resuelto en Checkpoint 0: descartados; se usa inline-VALUES días + subquery correlacionada (probado en 2.3.1) |
| Cantidad de parámetros crece con el rango (`numDays + numIds`) | Acotado por duraciones de alquiler razonables; muy por debajo del límite JDBC. Cap opcional en el form (fuera de alcance) |
| Desalineación con `Price.EFFECTIVE_ORDER` (falta `id DESC`) | §2: incluir los 3 niveles; caso de test 3 ejercita el desempate (spike confirmó 360 vía `inserted_at`) |
| Moneda incorrecta si un producto mezclara monedas | Invariante de dominio (una moneda por producto); `MIN(currency)` + comentario justificando |
| Romper la card al perder `segments` | Verificado: card no usa segments; service test ajustado |
| `totalCount` drift entre páginas | Sin cambios: se mantiene el `totalCount` del DAO tal cual (comentario existente) |
| Tabla `prices` leída por `ProductDao` (capa) | §3: precedente existente (`EFFECTIVE_PRICE_JOIN`); `PriceDao` sigue siendo único escritor; comentar la decisión |
