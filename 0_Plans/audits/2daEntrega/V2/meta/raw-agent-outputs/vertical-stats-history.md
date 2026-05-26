# Vertical audit — STATISTICS & HISTORY & PRODUCT VIEWS

Branch `main` · commit `38f6d5f` · Auditoría 2daEntrega/V2

## Scope
- Controllers: ProductStatisticsController, HistoryController, ProductController (parte recordView)
- Services: ProductStatisticsServiceImpl, ProductViewServiceImpl
- Service contracts: ProductStatisticsService, ProductViewService, DTOs (ProductStatistics, MonthlyValue, DoughnutSlice)
- DAOs: ProductViewJpaDao + agregaciones en RentJpaDao y ReviewJpaDao
- Models: ProductView (JPA entity), DTOs
- Vistas: statistics/product.jsp, history/list.jsp, tags/stat-card.tag
- Migration: V27__add_product_views.sql + schema.sql

## Arquitectura general (positiva)
- `@Async` está correctamente envuelto en try/catch + `LOGGER.error` en `ProductViewServiceImpl.recordView` (cumple `docs/architecture.md` y `docs/logging.md`).
- `@EnableAsync` está en `WebConfig`, hay un `ThreadPoolTaskExecutor` propio.
- Ownership en stats se delega a `productService.getOwnedProduct(productId, viewerUserId)` que tira `ForbiddenException`. Controller permanece flaco.
- Self-view se filtra en el service (`shouldRecord`) usando `providerId` pasado por parámetro — evita lazy access en thread async, alineado con el plan `plan_08-recordview-layering-and-boolean.md`.
- DTOs son `final` con campos `final`, getters de lectura. No tienen lógica.
- Pre-cómputo de geometría doughnut + barras (`barHeightPercent`, `dashLength`, `dashOffset`) en el service — el JSP no hace aritmética de negocio.
- `recordView` devuelve `Boolean` (boxed) por design para que el proxy `@Async` retorne `null` sin NPE y el test pueda assertar la rama observable.
- `findByUser` usa `JOIN FETCH pv.product` para evitar N+1 al renderizar history/list.jsp.
- Schema HSQL en `test/resources/schema.sql` está en paridad con la migración V27 (tabla + 2 índices).
- Controllers no usan `SecurityContextHolder`; consumen `@ModelAttribute("loggedUser")`.
- `recordView` declarado `@Transactional(propagation = REQUIRES_NEW)` para no contaminar la transacción de lectura del producto en el caller (`getProductDetailAndRecordView`).

## HALLAZGOS

### HALLAZGO B-1 — `HistoryController` puede NPE si `loggedUser` es null
**Severidad:** B (bug latente, severidad baja a media)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java:38`
**Detalle:** `productViewService.getViewHistory(loggedUser.getId(), pageNumber)` desreferencia `loggedUser` sin checkear null. Idem en `ProductStatisticsController:31` (`loggedUser.getId()`).
**Por qué no rompe hoy:** `WebAuthConfig` cubre `/my-history` y `/products/{id}/stats` via `anyRequest().hasAnyRole("USER","ADMIN")`, por lo que el filter chain redirige a `/login` antes del controller. Pero el patrón es frágil — si alguien agrega `permitAll()` para esa ruta, hay NPE silencioso.
**Fix sugerido:** Defensivamente, `if (loggedUser == null) return new ModelAndView("redirect:/login");` o seguir el patrón del resto del proyecto y confiar exclusivamente en el `SecurityFilterChain` (entonces documentarlo explícitamente). En `HistoryController`, ya hay un check en el service (`if (userId == null) return empty page`), pero la NPE ocurre antes en `loggedUser.getId()`.

### HALLAZGO V-1 — Sin clamp/validación de `page` en `HistoryController`
**Severidad:** V (violación de directiva de paginación)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java:37-38`
**Detalle:** `docs/pagination-and-search.md` explícita: "Page out of range → clamp to nearest valid page. Page negative or non-numeric → fall back to page 1 (do not 500)." El controller pasa `pageNumber` raw al service. El service clampea `page < 1 → 1`, pero **no clampea `page > totalPages`**. El query `setFirstResult(Math.max(0, (pageNumber - 1) * pageSize))` aceptará offsets enormes — produce página vacía silenciosa en lugar de redirigir a la última.
**Cátedra (TP1):** "pag=999 shows page 7 with empty results instead of clamping or redirecting to 1." Es un anti-pattern explícitamente listado en `docs/anti-patterns.md`.
**Fix sugerido:** En `ProductViewServiceImpl.getViewHistory`, calcular `totalPages = ceil(totalCount / pageSize)` y clampear `pageNumber > totalPages → totalPages`, o redirigir al controller.

