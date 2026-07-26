# Vertical audit — STATISTICS + PRODUCT VIEW TRACKING + MY-HISTORY

Branch `main`, commit `d005ce61`. Auditor forensic pass — slice cubre `/products/{id}/stats`, `recordView` async, `/my-history`, DAOs, migraciones y vistas asociadas.

Prefijos: **S**eguridad · **L**ayering · **A**rquitectura · **M**odel · **V**iew · **T**ests · **B**ug · **C**ross-cutting · **I**18n.

---

## ⚡ RE-VERIFICACIÓN CONTRA CÓDIGO ACTUAL (2026-06-07)

| ID | Finding | Veredicto |
|----|---------|-----------|
| I-01 / B-I-STATS-01 | Abreviaciones de mes en inglés (`fn:substring(mv.month.month,0,3)`) en `statistics/product.jsp` en 5 lugares | **ABIERTO** — confirmado en líneas 239,253,288,304,325 → **ESTADO.md: B-I-STATS-01** |
| I-02 | `arguments="${monthLabel},${mv.value}"` comma-sep en `statistics/product.jsp:241` — valor llega como String, rompería ChoiceFormat futuro | **ABIERTO** — menor / style; no registrado en ESTADO.md (out-of-scope para el corrector) |
| T-01 / B-T-STATS-01 | `testFindByUserExcludesAnonymousRows` llama `findByUser` 2 veces en Exercise | **ABIERTO** — `ProductViewJpaDaoTest.java:330-331` → **ESTADO.md: B-T-STATS-01** |
| B-01 / B-STATS-01 | `HistoryController` doble query cuando `page > totalPages` (clamp + re-fetch) | **ABIERTO** — `HistoryController.java:37-40` → **ESTADO.md: B-STATS-01** |
| L-01 / B-L-STATS-01 | `RentJpaDao.avgRentDurationDaysByProduct` calcula AVG en Java (fetcha todos los Rent) | **ABIERTO** — `RentJpaDao.java:440-454` → **ESTADO.md: B-L-STATS-01** |
| L-02 / B-L-STATS-02 | `RentJpaDao.countRepeatRenters` materializa List para llamar `.size()` | **ABIERTO** — `RentJpaDao.java:490-499` → **ESTADO.md: B-L-STATS-02** |

---

---

## RESUMEN EJECUTIVO

| Sev | Pre | ID    | Título                                                                                                       | Archivo:línea(s)                                            |
|-----|-----|-------|--------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------|
| MED | I   | I-01  | Meses en charts y heatmap salen en inglés (substring de `Month.toString()`) — i18n incompleta                | `views/statistics/product.jsp:248,262,297,313,334`           |
| MED | M   | M-01  | `DoughnutSlice.label` es código muerto: siempre se construye con `null`, getter sin consumidores             | `dto/DoughnutSlice.java:17,24,34` ; `ProductStatisticsServiceImpl.java:184` |
| MED | T   | T-01  | `testFindByUserExcludesAnonymousRows` ejerce 2 llamadas al método bajo test en un solo `Exercise`            | `ProductViewJpaDaoTest.java:317-328`                         |
| MED | I   | I-02  | `productStats.tooltip.month` recibe 2 args por coma (Number+String) — pierde el Number en `ChoiceFormat`-able | `views/statistics/product.jsp:250,301` ; `messages.properties:productStats.tooltip.month` |
| BAJ | L   | L-01  | `avgRentDurationDaysByProduct` calcula AVG en Java sobre todas las filas (debería ser `AVG(...)` en SQL)     | `RentJpaDao.java:430-444`                                    |
| BAJ | L   | L-02  | `countRepeatRenters` materializa `List<Long>` para sólo devolver `.size()` (anti-`.size()` lazy de TP2)      | `RentJpaDao.java:480-490`                                    |
| BAJ | B   | B-01  | `HistoryController` hace 2 queries cuando `pageNumber > totalPages` (clamp por re-fetch en vez de in-place)  | `HistoryController.java:37-40`                               |
| INF | T   | T-02  | `ProductViewServiceImplTest.testGetViewHistoryWhenPageNumberIsZero...` no asserta el `getTotalCount`         | `ProductViewServiceImplTest.java:152-162`                    |
| OK  | S   |       | `@PreAuthorize("@productAccessHandler.isOwner(...)")` declarativa en controller, sin Forbidden en service     | `ProductStatisticsController.java:25` ; `ProductStatisticsServiceImpl.java:47-105` |
| OK  | A   |       | `recordView` boxed `Boolean` + `@Async` + `@Transactional(REQUIRES_NEW)` con try/catch para no perder excepciones | `ProductViewServiceImpl.java:43-78`                          |
| OK  | A   |       | `UNIQUE (user_id, product_id)` aplicado (M-01 cerrado por V36); paridad `schema.sql` confirmada               | `V36__product_views_user_product_unique.sql:5-6` ; `schema.sql:277` |
| OK  | V   |       | JSP usa `<c:out>`, `<spring:message>`, `<c:url>` consistentemente; sin scriptlets; sin hex hardcodeado en CSS de stats | `views/statistics/product.jsp` ; `css/stats.css` (0 hex/rgba) |
| OK  | A   |       | Sin ciclo `ProductService ↔ ProductViewService`: `providerId` viaja como parámetro (ver `ProductService.getProductDetailAndRecordView`) | `ProductServiceImpl.java:161-173` ; `ProductViewService.java:18-31` |
| OK  | L   |       | Hidratación de `Product.images` en `getViewHistory` con una sola query (sin N+1)                              | `ProductViewServiceImpl.java:102-119`                        |

