# Vertical MODERATION — Auditoría forense (commit `caafdf0`)

Scope: AdminController, AdminLocationController, ReportController, MyListings(Reports|ProductReports)Controller, RequestLocationController, forms (Report/ResolveReport/BulkResolveReports/AskProvider/ProviderResponse/DeactivateUser/CreateLocation/ApproveLocation/RequestLocation), ReportServiceImpl, AdminActionServiceImpl, LocationServiceImpl, AdminBootstrap, ReportJpaDao, AdminActionJpaDao, LocationJpaDao, ReportAccessHandler, Report/AdminAction/Location/ProductReportCount/ProviderReportCount + enums, vistas admin/* y my-listings/*reports*, location/requestLocation, tags admin-tabs/admin-reports-list-modal, tests Report/Location service y persistence.

Convención de prefijos: **S** seguridad / **L** layering / **A** anti-patrón / **M** model / **V** view / **T** test / **B** bug / **C** config / **I** info.

---

## Tabla resumen

| # | ID | Severidad | Ubicación | Resumen |
|---|---|---|---|---|
| 1 | A-MOD-01 | MEDIA | `services/.../LocationServiceImpl.java:97,133` (test) | Tests usan `thenAnswer` para mutar el argumento via `ReflectionTestUtils.setField` — patrón cercano a `doAnswer`; valida implementación |
| 2 | V-MOD-02 | BAJA | `admin/report-detail.jsp:206-208,227-228` y `my-listings/report-respond.jsp:50-51` | Iniciales de avatar tomadas del `email` con `fn:substring` — leak menor de PII (primeros 2 caracteres del email) en mensaje HTML accesible a otro admin |
| 3 | I-MOD-03 | INFO | `webapp/.../AdminController.java:152-165, 167-174, 194-219, 330-380, 402-417` | Acciones de administración (deactivate/reactivate, pause/resume/delete, resolve, ask, bulk-resolve) sin modal de confirmación en algunos paths (ej. `/users/{id}/reactivate`, `/admin/users/{userId}/reset-password`) — observación UX, no defecto técnico |
| 4 | I-MOD-04 | INFO | `LocationServiceImpl.java:108` | `FEATURED_LOCATION_IDS = List.of(1L, 2L, 3L, 4L)` magic numbers — IDs de location hardcodeados; ya está en SQL no in-memory (M-18 V4 OK) pero los IDs son frágiles ante repoblación |
| 5 | I-MOD-05 | INFO | `MyListingsReportsController.java:43-53` | `listAwaiting` no clampa `page` ante negativo / no-numérico (Spring tira 400 ante no-numérico vía `int`); está cubierto por `pageNumber < 1 ? 1 : pageNumber` en el service. OK |
| 6 | I-MOD-06 | INFO | `AdminBootstrap.java:40` | Promueve con `actorUserId = 0L` — convención "sistema/bootstrap"; documentado en comentario, NO infrage el patrón porque es bootstrap único |
| 7 | I-MOD-07 | INFO | `ReportJpaDao.java:148-153` | `existsByStatus` usa `SELECT 1 ... setMaxResults(1)` y `!isEmpty()` — patrón correcto y eficiente |
| 8 | I-MOD-08 | INFO | `admin/reports.jsp:328-331` (paginación) | Construcción de `paginationBase` con `<c:url><c:param/></c:url>` preservando filtros — correctísimo |

> Total: 0 críticos · 0 altos · 1 medio · 2 bajos · 5 info.
> Sin findings de reincidencia TP1 sobre este slice.

---

## Hallazgos detallados

### A-MOD-01 · MEDIA · `LocationServiceImplTest.java:97-101, 133-137`

```java
Mockito.when(locationDao.create(Mockito.any(Location.class))).thenAnswer(inv -> {
    final Location passed = inv.getArgument(0);
    ReflectionTestUtils.setField(passed, "id", LOCATION_ID);
    return passed;
});
```

**Por qué es un problema.** `docs/testing.md` "Why no `Mockito.verify` / `Mockito.spy`" + `docs/anti-patterns.md` Severidad: error conceptual grave — *Tests con `Mockito.verify()` o `Mockito.spy()` / equivalentes*: el `thenAnswer` que **mutará** el argumento pasado por el SUT al mock es una variante del patrón `AtomicReference + doAnswer` ya nominado en `docs/correcciones-cohorte.md §2.1` (nuestro TP1) — captura/manipula args pasados al mock para luego assertarlos. Es testear implementación (la entidad pasada al `create()` recibe el id antes de devolverse) en vez del contrato observable. La firma actual del DAO devuelve `Location create(Location location)` y el service devuelve el resultado; lo natural sería que el mock devuelva una `Location` ya con id (`locationWithIdAndStatus(...)`) y el test no necesite mutar el argumento.

**Severidad.** MEDIA porque no es `verify` puro, pero pisa la barrera que la cátedra ya marcó en G10 TP1 (cinco fixes A-04 V4 supuestamente limpiaron esto del repo — ver `0_Plans/audits/2daEntrega/V5/`). Cualquier corrector que cruza-grep `thenAnswer.*setField` va a marcarlo.

**Fix sugerido.** Reemplazar por un mock plano:

```java
final Location persisted = pendingLocationWithRequester(); // ya tiene id forzado
Mockito.when(locationDao.create(Mockito.any(Location.class))).thenReturn(persisted);
```

Y assertar contra `persisted`. (Si el contrato del DAO requería conservar el objeto entrante, eso ya es responsabilidad del test de persistencia `LocationJpaDaoTest`.)

**Referencias.** `docs/testing.md` ("Why no `Mockito.verify` / `Mockito.spy`"); `docs/anti-patterns.md` "Tests con `Mockito.verify()` o `Mockito.spy()` o tests no unitarios"; `docs/correcciones-cohorte.md §2.1` (cuatro tests en `ProductServiceImplTest` con `AtomicReference + doAnswer` — nominados nominales por la cátedra en TP1).

---

### V-MOD-02 · BAJA · `admin/report-detail.jsp:205-208, 227-228` y `my-listings/report-respond.jsp:50-51`

```jsp
<c:set var="adminEmailRaw" value="${report.adminQuestionBy.email}"/>
<c:set var="adminInitials" value="${fn:toUpperCase(fn:substring(adminEmailRaw, 0, 2))}"/>
```

Idem para `providerEmailRaw` (linea 227-228 en `report-detail.jsp`) y `adminEmailRaw` en `report-respond.jsp` (50-51, mostrado a otros admins / al provider).

**Por qué es un problema.** El correo del admin que hizo la pregunta se reduce a sus 2 primeras letras para renderizar como "avatar". No es un leak total, pero `docs/logging.md` permite logar emails pero **no** los expone como avatar inicial en la UI a contrapartes (el correo de admin Y/O del provider llega al destinatario contrario). Es de severidad BAJA porque (a) el rol "Admin" es público en el sistema y (b) el provider ve un avatar de iniciales del admin que ya está identificado como "Admin" en el conversation bubble; lo análogo para el otro lado. Si en un futuro el equipo decide ocultar identidad de admin individuales, hay que centralizar esto.

**Fix sugerido.** Hardcodear "A" para admin y "P" para provider (como ya hace `my-listings/product-reports.jsp:100,120` que muestran "A" y "YO" sin tocar emails). Es trivial y elimina la ventana de leak.

**Referencias.** `docs/views-and-jsp.md` ("XSS — `<c:out>` obligatorio" — `<c:out>` está usado, no es XSS) y `docs/architecture.md` ("Privacy: the focused view shows ONLY..." documentado en el header del controller `MyListingsReportsController.java:25-30`).

---

### I-MOD-03 · INFO · `AdminController.java:152-165, 167-174, 194-219, 330-380, 402-417`

Acciones destructivas como `deactivateUser`, `reactivateUser`, `pauseProduct`, `resumeProduct`, `deleteProduct`, `resolveReport`, `bulkResolve`, `startReview`, `endReview` no tienen TODAS modal de confirmación frontend. El TP1 del Grupo 10 fue nominado por la cátedra por **"Acciones terminales (eliminar, pausar) sin modal de confirmación"** (`docs/correcciones-cohorte.md §2.1` — Demo).

Estado real:
- `admin/products.jsp:194-260`: `pause` y `delete` tienen modal de confirmación con Bootstrap (OK).
- `admin/users.jsp:323-339`: `deactivate` tiene modal (OK); `reset-password` y `reactivate` van directo (forms POST simples sin confirm). 
- `admin/report-detail.jsp:543-587`: `ask` tiene modal (OK); pero `resolve`, `start-review`, `end-review` van directo via `<paw:button type="submit">` (sin modal — acciones terminales sin confirmación).
- `admin/reports-by-product.jsp:151-184`: bulk-resolve tiene **`@AssertTrue confirmed`** checkbox en el form (`BulkResolveReportsForm.java:17-19`) — eso ya es una forma de confirmación, OK.

**Observación.** No es un defecto técnico (la lógica es transaccional, idempotente vía `ConflictException`), pero la cátedra explícitamente lo marcó como UX. Si querés cerrar el finding TP1 al 100%, agregar modal de confirmación a `resolve` (especialmente `PRODUCT_DELETED`/`USER_DEACTIVATED`) y a `reactivate` users.

---

### I-MOD-04 · INFO · `LocationServiceImpl.java:108`

```java
private static final List<Long> FEATURED_LOCATION_IDS = List.of(1L, 2L, 3L, 4L);
```

**Observación.** Acepta — corresponde a las 4 locations seed del populator (Bariloche=1, San Martín=2, Mendoza=3, Ushuaia=4). La decisión M-18 V4 prefiere filtrar en SQL via `findFeatured(ids)` en vez de filtrar in-memory; eso ya está OK. Lo único que sigue como "magic number" son los IDs en sí. Si la cátedra quiere algo más portable, podrían moverse a `application.properties` (`app.featured-locations=1,2,3,4`) — pero no es bloqueante.

**Referencia.** `docs/guidelines.md` "Magic Strings & Magic Numbers".

---

### I-MOD-05 · INFO · `MyListingsReportsController.java:43-53`

```java
@RequestParam(value = "page", defaultValue = "1") final int pageNumber
```

`int` (no `Integer`). Spring devolverá 400 si el query param es no-numérico (ej. `?page=abc`). El service `findReportsAwaitingProviderResponse` ya hace `pageNumber < 1 ? 1 : pageNumber` (M-26 V4: clampear, no 500). El `page=-1` produce página 1 (OK, no explota). Coherente con `docs/pagination-and-search.md`.

---

### I-MOD-06 · INFO · `AdminBootstrap.java:40`

```java
userService.promoteToAdmin(0L, user.getId());
// Actor 0 = system/bootstrap (no human admin involved).
```

Está documentado. No hay otro lugar del código que pase `actorUserId = 0L`, así que es seguro. Si en el futuro `AdminActionService.log` rechaza `adminUserId = 0L` (FK constraint a `users.id`), va a fallar — pero el promote a través de bootstrap pasa por `UserServiceImpl.promoteToAdmin` que ya tiene su propio logging interno y no toca `admin_actions` cuando el actor es 0 (verificar en UserService — fuera de scope MODERATION).

---

### I-MOD-07 · INFO · `ReportJpaDao.java:148-164`

```java
return !em.createQuery(
        "SELECT 1 FROM Report r WHERE r.status = :status", Integer.class)
        .setParameter("status", status)
        .setMaxResults(1)
        .getResultList()
        .isEmpty();
```

Eficiente — usa `setMaxResults(1)` para no traer todas las filas. Mismo patrón se ve en `LocationJpaDao.java:68-74` (`existsByStatus`). Buena práctica, no es defecto.

---

### I-MOD-08 · INFO · `admin/reports.jsp:326-336`

```jsp
<c:url var="paginationBase" value="/admin/reports">
    <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
    <c:if test="${not empty filterReason}"><c:param name="reason" value="${filterReason}"/></c:if>
    <c:if test="${filterFromDate != null}"><c:param name="fromDate" value="${filterFromDate}"/></c:if>
    <c:if test="${filterToDate != null}"><c:param name="toDate" value="${filterToDate}"/></c:if>
</c:url>
```

Paginación preserva estado de filtros usando `<c:url><c:param/></c:url>` que ya escapa los valores (`docs/views-and-jsp.md`). Adecuado y exactamente lo que pidió la cátedra en lugar del `CatalogController.buildFilterQueryString` con `StringBuilder` del TP1 (`docs/correcciones-cohorte.md §2.1`).

---

## Checks negativos verificados (NO se encontraron)

- ❌ **Scriptlets `<% %>`** en JSPs del slice: ninguna (grep limpio).
- ❌ **Inline `style="..."`** en JSPs del slice: ninguna (grep limpio).
- ❌ **`@PreAuthorize` en services**: ninguna; la única mención (`ReportServiceImpl.java:464`) está en un comentario explicativo.
- ❌ **`@Transactional` en DAOs**: ninguna en `ReportJpaDao`, `AdminActionJpaDao`, `LocationJpaDao`.
- ❌ **`Mockito.verify(...)` / `Mockito.spy(...)`**: ninguna en los tests de `ReportServiceImplTest` ni `LocationServiceImplTest`.
- ❌ **`AtomicReference + doAnswer`**: ninguna; pero ver A-MOD-01 (`thenAnswer + setField` es una variante del mismo patrón).
- ❌ **`LocalDateTime.now()` en constructores de `Report`, `AdminAction`, `Location`**: ninguna; `now()` se inyecta desde service/DAO (M-14 V4 fix confirmado).
- ❌ **`setStatus`/`setResolution`/`setReason`/`setComments` directos en service**: ninguna; todo el código usa los métodos de dominio (`resolve`, `reject`, `markTerminal`, `askProviderForInfo`, `recordProviderResponse`) — M-12 V4 fix confirmado.
- ❌ **`@RequestMapping` method-level sin `method=`**: ninguna; todos los handlers method-level declaran `method = RequestMethod.GET/POST` o usan `@GetMapping/@PostMapping`. Las `@RequestMapping(...)` class-level (path prefix) están bien sin `method`.
- ❌ **`c:if` con magic string de role**: ninguna; `/admin/**` lo gate `WebAuthConfig.java:94` (`.hasRole("ADMIN")`), las views ya están en zona-admin por construcción y no necesitan `<sec:authorize>`.
- ❌ **`SecurityContextHolder` en controllers/services del slice**: ninguna (solo `CurrentUserAdvice` lo usa, fuera de scope).
- ❌ **N+1**: `AdminAction.findByTargets(...)` (`AdminActionJpaDao.java:90-111`) batched + `LinkedHashMap` group-by; `Report.findAll/findByProductId/findAwaitingProviderResponseByProviderId` siguen modelo 1+1 con `JOIN FETCH` de `product+provider+reporter`. `MyListingsProductReportsController.java:60-71` usa `findByTargets` para timeline batched (M-03 V4 fix confirmado).
- ❌ **EAGER en cascada**: `Report.product/reporter/resolvedBy/adminQuestionBy` son todos `FetchType.LAZY`; ídem `AdminAction.adminUser` y `Location.requester`.
- ❌ **`java.sql.*` fuera de persistence**: ninguna (uso de `LocalDate`, `LocalDateTime`).
- ❌ **Versiones de dependencias en POMs hijos**: fuera de scope MODERATION (no hay POMs específicos de este slice).
- ❌ **Hardcoded credentials / URLs**: ninguna en el slice; `admin.bootstrap.email` viene por `@Value` (`AdminBootstrap.java:21`).
- ❌ **i18n incompleta o textos hardcodeados**: todas las JSPs revisadas usan `<spring:message>` para textos visibles. Único punto a revisar: `my-listings/product-reports.jsp:100, 120` con `"A"` y `"YO"` como avatares — texto literal pero es 1 letra de iniciales, no traducible significativamente.
- ❌ **`<c:out>` faltante en datos de usuario**: revisado. `r.comments`, `r.product.title`, `r.reporter.email`, `r.adminQuestion`, `r.providerResponse`, `loc.name`, `loc.countryRegion`, `loc.requester.name/surname`, `p.providerEmail`, etc. todos van por `<c:out>` (`docs/views-and-jsp.md`). Los `alt="<c:out value='${...}'/>"` (`admin/reports.jsp:270`, `admin/reports-repeated.jsp:104,184`, `admin/admin-reports-list-modal.tag:109`) son el patrón seguro estándar (`<c:out>` dentro de atributo).
- ❌ **Acciones de admin sin log en `admin_actions`**: todas las paths que mutan estado loggean (`ReportServiceImpl` → `adminActionService.log(...)`, `UserService.deactivate/reactivate/promote/demote` igual — fuera de scope).
- ❌ **Migración V37 sin schema test parity**: `persistence/src/test/resources/schema.sql:241` tiene `CONSTRAINT reports_product_reporter_unique UNIQUE (product_id, reporter_user_id)` (paridad confirmada con `V37__reports_product_reporter_unique.sql`).
- ❌ **Tests sin `JdbcTestUtils.countRowsInTableWhere` en writes**: `ReportJpaDaoTest.testCreateReturnsPersistedReport` (líneas 89-120) y `AdminActionJpaDaoTest.testCreateWhenReasonProvidedReturnsPersistedAction` (líneas 75-101) ambos hacen `em.flush()` antes del assert de BD (trampa nueva TP2 cubierta).
- ❌ **Tests no unitarios**: el `Exercise` siempre llama un único método del SUT; el `Assert` no reusa otros métodos del mismo DAO/service para verificar.
- ❌ **Page size hardcoded**: `PAGE_SIZE = 2` declarado como `private static final int` (`ReportJpaDaoTest.java:50`, `AdminActionJpaDaoTest.java:44`).
- ❌ **Tests de paginación sin asserts exactos de IDs ordenados**: cubierto exhaustivamente — `ReportJpaDaoTest` valida 9 escenarios de paginación con listas de IDs esperadas exactas (`List.of(...)`) + total + page metadata.

---

## Sin resolver (preguntas/dudas para el dueño del slice)

- **Q1.** ¿Es deseable bloquear el bulk-resolve y el resolve individual de un mismo report en milisegundos consecutivos por dos admins? Hoy se detecta vía `ConflictException` ("not pending") y `applyResolution` aplica `409`. Si dos admins refrescan `/admin/reports/{id}` y ambos hacen click en "resolve" casi simultáneamente, el ganador queda en RESOLVED y el segundo recibe error 409 (`GlobalExceptionHandler` → `error/409`?). Aceptable, pero confirmar UX esperada.
- **Q2.** `Location.equals` (line 88) compara solo por id. Acepta para entidad JPA. Pero `Location.toString` (line 102) imprime `name` y `status` — leak menor en logs si se loggea una location entera. Hoy `LocationServiceImpl` solo loggea `name` (`location.getName()`), no la entidad completa — OK.

---

## Recomendaciones priorizadas

1. **A-MOD-01 (MEDIA).** Refactor 2 tests de `LocationServiceImplTest` para no usar `thenAnswer + setField`. 10 min de trabajo, cierra la ventana TP1.
2. **V-MOD-02 (BAJA).** Reemplazar iniciales-desde-email por hard-coded "A"/"P" en `admin/report-detail.jsp` y `my-listings/report-respond.jsp`. 5 min, evita leak menor.
3. **I-MOD-03 (INFO).** Considerar añadir modal de confirmación a `resolve` (esp. `PRODUCT_DELETED`/`USER_DEACTIVATED`) y al `reactivate` de users. Cierra el finding TP1 al 100%.

El slice MODERATION está en muy buena forma: cero críticos, cero altos, paginación 1+1 con JOIN FETCH consistente, ownership declarativo via `@PreAuthorize` + access handlers, métodos de dominio del modelo en lugar de setters dispersos, `em.flush()` en tests de write, `now()` inyectado desde fuera del entity ctor, V37 unique con paridad en schema.sql. Los findings son refinamientos.
