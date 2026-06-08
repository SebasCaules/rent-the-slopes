# Plan: `ReportCriteria` — objeto de filtro para `/admin/reports`

## Motivación

`ReportDao.findByCriteria` (hoy `findAll`) y `ReportService.findByCriteria` (hoy `findAllPaginated`) reciben hoy sus filtros como parámetros sueltos
(`status`, `reason`, `fromDate`, `toDate`). Se quiere:

1. Consolidarlos en un objeto `ReportCriteria` (al estilo `CatalogCriteria`) para consistencia y
   extensibilidad.
2. Agregar dos nuevos criterios de búsqueda: **título de producto** (`productQuery`) y
   **email del reportante** (`reporterQuery`), con matching parcial insensible a mayúsculas.

Capas tocadas: `models` → `persistence-contracts` → `persistence` → `service-contracts` →
`services` → `webapp` (controller + JSP).

---

## Paso 1 — `ReportCriteria` en `models`

Crear `ar.edu.itba.paw.models.ReportCriteria` con builder (patrón idéntico a `CatalogCriteria`).

**Campos:**

| Campo | Tipo | Significado |
|---|---|---|
| `status` | `ReportStatus` | Filtra por estado (null = todos) |
| `reason` | `ReportReason` | Filtra por motivo (null = todos) |
| `fromDate` | `LocalDate` | `createdAt >= fromDate` a las 00:00 (null = sin límite) |
| `toDate` | `LocalDate` | `createdAt <= toDate` a las 23:59 (null = sin límite) |
| `productQuery` | `String` | Coincidencia parcial en `product.title` (null/blank = sin filtro) |
| `reporterQuery` | `String` | Coincidencia parcial en `reporter.email` (null/blank = sin filtro) |
| `pageNumber` | `int` | Página solicitada (1-based) |
| `pageSize` | `int` | Tamaño de página (lo fija el service como constante) |

**Reglas:**
- Clase inmutable; todos los campos se asignan solo en el constructor privado que recibe el builder.
- El builder expone setter fluido para cada campo; `pageNumber` por defecto 1; `pageSize` sin default
  (el caller debe setearlo explícitamente, igual que `CatalogCriteria`).
- No lleva lógica: es un DTO de query pura.
- Solo importa `java.time.*` y los enums del mismo módulo `models` → no viola ninguna regla de capas.

---

## Paso 2 — `ReportDao` (interface, `persistence-contracts`)

Reemplazar la firma:

```
Page<Report> findAll(int pageNumber, int pageSize,
                     ReportStatus status, ReportReason reason,
                     LocalDate fromDate, LocalDate toDate);
```

por:

```
Page<Report> findByCriteria(ReportCriteria criteria);
```

Sin más cambios en el contrato; el resto de métodos de `ReportDao` no se toca.

---

## Paso 3 — `ReportJpaDao.findByCriteria` (`persistence`)

Adaptar la implementación para leer los campos de `ReportCriteria`.

**Cambios en el JPQL dinámico:**

- Los filtros existentes (`status`, `reason`, `fromDate`, `toDate`) se leen del criteria en vez de
  como params individuales: el comportamiento no cambia.
- Se agregan dos cláusulas opcionales nuevas:
  - Si `productQuery` no es null ni blank:
    `AND LOWER(r.product.title) LIKE :productQuery`  
    con el valor `"%" + escapedQuery + "%"` (escape de `%` y `_`, igual que el catalog).
  - Si `reporterQuery` no es null ni blank:
    `AND LOWER(r.reporter.email) LIKE :reporterQuery`  
    con el mismo escape.
- Las queries de count e IDs (patrón 1+1 ya existente) reciben ambas cláusulas.
- No se agrega `JOIN FETCH`: los joins de filtrado en JPQL son implícitos al navegar
  `r.product.title` y `r.reporter.email`; la hidratación de las entidades sigue siendo la
  query 2 del patrón 1+1 (`id IN (:ids)` con `JOIN FETCH`).
- Agregar helper privado `escape(String)` en la clase (o reusar si ya existe en el proyecto).

**Tests (`ReportJpaDaoTest`):**

#### Migración de los 8 tests `findAll` existentes

Los tests actuales llaman a `reportDao.findAll(pageNumber, PAGE_SIZE, status, reason, fromDate, toDate)`.
Renombrar la llamada a `reportDao.findByCriteria(ReportCriteria.builder()...build())` con los mismos
valores. El comportamiento no cambia; solo cambia el nombre del método y la forma del argumento.