Totales: 0 graves · 0 críticos · **4 medios** · 3 bajos · 1 informativo · 5 OK explícitos.

---

## DETALLE DE HALLAZGOS

### I-01 — Meses hardcodeados en inglés en charts y heatmap (MED)

**Archivos**: `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp:248, 262, 297, 313, 334`

**Evidencia literal** (línea 248, idéntica en 262/297/313/334 con substring):
```jsp
<c:set var="monthLabel" value="${fn:substring(mv.month.month, 0, 3)} ${mv.month.year}"/>
```

`mv.month` es `YearMonth`; `YearMonth.getMonth()` devuelve un `java.time.Month` cuyo `toString()` es el nombre del enum en inglés (`"JANUARY"`, `"FEBRUARY"`, ...). `fn:substring(..., 0, 3)` produce `"JAN"`, `"FEB"`, etc. — **mismo string para los 3 locales** (es/en/fr). El usuario en español ve `JAN`, `FEB`. Misma falla en el heatmap (línea 334: `<c:out value='${m}'/>` y el sustring del label) que itera sobre `months` (Java `Month[]`).

**Fuente**: `docs/views-and-jsp.md` §"i18n", `docs/anti-patterns.md` §"i18n incompleta". `docs/correcciones-cohorte.md` §3.1 #13 lista "i18n incompleta" como recurrente; B7/B10/B4 del TP2 (correcciones de la cohorte) recibieron este finding.

**Fix**: introducir `<spring:message code="month.short.JAN"/>` con 12 claves cortas por bundle (es/en/fr), o usar `<fmt:formatDate>` con un `LocalDate.of(year, month, 1)` y patrón `MMM` (Java resuelve mes con `Locale`). El heatmap también requiere el mismo fix para el `title=` y el label corto.

---

### M-01 — `DoughnutSlice.label` campo muerto (MED)

**Archivos**:
- `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/DoughnutSlice.java:17, 24, 34`
- `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java:184`

**Evidencia** (`ProductStatisticsServiceImpl.java:182-184`):
```java
// The view derives the human-readable label from cssClass via <spring:message>
// (i18n), so DoughnutSlice.label is never read — pass null instead of a
// hardcoded UI string (which would also be a layering/i18n smell in a service).
slices.add(new DoughnutSlice(null, count, percent, dashLength, dashOffset, cssClass));
```

`grep -rn "\.getLabel"` en `webapp/` y `services/` no devuelve consumidores. El JSP **deriva la etiqueta** del `cssClass` (`product.jsp:188-203`). El campo `private final String label` + su getter forman un DTO carrier inflado con código muerto. El comentario en el service reconoce la situación pero no se borra el campo.

**Fuente**: `docs/guidelines.md` §"DTOs / View Models" + `docs/anti-patterns.md` §"DTOs sin builder ni `.fromModel()` / `.toDTO()`" (estilo). `docs/correcciones-cohorte.md` §5 incluye "Magic strings/numbers" pero esto es código muerto puro.

