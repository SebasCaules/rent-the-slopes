# Plan — Sort por `TOTAL_PRICE` paginado en SQL (`ProductJpaDao`)

Referencia: [`analysis_total-price-sort-approaches.md`](analysis_total-price-sort-approaches.md)

## Contexto

El sort por `TOTAL_PRICE` vive hoy íntegramente en `ProductServiceImpl.searchCatalogByTotalPrice` (líneas 483-520): trae **todos** los IDs matching del DAO, carga todos sus precios, ordena en Java y pagina en memoria.

Los profesores exigen que la paginación ocurra **en el DAO** (`findByCriteria` retorna la página correcta, no todos los IDs). Eso requiere que el cómputo del total y el `ORDER BY` vivan en SQL.

Este plan describe los cambios para mover ese trabajo al DAO con dos sub-opciones de query.

---

## Qué cambia

### Antes (actual)

```
searchCatalogByTotalPrice(criteria):
  1. productDao.findIdsByCriteriaWithoutPagination(criteria)   → todos los IDs
  2. priceService.findOverlappingPricesByProductIds(allIds)    → precios de todos
  3. exchangeRateDao.findAllToUsd()                            → tasas
  4. loop Java: computeRentPriceFromPrices por ID
  5. Collections.sort en Java
  6. slice en memoria [offset, offset+pageSize)
  7. productDao.findByIds(pageIds)
  8. productImageService.findByProductIds(pageIds)
```

### Después (target)

```
searchCatalogByTotalPrice(criteria):
  1. productDao.findIdsByCriteriaSortedByTotalPrice(criteria)  → Page<Long> paginado en SQL
  2. productDao.findByIds(pageIds)
  3. productImageService.findByProductIds(pageIds)
  4. priceService.findOverlappingPricesByProductIds(pageIds)   → solo los 12 visibles
     → para poblar CatalogItem.rentTotal en la card
```

`exchangeRateDao` ya no se usa en `ProductServiceImpl` para este path (el JOIN con `exchange_rates` pasa a SQL).

---

## Método nuevo en `ProductDao` y DTO de resultado

```java
// persistence-contracts/.../ProductDao.java
Page<TotalPriceSummary> findByCriteriaSortedByTotalPrice(CatalogCriteria criteria);
```

```java
// persistence-contracts/.../dto/TotalPriceSummary.java
public final class TotalPriceSummary {
    private final long productId;
    private final BigDecimal total;
    private final Currency currency;

    public TotalPriceSummary(final long productId, final BigDecimal total, final Currency currency) {
        this.productId = productId;
        this.total = total;
        this.currency = currency;
    }

    public long getProductId() { return productId; }
    public BigDecimal getTotal() { return total; }
    public Currency getCurrency() { return currency; }
}
```

El CTE ya tiene `total` y `currency` en el paso `totals`. Devolverlos evita que el servicio tenga que relanzar `findOverlappingPricesByProductIds` + `computeRentPriceFromPrices` solo para armar la card del catálogo.

`TotalPriceSummary` vive en `persistence-contracts` porque es el tipo de retorno de este método DAO. `Currency` ya está en `models`, que `persistence-contracts` puede usar.

**Queries resultantes: 3**
1. CTE (data) + CTE (count) — dos round-trips, o 1 si se usa `COUNT(*) OVER ()` (ver §Nota sobre count)
2. `findByIds` → entidades `Product` vía JPA
3. `findByProductIds` → imágenes (siempre separada: relación 1:N mete filas duplicadas en el CTE)

vs 8 queries en la implementación actual (todos los IDs + todos sus precios + rates + products página + images página).

---

## Sub-opción B1 — `generate_series` (PostgreSQL nativo)

### Query de datos

