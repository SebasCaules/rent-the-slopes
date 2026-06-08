# Plan — Filtros en `/admin/actions` (mismo estilo visual que `/admin/reports`)

**Tipo:** Feature
**Tópico:** `moderation/`
**Objetivo:** Agregar a `/admin/actions` un panel de filtros visualmente idéntico al de `/admin/reports` (panel `admin-panel` con ícono `bi-funnel`, dropdowns + rango de fechas, chips de filtro activo, paginación que preserva el estado).

---

## Decisión de scope — qué filtros

Reports filtra por **status (dropdown) + reason (dropdown) + rango de fechas**. El paralelo natural para actions, con la misma estructura visual (dos `<select>` + un `<paw:calendar>` de rango):

| Filtro reports | Filtro actions (nuevo) | Tipo | Query param |
|---|---|---|---|
| `status` (`ReportStatus`) | **`targetType`** (`AdminActionTargetType`: USER/PRODUCT/REPORT) | enum dropdown | `targetType` |
| `reason` (`ReportReason`) | **`actionType`** (`AdminActionType`: 12 valores) | enum dropdown | `actionType` |
| `fromDate` / `toDate` (sobre `createdAt`) | **`fromDate` / `toDate`** (sobre `createdAt`) | rango de fechas | `fromDate` / `toDate` |

Las acciones siempre se registran en el pasado, así que el rango de fechas reusa **exactamente** el mismo patrón que reports: `@PastOrPresentDate` + `@ValidDateRange` en el form, y `allowFuture="${false}"` en el calendario. No se filtra por admin-actor (queda como posible extensión futura; lo dejamos fuera para no romper el paralelismo visual de dos dropdowns).

Los enums ya existen (`AdminActionType`, `AdminActionTargetType`) e implementan `HasMessageCode`, y ya hay claves i18n para `admin.action.type.*` y `admin.actions.target.*`.

---

## Estrategia de incrementalidad

Cada paso **compila** y **pasa los tests** por separado. Para no romper la compilación entre capas, las firmas nuevas (con filtros) se agregan como **sobrecarga** bottom-up; las firmas viejas sin filtros se eliminan recién en el paso del controller (Paso 3), cuando quedan sin uso. Estado final: sin código muerto.

Orden: **persistencia → servicio → controller/form → vista/i18n**.

---

## Paso 1 — Persistencia: `AdminActionDao.findAll` con filtros

**Archivos:**
- `persistence-contracts/.../AdminActionDao.java`
- `persistence/.../AdminActionJpaDao.java`
- `persistence/src/test/.../AdminActionJpaDaoTest.java`
- (si hace falta) `persistence/src/test/resources/populator.sql`

**Qué hacer:**

1. Agregar al **interface** una sobrecarga (espeja `ReportDao.findAll`):
   ```java
   /** Paginado con filtros opcionales (null = sin filtrar), newest first. */
   Page<AdminAction> findAll(int pageNumber, int pageSize,
                             AdminActionType actionType, AdminActionTargetType targetType,
                             LocalDate fromDate, LocalDate toDate);
   ```
   Mantener temporalmente la firma vieja `findAll(int, int)`.

2. En **`AdminActionJpaDao`**, implementar la nueva con el patrón 1+1 ya usado, copiando la construcción dinámica del `WHERE` de `ReportJpaDao.findAll`:
   - `WHERE 1 = 1` + `AND a.actionType = :actionType` / `AND a.targetType = :targetType` / `AND a.createdAt >= :fromDateTime` / `AND a.createdAt <= :toDateTime` (solo si el filtro no es null).
   - `fromDate.atStartOfDay()` y `LocalDateTime.of(toDate, LocalTime.MAX)` para el rango inclusivo.
   - Query 1: `SELECT a.id ... ORDER BY a.createdAt DESC, a.id DESC` paginada.
   - Query 2: `SELECT DISTINCT a FROM AdminAction a JOIN FETCH a.adminUser WHERE a.id IN :ids ORDER BY ...` (mantiene el `JOIN FETCH a.adminUser` que ya tiene la vista para `a.adminUser.email`).
   - Hacer que la **firma vieja delegue**: `return findAll(pageNumber, pageSize, null, null, null, null);` (sin código duplicado).