### HALLAZGO M-1 — `${slice.cssClass}` y `${swatchClass}` se imprimen sin `<c:out>` en atributos HTML
**Severidad:** M (XSS técnico, severidad baja porque el valor lo origina el server)
**Archivo:** `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp:160,190,315`
**Detalle:**
- Línea 160: `class="<c:out value='${slice.cssClass}'/>"` — OK (escapado).
- Línea 190: `<span class="${swatchClass}" aria-hidden="true"></span>` — el valor lo arma el JSP a partir de un branch contra valores hardcodeados, no input de usuario.
- Línea 315: `<div class="${cellClass}">` — idem, `cellClass` es ternario interno.
- Línea 161: `stroke-dasharray="${slice.dashLength} ${251.33 - slice.dashLength}"` y línea 162 `stroke-dashoffset="${slice.dashOffset}"` — son numéricos `double` desde el DTO; no son input de usuario.
**Veredicto:** Técnicamente no son XSS porque ningún campo del DTO `DoughnutSlice` viene de input de usuario (todo lo computa el service). Pero **inconsistencia con la regla "XSS — `<c:out>` obligatorio para `${var}` en atributos"** (docs/views-and-jsp.md). Los valores "seguros sin `<c:out>`" en la doc son URLs `<c:url>`, números, booleanos, enums; `cellClass`/`swatchClass` son strings JSP-derivados, técnicamente borderline. **No descuento, pero recomiendo envolver con `<c:out>` para coherencia.**

### HALLAZGO M-2 — `productStats.tooltip.month` recibe el título del producto sin sanitizar via tooltip
**Severidad:** M (XSS path — viable)
**Archivo:** `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp:22-23, 232-242`
**Detalle:**
- Línea 22-23: `<spring:message code="productStats.subtitle.for" arguments="${stats.productTitle}" var="subtitle"/>` — `subtitle` se imprime en línea 41 via `<paw:p text="${subtitle}" .../>`. Depende de `paw:p` cómo escape.
- Línea 232-242: `<spring:message code="productStats.tooltip.month" arguments="${monthLabel},${mv.value}" var="barTooltip"/>` y luego `title="${barTooltip}"` y `aria-label="${barTooltip}"` **sin `<c:out>`** sobre el atributo HTML. Los atributos `title` y `aria-label` pueden cerrar la quote y romper HTML.

`monthLabel` y `mv.value` son numéricos/enum, **no XSS hoy**, pero `productTitle` (línea 22-23) sí es input de usuario. El template `productStats.subtitle.for=Estadísticas para «{0}»` interpola `productTitle` adentro del mensaje. Cuando se imprime ese mensaje en `paw:p` o como atributo, depende del custom tag si escapa.

**Verificación pendiente del corrector:** revisar `paw:p` (tag file) para ver si hace `<c:out>` sobre `text=`. Si no, hay XSS via `productTitle` que el provider controla — un provider malicioso podría poner `<script>` en el título de su producto.

### HALLAZGO M-3 — `recordView` no hace null-check de productId hasta dentro del try
**Severidad:** M (logging/orden defensivo)
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java:38-41`
**Detalle:** Si `productId == null`, retorna `false` sin loguear. No es bug funcional, pero es una rama que vale la pena loguear a `WARN` para tracear casos extraños. Mínimo.

### HALLAZGO M-4 — `findMonthsWithCompletedRents` trae **todas** las fechas y bucketea en Java
**Severidad:** M (eficiencia — N filas en lugar de DISTINCT YearMonth)
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:374-385`
**Detalle:**
```java
"SELECT r.block.blockTo FROM Rent r WHERE r.product.id = :pid AND r.status = :status"
```
Trae **todas** las `blockTo` para construir un `Set<YearMonth>` en Java. Para un producto popular con cientos de rents, el query trae N filas y la deduplicación se hace en memoria. Lo correcto sería `SELECT DISTINCT FUNCTION('year_month', r.block.blockTo)` o agruparlo en SQL. **Es la única agregación que no está hecha en SQL** — el resto sí (`COUNT`, `SUM`, `GROUP BY`).
**Fix sugerido:** Usar `SELECT DISTINCT r.block.blockTo` (al menos reduce duplicados) o reemplazar con un native query con `DATE_TRUNC('month', block_to)` y traer un conjunto pequeño.