```sql
WITH days AS (
    SELECT generate_series(
        ?::date,    -- dateFrom
        ?::date,    -- dateTo
        INTERVAL '1 day'
    )::date AS day
),
ranked AS (
    SELECT
        p.id                                                        AS product_id,
        d.day,
        pr.amount,
        pr.currency,
        ROW_NUMBER() OVER (
            PARTITION BY p.id, d.day
            ORDER BY CASE WHEN pr.price_to IS NOT NULL THEN 1 ELSE 0 END DESC,
                     pr.inserted_at DESC
        ) AS rn
    FROM products p
    CROSS JOIN days d
    JOIN prices pr
        ON  pr.product_id = p.id
        AND pr.price_from  <= d.day
        AND (pr.price_to IS NULL OR pr.price_to >= d.day)
    /* WHERE generado por buildWhereClause(criteria, params) */
    /* incluye: p.status, p.location, p.category/size, p.gender,
                p.condition, pr.currency, LOWER(p.title) LIKE ...,
                NOT EXISTS blocks solapando */
),
effective AS (
    SELECT product_id, day, amount, currency
    FROM ranked
    WHERE rn = 1
),
totals AS (
    SELECT product_id,
           SUM(amount)      AS total,
           MAX(currency)    AS currency
    FROM effective
    GROUP BY product_id
),
normalized AS (
    SELECT t.product_id,
           t.total,
           t.currency,
           t.total * COALESCE(er.rate, 1.0) AS usd_total
    FROM totals t
    LEFT JOIN exchange_rates er
           ON er.from_currency = t.currency
          AND er.to_currency   = 'USD'
)
SELECT product_id, total, currency
FROM normalized
ORDER BY usd_total <ASC|DESC>, product_id ASC
LIMIT ? OFFSET ?
```

### Query de conteo (para `totalCount`)

```sql
-- mismos CTEs hasta normalized, sin LIMIT/OFFSET
WITH days AS ( ... ),
ranked AS ( ... ),
effective AS ( ... ),
totals AS ( ... ),
normalized AS ( ... )
SELECT COUNT(*) FROM normalized
```

### Problema con HSQLDB

`generate_series` no existe en HSQLDB → los tests de persistencia (`ProductJpaDaoTest`) rompen.

**Solución:** los tests de persistencia para este método se marcan con `@Disabled("generate_series is PostgreSQL-only; run against real PostgreSQL")` o se omiten del test suite. Los tests de **servicio** (`ProductServiceImplTest`) ya mockean el DAO, así que no les afecta.

Si el equipo quiere cobertura en CI con HSQLDB, pasar directamente a B2.

---

## Sub-opción B2 — CTE recursivo (portátil)

Reemplaza `generate_series` por un CTE recursivo estándar SQL. El resto de la query es idéntico a B1.

### Query de datos

```sql
WITH RECURSIVE days(day) AS (
    SELECT CAST(? AS DATE)                               -- dateFrom
    UNION ALL
    SELECT CAST(days.day + INTERVAL '1' DAY AS DATE)
    FROM days
    WHERE days.day < CAST(? AS DATE)                     -- dateTo
),
ranked AS (
    SELECT
        p.id                                             AS product_id,
        d.day,
        pr.amount,
        pr.currency,
        ROW_NUMBER() OVER (
            PARTITION BY p.id, d.day
            ORDER BY CASE WHEN pr.price_to IS NOT NULL THEN 1 ELSE 0 END DESC,
                     pr.inserted_at DESC
        ) AS rn
    FROM products p
    CROSS JOIN days d
    JOIN prices pr
        ON  pr.product_id = p.id
        AND pr.price_from  <= d.day
        AND (pr.price_to IS NULL OR pr.price_to >= d.day)
    /* WHERE generado por buildWhereClause(criteria, params) */
),
effective AS (
    SELECT product_id, day, amount, currency
    FROM ranked
    WHERE rn = 1
),
totals AS (
    SELECT product_id,
           SUM(amount)      AS total,
           MAX(currency)    AS currency
    FROM effective
    GROUP BY product_id
),
normalized AS (
    SELECT t.product_id,
           t.total,
           t.currency,
           t.total * COALESCE(er.rate, 1.0) AS usd_total
    FROM totals t
    LEFT JOIN exchange_rates er
           ON er.from_currency = t.currency
          AND er.to_currency   = 'USD'
)
SELECT product_id, total, currency
FROM normalized
ORDER BY usd_total <ASC|DESC>, product_id ASC
LIMIT ? OFFSET ?
```

### Query de conteo

