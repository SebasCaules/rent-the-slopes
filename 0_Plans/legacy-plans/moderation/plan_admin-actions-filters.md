# Plan: `AdminActionCriteria` — objeto de filtro para `/admin/actions`

## Motivación

`AdminActionDao.findAll` y `AdminActionService.findAllPaginated` reciben hoy un solo parámetro de
paginación sin ningún filtro. Se quiere:

1. Consolidar paginación y filtros en un objeto `AdminActionCriteria` (al estilo `ReportCriteria`
   / `CatalogCriteria`) para consistencia y extensibilidad.
2. Agregar cuatro criterios de búsqueda/filtrado:
   - **Tipo de acción** (`actionType`) — dropdown enum.
   - **Tipo de objetivo** (`targetType`) — dropdown enum.
   - **Rango de fechas** (`fromDate`/`toDate`) — sobre `createdAt`.
   - **Email del actor** (`actorQuery`) — matching parcial insensible a mayúsculas sobre el email
     del admin que realizó la acción.

Este plan **reemplaza** el anterior `plan_admin-actions-filters.md` que usaba parámetros sueltos.

Capas tocadas: `models` → `persistence-contracts` → `persistence` → `service-contracts` →
`services` → `webapp` (controller + JSP).

---

## Paso 1 — `AdminActionCriteria` en `models`

Crear `ar.edu.itba.paw.models.AdminActionCriteria` con builder (patrón idéntico a `ReportCriteria`
y `CatalogCriteria`).

**Campos:**

| Campo | Tipo | Significado |
|---|---|---|
| `actionType` | `AdminActionType` | Filtra por tipo de acción (null = todos) |
| `targetType` | `AdminActionTargetType` | Filtra por tipo de objetivo (null = todos) |
| `fromDate` | `LocalDate` | `createdAt >= fromDate` a las 00:00 (null = sin límite) |
| `toDate` | `LocalDate` | `createdAt <= toDate` a las 23:59 (null = sin límite) |
| `actorQuery` | `String` | Coincidencia parcial en `adminUser.email` (null/blank = sin filtro) |
| `pageNumber` | `int` | Página solicitada (1-based) |
| `pageSize` | `int` | Tamaño de página (lo fija el service como constante) |

**Reglas:**
- Clase inmutable; todos los campos se asignan solo en el constructor privado que recibe el builder.
- El builder expone setter fluido por campo; `pageNumber` por defecto 1; `pageSize` sin default
  (el service lo inyecta, igual que `ReportCriteria`).
- No lleva lógica — es un DTO de query pura.
- Solo importa `java.time.*` y los enums del módulo `models` → sin violación de capas.

---

## Paso 2 — `AdminActionDao` (interface, `persistence-contracts`)

Reemplazar la firma:

```
Page<AdminAction> findAll(int pageNumber, int pageSize);
```

por:

```
Page<AdminAction> findByCriteria(AdminActionCriteria criteria);
```

El resto de métodos (`create`, `findById`, `findByTarget`, `findByTargets`) no se toca.

---

## Paso 3 — `AdminActionJpaDao.findByCriteria` (`persistence`)

Adaptar la implementación actual de `findAll(int, int)` para que lea los campos de
`AdminActionCriteria`.

### Cambios en el JPQL dinámico

**Query 1 — IDs paginados:**

```
SELECT a.id FROM AdminAction a
[WHERE 1 = 1
  [AND a.actionType = :actionType]
  [AND a.targetType = :targetType]
  [AND a.createdAt >= :fromDateTime]
  [AND a.createdAt <= :toDateTime]
  [AND LOWER(a.adminUser.email) LIKE :actorQuery]]
ORDER BY a.createdAt DESC, a.id DESC
```

- `fromDate.atStartOfDay()` para `fromDateTime`.
- `LocalDateTime.of(toDate, LocalTime.MAX)` para `toDateTime`.
- Si `actorQuery` no es null ni blank:
  `AND LOWER(a.adminUser.email) LIKE :actorQuery`
  con el valor `"%" + escapedQuery + "%"` (escape de `%` y `_`, igual que el catálogo y los
  reportes: `query.replace("%", "\\%").replace("_", "\\_")` + `ESCAPE '\\'`).