### HALLAZGO M-5 — `avgRentDurationDaysByProduct` también hace cómputo de agregación en Java
**Severidad:** M (eficiencia, en línea con M-4)
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:387-402`
**Detalle:** Trae todas las tuplas `(blockFrom, blockTo)` y calcula el promedio con `stream().mapToLong(...).average()`. El cálculo de `AVG((blockTo - blockFrom) + 1)` se puede expresar en SQL/JPQL (`SELECT AVG(...) FROM Rent r WHERE ...`) — bajo costo de query, costo lineal en memoria.
**Fix sugerido:** `SELECT AVG(...) FROM ...` directamente, devolver `Double`. Misma forma que `sumRevenueByProduct`.

### HALLAZGO M-6 — `sumViewsByProductPerMonth` también bucketea YearMonth en Java
**Severidad:** M (eficiencia)
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java:108-123`
**Detalle:** Selecciona todos los `(lastViewedAt, viewCount)` y arma el `Map<YearMonth, Long>` en Java con `merge`. Para un producto con miles de rows en `product_views`, esto puede traer muchas filas. Mejor:
```sql
SELECT YEAR(lastViewedAt), MONTH(lastViewedAt), SUM(viewCount) FROM ... GROUP BY YEAR, MONTH
```
**Nota:** Es coherente con M-4 y M-5 — el patrón "traigo crudo y agrupo en Java" se repite. El corrector lo va a marcar como **agregaciones en aplicación, no en base de datos**, que es el inverso de la regla `docs/guidelines.md`.

### HALLAZGO M-7 — `countRepeatRenters` cuenta el size de la lista en Java
**Severidad:** M (estilo más que eficiencia — es minor)
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:404-415`
**Detalle:**
```java
... .getResultList().size()
```
Esto trae N userIds y cuenta el size. Lo correcto sería `SELECT COUNT(DISTINCT r.renter.id) FROM ... HAVING ...` (no se puede directamente con HAVING sin group by, pero un subquery: `SELECT COUNT(*) FROM (SELECT 1 FROM Rent r WHERE ... GROUP BY r.renter.id HAVING COUNT(r) >= 2) sub`). Es minor porque N (repeat renters) suele ser chico, pero para coherencia con docs/guidelines.md sigue siendo "agregación en Java".

### HALLAZGO V-2 — `i18n_fr.properties` no tiene las claves `myHistory.*`
**Severidad:** V (violación directiva i18n)
**Archivos:** `webapp/src/main/resources/i18n/messages_fr.properties`
**Detalle:** El proyecto soporta tres locales (es/en/fr — confirmado en `MEMORY.md`). `myHistory.title`, `myHistory.empty.title`, `myHistory.empty.desc`, `myHistory.empty.cta`, `myHistory.lastViewed` existen en `messages.properties` (5 claves) y `messages_en.properties` (5 claves), pero **0 en `messages_fr.properties`**.
**Nota:** `productStats.*` (33 claves) **sí** está en fr — alguien tradujo stats pero olvidó history.
**Impacto:** Usuarios con locale `fr` ven los textos en español (heredados del default `messages.properties`) en la página de history. Inconsistencia visual.
**Fix sugerido:** Agregar las 5 keys traducidas a `messages_fr.properties`.

### HALLAZGO V-3 — Heatmap: `${fn:substring(m, 0, 3)}` se basa en `Month.toString()` no en `Month.getDisplayName(...)`
**Severidad:** V (i18n + dependencia de implementación)
**Archivo:** `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp:312-318`
**Detalle:** Imprime `JAN`, `FEB`, ... — siempre en inglés y mayúsculas (Java `Month.JANUARY.toString() = "JANUARY"`). No usa el locale del usuario. Mismo issue en líneas 231, 245, 280, 295 (etiquetas de barras del chart). Solución: pasar nombres ya localizados del service (DTO) o usar `<fmt:formatDate>` con el `Month` apropiado convertido a LocalDate.
**Adicional:** `mv.month.month` es `Month.toString()` (JANUARY...DECEMBER). El JSP toma `substring(0,3)` → `JAN`, `FEB`, ... Las traducciones a `fr` o `es` no aplican aquí.

### HALLAZGO V-4 — Lógica de presentación (substring de mes) y interpolación matemática en el JSP
**Severidad:** V (lógica en JSP)
**Archivo:** `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp:228-247, 276-298`
**Detalle:** El JSP hace aritmética:
- Línea 161: `${251.33 - slice.dashLength}` — el dasharray del SVG se computa parcialmente en el JSP. El service ya pre-computó `dashLength` y `dashOffset`, **pero** el segundo número del `dasharray` (gap) lo calcula el JSP. Mover a un campo del DTO (`dashGap`) o concatenar el string final en el service.
- Líneas 228-230, 277-279: `${idx * 40 + 5}`, `${mv.barHeightPercent * chartHeight / 100}`, `${chartHeight - barH}` — el JSP recomputa la altura efectiva de la barra. El `barHeightPercent` es 0-100 (ya pre-computado), pero la conversión a píxeles dentro del viewBox (`* 180/100`) está en el JSP. La directiva `docs/views-and-jsp.md` dice "El backend pasa data lista; el JSP solo formatea". Es lógica de presentación menor, pero el corrector puede señalarlo. Mover a un `barHeightPx` o ajustar el `barHeightPercent` a un rango pixel-ready.
**Fix sugerido:** Pre-computar todos los valores de geometría en el service (incluido `dashGap = circumference - dashLength` y `barHeightPx = round(barHeightPercent * 180 / 100)`).

### HALLAZGO V-5 — DTO de stats expone `Currency` (enum del modelo) — coupling cross-module ok pero acoplamiento
**Severidad:** V (estilo, baja)
**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/ProductStatistics.java:25`
**Detalle:** El DTO tiene `private final Currency currency;` (enum de `models`). Está bien porque `service-contracts` puede importar `models`. Sin embargo, el JSP hace `${stats.currency.symbol}` — accede al `symbol` del enum. Si `Currency` cambia su contrato, el JSP rompe. Patrón aceptable pero más robusto sería pasar `currencySymbol` ya resuelto como `String`.