3. **Populator:** los 3 rows actuales (`PRODUCT_PAUSED`/PRODUCT/14, `REPORT_RESOLVED`/REPORT/3, `USER_DEMOTED`/USER/4 en 2025-01-15, 2025-03-02, 2025-06-01) ya cubren 3 `actionType` distintos, 3 `targetType` distintos y 3 fechas separadas. Es suficiente para las 8 escenas de paginación con filtros **si** `PAGE_SIZE = 2`. Si una escena "segundo página filtrada con total > PAGE_SIZE" necesita ≥3 matches de un mismo filtro, **agregar 1–2 rows** de un mismo `targetType` (ej. dos `PRODUCT` más, fechas distintas) para tener un filtro con >2 matches. Mantener IDs incrementales y `RESTART WITH 100`.

4. **Tests** (`AdminActionJpaDaoTest`), siguiendo `docs/testing.md` — las **8 escenas de paginación** sobre la firma nueva, con `PAGE_SIZE = 2`, asserts de metadata (`pageNumber`, `pageSize`, `totalCount`) + IDs ordenados exactos:
   1. primera página, sin filtros, sin matches (usar dataset vacío → no aplica; usar filtro imposible o documentar) — en la práctica para "sin filtros, sin matches" se cubre con la suite ya existente; las escenas **con filtros** son las nuevas:
   - filtro `actionType` con matches (1ª página), sin matches (valor sin filas → empty).
   - filtro `targetType` con matches / sin matches.
   - filtro rango de fechas: dentro del rango, fuera del rango (empty).
   - filtro combinado (`targetType` + rango) con/ sin matches.
   - 2ª página filtrada con total > PAGE_SIZE (requiere el row extra del punto 3) y con total ≤ PAGE_SIZE (empty).
   - Declarar los IDs esperados como constantes y comparar `result.getContent()` exacto.

   Reusar el `private static final int PAGE_SIZE = 2;` ya presente y el helper `sqlString(...)` si se arman condiciones SQL (acá no hace falta porque son reads con `JdbcTestUtils` indirectos — en realidad son reads puros, solo asserts sobre el `Page`).

**Verificación:** `mvn test -pl persistence -Dtest=AdminActionJpaDaoTest`. Compila todo (`mvn -q -pl persistence -am test-compile`).

---

## Paso 2 — Servicio: `AdminActionService.findAllPaginated` con filtros

**Archivos:**
- `service-contracts/.../AdminActionService.java`
- `services/.../AdminActionServiceImpl.java`
- `services/src/test/.../AdminActionServiceImplTest.java`

**Qué hacer:**

1. Agregar al **interface** la sobrecarga (espeja `ReportService.findAllPaginated`):
   ```java
   Page<AdminAction> findAllPaginated(int pageNumber, AdminActionType actionType,
                                      AdminActionTargetType targetType,
                                      LocalDate fromDate, LocalDate toDate);
   ```
   Mantener temporalmente `findAllPaginated(int)`.

2. En **`AdminActionServiceImpl`**, implementar con la **misma lógica de negocio que `ReportServiceImpl.findAllPaginated`**:
   - `normalizedPage = pageNumber < 1 ? 1 : pageNumber`.
   - Rango invertido (`fromDate`/`toDate` con `toDate.isBefore(fromDate)`) → ignorar **ambos** (no 500). Esa normalización es la lógica de negocio que justifica el test.
   - `@Transactional(readOnly = true)`.
   - Llamar `adminActionDao.findAll(normalizedPage, PAGE_SIZE, actionType, targetType, fromN, toN)`.
   - Hacer que `findAllPaginated(int)` viejo delegue a `findAllPaginated(page, null, null, null, null)`.

3. **Tests** (`AdminActionServiceImplTest`, Mockito, sin `verify`): el método tiene lógica propia (normalización de página + rango invertido), así que se testea:
   - happy path: con filtros, devuelve el `Page` del DAO mockeado (assert sobre el retorno).
   - rango invertido: `from > to` → el service llama al DAO con ambos null. Como no usamos `verify`, mockear `dao.findAll(anyInt, anyInt, any, any, isNull, isNull)` para que devuelva un `Page` "marcador" y assertar que ese es el retorno (o usar `ArgumentMatchers` y assertar el resultado observable). Alternativa válida: mockear el DAO para devolver distinto `Page` según args y assertar cuál vuelve.
   - page < 1 normaliza a 1 (assert sobre el retorno del mock condicionado).

   > Nota: si la única forma observable de validar la normalización del rango fuera `verify`, está prohibido. Se valida condicionando el stub del DAO a los args normalizados y asertando el `Page` devuelto, igual que el patrón de `ReportServiceImplTest`.

**Verificación:** `mvn test -pl services -Dtest=AdminActionServiceImplTest`.

---

