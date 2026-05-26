# Plan — Filtro por rango de fechas en el catálogo

## Context

El catálogo de productos hoy soporta filtros por location, category/size, gender, condition, currency y query de texto, con paginación y orden por title/published/price-per-day. Cuando un usuario quiere alquilar un producto entre dos fechas, no tiene cómo filtrar el listado por disponibilidad ni ver el costo total estimado del alquiler antes de entrar al detalle.

Este cambio agrega:

1. **Dos query params nuevos** (`dateFrom`, `dateTo`) que filtran el catálogo a productos disponibles (sin `blocks` solapando) en ese rango. Como `RentServiceImpl#requestRent` crea automáticamente un `Block` por cada rent (ver `RentServiceImpl.java:81`), filtrar contra `blocks` cubre tanto la indisponibilidad manual como las reservas confirmadas.
2. **Cálculo y display del total** estimado del alquiler en la card de cada producto cuando hay filtro activo, reusando `ProductService.computeRentPrice` (`ProductServiceImpl.java:323-371`).
3. **Nuevo sort `TOTAL_PRICE`** disponible sólo cuando hay rango activo.
4. **UX**: integración de `calendar.tag` en el panel de filtros + pill arriba del listado mostrando rango activo y cantidad de días.
5. **Validación**: rechazo de fechas pasadas tanto en front (ya cubierto por `calendar.tag#isDisabled`) como en back (manual en el controller, ignorando el filtro si es inválido — consistente con `docs/pagination-and-search.md`).

Invariante de dominio asumida: cada producto tiene una única `Currency` a lo largo del tiempo (puede cambiar el `amount` por rangos especiales pero no el `currency`). Esto simplifica `computeRentPrice` para el catálogo — el total siempre es bien definido para un producto activo.

---

## Recommended approach