- La navegación `a.adminUser.email` en JPQL genera un JOIN implícito — no hace falta `JOIN FETCH`
  en la query de IDs. La hidratación viene en la query 2.

**Query 2 — entidades rehidratadas:**

```
SELECT DISTINCT a FROM AdminAction a JOIN FETCH a.adminUser
WHERE a.id IN :ids
ORDER BY a.createdAt DESC, a.id DESC
```

Sin cambios respecto al `JOIN FETCH a.adminUser` ya existente (la vista renderiza
`a.adminUser.email` por fila).

**Lógica de clamp** (ya existente, sin cambios): `lastPage = totalCount == 0 ? 1 : ceil(total/pageSize)`.

**Agregar helper privado `escape(String)`** para escapar `%` y `_`, igual que en
`ReportJpaDao` / `ProductJpaDao`.

### Fixtures del populator — agregar 3 filas

El populator actual tiene 3 acciones, todas con el mismo `targetType` distinto y todas por el mismo
admin. Son necesarios dos cambios:

1. **Para paginación con filtro**: `targetType = PRODUCT` necesita ≥ 3 matches para cubrir la escena
   "segunda página filtrada con total > PAGE_SIZE" con `PAGE_SIZE = 2`.
2. **Para `actorQuery` con filtrado real**: añadir acciones por un segundo admin (usuario 4,
   `provider2@populator.test`) para que el filtro por actor devuelva un subconjunto, no todos los
   registros. En el populator el usuario 4 es `ROLE_USER`; el DAO solo almacena la FK a `users` y no
   valida el rol, así que es válido para tests de persistencia.

**Agregar al bloque `admin_actions` de `populator.sql`:**

```sql
(4, 1, 'PRODUCT_REACTIVATED', 'PRODUCT', 14, NULL,  '2025-02-10 10:00:00'),
(5, 4, 'PRODUCT_DELETED',     'PRODUCT', 16, NULL,  '2025-04-20 10:00:00'),
(6, 4, 'USER_REACTIVATED',    'USER',     5, NULL,  '2025-05-15 10:00:00');
```

- ids 1 y 4 → PRODUCT by `provider1@populator.test` (user 1).
- ids 5 y 6 → by `provider2@populator.test` (user 4).
- id 5 es el tercer PRODUCT necesario para paginación filtrada.

Mantener `ALTER TABLE admin_actions ALTER COLUMN id RESTART WITH 100;` ya presente.

**Dataset resultante (6 acciones, orden newest-first por created_at DESC, id DESC):**

| id | actionType | targetType | admin_user_id | actor email | createdAt |
|---|---|---|---|---|---|
| 3 | USER_DEMOTED | USER | 1 | provider1@populator.test | 2025-06-01 |
| 6 | USER_REACTIVATED | USER | 4 | provider2@populator.test | 2025-05-15 |
| 5 | PRODUCT_DELETED | PRODUCT | 4 | provider2@populator.test | 2025-04-20 |
| 2 | REPORT_RESOLVED | REPORT | 1 | provider1@populator.test | 2025-03-02 |
| 4 | PRODUCT_REACTIVATED | PRODUCT | 1 | provider1@populator.test | 2025-02-10 |
| 1 | PRODUCT_PAUSED | PRODUCT | 1 | provider1@populator.test | 2025-01-15 |

### Tests (`AdminActionJpaDaoTest`)

#### Constantes nuevas y actualizadas

```java
// Actualizar de 3L a 6L
private static final long TOTAL_ACTIONS = 6L;

// Nuevas constantes de IDs
private static final Long ACTION_ID_PRODUCT_REACTIVATED = 4L;  // user 1, 2025-02-10
private static final Long ACTION_ID_PRODUCT_DELETED     = 5L;  // user 4, 2025-04-20
private static final Long ACTION_ID_USER_REACTIVATED    = 6L;  // user 4, 2025-05-15

// Segundo admin (user_id=4 en populator, email provider2@populator.test)
private static final Long SECOND_ADMIN_USER_ID = 4L;

// Conteos por subconjunto
private static final long TOTAL_PRODUCT_ACTIONS  = 3L;  // ids 1, 4, 5
private static final long TOTAL_PROVIDER1_ACTIONS = 4L; // ids 1, 2, 3, 4
private static final long TOTAL_PROVIDER2_ACTIONS = 2L; // ids 5, 6

// actorQuery
private static final String ACTOR_QUERY_PROVIDER1    = "PROVIDER1";  // uppercase → testa case-insensitive
private static final String ACTOR_QUERY_PROVIDER2    = "provider2";  // lowercase → testa parcialidad
private static final String ACTOR_QUERY_BLANK        = "   ";
private static final String UNMATCHED_ACTOR_QUERY    = "[UNMATCHED_QUERY]";
```