#### Fixtures del populator — no se necesitan nuevas

El populator ya provee la diversidad necesaria para los nuevos criterios:

| Campo | Valores disponibles |
|---|---|
| `product.title` | "Campera Rossignol Hero" (product 1, reports 1+2), "Campera Burton" (product 2, reports 3+4), "Pantalon Salomon" (product 5, report 5) |
| `reporter.email` | "renter-a@populator.test" (reporter_id=2, reports 1+3+5), "renter-b@populator.test" (reporter_id=3, reports 2+4) |

No agregar nada a `populator.sql`.

#### Tests nuevos para `productQuery` (inspirados en `ProductJpaDaoTest.testFindByCriteria*`)

Los 5 tests siguientes usan una sola página con `PAGE_SIZE` suficiente para ver todos los resultados,
o bien `PAGE_SIZE = 2` con `pageNumber = 1` cuando solo importa saber que hay coincidencias y el total.

1. **`testFindAllWhenProductQueryMatchesReturnsMatchingReports`**  
   `productQuery = "ROSSIGNOL"` (uppercase, parcial) → coincide con "Campera Rossignol Hero" →
   `totalCount = 2`, contenido = `[2L, 1L]` (reportes de product_id=1, orden DESC por created_at).

2. **`testFindAllWhenProductQueryNoMatchReturnsEmptyPage`**  
   `productQuery = "[UNMATCHED_QUERY]"` → `totalCount = 0`, contenido vacío.

3. **`testFindAllWhenProductQueryIsBlankIsTreatedAsNoFilter`**  
   `productQuery = "   "` (solo espacios) → sin filtro → `totalCount = 5`
   (mismo resultado que sin criteria de texto).

4. **`testFindAllWhenProductQueryIsPercentReturnsEmptyPage`**  
   `productQuery = "%"` → escapado como literal → ningún título contiene `%` →
   `totalCount = 0`, contenido vacío.

5. **`testFindAllWhenProductQueryIsUnderscoreReturnsEmptyPage`**  
   `productQuery = "_"` → escapado como literal → ningún título contiene `_` →
   `totalCount = 0`, contenido vacío.

#### Tests nuevos para `reporterQuery`

6. **`testFindAllWhenReporterQueryMatchesReturnsMatchingReports`**  
   `reporterQuery = "renter-a"` (parcial, coincide con "renter-a@populator.test") →
   reporter_id=2 → reportes 1, 3, 5 → `totalCount = 3`, contenido = `[5L, 3L, 1L]` (DESC).

7. **`testFindAllWhenReporterQueryNoMatchReturnsEmptyPage`**  
   `reporterQuery = "[UNMATCHED_QUERY]"` → `totalCount = 0`, contenido vacío.

8. **`testFindAllWhenReporterQueryIsBlankIsTreatedAsNoFilter`**  
   `reporterQuery = "   "` → sin filtro → `totalCount = 5`.

9. **`testFindAllWhenReporterQueryIsPercentReturnsEmptyPage`**  
   `reporterQuery = "%"` → escapado → ningún email contiene `%` → `totalCount = 0`.

10. **`testFindAllWhenReporterQueryIsUnderscoreReturnsEmptyPage`**  
    `reporterQuery = "_"` → escapado → ningún email contiene `_` → `totalCount = 0`.

#### Test de combinación de filtros

11. **`testFindAllWhenProductQueryAndReporterQueryBothMatchReturnsIntersection`**  
    `productQuery = "rossignol"` + `reporterQuery = "renter-a"` → intersección: solo reporte 1
    (product_id=1, reporter_id=2) → `totalCount = 1`, contenido = `[1L]`.

#### Constantes de test sugeridas

```java
private static final String PRODUCT_QUERY_ROSSIGNOL     = "ROSSIGNOL";
private static final String PRODUCT_QUERY_BLANK         = "   ";
private static final String REPORTER_QUERY_RENTER_A     = "renter-a";
private static final String REPORTER_QUERY_BLANK        = "   ";
private static final String UNMATCHED_TEXT_QUERY        = "[UNMATCHED_QUERY]";
// Totales esperados para tests de texto sin filtros adicionales
private static final long REPORTS_MATCHING_PRODUCT_ROSSIGNOL = 2L;
private static final long REPORTS_MATCHING_REPORTER_RENTER_A = 3L;
```