```sql
WITH RECURSIVE days(day) AS ( ... ),
ranked AS ( ... ),
effective AS ( ... ),
totals AS ( ... ),
normalized AS ( ... )
SELECT COUNT(*) FROM normalized
```

### Compatibilidad con HSQLDB

`WITH RECURSIVE` es SQL estándar. HSQLDB 2.3.x lo soporta.
`INTERVAL '1' DAY` es SQL estándar. HSQLDB lo soporta.
`ROW_NUMBER() OVER (PARTITION BY ... ORDER BY ...)` está soportado en HSQLDB 2.3.x.
`CAST(? AS DATE)` es SQL estándar.

Los tests de persistencia corren sin cambios.

---

## Cómo integrar `buildWhereClause` en la query CTE

El método `buildWhereClause(criteria, params)` ya existe y devuelve un `String` con `?` posicionales y llena `params`. Se puede reusar directamente:

```java
// En ProductJpaDao
public Page<Long> findIdsByCriteriaSortedByTotalPrice(final CatalogCriteria criteria) {
    final LocalDate dateFrom = criteria.getDateFrom();
    final LocalDate dateTo   = criteria.getDateTo();
    final String dir = (criteria.getDirection() == OrderDirection.DESC) ? "DESC" : "ASC";

    // params para el CTE recursivo: dateFrom, dateTo (2 params) + whereParams + dateTo, dateFrom (LIMIT/OFFSET al final)
    final List<Object> whereParams = new ArrayList<>();
    final String where = buildWhereClause(criteria, whereParams);
    // Note: buildWhereClause ya agrega el NOT EXISTS blocks cuando dateFrom/dateTo != null.
    // Para TOTAL_PRICE siempre son != null, así que siempre se incluye.

    final String cte =
        "WITH RECURSIVE days(day) AS ("
        + " SELECT CAST(? AS DATE)"
        + " UNION ALL"
        + " SELECT CAST(days.day + INTERVAL '1' DAY AS DATE)"
        + " FROM days WHERE days.day < CAST(? AS DATE)"
        + "),"
        + "ranked AS ("
        + " SELECT p.id AS product_id, d.day, pr.amount, pr.currency,"
        + " ROW_NUMBER() OVER (PARTITION BY p.id, d.day"
        + "   ORDER BY CASE WHEN pr.price_to IS NOT NULL THEN 1 ELSE 0 END DESC, pr.inserted_at DESC) AS rn"
        + " FROM products p CROSS JOIN days d"
        + " JOIN prices pr ON pr.product_id = p.id"
        + "   AND pr.price_from <= d.day AND (pr.price_to IS NULL OR pr.price_to >= d.day)"
        + where       // <-- WHERE p.status = ? AND ... (incluye NOT EXISTS blocks)
        + "),"
        + "effective AS (SELECT product_id, day, amount, currency FROM ranked WHERE rn = 1),"
        + "totals AS (SELECT product_id, SUM(amount) AS total, MAX(currency) AS currency"
        + "  FROM effective GROUP BY product_id),"
        + "normalized AS ("
        + " SELECT t.product_id, t.total * COALESCE(er.rate, 1.0) AS usd_total"
        + " FROM totals t"
        + " LEFT JOIN exchange_rates er ON er.from_currency = t.currency AND er.to_currency = 'USD'"
        + ")";

    // --- count query ---
    final Query countQuery = em.createNativeQuery(cte + " SELECT COUNT(*) FROM normalized");
    int p = 1;
    countQuery.setParameter(p++, dateFrom);   // days CTE dateFrom
    countQuery.setParameter(p++, dateTo);     // days CTE dateTo
    for (final Object param : whereParams) {
        countQuery.setParameter(p++, param);
    }
    final long total = ((Number) countQuery.getSingleResult()).longValue();

    // --- data query ---
    final Query dataQuery = em.createNativeQuery(
        cte + " SELECT product_id, total, currency FROM normalized ORDER BY usd_total " + dir + ", product_id ASC");
    p = 1;
    dataQuery.setParameter(p++, dateFrom);
    dataQuery.setParameter(p++, dateTo);
    for (final Object param : whereParams) {
        dataQuery.setParameter(p++, param);
    }
    dataQuery.setFirstResult((criteria.getPageNumber() - 1) * criteria.getPageSize());
    dataQuery.setMaxResults(criteria.getPageSize());

    @SuppressWarnings("unchecked")
    final List<Object[]> rows = dataQuery.getResultList();
    final List<TotalPriceSummary> summaries = rows.stream()
            .map(row -> new TotalPriceSummary(
                    ((Number) row[0]).longValue(),
                    (BigDecimal) row[1],
                    Currency.valueOf((String) row[2])))
            .collect(Collectors.toList());
    return new Page<>(summaries, criteria.getPageNumber(), criteria.getPageSize(), total);
}
```