### HALLAZGO V-6 — `ProductStatisticsServiceImpl` no usa `RentDashboardCategory.ACTIVE` para "pendingRents" — semántica confusa
**Severidad:** V (semántica)
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java:75-79`
**Detalle:**
```java
final long pendingRents  = sumByCategory(countsByStatus, RentDashboardCategory.ACTIVE);
final long approvedRents = sumByCategory(countsByStatus, RentDashboardCategory.FINISHED);
```
El campo se llama `pendingRents` pero suma la categoría `ACTIVE` (que probablemente incluya `PENDING`, `PAYMENT_PENDING`, etc.). Y `approvedRents` mapea a `FINISHED`. Las etiquetas i18n del JSP confirman la disonancia: `productStats.card.totalRents=Reservas completadas` se renderiza con `${stats.approvedRents}`. El naming del DTO no matchea su semántica — `approvedRents` realmente significa "rents that finished and were paid". Para una auditoría, esto va a ser confuso para el corrector.
**Fix sugerido:** Renombrar campos del DTO a `activeRents`, `finishedRents`, etc., en línea con `RentDashboardCategory`. O añadir un comentario claro en `ProductStatistics`.

### HALLAZGO C-1 — `ProductStatisticsServiceImpl` inyecta 5 services (productService, rentService, productViewService, reviewService, priceService)
**Severidad:** C (coupling)
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java:31-47`
**Detalle:** Este service orquesta agregaciones de otros 5 dominios. Es coherente con la regla "services dependen de services" (no DAOs), y el orquestador es legítimo (es un service de presentación de stats). Pero la "explosividad" de dependencies sugiere considerar mover algunas agregaciones a un único agregador (un nuevo `ProductAggregationDao` que devuelve todo en uno o dos queries). Es discusión arquitectónica, no bloqueante.