---

## Paso 4 — `ReportService` (interface, `service-contracts`)

Reemplazar la firma:

```
Page<Report> findAllPaginated(int pageNumber, ReportStatus status, ReportReason reason,
                              LocalDate fromDate, LocalDate toDate);
```

por:

```
Page<Report> findByCriteria(ReportCriteria criteria);
```

El contrato de los otros métodos no cambia.

---

## Paso 5 — `ReportServiceImpl` (`services`)

- Declarar `private static final int REPORTS_PAGE_SIZE = 10;` (verificar/alinear con el valor que
  ya usa la implementación).
- El método `findByCriteria(ReportCriteria criteria)` pasa el criteria al DAO directamente.
- El `pageSize` se inyecta en el criteria desde aquí antes de llamar al DAO:
  usar el builder para clonar/completar el criteria con el page size si el caller no lo setea,
  **o** simplemente documentar que el service siempre construye el criteria (opción más limpia:
  el controller nunca pone el `pageSize`, solo el service lo fija).

  Opción recomendada: el controller construye el criteria **sin** `pageSize`; el service lo
  completa con su constante antes de delegar al DAO. Esto espeja el patrón de `CatalogCriteria`.

**Tests (`ReportServiceImplTest`):**
- Actualizar mocks y llamadas para pasar `ReportCriteria`.
- No hay tests nuevos de negocio aquí: `findByCriteria` es un passthrough al DAO
  (recordar la regla de la cátedra: si no hay lógica propia en el service, no se testea).

---

## Paso 6 — `AdminController.listReports` (`webapp`)

Agregar dos nuevos `@RequestParam`:

```java
@RequestParam(value = "productQuery", required = false) final String productQuery,
@RequestParam(value = "reporterQuery", required = false) final String reporterQuery,
```

Construir `ReportCriteria` con builder usando todos los filtros y llamar a `findByCriteria`:

```java
final ReportCriteria criteria = ReportCriteria.builder()
        .status(status)
        .reason(reason)
        .fromDate(fromDate)
        .toDate(toDate)
        .productQuery(productQuery)
        .reporterQuery(reporterQuery)
        .pageNumber(page)
        .build();  // pageSize lo completa el service
```

Pasar al modelo los nuevos valores para que la vista pueda re-exponerlos en los filtros:

```java
mav.addObject("filterProductQuery", productQuery);
mav.addObject("filterReporterQuery", reporterQuery);
```

Clamping de `page` (ya existente): sin cambios.

---

## Paso 7 — `admin/reports.jsp`

**Nuevos inputs de búsqueda:**
- Añadir un campo de texto `name="productQuery"` con el valor `${filterProductQuery}` (usando
  `<c:out>` para evitar XSS).
- Añadir un campo de texto `name="reporterQuery"` con el valor `${filterReporterQuery}`.
- Ambos viven en el mismo `<form method="get">` de filtros ya existente (junto con `status`,
  `reason` y el rango de fechas), de modo que todos los filtros se envían juntos.

**Links de paginación:**
- Añadir `<c:param name="productQuery" value="${filterProductQuery}"/>` y el equivalente para
  `reporterQuery` en cada `<c:url>` que construye los links de página, para que no se pierdan al
  paginar.

**Chips de filtro activo (si los hay):**
- Si la vista ya muestra chips tipo "Filtrando por: PENDING ×", agregar los equivalentes para
  los dos nuevos filtros.

---

## Impacto en otros usos de `findAllPaginated` / `findAll`

Buscar todos los callers antes de tocar las interfaces. En este momento los únicos identificados
son `AdminController.listReports` (service) y `ReportJpaDao` (DAO). Confirmar con grep antes de
implementar.

```bash
grep -rn "findAllPaginated\|reportDao\.findAll" --include="*.java" .
```

---

## Orden de implementación

1. `ReportCriteria` en `models` (sin dependencias).
2. `ReportDao` interface.
3. `ReportJpaDao` + tests de persistencia.
4. `ReportService` interface.
5. `ReportServiceImpl` + tests de servicio (solo adaptar los existentes).
6. `AdminController`.
7. `admin/reports.jsp`.

Compilar y correr tests de persistencia (`mvn test -pl persistence`) después del paso 3,
y tests completos (`mvn test`) después del paso 5, antes de tocar `webapp`.