**Nota importante sobre `buildWhereClause` y el alias `pr`:**
`buildWhereClause` agrega `AND pr.currency IN (...)` cuando hay filtro de moneda. En la query CTE el alias `pr` viene del `JOIN prices pr` dentro del `ranked` CTE. Aplica antes del windowing, pero dado que la invariante garantiza una sola moneda por producto activo, filtra correctamente.

---

## Cambios en `ProductServiceImpl.searchCatalog`

### Por qué se elimina `searchCatalogByTotalPrice`

El método privado existía porque el path de TOTAL_PRICE era **radicalmente distinto** al resto: loads masivos en memoria, sort en Java, slice en Java. Esa diferencia justificaba extraerlo.

Después del refactor, esa distinción desaparece: el path pasa a ser el mismo patrón que los demás (DAO devuelve página → cargar entities → cargar imágenes → cargar precios → armar items). No hay razón para mantenerlo como función separada; se integra inline en `searchCatalog` como una tercera rama, simétrica a las otras dos.

### Estructura resultante de `searchCatalog`

Tres ramas inline, ningún helper privado para este flujo:

```
Rama 1 — date filter activo + TOTAL_PRICE sort
  → productDao.findIdsByCriteriaSortedByTotalPrice(criteria)  [Page<Long> paginado en SQL]
  → productDao.findByIds(pageIds)
  → productImageService.findByProductIds(pageIds)
  → priceService.findOverlappingPricesByProductIds(pageIds, dateFrom, dateTo)
  → build CatalogItems con rentTotal

Rama 2 — date filter activo + cualquier otro sort
  → productDao.findByCriteria(criteria)                       [Page<Product> paginado en SQL]
  → productImageService.findByProductIds(ids)
  → priceService.findOverlappingPricesByProductIds(ids, dateFrom, dateTo)
  → build CatalogItems con rentTotal

Rama 3 — sin date filter
  → productDao.findByCriteria(criteria)                       [Page<Product> paginado en SQL]
  → productImageService.findByProductIds(ids)
  → priceService.getEffectivePricesMap(ids, LocalDate.now())
  → build CatalogItems con effectivePrice (sin rentTotal)
```

Rama 1 en código:

```java
if (dateFilterActive && normalized.getOrderBy() == CatalogOrderBy.TOTAL_PRICE) {
    final Page<TotalPriceSummary> summaryPage =
            productDao.findByCriteriaSortedByTotalPrice(normalized);
    if (summaryPage.getContent().isEmpty()) {
        return new Page<>(Collections.emptyList(), summaryPage.getPageNumber(),
                summaryPage.getPageSize(), summaryPage.getTotalCount());
    }

    final List<Long> pageIds = summaryPage.getContent().stream()
            .map(TotalPriceSummary::getProductId).collect(Collectors.toList());
    final Map<Long, TotalPriceSummary> summaryById = summaryPage.getContent().stream()
            .collect(Collectors.toMap(TotalPriceSummary::getProductId, s -> s));

    final List<Product> products = productDao.findByIds(pageIds);
    final Map<Long, Product> productById = products.stream()
            .collect(Collectors.toMap(Product::getId, p -> p));
    final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(pageIds);

    // total y currency vienen del DAO directamente — no necesitamos findOverlappingPricesByProductIds
    final List<CatalogItem> items = new ArrayList<>();
    for (final Long id : pageIds) {
        final Product p = productById.get(id);
        if (p == null) continue;    // eliminado entre las dos queries: edge case de concurrencia
        final TotalPriceSummary s = summaryById.get(id);
        final RentPriceResult rentTotal =
                new RentPriceResult(s.getTotal(), s.getCurrency(), Collections.emptyList());
        items.add(new CatalogItem(
                rebuild(p, imagesMap.getOrDefault(id, Collections.emptyList()), null),
                rentTotal));
    }
    return new Page<>(items, summaryPage.getPageNumber(),
            summaryPage.getPageSize(), summaryPage.getTotalCount());
}
```