#### Migración de los 3 tests `findAll` existentes

Renombrar la llamada `adminActionDao.findAll(pageNumber, PAGE_SIZE)` por
`adminActionDao.findByCriteria(AdminActionCriteria.builder().pageNumber(pageNumber).pageSize(PAGE_SIZE).build())`.
Actualizar los valores esperados para el nuevo dataset de 6 acciones
(6 acciones, ceil(6/2)=3 páginas, orden: 3, 6, 5, 2, 4, 1):

1. **`testFindByCriteriaWhenFirstPageNoFilterReturnsContent`**
   pageNumber=1 → expectedIds=`[3, 6]`, totalCount=6.

2. **`testFindByCriteriaWhenSecondPageNoFilterReturnsContent`**
   pageNumber=2 → expectedIds=`[5, 2]`, totalCount=6.

3. **`testFindByCriteriaWhenOutOfRangePageClampsToLastPage`**
   pageNumber=10 → clamps a la última página (ceil(6/2)=3) → expectedIds=`[4, 1]`, totalCount=6.

#### Tests nuevos para filtros de enum y fecha

Los 3 PRODUCT actions ordenados newest-first: id=5 (2025-04-20), id=4 (2025-02-10), id=1 (2025-01-15).

4. **`testFindByCriteriaWhenTargetTypeFilterFirstPageReturnsContent`**
   `targetType=PRODUCT`, pageNumber=1 → expectedIds=`[5, 4]`, totalCount=3.

5. **`testFindByCriteriaWhenTargetTypeFilterSecondPageReturnsContent`**
   `targetType=PRODUCT`, pageNumber=2 → expectedIds=`[1]`, totalCount=3.

6. **`testFindByCriteriaWhenTargetTypeFilterOutOfRangePageClampsToLastPage`**
   `targetType=PRODUCT`, pageNumber=10 → clamps a página 2 → expectedIds=`[1]`, totalCount=3.

7. **`testFindByCriteriaWhenActionTypeFilterNoMatchReturnsEmptyPage`**
   `actionType=PRODUCT_PAUSED` ya existe, pero `actionType=USER_BANNED` no tiene ningún row →
   totalCount=0, contenido vacío.

8. **`testFindByCriteriaWhenDateRangeFilterMatchesReturnsContent`**
   `fromDate=2025-03-01, toDate=2025-06-30` → matches: id=3 (2025-06-01), id=6 (2025-05-15),
   id=5 (2025-04-20), id=2 (2025-03-02) → totalCount=4, page 1 expectedIds=`[3, 6]`.

9. **`testFindByCriteriaWhenDateRangeFilterNoMatchReturnsEmptyPage`**
   `fromDate=2024-01-01, toDate=2024-12-31` → ninguna acción en 2024 → totalCount=0, vacío.

10. **`testFindByCriteriaWhenTargetTypeAndDateRangeFilterBothMatchReturnsIntersection`**
    `targetType=PRODUCT` + `fromDate=2025-03-01, toDate=2025-06-30`
    → intersección: solo id=5 (PRODUCT, provider2, 2025-04-20) → totalCount=1, expectedIds=`[5]`.

#### Tests nuevos para `actorQuery`

Con dos actores distintos en el populator, los tests validan filtrado real por subconjunto:
- `PROVIDER1` (uppercase) → 4 acciones (ids 1, 2, 3, 4) — prueba case-insensitivity.
- `provider2` (lowercase) → 2 acciones (ids 5, 6) — prueba que el filtro devuelve un subconjunto.