### 1. Modelo — extender `CatalogCriteria`

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java`

Agregar dos campos finales: `LocalDate dateFrom`, `LocalDate dateTo`. **Modificar los constructores existentes** (no agregar nuevos) para que reciban estos dos parámetros. Getters acordes.

Convención: ambos son nullable; "filtro activo" = ambos no-null. Si solo uno está seteado, se considera el filtro inactivo (validation en controller).

**Update de tests existentes**: todos los callers de los constructores de `CatalogCriteria` (tests de persistencia y de servicio) deben pasar `null, null` en las nuevas posiciones cuando el escenario no usa filtro de fechas. Tocar todos los sitios que construyan un `CatalogCriteria` (greppear `new CatalogCriteria(`).

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java`

Agregar valor `TOTAL_PRICE`. El controller debe rechazarlo (fallback a default) si `dateFrom`/`dateTo` no están presentes.

### 2. DTO — `CatalogItem`

**Archivo nuevo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/dtos/CatalogItem.java`

```java
public final class CatalogItem {
    private final Product product;
    private final RentPriceResult rentTotal; // null cuando no hay filtro de fechas
    // constructor, getters
}
```

Cambiar la firma de `ProductService.searchCatalog` para devolver `Page<CatalogItem>` (afecta callers — únicamente `CatalogController`).

### 3. Persistencia — `findByCriteria` con filtro de disponibilidad

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java` (`buildWhereClause`, líneas 245-300)

Si `criteria.getDateFrom() != null && criteria.getDateTo() != null`, agregar:

```sql
AND NOT EXISTS (
    SELECT 1 FROM blocks b
    WHERE b.product_id = p.id
      AND b.block_from <= ?
      AND b.block_to   >= ?
)
```

con parámetros `(dateTo, dateFrom)` (solapamiento estándar de intervalos). Aplica también al `COUNT(*)` de `findByCriteria`.

No requiere migración Flyway. Los índices existentes sobre `blocks(product_id)` deberían alcanzar; si los tests de performance muestran problemas, sumar índice compuesto en un plan separado.

### 4. Servicio — batch de precios + cálculo de total

**Archivo:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PriceDao.java` y impl

Agregar `Map<Long, List<Price>> findOverlappingPricesByProductIds(Collection<Long> productIds, LocalDate from, LocalDate to)`. Una sola query JPQL/native, agrupar en memoria por `productId`.

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java`

Wrapper público del nuevo método del DAO.

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`

- Refactor: extraer el cuerpo de `computeRentPrice` (líneas 329-370) a un helper privado `computeRentPriceFromPrices(Long productId, LocalDate from, LocalDate to, List<Price> prices)`. `computeRentPrice` queda como wrapper que llama a `priceService.findOverlappingPrices` + helper.
- En `searchCatalog`:
  - Caso sin filtro de fechas (`dateFrom == null || dateTo == null`): comportamiento actual. Devolver `Page<CatalogItem>` con `rentTotal = null` por item.
  - Caso con filtro:
    - **Si `orderBy != TOTAL_PRICE`** (camino rápido): paginar en SQL como hoy (ya con `NOT EXISTS` aplicado). Batch fetch de overlapping prices para los 12 IDs visibles. Computar `rentTotal` por producto en memoria.
    - **Si `orderBy == TOTAL_PRICE`** (camino con sort por total): pedir al DAO **todos los IDs matching** (sin `LIMIT`/`OFFSET`) — agregar un método `findIdsByCriteriaWithoutPagination`. Batch fetch de prices (1 query). Cargar la tabla de exchange rates a USD (1 query, ver §4.bis). Computar `rentTotal` por ID. Ordenar en memoria por la **sort key normalizada a USD** = `rentTotal.total × exchangeRates.get(rentTotal.currency)` (con `1.0` para USD), respetando `direction`. Luego paginar en memoria. Esto replica exactamente el comportamiento del sort por `PRICE` actual (`ProductJpaDao.java:215-235`), que también normaliza a USD via `exchange_rates`, pero a nivel de total.

### 4.bis. ExchangeRate DAO

**Archivos nuevos:**
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ExchangeRateDao.java`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ExchangeRateJpaDao.java`

Método único: `Map<Currency, BigDecimal> findAllToUsd()` → una query simple `SELECT from_currency, rate FROM exchange_rates WHERE to_currency = 'USD'`, mapeada a un `Map`. Inyectado en `ProductServiceImpl` para usar en el sort por TOTAL_PRICE.

Defensive: si una currency no tiene rate a USD en la tabla, usar `BigDecimal.ONE` como fallback (igual que el `COALESCE(er.rate, 1.0)` del SQL existente).

Defensive: si `computeRentPrice` tira `NoPriceForRentRangeException` para algún producto (no debería pasar por la invariante de "todo producto activo tiene precio default vigente"), loggear `WARN` y excluir el producto del resultado.

### 5. Controller — recepción y validación

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java`

Agregar dos `@RequestParam(required = false)` con `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)`:

```java
@RequestParam(required = false)
@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
final LocalDate dateFrom,
@RequestParam(required = false)
@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
final LocalDate dateTo
```

Validación manual (helper privado en el controller, retornando el par normalizado o `null,null`):

```java
private static LocalDate[] normalizeDateFilter(LocalDate from, LocalDate to) {
    if (from == null || to == null) return new LocalDate[]{null, null};
    final LocalDate today = LocalDate.now();
    if (from.isBefore(today) || to.isBefore(today)) return new LocalDate[]{null, null};
    if (from.isAfter(to)) return new LocalDate[]{null, null};
    return new LocalDate[]{from, to};
}
```

Si el `orderBy` recibido es `TOTAL_PRICE` y el filtro normalizado es inactivo, descartarlo (fallback al default).

Agregar `dateFrom`/`dateTo` a `buildFilterQueryString` para que paginación y sort lo preserven (ya es el patrón existente con los otros filtros).

Si el filtro está activo, computar `daysCount = ChronoUnit.DAYS.between(dateFrom, dateTo) + 1` y agregarlo al `ModelAndView`.

### 6. Vista — pill + integración del calendario + card

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp`

Dentro del `<form id="catalog-filter-form">` (línea 33), agregar una nueva sección "Disponibilidad / Fechas":

```jsp
<paw:calendar
    id="catalog-date-range"
    label="${dateRangeLabel}"
    startName="dateFrom"
    endName="dateTo"
    startValue="${criteria.dateFrom}"
    endValue="${criteria.dateTo}"
    placeholder="${dateRangePlaceholder}" />
```

(no pasar `blockedRanges`/`defaultPrice` — son opcionales y default a vacío en el tag, líneas 44-47).

**Pill activa** arriba del listado (cuando el filtro está aplicado): renderiza el rango + `daysCount` igual al patrón de pills de filtros existentes. Mensajes i18n nuevos:

```properties
# messages.properties (y _en.properties)
catalog.dateRange.label=Disponibilidad
catalog.dateRange.placeholder=Seleccionar rango
catalog.dateRange.pill={0} - {1} · {2, plural, one{# día}other{# días}}
catalog.sort.totalPrice=Precio total
catalog.card.totalDays=total · {0, plural, one{# día}other{# días}}
```

**Sort dropdown** (swap, no agregar): el ordenamiento por precio cambia de naturaleza según el filtro:
- **Filtro de fechas inactivo** → opción visible: "Precio por día" (`PRICE` asc/desc). "Precio total" oculto.
- **Filtro de fechas activo** → opción visible: "Precio total" (`TOTAL_PRICE` asc/desc). "Precio por día" oculto.

Implementación: lógica condicional en el JSP del sort dropdown leyendo `${not empty criteria.dateFrom and not empty criteria.dateTo}`. Si el server recibe `orderBy=PRICE` con filtro activo (porque el usuario navegó con URL vieja), el controller lo mappea a `TOTAL_PRICE` con la misma dirección. Recíprocamente, si recibe `orderBy=TOTAL_PRICE` sin filtro, lo mappea a `PRICE`. Esto evita estados inválidos sin romper bookmarks.

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/product-card.tag`

Aceptar un nuevo atributo opcional `rentTotal` (`RentPriceResult`) y `rentDays` (long). Si `rentTotal != null`, renderizar el total usando el tag `paw:price` con la moneda del `rentTotal` y la leyenda `catalog.card.totalDays`. Si es null, comportamiento actual ("/día").

**`catalog.jsp`**: pasar `rentTotal="${item.rentTotal}"` (donde `item` es `CatalogItem`) y `rentDays="${daysCount}"`.

### 7. Tests

**Persistence** (`persistence/src/test/java/.../ProductJpaDaoTest.java`):
- `testFindByCriteriaWhenDateRangeFilterExcludesBlockedProducts` — producto con `blocks` solapando no aparece.
- `testFindByCriteriaWhenDateRangeFilterIncludesAvailableProducts` — producto sin blocks solapando aparece.
- `testFindByCriteriaWhenDateRangeBordersBlockBoundaryExcludesIt` — edge: solapamiento exacto en un día. Verificar que `[from, to]` solapa con `[blockFrom, blockTo]` si `blockTo >= from && blockFrom <= to`.

Agregar fixtures al `populator.sql` solo si los IDs existentes no cubren los escenarios (siguiendo `docs/testing.md`).

**Service** (`services/src/test/java/.../ProductServiceImplTest.java`):
- `testSearchCatalogWhenDateFilterActiveComputesRentTotal` — verifica que el `CatalogItem` trae `rentTotal` no-null y el total esperado.
- `testSearchCatalogWhenNoDateFilterRentTotalIsNull`.
- `testSearchCatalogWhenOrderByTotalPriceSortsByTotalAcrossAllMatching`.
- `testSearchCatalogWhenComputeRentPriceThrowsExcludesProduct`.

Reglas: una sola llamada al método bajo test en Exercise, asserts sobre el retorno (no `Mockito.verify`).

---

## Archivos críticos a modificar

| Archivo | Cambio |
|---|---|
| `models/.../CatalogCriteria.java` | + `dateFrom`, `dateTo` en los **constructores existentes** + getters |
| `models/.../enums/CatalogOrderBy.java` | + `TOTAL_PRICE` |
| `service-contracts/.../dtos/CatalogItem.java` | **nuevo** DTO |
| `service-contracts/.../ProductService.java` | firma de `searchCatalog` → `Page<CatalogItem>` |
| `services/.../ProductServiceImpl.java` | refactor `computeRentPrice` + lógica de `searchCatalog` con sort por USD-normalized total |
| `persistence-contracts/.../PriceDao.java` | + `findOverlappingPricesByProductIds` |
| `persistence/.../PriceHibernateDao.java` | impl del batch |
| `persistence-contracts/.../ExchangeRateDao.java` | **nuevo** + `findAllToUsd()` |
| `persistence/.../ExchangeRateJpaDao.java` | **nuevo** impl |
| `persistence-contracts/.../ProductDao.java` | + `findIdsByCriteriaWithoutPagination` |
| `persistence/.../ProductJpaDao.java` | `buildWhereClause` + `NOT EXISTS blocks` + nuevo método sin paginación |
| `webapp/.../controller/CatalogController.java` | recepción + validación + mapeo PRICE↔TOTAL_PRICE según filtro + model attrs |
| `webapp/.../views/catalog/catalog.jsp` | calendar.tag en filtros + pill + **swap** sort option |
| `webapp/.../tags/product-card.tag` | atributos opcionales `rentTotal`/`rentDays` |
| `webapp/.../i18n/messages.properties` + `_en.properties` + `_es.properties` (vacío OK) | 5 nuevas claves |
| Tests existentes que instancian `CatalogCriteria` | pasar `null, null` en las nuevas posiciones |

**No requiere migración Flyway** ni cambios en `schema.sql`.

---

## Reutilización

- `ProductService.computeRentPrice` (`ProductServiceImpl.java:323`) — algoritmo de breakpoints, se refactoriza para aceptar `List<Price>` ya cargado.
- `priceService.getEffectivePricesMap` (patrón batch existente) — modelo para el nuevo `findOverlappingPricesByProductIds`.
- Patrón de **normalización a USD vía `exchange_rates`** que ya usa el sort por `PRICE` (`ProductJpaDao.java:213-216, 234-235`) — replicado en Java para `TOTAL_PRICE`.
- `calendar.tag` — sin modificaciones, sus atributos `blockedRanges`/`defaultPrice` son opcionales (líneas 44-47).
- `@FutureOrPresentDate` validator — no se aplica directo (no es form), pero su lógica es la misma que el helper manual `normalizeDateFilter`.
- Patrón de hidden inputs / `buildFilterQueryString` del controller actual — extendido para preservar `dateFrom`/`dateTo`.
- `RentPriceResult`, `PriceSegment` (`service-contracts/dtos`) — reusados tal cual.
- `paw:price` tag — reusado para renderizar el total.

---

---

## Implementación incremental (14 pasos)

Cada paso es self-contained: compila (`mvn clean package`) y los tests pasan (`mvn test`). El orden minimiza diffs y permite parar / revisar entre pasos.

### Paso 1 — Extender `CatalogCriteria` con `dateFrom`/`dateTo`

- Agregar campos finales `LocalDate dateFrom`, `LocalDate dateTo` + getters.
- Modificar los **3 constructores existentes** para que reciban (o forwarden) los nuevos parámetros.
- Greppear `new CatalogCriteria(` en todo el repo. Para cada call site (controller + tests), pasar `null, null` en las nuevas posiciones.

**Verificación:** `mvn clean test` verde. Sin cambios de comportamiento.

### Paso 2 — DTO `CatalogItem` + cambiar firma de `ProductService.searchCatalog`

- Crear `service-contracts/.../dtos/CatalogItem.java` con `Product product` + `RentPriceResult rentTotal` (nullable) + getters.
- Cambiar firma: `Page<Product> searchCatalog(...)` → `Page<CatalogItem> searchCatalog(...)`.
- Impl en `ProductServiceImpl` wrappea cada `Product` con `new CatalogItem(p, null)` por ahora (rentTotal siempre null en este paso).
- `CatalogController`: tras llamar al service, **deswrappear para el modelo** (`page.getContent().stream().map(CatalogItem::getProduct).collect(...)`) y exponerlo con el mismo nombre que hoy (`publications`). JSP no cambia.
- Actualizar tests de `ProductServiceImplTest` que verifiquen el retorno.

**Verificación:** `mvn clean test` verde. JSP sigue renderizando igual.

### Paso 3 — Filtro de disponibilidad en SQL (`NOT EXISTS` blocks)

- Modificar `ProductJpaDao.buildWhereClause` para agregar el `NOT EXISTS` cuando `criteria.getDateFrom() != null && criteria.getDateTo() != null` (aplica también al `COUNT(*)`).
- Como ningún caller pasa fechas todavía, no hay cambio de comportamiento observable.
- Agregar tests en `ProductJpaDaoTest`:
  - `testFindByCriteriaWhenDateRangeFilterExcludesBlockedProducts`
  - `testFindByCriteriaWhenDateRangeFilterIncludesAvailableProducts`
  - `testFindByCriteriaWhenDateRangeFilterBordersBlockBoundary` (edge: solapamiento por un día)
- Si los IDs del `populator.sql` no cubren los escenarios, agregar fixtures mínimos.

**Verificación:** `mvn clean test -pl persistence` verde + el resto.

### Paso 4 — Batch `PriceDao.findOverlappingPricesByProductIds`

- Agregar el método al contrato + impl (1 query JPQL/native, agrupar en memoria por `productId`).
- Wrapper público en `PriceServiceImpl`.
- Test en `PriceHibernateDaoTest` (siguiendo convenciones de `docs/testing.md`).
- Sin caller todavía.

**Verificación:** `mvn clean test -pl persistence` verde.

### Paso 5 — Refactor `computeRentPrice` para aceptar precios pre-cargados

- Extraer el cuerpo de `ProductServiceImpl.computeRentPrice` (líneas 329-370) a un helper privado `computeRentPriceFromPrices(Long productId, LocalDate from, LocalDate to, List<Price> prices)`.
- `computeRentPrice` queda como wrapper de una línea: `findOverlappingPrices` + helper.
- Los tests existentes de `computeRentPrice` siguen pasando (mismo comportamiento).

**Verificación:** `mvn clean test -pl services` verde.

### Paso 6 — `searchCatalog` computa `rentTotal` cuando filtro está activo

- En `ProductServiceImpl.searchCatalog`: si `dateFrom`/`dateTo` no-null, después del paginado, batch fetch de overlapping prices (Paso 4) y aplicar el helper (Paso 5) por cada producto. Hidratar `CatalogItem.rentTotal`.
- Si `computeRentPriceFromPrices` falla (sin precio en el rango — edge case), loggear `WARN` y excluir el producto del `Page` (recalcular `totalCount`).
- Tests nuevos en `ProductServiceImplTest`:
  - `testSearchCatalogWhenDateFilterActiveComputesRentTotal`
  - `testSearchCatalogWhenNoDateFilterRentTotalIsNull`
- Todavía nadie le pasa fechas al service → comportamiento end-to-end sin cambios.

**Verificación:** `mvn clean test` verde.

### Paso 7 — `CatalogController` recibe `dateFrom`/`dateTo` y los plumbea

- Agregar los dos `@RequestParam(required = false) @DateTimeFormat(iso = DATE)`.
- Helper privado `normalizeDateFilter(from, to)` que devuelve `[null, null]` si: alguno es null, alguno en pasado, `from > to`.
- Construir `CatalogCriteria` con las fechas normalizadas.
- Agregar `dateFrom`/`dateTo` a `buildFilterQueryString` para preservarlos en paginación y sort.
- Agregar al `ModelAndView`: `criteria` ya los expone (los lee la vista en el siguiente paso). Calcular `daysCount` y agregarlo si filtro activo.
- Test manual: `GET /catalog?dateFrom=...&dateTo=...` ahora filtra por disponibilidad y la card sigue mostrando per-día (la vista aún no muestra total).

**Verificación:** `mvn clean test` verde + smoke manual con jetty.

### Paso 8 — Vista: calendar.tag + pill + `product-card.tag` muestra total

- Agregar al filter form de `catalog.jsp` el `<paw:calendar>` con `startName="dateFrom"` / `endName="dateTo"`.
- Cambiar JSP para iterar `CatalogItem`s (en el controller, exponer `items` como atributo además de o en vez de `publications`, decidir según el JSP actual).
- Agregar pill arriba del listado con rango + `daysCount` cuando filtro activo.
- Modificar `product-card.tag`: aceptar atributos opcionales `rentTotal` y `rentDays`; si `rentTotal != null` renderizar `{symbol}{amount} total · {N} días`, si no, comportamiento actual.
- Agregar 4 claves i18n: `catalog.dateRange.label`, `catalog.dateRange.placeholder`, `catalog.dateRange.pill`, `catalog.card.totalDays`. En `messages.properties` y `messages_en.properties`; `messages_es.properties` puede quedar vacío (hereda).

**Verificación:** `mvn clean test` verde + smoke manual: seleccionar rango → ver pill, totales en cards, productos no disponibles excluidos.

### Paso 9 — `CatalogOrderBy.TOTAL_PRICE` enum value

- Agregar el valor `TOTAL_PRICE` al enum `CatalogOrderBy` (con su `slug` y entry en `tryFromSlug`).
- No hay callers todavía: el valor existe pero no es seleccionable desde el dropdown ni interpretado por el service.

**Verificación:** `mvn clean test` verde. Sin cambios de comportamiento.

### Paso 10 — `ExchangeRateDao` (contrato + impl + test)

- Crear `persistence-contracts/.../persistence/ExchangeRateDao.java` con `Map<Currency, BigDecimal> findAllToUsd()`.
- Impl en `persistence/.../persistence/ExchangeRateJpaDao.java`: una query simple `SELECT from_currency, rate FROM exchange_rates WHERE to_currency = 'USD'` → `Map<Currency, BigDecimal>`. Currency sin rate a USD se omite del map (caller usa `getOrDefault(c, BigDecimal.ONE)`).
- Test mínimo en `ExchangeRateJpaDaoTest` siguiendo `docs/testing.md`: verificar el map devuelto contra los rates en `populator.sql` (la tabla `exchange_rates` ya existe en el schema).
- No tiene callers todavía.

**Verificación:** `mvn clean test` verde.

### Paso 11 — `ProductDao.findIdsByCriteriaWithoutPagination` (contrato + impl + test)

- Agregar `List<Long> findIdsByCriteriaWithoutPagination(CatalogCriteria criteria)` al contrato.
- Impl en `ProductJpaDao`: reusa `buildWhereClause(criteria, params)` para el WHERE (incluye `NOT EXISTS blocks` del Paso 3, currencies, location, etc.), pero sin `LIMIT`/`OFFSET` ni `ORDER BY` (el sort es post-query en memoria para el caso TOTAL_PRICE).
- Test en `ProductJpaDaoTest` que ejercite el método con filtros, verificando el set completo de IDs devuelto.
- No tiene callers todavía.

**Verificación:** `mvn clean test` verde.

### Paso 12 — `searchCatalog` rama TOTAL_PRICE (sort en memoria normalizado a USD)

- Inyectar `ExchangeRateDao` en `ProductServiceImpl`.
- En `searchCatalog`: si `orderBy == TOTAL_PRICE` y filtro de fechas activo:
  1. `productDao.findIdsByCriteriaWithoutPagination(criteria)` → todos los IDs matching.
  2. `priceService.findOverlappingPricesByProductIds(ids, dateFrom, dateTo)` → batch prices.
  3. `exchangeRateDao.findAllToUsd()` → tasas USD.
  4. Loop: por cada ID, computar `rentTotal` (helper del Paso 5). Sort key = `total × rateToUsd(currency)` (con `BigDecimal.ONE` fallback). Excluir productos sin precio en el rango (mismo defensive WARN).
  5. Ordenar la lista por sort key respetando `direction`.
  6. Slice según `pageNumber`/`pageSize` para paginar en memoria. `totalCount` = tamaño total de la lista ordenada.
  7. Hidratar imágenes y `effectivePrice = null` para la página visible.
- Tests nuevos en `ProductServiceImplTest`:
  - `testSearchCatalogWhenOrderByTotalPriceAscSortsByUsdNormalizedTotal` — 2+ productos en monedas distintas, USD normalizado debe determinar el orden.
  - `testSearchCatalogWhenOrderByTotalPriceDescReversesOrder`.
  - `testSearchCatalogWhenOrderByTotalPricePaginatesInMemory` — verifica que `pageNumber=2` devuelve el slice correcto del total ordenado.
- El controller todavía no expone `TOTAL_PRICE` (sin entry en el dropdown); las pruebas se hacen vía URL manual o test.

**Verificación:** `mvn clean test` verde + smoke opcional con `?orderBy=total-price&dateFrom=...&dateTo=...`.

### Paso 13 — Controller: mapeo `PRICE` ↔ `TOTAL_PRICE` según filtro

- En `CatalogController.catalog`, después de normalizar `dateFrom`/`dateTo`:
  - Si `orderBy == PRICE` y filtro de fechas activo → reemplazar por `TOTAL_PRICE` (preservando `direction`).
  - Si `orderBy == TOTAL_PRICE` y filtro inactivo → reemplazar por `PRICE`.
- Esto evita estados inválidos cuando el usuario navega con bookmarks viejos o cambia las fechas sin tocar el sort.
- El sort dropdown del JSP aún no ofrece `TOTAL_PRICE` — el mapeo solo cubre URLs manuales. El Paso 14 cierra el ciclo en la UI.

**Verificación:** `mvn clean test` verde. Smoke: `GET /catalog?orderBy=price-asc&dateFrom=...&dateTo=...` → URL final con `orderBy=total-price-asc`.

### Paso 14 — Sort dropdown: swap `PRICE` ↔ `TOTAL_PRICE` según filtro

- Agregar i18n keys `catalog.sort.totalPrice.asc` y `catalog.sort.totalPrice.desc` en `messages.properties` y `messages_en.properties`.
- En el controller, construir `SORT_OPTIONS` dinámicamente según `dateFilterActive` (en vez de constante estática): si activo, reemplazar las entries `price-*` por `total-price-*`. Pasar el map resultante como `sortOptions` al model.
- El JSP no cambia (sigue iterando `${sortOptions}` y renderizando el dropdown).
- Smoke manual completo: sin filtro → dropdown muestra "Precio por día"; aplicar filtro → dropdown cambia a "Precio total"; ordenar asc/desc funciona; quitar filtro → vuelve a "Precio por día".

**Verificación:** `mvn clean test` verde + smoke manual end-to-end del flujo completo.

---

## Verification

1. **Build + tests**:
   ```bash
   cd /root/paw/workplace/paw-2026a-10 && mvn clean test
   ```
   Esperar 0 fallos.

2. **Test end-to-end manual** (`mvn jetty:run` en `webapp/`):
   - `GET /catalog` → comportamiento actual sin cambios visibles.
   - Seleccionar rango de fechas en el calendario del panel filtros → submit → URL incluye `dateFrom=YYYY-MM-DD&dateTo=YYYY-MM-DD`, pill aparece arriba del listado con "DD/MM/YYYY - DD/MM/YYYY · N días", cards muestran `AR$X.XX total · N días` en vez de `/día`.
   - El dropdown de sort muestra "Precio total" en vez de "Precio por día" (swap). Cambiar a "Precio total ↑" → el listado se reordena por total normalizado a USD (productos en ARS y USD comparables). Cambiar a "↓" → orden invertido.
   - Visitar URL vieja con `?orderBy=PRICE&dateFrom=...&dateTo=...` → el controller la mappea a TOTAL_PRICE, no rompe.
   - Sin filtro de fechas, `?orderBy=TOTAL_PRICE` → mappea a PRICE.
   - Producto con `block` que solapa el rango seleccionado → no aparece en el listado.
   - Cambiar fecha y mantener filtros activos → fecha actualizada, otros filtros preservados, página = 1.
   - Cambiar de página → fechas y filtros preservados.
   - `GET /catalog?dateFrom=2020-01-01&dateTo=2020-12-31` (fechas pasadas) → backend ignora el filtro, listado completo se muestra, no se renderizan pill ni totales.
   - `GET /catalog?dateFrom=2026-06-01` (solo una fecha) → backend ignora.
   - `GET /catalog?dateFrom=2026-12-01&dateTo=2026-06-01` (from > to) → backend ignora.
   - `GET /catalog?orderBy=TOTAL_PRICE` sin fechas → fallback al default sort, sin error.

3. **Verificación de logs**: ningún `ERROR`. `WARN` solo si algún producto falló `computeRentPrice` (edge case que no debería ocurrir).

4. **Verificación de SQL**: con `-Dar.edu.itba.log.level=DEBUG` y Hibernate SQL logging, confirmar que con filtro de fechas:
   - Sin sort por total: 1 query de productos paginada + 1 query batch de prices (12 productos).
   - Con sort por total: 1 query de IDs sin paginar + 1 query batch de prices para todos los matching.
   No debe haber N+1.

5. **XSS**: confirmar que la pill usa `<c:out>` para los valores formateados y que `calendar.tag` no introduce HTML sin escapar (ya escapa con `fn:escapeXml` — verificar visualmente con `<script>` en otros params).