**Fix**: borrar el campo `label`, el parámetro del constructor, y el getter; actualizar el único call site en `ProductStatisticsServiceImpl.addSlice`. Cambio mecánico de 6 líneas.

---

### T-01 — Test con 2 llamadas al método bajo test en un `Exercise` (MED)

**Archivo**: `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductViewJpaDaoTest.java:317-328`

**Evidencia literal**:
```java
@Test
public void testFindByUserExcludesAnonymousRows() {
    // 1. Arrange — populator has one row with user_id IS NULL (id=4) that must never be
    // attributed to any user via findByUser
    // 2. Exercise
    final Page<ProductView> resultUser2 = productViewDao.findByUser(USER_WITH_THREE_VIEWS, 1, 100);
    final Page<ProductView> resultUser3 = productViewDao.findByUser(USER_WITH_TWO_VIEWS, 1, 100);
    // 3. Assert
    Assertions.assertTrue(resultUser2.getContent().stream().noneMatch(v -> v.getUserId() == null));
    Assertions.assertTrue(resultUser3.getContent().stream().noneMatch(v -> v.getUserId() == null));
}
```

**Fuente**: `docs/testing.md` §"Unit Boundaries" — "A persistence test must call only the DAO method being tested in the Exercise section." `docs/anti-patterns.md` §"Tests con multiple calls a la clase under test".

**Fix**: dividir en dos tests (`...ForUser2ExcludesAnonymous` / `...ForUser3ExcludesAnonymous`) o consolidar en un solo `Page` y un solo Exercise.

---

### I-02 — Tooltip con 2 args separados por coma (`Number,String`) — riesgo `ChoiceFormat` (MED)

**Archivos**: `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp:249-250, 300-301` ; `messages.properties` clave `productStats.tooltip.month={0}: {1}`

**Evidencia** (líneas 249-250):
```jsp
<spring:message code="productStats.tooltip.month"
                arguments="${monthLabel},${mv.value}" var="barTooltip"/>
```

`<spring:message arguments="${a},${b}">` parte el string por coma, así que **todo llega como `String`** (incluido `mv.value` que es `Long`/`BigDecimal`). Hoy la clave es `{0}: {1}` y el daño es sólo cosmético, pero `docs/views-and-jsp.md` §"Pluralización (Sutilezas de `ChoiceFormat`)" advierte explícitamente: *"si necesitás el plural dentro de un mensaje compuesto, resolvé la frase con su propia clave choice (arg único, que se preserva como Number) y inyectá el string resultante en el mensaje padre — no embebas el choice con el número viniendo de una lista por coma"*. Si mañana se agrega plural ("1 vista" / "5 vistas") al template, **la página rompe en runtime con `IllegalArgumentException`**.

Mismo patrón en línea 300-301 (revenue tooltip).

**Fuente**: `docs/views-and-jsp.md` §"Pluralización".

**Fix**: dejar el patrón listo para futuros plurales pasando `value` como `Number` en una clave aparte. Hoy aceptable como warning con comentario; en `messages.properties` agregar comentario que esta clave NO debe migrar a `choice` sin refactor.

---

### L-01 — `avgRentDurationDaysByProduct` calcula AVG en Java (BAJ)

**Archivo**: `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:430-444`

**Evidencia** (`RentJpaDao.java:431-443`):
```java
final List<Object[]> rows = em.createQuery(
        "SELECT r.block.blockFrom, r.block.blockTo FROM Rent r " +
        "WHERE r.product.id = :pid AND r.status = :status", Object[].class)
        ...
        .getResultList();
if (rows.isEmpty()) return Optional.empty();
final double avg = rows.stream()
        .mapToLong(row -> ChronoUnit.DAYS.between((LocalDate) row[0], (LocalDate) row[1]) + 1)
        .average().getAsDouble();
```

Tira **todas** las filas de rents `PAYMENT_ACCEPTED` del producto a memoria para promediar. En SQL: `SELECT AVG(blockTo - blockFrom + 1) FROM rents WHERE ...`. Para una publicación con 10k rents históricos el dump completo es innecesario.

**Fuente**: `docs/guidelines.md` §"Data Access & Performance" + `docs/correcciones-cohorte.md` §4.1 #5 (".size() sobre colección lazy materializa toda la colección" — mismo principio: agregaciones en SQL, no en Java).

**Fix**: query `SELECT AVG(...) FROM Rent` con cálculo en SQL.