Los 4 actions de provider1 ordenados newest-first: 3, 2, 4, 1.
Los 2 actions de provider2 ordenados newest-first: 6, 5.

11. **`testFindByCriteriaWhenActorQueryMatchesReturnsMatchingActions`**
    `actorQuery="PROVIDER1"` (uppercase, parcial) → coincide con `provider1@populator.test` →
    totalCount=4, page 1 expectedIds=`[3, 2]`.

12. **`testFindByCriteriaWhenActorQueryMatchesSubsetReturnsMatchingSubset`**
    `actorQuery="provider2"` (lowercase, parcial) → coincide con `provider2@populator.test` →
    totalCount=2, expectedIds=`[6, 5]`.

13. **`testFindByCriteriaWhenActorQueryNoMatchReturnsEmptyPage`**
    `actorQuery="[UNMATCHED_QUERY]"` → totalCount=0, vacío.

14. **`testFindByCriteriaWhenActorQueryIsBlankIsTreatedAsNoFilter`**
    `actorQuery="   "` → sin filtro → totalCount=6.

15. **`testFindByCriteriaWhenActorQueryIsPercentReturnsEmptyPage`**
    `actorQuery="%"` → escapado como literal → ningún email contiene `%` → totalCount=0, vacío.

16. **`testFindByCriteriaWhenActorQueryIsUnderscoreReturnsEmptyPage`**
    `actorQuery="_"` → escapado → ningún email contiene `_` → totalCount=0, vacío.

#### Test de combinación actorQuery + targetType

17. **`testFindByCriteriaWhenActorQueryAndTargetTypeFilterBothMatchReturnsIntersection`**
    `actorQuery="provider1"` + `targetType=PRODUCT`
    → PRODUCT actions by user 1: ids 4 (2025-02-10) y 1 (2025-01-15)
    → totalCount=2, expectedIds=`[4, 1]`.

---

## Paso 4 — `AdminActionService` (interface, `service-contracts`)

Reemplazar la firma:

```
Page<AdminAction> findAllPaginated(int pageNumber);
```

por:

```
Page<AdminAction> findByCriteria(AdminActionCriteria criteria);
```

El resto de métodos (`log`, `findByTarget`, `findByTargets`, `findReportTimeline`) no se toca.

---

## Paso 5 — `AdminActionServiceImpl` (`services`)

- `PAGE_SIZE = 20` ya está declarado — sin cambios.
- `findByCriteria(AdminActionCriteria criteria)`: normaliza `pageNumber < 1 → 1` y completa el
  `pageSize` antes de delegar al DAO. El controller construye el criteria **sin** `pageSize`; el
  service lo inyecta aquí con su constante. Patrón idéntico a `ReportServiceImpl`.
- Eliminar el método `findAllPaginated(int)` que queda sin uso.

**Tests (`AdminActionServiceImplTest`):**
- `findByCriteria` es un passthrough al DAO (la única lógica propia es la normalización de
  `pageNumber`). Según la regla de la cátedra "si no hay lógica propia en el service, no se
  testea", no se agregan tests nuevos de negocio.
- Actualizar los mocks y llamadas existentes para pasar `AdminActionCriteria`.

---

## Paso 6 — `AdminController.listActions` (`webapp`)

Agregar nuevos `@RequestParam`:

```java
@RequestParam(value = "actionType",  required = false) final String actionTypeParam,
@RequestParam(value = "targetType",  required = false) final String targetTypeParam,
@RequestParam(value = "actorQuery",  required = false) final String actorQuery,
```

Y el form de rango de fechas (replicando `listReports`):

```java
@Valid @ModelAttribute("adminActionFilterDateRangeForm")
        final AdminActionFilterDateRangeForm dateRangeForm,
final BindingResult dateRangeBindingResult,
```

Construir `AdminActionCriteria` con builder:

```java
final AdminActionType actionType = parseEnumOrNull(AdminActionType.class, actionTypeParam);
final AdminActionTargetType targetType = parseEnumOrNull(AdminActionTargetType.class, targetTypeParam);
// mismo patrón que listReports: si dateRangeBindingResult tiene errores → drop ambas fechas
final LocalDate fromDate = dateRangeBindingResult.hasErrors() ? null : dateRangeForm.getFromDate();
final LocalDate toDate   = dateRangeBindingResult.hasErrors() ? null : dateRangeForm.getToDate();

final AdminActionCriteria criteria = AdminActionCriteria.builder()
        .actionType(actionType)
        .targetType(targetType)
        .fromDate(fromDate)
        .toDate(toDate)
        .actorQuery(actorQuery)
        .pageNumber(page)
        .build();  // pageSize lo completa el service

final Page<AdminAction> actionsPage = adminActionService.findByCriteria(criteria);
```

Pasar al modelo los valores para que la vista re-exponga los filtros:

```java
mav.addObject("filterActionType",  actionType  != null ? actionType.name()  : null);
mav.addObject("filterTargetType",  targetType  != null ? targetType.name()  : null);
mav.addObject("filterActorQuery",  actorQuery);
mav.addObject("filterFromDate",    fromDate);
mav.addObject("filterToDate",      toDate);
mav.addObject("hasDateRangeError", dateRangeBindingResult.hasErrors());
mav.addObject("actionTypeOptions", AdminActionType.values());
mav.addObject("targetTypeOptions", AdminActionTargetType.values());
```

El clamping de `page` (ya existente en el servicio) no cambia.

**Form `AdminActionFilterDateRangeForm`** — crear en `webapp/form/`, espejando
`ReportFilterDateRangeForm`:

```java
@ValidDateRange
public class AdminActionFilterDateRangeForm implements DateRange {
    @PastOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @PastOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    // getters + setters + getRangeFrom/getRangeTo + getRangeErrorField()="toDate" + allowsSameDay()=true
}
```

No necesita validator nuevo — reusa `@ValidDateRange` y `@PastOrPresentDate` ya existentes.

---

## Paso 7 — `admin/actions.jsp`

**Panel de filtros** — agregar antes del panel de listado existente, copiando la estructura
visual de `reports.jsp` (`section.admin-panel` con `bi-funnel`, form GET, dos `<select>`, un
`<paw:calendar>` de rango, campo `actorQuery`, botones Aplicar/Limpiar):

```jsp
<form action="<c:url value='/admin/actions'/>" method="get">
    <input type="hidden" name="page" value="1"/>

    <%-- dropdown actionType --%>
    <select name="actionType">
        <option value=""><spring:message code="admin.actions.filter.all"/></option>
        <c:forEach var="o" items="${actionTypeOptions}">
            <option value="${o.name()}"
                <c:if test="${o.name() == filterActionType}">selected</c:if>>
                <spring:message code="${o.messageCode}"/>
            </option>
        </c:forEach>
    </select>

    <%-- dropdown targetType --%>
    <select name="targetType">
        <option value=""><spring:message code="admin.actions.filter.all"/></option>
        <c:forEach var="o" items="${targetTypeOptions}">
            <option value="${o.name()}"
                <c:if test="${o.name() == filterTargetType}">selected</c:if>>
                <spring:message code="${o.messageCode}"/>
            </option>
        </c:forEach>
    </select>

    <%-- campo actorQuery --%>
    <input type="text" name="actorQuery"
           value="<c:out value='${filterActorQuery}'/>"
           placeholder="<spring:message code='admin.actions.filter.actorQuery.placeholder'/>"/>

    <%-- rango de fechas con paw:calendar —mismas props que reports --%>
    <paw:calendar name="adminActionFilterDateRangeForm"
                  fromField="fromDate" toField="toDate"
                  fromValue="${filterFromDate}" toValue="${filterToDate}"
                  allowFuture="false" allowPast="true" allowSameDay="true"/>

    <%-- errores de rango (GET form, misma mecánica que reports) --%>
    <c:if test="${hasDateRangeError}">
        <spring:bind path="adminActionFilterDateRangeForm.toDate">
            <p class="field-error"><c:out value="${status.errorMessage}"/></p>
        </spring:bind>
    </c:if>

    <paw:button type="submit" label="admin.actions.filter.apply" .../>
    <c:url var="clearUrl" value="/admin/actions"/>
    <a href="${clearUrl}"><spring:message code="admin.actions.filter.clear"/></a>
</form>
```