Sin `NoPriceForRentRangeException`: el CTE solo incluye productos que tienen al menos un precio solapando el rango (sin precio no aparecen en `ranked`), así que `total != null` está garantizado por la query.

`exchangeRateDao` y `findOverlappingPricesByProductIds` ya no se usan en este path. Eliminar la inyección de `exchangeRateDao` del servicio si no se usa en otro método.

---

## Nota sobre count

Hay dos opciones para obtener `totalCount`:

**Opción A — dos queries separadas** (más simple, la descripta arriba): una query CTE con `LIMIT`/`OFFSET` para los datos, otra con `SELECT COUNT(*) FROM normalized` para el conteo. Ambas son idénticas en su CTE, PostgreSQL y HSQLDB las soportan sin problemas.

**Opción B — una sola query con window function** (evita un round-trip):

```sql
normalized AS (
    SELECT t.product_id, t.total, t.currency,
           t.total * COALESCE(er.rate, 1.0) AS usd_total,
           COUNT(*) OVER ()                 AS total_count   -- ← total en cada fila
    FROM totals t LEFT JOIN exchange_rates er ON ...
)
SELECT product_id, total, currency, total_count
FROM normalized
ORDER BY usd_total ASC, product_id ASC
LIMIT ? OFFSET ?
```

El `total_count` es idéntico en todas las filas; se lee de `row[3]` de la primera. HSQLDB 2.3.x soporta `COUNT(*) OVER ()` (SQL estándar). Si se confirma compatibilidad, esta opción reduce a **2 queries** (data+count combinados · `findByIds` · images). Si hay dudas, usar Opción A.

---

## Archivos a modificar

| Archivo | Cambio |
|---|---|
| `persistence-contracts/.../dto/TotalPriceSummary.java` | **nuevo** — 3 campos: `productId`, `total`, `currency` |
| `persistence-contracts/.../ProductDao.java` | + `Page<TotalPriceSummary> findByCriteriaSortedByTotalPrice(CatalogCriteria criteria)` |
| `persistence/.../ProductJpaDao.java` | impl del método (B1 o B2) |
| `services/.../ProductServiceImpl.java` | inline Rama 1 en `searchCatalog`; eliminar `searchCatalogByTotalPrice`; quitar inyección `exchangeRateDao` |
| `persistence/src/test/.../ProductJpaDaoTest.java` | tests del nuevo método (ver §Tests) |
| `services/src/test/.../ProductServiceImplTest.java` | actualizar mocks para el nuevo flujo |

**No requiere:** Flyway migration, cambios en `schema.sql`, cambios en el contrato de `ProductService`, cambios en el controller, cambios en JSPs.

---

## Implementación paso a paso

### Paso 1 — Agregar método al contrato

`ProductDao.java`: agregar firma `Page<Long> findIdsByCriteriaSortedByTotalPrice(CatalogCriteria criteria)`.

Sin implementación todavía. `mvn clean test` rojo (no compila).

### Paso 2 — Implementar en `ProductJpaDao`

Agregar el método con la query CTE (B1 o B2 según lo elegido). Ver el bloque de código Java de la sección anterior.

`mvn clean test -pl persistence` verde.

### Paso 3 — Tests de persistencia para el nuevo método

Ver §Tests. `mvn clean test -pl persistence` verde con los nuevos tests.

### Paso 4 — Simplificar `searchCatalogByTotalPrice` en `ProductServiceImpl`

Reemplazar el cuerpo actual (loop + sort + slice + exchangeRateDao) por la versión de ~30 líneas descrita arriba.