## Paso 3 — Controller + form + validación

**Archivos:**
- `webapp/.../form/AdminActionFilterDateRangeForm.java` (nuevo)
- `webapp/.../controller/AdminController.java` (`listActions`)
- Limpieza: borrar las firmas viejas sin filtros en `AdminActionService` / `AdminActionServiceImpl` / `AdminActionDao` / `AdminActionJpaDao` si quedaron sin uso (ahora el único caller pasa a la firma con filtros).

**Qué hacer:**

1. **Form de rango de fechas** (espeja `ReportFilterDateRangeForm`), implementando el contrato `DateRange`:
   ```java
   @ValidDateRange
   public class AdminActionFilterDateRangeForm implements DateRange {
       @PastOrPresentDate @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
       private LocalDate fromDate;
       @PastOrPresentDate @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
       private LocalDate toDate;
       // getters/setters + getRangeFrom/getRangeTo + getRangeErrorField()="toDate" + allowsSameDay()=true
   }
   ```
   No necesita validador nuevo: reusa `@ValidDateRange` + `@PastOrPresentDate`, ya testeados genéricamente.

2. **`listActions`** pasa a recibir y procesar filtros, copiando el patrón exacto de `listReports`:
   ```java
   @GetMapping("/actions")
   public ModelAndView listActions(
           @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
           @RequestParam(value = "actionType", required = false) final String actionTypeParam,
           @RequestParam(value = "targetType", required = false) final String targetTypeParam,
           @Valid @ModelAttribute("adminActionFilterDateRangeForm") final AdminActionFilterDateRangeForm dateRangeForm,
           final BindingResult dateRangeBindingResult) {
       final AdminActionType actionType = parseEnumOrNull(AdminActionType.class, actionTypeParam);
       final AdminActionTargetType targetType = parseEnumOrNull(AdminActionTargetType.class, targetTypeParam);
       // misma lógica de drop de fecha inválida que listReports (LOGGER.warn, no 500)
       ...
       final Page<AdminAction> actionsPage = adminActionService.findAllPaginated(page, actionType, targetType, fromDate, toDate);
       mav.addObject("actionsPage", actionsPage);
       mav.addObject("filterActionType", actionType != null ? actionType.name() : null);
       mav.addObject("filterTargetType", targetType != null ? targetType.name() : null);
       mav.addObject("filterFromDate", fromDate);
       mav.addObject("filterToDate", toDate);
       mav.addObject("hasDateRangeError", dateRangeBindingResult.hasErrors());
       mav.addObject("actionTypeOptions", AdminActionType.values());
       mav.addObject("targetTypeOptions", AdminActionTargetType.values());
       return mav;
   }
   ```
   Reusa el helper privado `parseEnumOrNull` ya existente. Igual que en reports, se exponen los **nombres de enum validados** (o null), nunca el query param crudo, para no romper la resolución de message codes.

3. **Limpieza** de las firmas sin filtros (Paso 1/2) ahora que `listActions` es el único consumidor.

**Verificación:** `mvn -q -pl webapp -am test-compile`. La vista todavía no usa los nuevos atributos → la página renderiza igual que antes, sin filtros visibles, sin errores. `mvn test` global verde.

---

## Paso 4 — Vista (`actions.jsp`) + i18n

**Archivos:**
- `webapp/src/main/webapp/WEB-INF/views/admin/actions.jsp`
- `webapp/src/main/resources/i18n/messages.properties` (+ `_en`, `_es`, `_fr`)

**Qué hacer:**