**Chips de filtro activo** — replicar el bloque de `reports.jsp` adaptando los nombres de param
(`actionType`, `targetType`, `actorQuery`, `fromDate`, `toDate`). Cada chip incluye un link que
quita ese filtro conservando los demás.

**Empty state filtrado vs no-filtrado** — `<c:choose>`:
- Si hay filtros activos y 0 resultados: "Ajustá los filtros" con CTA "Limpiar filtros".
- Si no hay filtros y 0 resultados: el empty state actual.

**Paginación** — agregar `<c:param>` para los 5 filtros en `<c:url var="paginationBase">`:

```jsp
<c:url var="paginationBase" value="/admin/actions">
    <c:param name="actionType"  value="${filterActionType}"/>
    <c:param name="targetType"  value="${filterTargetType}"/>
    <c:param name="actorQuery"  value="${filterActorQuery}"/>
    <c:param name="fromDate"    value="${filterFromDate}"/>
    <c:param name="toDate"      value="${filterToDate}"/>
</c:url>
```

**i18n** — agregar en los cuatro archivos (`messages.properties`, `_en`, `_es`, `_fr`).
Claves nuevas mínimas:

```properties
admin.actions.filter.panel.title=Filtrar acciones
admin.actions.filter.panel.subtitle=Aplicá uno o más criterios de búsqueda
admin.actions.filter.all=Todas
admin.actions.filter.apply=Aplicar filtros
admin.actions.filter.clear=Limpiar filtros
admin.actions.filter.actionType=Tipo de acción
admin.actions.filter.targetType=Tipo de objetivo
admin.actions.filter.actorQuery=Admin
admin.actions.filter.actorQuery.placeholder=Email del admin…
admin.actions.filter.dateRange=Período
admin.actions.filters.active.one={0} filtro activo
admin.actions.filters.active.many={0} filtros activos
admin.actions.filters.chip.actionType=Tipo de acción: {0}
admin.actions.filters.chip.targetType=Tipo de objetivo: {0}
admin.actions.filters.chip.actorQuery=Admin: {0}
admin.actions.filters.chip.fromDate=Desde: {0}
admin.actions.filters.chip.toDate=Hasta: {0}
admin.actions.filters.chip.remove=Quitar filtro
admin.actions.empty.filtered.title=Sin resultados
admin.actions.empty.filtered.description=No hay acciones que coincidan con los filtros aplicados.
admin.actions.empty.filtered.cta=Limpiar filtros
```

Verificar que `AdminActionType.getMessageCode()` y `AdminActionTargetType.getMessageCode()`
apuntan a claves ya existentes en `messages.properties` — si no, agregarlas.

**Reglas JSP** (`docs/views-and-jsp.md`): todo valor de usuario/BD con `<c:out>`, URLs con
`<c:url>`, textos con `<spring:message>`, sin `<style>` inline, reusar clases `admin-*` de
`admin.css`.

---

## Impacto en otros callers de `findAllPaginated` / `findAll`

Solo hay un caller de cada uno:
- `AdminController.listActions` → `adminActionService.findAllPaginated(page)`.
- `AdminActionServiceImpl.findAllPaginated` → `adminActionDao.findAll(normalizedPage, PAGE_SIZE)`.

Confirmar con grep antes de eliminar las firmas antiguas:

```bash
grep -rn "findAllPaginated\|adminActionDao\.findAll" --include="*.java" .
```

---

## Orden de implementación

1. `AdminActionCriteria` en `models` (sin dependencias).
2. `AdminActionDao` interface — reemplazar firma.
3. `AdminActionJpaDao` + fixtures de populator + tests de persistencia.
4. `AdminActionService` interface — reemplazar firma.
5. `AdminActionServiceImpl` + adaptar tests de servicio existentes.
6. `AdminActionFilterDateRangeForm` + `AdminController.listActions`.
7. `admin/actions.jsp` + i18n.

Compilar y correr tests de persistencia (`mvn test -pl persistence -Dtest=AdminActionJpaDaoTest`)
después del paso 3, y tests completos (`mvn test`) después del paso 5, antes de tocar `webapp`.
