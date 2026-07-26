# Análisis — Sort por `TOTAL_PRICE`: en memoria vs. en SQL

## Contexto

El sort por `TOTAL_PRICE` es fundamentalmente distinto al sort por `PRICE`:

- **`PRICE`** ordena por `pr.amount * COALESCE(er.rate, 1.0)` — un valor que ya existe como columna en la BD y se puede poner directamente en `ORDER BY`.
- **`TOTAL_PRICE`** ordena por la suma de segmentos de precio sobre un rango de fechas. Ese valor **no existe en ninguna columna**: hay que calcularlo recorriendo los breakpoints del rango y eligiendo el precio efectivo por segmento (algoritmo de `computeRentPriceFromPrices`).

Dos opciones para resolver el `ORDER BY` y la paginación.

---

## Opción A — Sort en memoria (implementación actual)

### Flujo

```
1. productDao.findIdsByCriteriaWithoutPagination(criteria)
       → SELECT p.id FROM products p <WHERE> (sin LIMIT/OFFSET)
         devuelve todos los IDs que matchean los filtros (disponibilidad incluida)

2. priceService.findOverlappingPricesByProductIds(allIds, dateFrom, dateTo)
       → 1 query batch para todos los IDs

3. exchangeRateDao.findAllToUsd()
       → 1 query

4. Loop en Java:
   - por cada ID, computeRentPriceFromPrices(id, dateFrom, dateTo, prices)
   - sort key = total × rate.getOrDefault(currency, BigDecimal.ONE)
   - excluir productos sin precio en el rango (WARN + skip)

5. Collections.sort en Java por la sort key, respetando direction

6. Slice [offset, offset+pageSize) en memoria

7. productDao.findByIds(pageIds)  ← solo los 12 de la página visible
8. productImageService.findByProductIds(pageIds)
```

**Total queries: 5** (ids sin paginar + prices batch + rates + entities página + images página)

### Pros

- **Single source of truth:** `computeRentPriceFromPrices` vive solo en Java. Si cambia la lógica de precios (nueva regla de prioridad, nuevo tipo de precio), se toca un solo lugar.
- **Compatible con HSQLDB.** Los tests de persistencia corren sin cambios.
- **Simple de razonar.** La lógica de sort es código Java legible; no hay SQL que interpretar.
- **Exactamente correcto.** Usa el mismo algoritmo que se usa al crear una reserva real.

### Contras

- **Carga todos los IDs matching en memoria.** Si hay 500 productos activos disponibles para esas fechas, se cargan 500 IDs + sus rows de precios.
- **Batch de precios crece con el catálogo.** Para N productos × P precios solapados cada uno = N×P rows traídas de BD, aunque solo se van a mostrar 12.
- **CPU O(N log N)** para el sort Java sobre todos los matching (aunque para catálogos típicos esto es despreciable).
- **No escala para catálogos masivos.** A partir de ~10,000 productos disponibles la combinación de memoria + batch query pesa.

---

## Opción B — Sort en SQL con `generate_series` (PostgreSQL nativo)

### Idea

Calcular el total directamente en la BD enumerando cada día del rango, eligiendo el precio efectivo por día, sumando y ordenando. El `LIMIT`/`OFFSET` vive en SQL, igual que para el sort por `PRICE`.

### La query

```sql
WITH days AS (
    SELECT generate_series(
        ?::date,               -- dateFrom
        ?::date,               -- dateTo
        INTERVAL '1 day'
    )::date AS day
),

-- Para cada producto × día, rankear sus precios y quedarse con el efectivo.
-- Efectivo = is_special DESC (price_to IS NOT NULL primero), inserted_at DESC.
ranked AS (
    SELECT
        p.id                                        AS product_id,
        d.day,
        pr.amount,
        pr.currency,
        ROW_NUMBER() OVER (
            PARTITION BY p.id, d.day
            ORDER BY (pr.price_to IS NOT NULL) DESC,
                     pr.inserted_at DESC
        ) AS rn
    FROM products p
    CROSS JOIN days d
    JOIN prices pr
        ON  pr.product_id = p.id
        AND pr.price_from  <= d.day
        AND (pr.price_to IS NULL OR pr.price_to >= d.day)
    WHERE p.status = 'ACTIVE'
      -- filtros de catálogo (location, category, currency, etc.)
      AND NOT EXISTS (
            SELECT 1 FROM blocks b
            WHERE b.product_id = p.id
              AND b.block_from <= ?    -- dateTo
              AND b.block_to   >= ?    -- dateFrom
      )
),

-- Un row por (product_id, day) con el precio efectivo
effective AS (
    SELECT product_id, day, amount, currency
    FROM ranked
    WHERE rn = 1
),

-- Total por producto (invariante: una sola currency por producto activo)
totals AS (
    SELECT product_id, SUM(amount) AS total, MAX(currency) AS currency
    FROM effective
    GROUP BY product_id
),

-- Normalizar a USD para sort comparablemente entre monedas
normalized AS (
    SELECT t.product_id,
           t.total * COALESCE(er.rate, 1.0) AS usd_total
    FROM totals t
    LEFT JOIN exchange_rates er
           ON er.from_currency = t.currency
          AND er.to_currency   = 'USD'
)

SELECT product_id
FROM normalized
ORDER BY usd_total ASC   -- o DESC
LIMIT 12 OFFSET 0        -- página solicitada
```