---

### L-02 — `countRepeatRenters` con `.size()` sobre lista materializada (BAJ)

**Archivo**: `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:480-490`

**Evidencia**:
```java
return em.createQuery(
        "SELECT r.renter.id FROM Rent r " +
        "WHERE r.product.id = :pid AND r.status = :status " +
        "GROUP BY r.renter.id HAVING COUNT(r) >= 2", Long.class)
        ...
        .getResultList().size();
```

Materializa todos los IDs solo para contarlos. Idéntico al anti-patrón TP2 marcado en grupos 12/14 del corrector A/B.

**Fuente**: `docs/correcciones-cohorte.md` §4.1 #5.

**Fix**: subquery `SELECT COUNT(DISTINCT r.renter.id) FROM Rent r WHERE r.product.id = :pid AND r.status = :status GROUP BY ... HAVING ...` o un `SELECT COUNT(*) FROM (SELECT 1 FROM Rent ... GROUP BY ... HAVING ...) sub`.

---

### B-01 — `HistoryController` hace 2 queries cuando page > totalPages (BAJ)

**Archivo**: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java:37-40`

**Evidencia**:
```java
Page<ProductView> page = productViewService.getViewHistory(loggedUser.getId(), pageNumber);
if (pageNumber > page.getTotalPages()) {
    page = productViewService.getViewHistory(loggedUser.getId(), page.getTotalPages());
}
```

Cuando `?page=999` y hay 3 páginas, la primera query corre con `pageNumber=999` (devuelve content vacío pero `totalPages=3`), y luego una segunda query corre con `pageNumber=3`. Dos round-trips a la DB cuando uno alcanzaba (clamp ANTES de la primera query). Para `pageNumber=0`, el service-side clamp a 1 enmascara el problema, pero la lógica es asimétrica.

**Fuente**: `docs/pagination-and-search.md` §"Query parameter validation (GET)" — recomienda *clampear antes de la primera query*.

**Fix**:
```java
int safePage = Math.max(1, pageNumber);
Page<ProductView> firstHit = productViewService.getViewHistory(loggedUser.getId(), safePage);
Page<ProductView> page = (safePage > firstHit.getTotalPages() && firstHit.getTotalPages() >= 1)
    ? productViewService.getViewHistory(loggedUser.getId(), firstHit.getTotalPages())
    : firstHit;
```

(O bien hacer un `getTotalPages` separado primero — pero eso *también* duplica; lo más limpio es clamp + 1 query si hay un método `getTotalPages` ya cacheado).

---

### T-02 — Test no asserta totalCount (INF)

**Archivo**: `services/src/test/java/ar/edu/itba/paw/services/ProductViewServiceImplTest.java:152-162`

`testGetViewHistoryWhenPageNumberIsZeroReturnsFirstPage` sólo asserta `result.getPageNumber()`. La promesa del nombre del test es "se clampea page=0 a page=1", pero también podría verificar `result.getTotalCount() == 0L` y `result.getContent().isEmpty()` para dejar la página vacía explícita. Severidad mínima.

---

## VERIFICACIONES OK (no son hallazgos)

1. **Ownership declarativa** (S-OK): `ProductStatisticsController:25` usa `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")`. `ProductStatisticsServiceImpl.getStatistics` no lanza `ForbiddenException` ni recibe `loggedUserId` — solo `productId` (líneas 47-49). Consistente con `docs/security.md` §"Ownership — declarativa at the web boundary" y `docs/correcciones-cohorte.md` §2.1 (finding "Ownership implementado manualmente dentro de los services").

2. **`recordView` async boxed Boolean correcto** (A-OK): `ProductViewServiceImpl.java:43-78` declara `@Async @Transactional(propagation = REQUIRES_NEW) Boolean recordView(...)`. El docstring del contrato (`ProductViewService.java:22-27`) explica el motivo (proxy JDK boxing). Se invoca desde otro bean (`ProductServiceImpl.java:171`) — vía proxy, async funciona. try/catch (`RuntimeException`) loguea ERROR para no perder fallas (`docs/logging.md` §"Async methods").

3. **UNIQUE (user, product) aplicado** (A-OK): `V36__product_views_user_product_unique.sql:5-6` agrega la constraint; `schema.sql:277` la replica para HSQLDB. El finding M-01 del audit 2da Entrega original está cerrado. La concurrencia upsert en el service (`findByUserAndProduct` + `save`/`touch`) sigue siendo racy a nivel aplicación, pero la BD ahora aborta el insert duplicado.