### HALLAZGO M-8 — `getOwnedProduct` hace `getProductDetail` que carga imágenes y precios
**Severidad:** M (eficiencia)
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:97-101, 105-113`
**Detalle:** El controller de stats llama `productService.getOwnedProduct` que internamente llama `getProductDetail` → `productDao.findById` + `priceService.getPriceBundle` + `productImageService.findByProductId`. Para la página de stats **solo necesita el título y el providerId**. Cargar imágenes y precios es overhead. Luego encima `ProductStatisticsServiceImpl` re-pide `priceService.getPriceBundle(productId)` (línea 97) — **dos llamadas al mismo servicio** dentro del mismo request.
**Fix sugerido:** Tener un `getOwnedProductShell(id, userId)` que solo verifique ownership y devuelva la entidad sin enriquecer.

### HALLAZGO B-2 — `findByUser` query trae `lastViewedAt DESC, id DESC` — el index es `(user_id, last_viewed_at DESC)` → no cubre `id DESC`
**Severidad:** B (performance edge)
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java:71` + `V27__add_product_views.sql:10`
**Detalle:** El sort es `(last_viewed_at DESC, id DESC)`. El index es `(user_id, last_viewed_at DESC)`. Para ordenar por tiebreaker (`id DESC`), Postgres puede tener que hacer un sort en memoria del subset. Para una user con muchas vistas, OK; para una user con miles, es perfectible. Cambiar el índice a `(user_id, last_viewed_at DESC, id DESC)`.

### HALLAZGO A-1 — `ProductView` permite múltiples rows para el mismo `(user_id, product_id)` sin uniqueness constraint
**Severidad:** A (data integrity)
**Archivo:** `persistence/src/main/resources/db/migration/V27__add_product_views.sql`
**Detalle:** El service usa `findByUserAndProduct` + `touch(view, now)` para mantener una sola fila por `(user, product)`. **Pero no hay constraint UNIQUE en la base** — si dos requests del mismo user para el mismo producto entran en race condition (dos threads de `@Async` que entran al try), pueden insertar dos rows. Las llamadas `setMaxResults(1)` en `findByUserAndProduct` esconden el problema (devuelven la primera), pero la suma `sumViewCountByProduct` cuenta ambas.
**Fix sugerido:** Agregar `UNIQUE (user_id, product_id) WHERE user_id IS NOT NULL` (partial unique en Postgres, en HSQLDB hay que ver). Esto formaliza el invariante. Adicionalmente, manejar `DataIntegrityViolationException` en `recordView` reintentando con `touch`.

### HALLAZGO B-3 — Recovery del @Async + REQUIRES_NEW: si falla el touch/save, no se reintenta
**Severidad:** B (resiliencia)
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java:34-69`
**Detalle:** Si el `touch` o `save` falla por race condition u otro motivo, se loguea ERROR y se pierde la view. Para un sistema productivo se documentaría como "best-effort", pero está OK para nivel TP — el log queda y no afecta UX (el producto se renderiza igual).

### HALLAZGO I-1 — Las explicaciones (`explanation`) van como `title=`  HTML attribute sin escapar el i18n
**Severidad:** I (info — no es bug)
**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/stat-card.tag:16`
**Detalle:** `title="<c:out value='${explanation}'/>"` — usa `<c:out>` correcto. **Pero** si el i18n message del `explanation` contiene `"` literal, el `<c:out>` lo escapará a `&quot;` correctamente. Bien hecho. No es hallazgo, lo dejo como cobertura.

### HALLAZGO V-7 — `stat-card.tag` tiene rama duplicada (con/sin tooltip)
**Severidad:** V (DRY)
**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/stat-card.tag:9-39`
**Detalle:** La estructura interior del `stat-card` se duplica para el branch `when explanation present` y `otherwise`. Refactor: usar un único bloque y aplicar los atributos de tooltip condicionalmente. No es bloqueante.

### HALLAZGO S-1 — Test de stats: `Currency` se mockea pero `ProductPriceBundle` se construye real. OK pero ojo.
**Severidad:** S (estructura de tests)
**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java:84-87`
**Detalle:** El test mockea `Price` y arma manualmente un `ProductPriceBundle`. No es problema en sí. Verificar que `ProductStatisticsServiceImplTest` cubra:
- Rama happy path (sí cubierta).
- Rama de unhappy: `getOwnedProduct` tira `ForbiddenException` → la línea de invocación 54 mockeada con `thenThrow(...)` y `assertThrows`. **NO está confirmado en la vista parcial del archivo, hay que revisar.**