El `COUNT(*)` para `totalCount` requiere un CTE separado sin `LIMIT`/`OFFSET` envuelto en `SELECT COUNT(*) FROM (...)`.

**Total queries: 3** (ids paginados + entities página + images página)

### Pros

- **Verdadera paginación en BD.** Solo se traen los 12 IDs de la página, el resto queda en el motor.
- **Escala para catálogos grandes.** El servidor de BD es el lugar correcto para hacer sort + paginar.
- **Misma cantidad de queries que los otros sorts.** Consistente con el patrón de `PRICE`.

### Contras

- **`generate_series` es PostgreSQL-only.** HSQLDB (base de datos de tests) no lo soporta. Los tests de persistencia rompen. Habría que:
  - Mockear la query en tests de servicio (no testea el SQL real), o
  - Cambiar el test DB a PostgreSQL (implica levantar PostgreSQL en CI/CD local), o
  - Tener dos implementaciones de la query (una para tests, una para prod) — duplicación peligrosa.
- **Duplica la lógica de precios en SQL.** El criterio de precio efectivo (`price_to IS NOT NULL DESC, inserted_at DESC`) está hoy solo en `Price.EFFECTIVE_ORDER`. Si se agrega un tercer criterio de desempate, hay que actualizar Java **y** esta query.
- **Query muy compleja.** El CTE tiene 5 pasos. Difícil de leer, difícil de mantener, difícil de debuggear.
- **`CROSS JOIN days` crece con el rango.** Para 14 días y 300 productos disponibles: 4,200 rows antes de aplicar el JOIN con prices. Para 90 días: 27,000 rows intermedias.
- **El `MAX(currency)` para la agregación es un truco.** Funciona por el invariante de "una sola currency por producto activo", pero no es idiomático y falla silenciosamente si el invariante se viola.

### Alternativa sin `generate_series`: breakpoints en SQL

Se puede evitar enumerar días usando ventanas de segmento (LEAD sobre los breakpoints de precio), pero la query es aún más compleja y sigue siendo PostgreSQL-specific por el uso de `LEAD`/`LAG` en CTEs recursivas. No simplifica el problema de compatibilidad con HSQLDB.

---

## Comparación directa

| | Opción A (memoria) | Opción B (SQL) |
|---|---|---|
| Queries al servidor | 5 | 3 |
| Rows transferidas | Todos los IDs + todos sus precios solapados | Solo los 12 IDs de la página |
| Lógica de precios | Una sola implementación (Java) | Duplicada (Java + SQL) |
| Compatible HSQLDB | Sí | No sin cambios |
| Complejidad de la query | Baja | Alta |
| Escala a N=10,000+ productos | No idealmente | Sí |
| Riesgo de divergencia (precio cambia) | Ninguno | Alto |

---

## Conclusión para este proyecto

La opción B se justifica cuando el catálogo tiene decenas de miles de productos activos simultáneos. En un marketplace de alquiler deportivo, el techo realista es del orden de **cientos a pocos miles** de productos activos, y el subset disponible para un rango de fechas dado es aún menor.

Para ese volumen, la Opción A es la elección correcta:
- El batch de IDs + precios es pequeño y rápido.
- La lógica de precios permanece en un único lugar.
- Los tests de persistencia corren sin infraestructura adicional.

La Opción B se volvería relevante si el catálogo crece a escala de marketplace generalista (Airbnb, MercadoLibre), momento en que también habría que repensar la arquitectura general de búsqueda (Elasticsearch, índices especializados, etc.) — no solo este sort.