1. **Panel de filtros** en `actions.jsp`, copiando la estructura de `reports.jsp` (líneas ~73–237): `section.admin-panel` con `bi-funnel`, `form action="/admin/actions" method="get"`, `<input type="hidden" name="page" value="1"/>`, dos `<select>` (`targetType`, `actionType`) con `<option value="">` "Todos" + `<c:forEach>` sobre `targetTypeOptions`/`actionTypeOptions` usando `<spring:message code="${o.messageCode}">` (o `admin.action.type.${o}` / `admin.actions.target-type.${o}`), el `<paw:calendar>` de rango con `allowFuture="${false}"` + `allowPast="${true}"` + `allowSameDay="${true}"`, los `<spring:bind path="adminActionFilterDateRangeForm.fromDate/toDate">` para errores, y los botones Aplicar/Limpiar (`<paw:button>`).
2. **Chips de filtro activo** + contador `activeFilterCount` (replicando el bloque de reports, adaptando params a `actionType`/`targetType`/`fromDate`/`toDate`).
3. **Empty state filtrado vs no-filtrado** (replicar el `<c:choose>` de reports: si hay filtros activos y 0 resultados → empty "ajustá los filtros" con CTA "Limpiar"; si no → el empty actual).
4. **Paginación**: agregar al `<c:url var="paginationBase">` los `<c:param>` de los 4 filtros (hoy `/admin/actions` sin params), para preservar el estado al paginar.
5. **i18n**: agregar claves nuevas en los 4 archivos (heredan del default; `messages_es.properties` puede quedar vacío para estas claves). Reusar donde se pueda las genéricas de reports (`admin.reports.filter.all/apply/clear`, `admin.reports.filters.chip.remove`) o crear el set paralelo `admin.actions.filter.*` / `admin.actions.filters.*`. Faltantes a crear (ejemplos):
   - `admin.actions.filters.panel.title` / `.subtitle`
   - `admin.actions.filter.actionType` / `admin.actions.filter.targetType` / `.dateRange` / `.dateRange.placeholder` / `.all` / `.apply` / `.clear`
   - `admin.actions.filters.activeOne` / `.activeMany` / `.chip.actionType` / `.chip.targetType` / `.chip.fromDate` / `.chip.toDate` / `.chip.remove`
   - `admin.actions.empty.filtered.title` / `.description` / `.cta`
   - Falta `admin.action.target-type.*` (el enum `AdminActionTargetType.getMessageCode()` apunta a `admin.action.target-type.USER/PRODUCT/REPORT`, pero la vista actual usa `admin.actions.target.user/product/report`). Verificar cuál existe; para el dropdown usar el messageCode del enum y **agregar** `admin.action.target-type.*` si no está, o usar las `admin.actions.target.*` existentes sin el `#{0}` (esas llevan `Usuario #{0}`, no sirven para el label del filtro). → crear `admin.actions.filter.targetType.USER` etc. o `admin.action.target-type.*` limpias.

**Reglas a respetar** (`docs/views-and-jsp.md`): todo texto con `<spring:message>`, todo valor de usuario/BD con `<c:out>`, URLs con `<c:url>`, nada de lógica de negocio en el JSP (el filtrado y la normalización ya ocurren en service/controller). Sin `<style>` inline; reusar las clases `admin-*` de `admin.css` (ya existen, las usa reports).

**Verificación:** levantar `cd webapp && mvn jetty:run`, ir a `/admin/actions`, probar cada filtro, combinación, rango inválido (`fromDate>toDate` → se ignora, no 500), `page=-1` (clamp), chips de quitar filtro, paginación preservando estado.

---

## Checklist anti-findings (cátedra)

- [ ] Filtrado en SQL/JPQL, no en Java (sin traer todo y filtrar en memoria) — patrón 1+1 con `JOIN FETCH a.adminUser`.
- [ ] `@RequestParam("name")` con nombre explícito; enums parseados con `parseEnumOrNull` (valor inválido → se ignora, no 500).
- [ ] `page=-1` / fuera de rango → clamp (lo hace el service + `Page`).
- [ ] Rango de fechas inválido → drop silencioso (no 500), mensaje vía `<spring:bind>` desde el `BindingResult` (GET form), nunca formateado en el controller.
- [ ] Tests de persistencia: 8 escenas de paginación, asserts de metadata + content exacto, `PAGE_SIZE = 2`, sin mutar tablas en Arrange de reads.
- [ ] Test de servicio solo por la lógica propia (normalización), sin `Mockito.verify`/`spy`.
- [ ] Sin código muerto al final (firmas viejas eliminadas en Paso 3).
- [ ] i18n completa (default + en + es vacío + fr); sin texto hardcodeado; `aria-label`/`title` de los chips con `<spring:message>`.
- [ ] `<c:out>` en todo dato variable; `<c:url>` en links; sin `<style>` en JSP.
- [ ] `@Transactional(readOnly = true)` en el read del service.

---

## Orden de ejecución y verificación por paso

| Paso | Módulo | Compila | Test |
|---|---|---|---|
| 1 | persistence | `mvn -q -pl persistence -am test-compile` | `mvn test -pl persistence -Dtest=AdminActionJpaDaoTest` |
| 2 | services | `mvn -q -pl services -am test-compile` | `mvn test -pl services -Dtest=AdminActionServiceImplTest` |
| 3 | webapp | `mvn -q -pl webapp -am test-compile` | `mvn test` (global) |
| 4 | webapp (JSP/i18n) | — | manual `jetty:run` sobre `/admin/actions` |