### HALLAZGO V-8 — Heatmap renderiza con `Set.contains(m)` sobre un `Set<Month>` y `m` es un `Month` — depende de `Month.equals` (que es OK porque es enum)
**Severidad:** N/A — no es hallazgo, queda nota. El JSP usa `${stats.monthsWithRentsThisYear.contains(m)}` con `m` viniendo de `Month.values()`. Funciona porque enums son singletons.

### HALLAZGO I-2 — Plan `plan_provider-statistics.md` menciona `CurrencyMonthlySeries` pero el código solo tiene `MonthlyValue<BigDecimal>` — divergencia plan ↔ código
**Severidad:** I (documentación)
**Detalle:** El plan original modelaba un revenue multi-currency (`List<CurrencyMonthlySeries>`). El código actual asume una sola currency por producto (`ProductStatistics.currency` field + `revenueLast12Months: List<MonthlyValue<BigDecimal>>`). Decisión válida porque cada producto tiene un solo currency (default price), pero **el catálogo de planes está desactualizado**. Actualizar `CATALOG.md` o el plan para reflejar el código real.

## RESUMEN

- **Críticos (C):** 1 — coupling de 5 services (no bloqueante, discusión arquitectónica).
- **Altos (A):** 1 — sin UNIQUE en `product_views(user_id, product_id)` (race condition latente).
- **Medios (M):** 8 — agregaciones en Java (M-4/5/6/7), null-check logging (M-3), getOwnedProduct overhead (M-8), XSS atributos inconsistentes (M-1/M-2).
- **Bajos/Bugs (B):** 3 — NPE potencial loggedUser (B-1), index sin tiebreaker (B-2), best-effort sin retry (B-3).
- **Violaciones de directiva (V):** 8 — no clamp de page (V-1), i18n fr faltante para `myHistory.*` (V-2), `Month.toString()` no i18n (V-3), aritmética en JSP (V-4), Currency expuesto vs symbol (V-5), naming pendingRents↔ACTIVE confuso (V-6), stat-card DRY (V-7), Set.contains nota (V-8).
- **Estructura de test (S):** 1 — verificar cobertura unhappy path Forbidden (S-1).
- **Info (I):** 2 — title escaping OK (I-1), plan ↔ código divergencia (I-2).

### Top fixes prioritarios (orden de impacto):
1. **V-2** — Agregar `myHistory.*` keys a `messages_fr.properties` (5 minutos, descuenta nota si lo ve el corrector).
2. **V-1** — Clampear `pageNumber > totalPages` en `getViewHistory` (anti-pattern explícito de la cátedra).
3. **A-1** — Constraint UNIQUE en `product_views(user_id, product_id)` partial (data integrity, requiere migration nueva).
4. **M-4/M-5/M-6/M-7** — Mover agregaciones a SQL (`DISTINCT`, `AVG`, `GROUP BY YearMonth`, `COUNT(DISTINCT)`). Es el patrón "agregaciones en aplicación" que el corrector marca.
5. **V-3** — `Month.toString()` en JSP no respeta locale. Pasar el display name resuelto desde el service.
6. **V-4** — Mover aritmética restante del JSP al service (geometría de SVG completa).
7. **V-6** — Renombrar fields del DTO para no confundir `pendingRents` con `ACTIVE` category.
8. **M-8** — `getOwnedProductShell` para evitar cargar precios+imágenes innecesarias.
9. **B-1** — Documentar explícitamente que `loggedUser != null` está garantizado por el filter chain, o agregar defensivo.
10. **M-2** — Auditar `paw:p` y otros custom tags para verificar escape sobre atributos cuando reciben i18n messages con `productTitle`.

### Aspectos correctos a destacar:
- `@Async` envuelto en try/catch + log error (cumple directiva).
- Ownership en service, no en controller.
- DTOs sin lógica, getters de lectura, `final` fields.
- Pre-cómputo de geometría chart (parcial — ver V-4).
- `JOIN FETCH` en `findByUser` para evitar N+1.
- Tests existen para ambos services (Mockito sin verify).
- Schema HSQL parity con migration V27.
- `@Transactional(propagation = REQUIRES_NEW)` sobre `recordView` para no contaminar la transacción de lectura.
- Custom executor `taskExecutor` con pool/queue limits.
- `productStats.*` i18n cubre 3 locales (es/en/fr) — solo `myHistory.*` falta en fr.