Quitar la inyección `@Autowired private ExchangeRateDao exchangeRateDao` si queda sin uso.

`mvn clean test` verde.

### Paso 5 — Actualizar tests de servicio

Los tests existentes de `searchCatalogByTotalPrice` mockeaban `productDao.findIdsByCriteriaWithoutPagination` y `exchangeRateDao.findAllToUsd()`. Ahora deben mockear `productDao.findIdsByCriteriaSortedByTotalPrice`. Ver §Tests.

`mvn clean test` verde.

---

## Tests

### Tests de persistencia (`ProductJpaDaoTest`)

Cubrir los 8 escenarios de paginación estándar (`docs/testing.md` §Pagination Tests) usando `PAGE_SIZE = 2`.

Escenarios mínimos:

```java
private static final int PAGE_SIZE = 2;

// happy path: primer página devuelve los IDs ordenados ASC por total
testFindIdsByCriteriaSortedByTotalPriceWhenFirstPageAscReturnsOrderedIds

// segundo página
testFindIdsByCriteriaSortedByTotalPriceWhenSecondPageReturnsSlice

// dirección DESC
testFindIdsByCriteriaSortedByTotalPriceWhenDescReversesOrder

// sin matches (sin precios en el rango)
testFindIdsByCriteriaSortedByTotalPriceWhenNoProductsHavePricesReturnsEmpty

// productos con blocks solapando quedan excluidos
testFindIdsByCriteriaSortedByTotalPriceWhenBlockedProductsAreExcluded
```

Todos usan fixtures de `populator.sql`. Los productos necesitan tener `prices` con `price_from`/`price_to` que solapen con el rango de test (por la invariante de `populator.sql`, todo producto tiene al menos un precio default con `price_to = NULL` desde `2020-01-01`, así que cualquier rango >= 2020-01-01 tiene precios).

**Para B1 solamente:** marcar los tests con `@Disabled("generate_series is PostgreSQL-only")` si el proyecto corre CI con HSQLDB.

### Tests de servicio (`ProductServiceImplTest`)

Reemplazar los tests que mockeaban `findIdsByCriteriaWithoutPagination` + `exchangeRateDao.findAllToUsd`:

```java
// testSearchCatalogWhenOrderByTotalPriceAscSortsByUsdNormalizedTotal
// → mock: productDao.findIdsByCriteriaSortedByTotalPrice returns Page([id1, id2], ...)
//         productDao.findByIds([id1, id2]) returns [p1, p2]
//         productImageService.findByProductIds([id1, id2]) returns map
//         priceService.findOverlappingPricesByProductIds([id1, id2], ...) returns pricesMap
// → assert: items.get(0) tiene el rentTotal esperado

// testSearchCatalogWhenOrderByTotalPriceReturnsEmptyPageWhenNoMatches
// → mock: productDao.findIdsByCriteriaSortedByTotalPrice returns Page([], 1, 12, 0)
// → assert: resultado es Page vacía

// testSearchCatalogWhenOrderByTotalPriceComputeFailsExcludesItem
// → mock: priceService.findOverlappingPricesByProductIds devuelve lista vacía para un ID
//         (computeRentPriceFromPrices lanzará NoPriceForRentRangeException internamente)
// → assert: el item queda fuera del resultado (sin verificar el WARN con Mockito.verify)
```

Regla: sin `Mockito.verify`. Sin `exchangeRateDao` mock (ya no se usa en el path).

---

## Comparación rápida B1 vs B2

| | B1 `generate_series` | B2 CTE recursivo |
|---|---|---|
| Sintaxis de la query | Más corta y legible | Ligeramente más larga |
| Compatible HSQLDB | No | Sí |
| Tests de persistencia | Requieren `@Disabled` o PostgreSQL en CI | Corren con HSQLDB sin cambios |
| Rendimiento en rangos largos | Similar | Similar (mismo plan de ejecución en PG) |
| Riesgo | Tests de DAO no se corren en CI local | Ninguno |

**Recomendación:** usar **B2** (CTE recursivo). La query es un poco más larga pero los tests de persistencia corren sin necesidad de PostgreSQL en CI local, que es el setup actual del proyecto.