4. **JSP segura** (V-OK):
   - `<c:out>` en todos los valores de usuario / DB (líneas 26, 170-178, 208-210, 262, 313, 334).
   - `<c:url>` para `/css/stats.css` (línea 13) y back link.
   - `<spring:message>` para todos los textos visibles (incluyendo `aria-label`, líneas 164, 239, 288).
   - `lang="${pageContext.response.locale}"` (línea 10) respeta el locale activo.
   - 0 hardcoded hex/rgba en `css/stats.css`.
   - Script inline solo manipula tooltips Bootstrap; sin lógica de negocio.

5. **Sin ciclo de services** (A-OK): `ProductServiceImpl.getProductDetailAndRecordView` pasa `product.getProviderId()` como parámetro a `productViewService.recordView(productId, providerId, viewerUserId)` (línea 171). `ProductViewService` no inyecta `ProductService`; rompe el ciclo. Docstring del contrato lo explica explícitamente (`ProductViewService.java:18-21`).

6. **Hidratación de imágenes batch en `getViewHistory`** (L-OK): `ProductViewServiceImpl.hydrateProductImages` (líneas 102-119) hace una sola query batch para todas las imágenes de la página (no N+1).

7. **Charts y agregaciones en SQL** (L-OK): `countByStatusForProduct`, `sumRevenueByProduct`, `sumRevenueByProductPerMonth`, `findMonthsWithCompletedRents`, `sumViewCountByProduct`, `countIdentifiedViewers`, `countAnonymousViews`, `sumViewsByProductPerMonth` son agregaciones SQL puras. Los buckets por mes se arman en Java sobre filas ya devueltas (no es N+1, sí podría ser GROUP BY en SQL — refactor cosmético).

8. **i18n cobertura completa** (I-OK): 33 claves `productStats.*` en `messages.properties`, `messages_en.properties`, `messages_fr.properties`. `messages_es.properties` vacío y hereda del default (convención del equipo, ver `docs/views-and-jsp.md`).

9. **DTO `ProductStatistics` inmutable** (M-OK): final fields, sin setters, getters explícitos. Sin lógica de negocio.

10. **Populator + tests DAO con fixtures realistas**: 6 filas en `product_views` cubriendo identified, anonymous, multi-view-count y producto sin vistas (populator.sql:225-231). 13 tests DAO cubriendo CRUD + paginación + agregaciones. Convenciones de `docs/testing.md` (PAGE_SIZE = 2, constantes de tabla, `JdbcTestUtils.countRowsInTableWhere`, sin `.get()` sin verificar).

---

## DESCARTADOS (la consigna los mencionaba pero NO se cumplen)

- **"hex hardcodeado en JS de charts"**: el JSP solo tiene un `<script>` de tooltips Bootstrap (líneas 388-399). Los colores viven en `css/stats.css` que no tiene hex/rgba. No hay hex hardcodeado en JS.
- **"skip self-view en SQL ambiguo"**: el skip vive en el service (`shouldRecord`, líneas 126-131). El SQL no lo replica — está bien encapsulado.
- **"ProductStatisticsServiceImplTest se quitó"**: la consigna dijo "se quitó por ownership"; el archivo está presente con 3 tests pasando que asumen ownership ya validado por `@PreAuthorize`. La eliminación referida no ocurrió (o se revirtió). El test reflejado es coherente con la arquitectura post-migración.
- **"product_views sin UNIQUE era M-01"**: cerrado por V36. Verificado en migración y `schema.sql`.

---

## REFERENCIAS A DOCS

- `docs/security.md` §"Ownership — declarativa at the web boundary"
- `docs/testing.md` §"Unit Boundaries", §"Why no `Mockito.verify`/`spy`"
- `docs/views-and-jsp.md` §"i18n — `<spring:message>`", §"Pluralización"
- `docs/architecture.md` §"@Async and ThreadLocal pitfalls", §"Transaction management"
- `docs/guidelines.md` §"Data Access & Performance"
- `docs/anti-patterns.md` §"i18n incompleta"
- `docs/correcciones-cohorte.md` §2.1, §3.1 #13, §4.1 #5
