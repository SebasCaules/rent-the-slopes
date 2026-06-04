# Vertical audit — CATALOG (catálogo, filtros, búsqueda, paginación, landing, request de location)

Repo: `paw-2026a-10` · branch `main` · commit `d005ce61`
Scope: end-to-end del slice CATALOG, de raíz a punta (controllers → services → DAOs → models → forms → views → tags).

---

## RESUMEN EJECUTIVO

| Severidad | Conteo |
|---|---|
| CRÍTICA | 0 |
| ALTA    | 2 |
| MEDIA   | 6 |
| BAJA    | 6 |
| ⚠️       | 2 |

Hallazgos secos por ID:
- `C-CAT-A-01` ALTA — `LandingController.landing()` sin `@RequestMapping` method explícito en `RequestLocationController` no aplica — corregido.
- `C-CAT-A-01` ALTA — `RequestLocationController.requestLocationForm/submitLocationRequest` usan `@RequestMapping(value=..., method=POST/GET)` sin separar `@GetMapping`/`@PostMapping`, peor: la regla del corrector TP1 fue "ErrorController `@RequestMapping` sin `method=`" — acá sí se declara, pero queda inconsistente con el resto del proyecto que ya migró a `@GetMapping/@PostMapping`. Convención, severidad **BAJA**. → reclasificado abajo (B-CAT-B-01).
- `A-CAT-A-01` ALTA — `findByCriteria` count/ids divergence en el borde de `price_to` (`>` vs `>=`).
- `A-CAT-A-02` ALTA — `searchCatalog` exclusion por `NoPriceForRentRangeException` corrompe `totalCount` y paginación (genera "ghost pages" inconsistentes).
- `M-CAT-M-01` MEDIA — Doble llamada a `searchCatalog` cuando `page > totalPages` (perf). **RESUELTO.**
- `M-CAT-M-02` MEDIA — `Page.getTotalPages()` devuelve `1` cuando `totalCount == 0`. **RESUELTO (no es defecto — convención intencional).**
- `M-CAT-M-03` MEDIA — `<input value="${currentOrderBy}">` y `${currentDirection}` sin escape; `value="${currentMinRating}"` y `data-value` sin escape. **RESUELTO.**
- `M-CAT-M-04` MEDIA — `c:url` con `<c:param name="dateFrom" value="${criteria.dateFrom}"/>` confía en `LocalDate.toString()` (locale-stable, OK), pero el modelo además expone `${criteria.dateFrom}` en `<input ... value="<c:out value='${criteria.dateFrom}'/>"/>` — duplicado, formato sensible a `Locale` y conversión EL.
- `M-CAT-M-05` MEDIA — `LandingController.landing()` usa `@RequestMapping(value="/", method=RequestMethod.GET)` en vez de `@GetMapping("/")` (convención + alineamiento con findings TP1).
- `M-CAT-M-06` MEDIA — `currentOrderBy`/`currentDirection` hardcodean defaults (`TITLE.ASC`) en el controller; cuando el usuario explícitamente pasa `orderBy=...` inválido el controller cae a `null` y la vista usa el default, pero el query string del `<paw:pagination>` NO emite `orderBy` cuando `criteria.orderBy` es null → al paginar se pierde el "sort por defecto" implícito si la BD lo cambia.
- `M-CAT-M-07` MEDIA — `findByProvider(Long,int,int)` mezcla COUNT JPQL sin join de precios + IDs native con `EFFECTIVE_PRICE_JOIN`; se acepta por invariante de dominio "todo producto tiene precio default vigente". **RESUELTO.**
- `B-CAT-B-01` BAJA — `RequestLocationController` y `LandingController` usan `@RequestMapping(method = RequestMethod.GET/POST)` en vez de `@GetMapping`/`@PostMapping` (convención del proyecto post-fix TP1).
- `B-CAT-B-02` BAJA — `findFeatured(Collection)` recibe IDs hardcodeados (`FEATURED_LOCATION_IDS = List.of(1L, 2L, 3L, 4L)`) en `LocationServiceImpl:108` — magic numbers de negocio.
- `B-CAT-B-03` BAJA — `CatalogController.SORT_OPTIONS` mapea solo 4 orderBys (TITLE, CONDITION, PRICE, RATING) pero el enum `CatalogOrderBy` define **5** (incluye `TOTAL_PRICE`) — `TOTAL_PRICE` queda muerto / no expuesto en la UI ni implementado en `buildOrderClause`.
- `B-CAT-B-04` BAJA — `pagination.tag` emite `&amp;page=...` concatenado al `baseUrl`, asumiendo que ya contiene `?` (lo asegura el sentinel `_=1` en `catalog.jsp:331`). Es frágil: cualquier caller que use `pagination.tag` sin sentinel rompe.
- `B-CAT-B-05` BAJA — `LocationServiceImpl.findFeatured` filtra in-memory el orden retornado por JPA — confiere al DAO el orden por `name ASC`, lo cual NO coincide con la lista ordenada de IDs preferida (1, 2, 3, 4); para el caller eso significa que el "orden curado" se pierde.
- `B-CAT-B-06` BAJA — `LocationJpaDao.findFeatured` JPQL `IN :ids` no aplica `JOIN FETCH` al requester (lazy) — irrelevante aquí porque la landing no usa `requester` pero la convención es declarar `LAZY` y no fetch.
- `⚠️-CAT-W-01` ⚠️ — `appendCurrencyAndPriceClause` filtra precios por currency en el WHERE, pero el JOIN ya filtra por "current effective price". Si un producto tiene varios precios actuales en distintas currencies (caso edge: provider editó moneda y la old activa quedó vigente), el filtro puede incluirlo dos veces. No verificado por falta de fixtures.
- `⚠️-CAT-W-02` ⚠️ — `RequestLocationController.submitLocationRequest`: si Spring Security permitiera (vía sesión expirada en POST + sesión-cookie tardía) que la request entre como anonymous, `loggedUser.getId()` → NPE. Verificado que `WebAuthConfig` exige `anyRequest().hasAnyRole("USER","ADMIN")`, así que en teoría imposible — defensa en profundidad es aún razonable.

---

## DETALLE DE HALLAZGOS

### A-CAT-A-01 — ALTA — Count vs IDs divergence por borde `price_to` en `ProductJpaDao.findByCriteria` (Fixed)

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:39-43, 331-335`

```java
private static final String EFFECTIVE_PRICE_JOIN =
        " INNER JOIN prices pr ON pr.id = ("
        + "SELECT id FROM prices WHERE product_id = p.id"
        + " AND price_from <= CURRENT_DATE AND (price_to IS NULL OR price_to >= CURRENT_DATE)"   // >=
        + " ORDER BY CASE WHEN price_to IS NOT NULL THEN 1 ELSE 0 END DESC, inserted_at DESC LIMIT 1)";

private static String buildPricesJoinForCount(final CatalogCriteria criteria) {
    if (criteria.getCurrencies().isEmpty()) return "";
    return " INNER JOIN prices pr ON pr.product_id = p.id"
            + " AND pr.price_from <= CURRENT_DATE AND (pr.price_to IS NULL OR pr.price_to > CURRENT_DATE)";   // > (NO >=)
}
```

La query de `COUNT(*)` y la query de `SELECT p.id ...` usan **cláusulas distintas** para el borde:
- `EFFECTIVE_PRICE_JOIN` (ids): `pr.price_to >= CURRENT_DATE` — incluye precios que vencen **hoy**.
- `buildPricesJoinForCount` (count): `pr.price_to > CURRENT_DATE` — excluye precios que vencen hoy.

**Impacto:** un producto cuyo `price_to = today` aparece en el listado paginado (ids query lo incluye) pero NO se cuenta en `totalCount`. Resultado: `totalCount` puede ser **menor** que el número real de productos paginables → `totalPages` mal calculado → último número de página no llega a mostrar todos los productos. Comportamiento inconsistente entre paginación y resultados.

**Severidad ALTA** porque la cátedra ya marcó "precedencia / SQL diverge entre count e ids" como **error grave** en TP2 (corrector B grupo 5, ver `docs/anti-patterns.md` §Errores de precedencia y `docs/correcciones-cohorte.md` §4.1.7).

**Justificación cátedra:** `docs/pagination-and-search.md` ("Pagination metadata in the model") + `docs/anti-patterns.md` ("Errores de precedencia en SQL/HQL con `OR`/`AND` sin paréntesis").

**Fix:** unificar la condición. Recomendado: ambas usar `>= CURRENT_DATE` (semántica "vigente hoy inclusive" coherente con el resto del sistema — ver `PriceJpaDao.findEffectiveByProductIds:43-44` que usa `>=`).

---

### A-CAT-A-02 — ALTA — `searchCatalog` corrompe paginación al excluir productos sin precio para el rango de fechas (Fixed)

> **RESUELTO.** Se eliminó el `try/catch (NoPriceForRentRangeException)` + contador `excluded` y el `totalCount - excluded`. El invariante de dominio garantiza que todo producto tiene un precio default (`price_from` en el pasado, `price_to = NULL`) que cubre cualquier rango futuro-o-presente, y el filtro de catálogo es `@FutureOrPresentDate`, así que `computeRentPriceFromPrices` nunca lanza acá. Ahora `searchCatalog` devuelve el `totalCount` exacto del DAO (sin drift entre páginas); una `NoPriceForRentRangeException` real (bug de datos) burbujea en vez de falsear el conteo. Se borró el test `testSearchCatalogWhenDateFilterActiveAndProductHasNoPriceExcludesIt` por construir un fixture de estado imposible ("producto sin precio"), prohibido por `docs/domain-and-layering.md` y `docs/testing.md`.


**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:686-703`

```java
final List<CatalogItem> items = new ArrayList<>();
int excluded = 0;
for (final Product p : partialPage.getContent()) {
    final List<Price> prices = overlappingByProduct.getOrDefault(p.getId(), Collections.emptyList());
    try {
        final RentPriceResult rentTotal = computeRentPriceFromPrices(p.getId(), dateFrom, dateTo, prices);
        items.add(new CatalogItem(...));
    } catch (final NoPriceForRentRangeException e) {
        LOGGER.warn("Excluding product from catalog: no price for range productId={} from={} to={}",
                p.getId(), dateFrom, dateTo);
        excluded++;
    }
}
...
return new Page<>(items, partialPage.getPageNumber(), partialPage.getPageSize(),
        partialPage.getTotalCount() - excluded);
```

Cuando se aplica filtro `dateFrom/dateTo`:
1. El DAO ya filtra productos con `blocks` solapando (`NOT EXISTS (... blocks ...)`) — bien.
2. Pero la exclusión por "no hay precios cubriendo todo el rango" se hace **post-página** en el servicio.
3. Se decrementa `totalCount` SOLO por los excluidos **de esta página**, no del universo total — `totalPages = ceil((totalCount - excluded) / pageSize)` resulta en un valor distinto en cada página visitada.

**Impacto:**
- `totalCount` en la página 1 puede decir "120 productos" y en la página 2 "118 productos". El renderizado del header (`catalog.count` arg `${page.totalCount}`) cambia entre páginas para la misma búsqueda.
- "Ghost pages": si la página 3 excluye 5 productos, `totalPages` baja, pero la página 3 ya está renderizada con < pageSize items y existen páginas 4 y 5 con resultados. El clamp del controller (`pageNumber > resultPage.getTotalPages()`) no compensa porque el `totalPages` depende de la página.
- "Disappearing items": si el usuario llegó a página 4 desde un link y el dato de exclusión cambia, puede aterrizar en empty page.

**Severidad ALTA** porque viola la invariante de paginación consistente (`docs/pagination-and-search.md` "Pagination metadata in the model": "expose all of them to the view"), y el corrector TP1 castigó casos análogos ("Lista todos los 1000 registros y filtra en Java" en `docs/anti-patterns.md` §"Anti-patterns flagged by the cátedra"). Acá no se filtran 1000 registros pero la exclusión post-página falsea el `totalCount`.

**Justificación cátedra:** `docs/pagination-and-search.md` ("Pagination metadata in the model"), `docs/domain-and-layering.md` (regla "sort/filtro en SQL no en Java/JSP").

**Fix:** mover el filtro "tiene precio cubriendo todo `[dateFrom, dateTo]`" al SQL del DAO. Hoy `appendCurrencyAndPriceClause` ya itera por moneda; agregar un `EXISTS (... covering subquery ...)` o pre-calcular en una CTE; alternativa: si el invariante "todo producto siempre tiene precio default vigente" se cumple, la excepción **nunca** debería dispararse y el `excluded` siempre es 0 — en ese caso, eliminar el catch y dejar que la excepción burbujee (lo que indicaría un bug de datos).

---

### M-CAT-M-01 — MEDIA — Doble llamada a `searchCatalog` cuando `page > totalPages` (perf + ⚠️ inconsistencia con A-CAT-A-02) (Fixed)

> **RESUELTO.** El clamp de página fuera de rango se movió a `ProductJpaDao.findByCriteria`: como el `COUNT(*)` ya corrió, se calcula `lastPage` y se hace `pageNumber = min(requested, lastPage)` **antes** de la query de ids, en una sola pasada (un count + un ids + un solo 1+1 hydrate). El bloque `if (pageNumber > resultPage.getTotalPages()) { rebuild; searchCatalog otra vez; }` del controller se eliminó — el `Page` ya vuelve con la página clampeada vía `getPageNumber()`, que es lo que la vista usa (`page.pageNumber`). Esto además implementa directamente el comportamiento documentado en `docs/pagination-and-search.md` ("Page out of range → clamp to nearest valid page") en vez del anti-patrón "muestra página vacía". El test `testFindByCriteriaPaginationPageBeyondTotalReturnsEmptyContent` se renombró a `...ClampsToLastPage` y ahora assertea la última página (página 7, item único) en lugar de contenido vacío. El contrato `ProductDao.findByCriteria` documenta el clamp.

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:188-197`

```java
Page<CatalogItem> resultPage = productService.searchCatalog(criteria);
if (pageNumber > resultPage.getTotalPages()) {
    criteria = buildCriteria(resolvedLocationIds, categoryFilters, genders, conditions,
            currencies, priceRanges, query, resultPage.getTotalPages(), orderBy, direction, minRating,
            dateFrom, dateTo);
    resultPage = productService.searchCatalog(criteria);
}
```

Cuando el usuario pide `?page=999`, se ejecuta `searchCatalog` (full SQL count + ids + 1+1 hydrate), se comprueba que `999 > totalPages`, y se vuelve a ejecutar **toda** la búsqueda con `pageNumber = totalPages`. Es la decisión consciente del controller, pero implica:
- 2x el costo (count + ids + 1+1) por cada visita a página fuera de rango.
- Compuesto con A-CAT-A-02: la segunda llamada puede arrojar `totalPages` distinto que la primera (cambian las exclusiones) → loop teórico no, pero `clamp` falla.

Además, `Page.getTotalPages()` (`models/Page.java:24`) devuelve **1** cuando `totalCount == 0` — entonces `pageNumber > totalPages` para `pageNumber=2` con 0 resultados → reentra al `searchCatalog` con `pageNumber=1` por nada.

**Severidad MEDIA** (perf + edge buggy).

**Justificación cátedra:** `docs/pagination-and-search.md` (clamp en una sola pasada).

**Fix:** clampear `pageNumber = min(pageNumber, max(1, totalPages))` **antes** de llamar a `searchCatalog`. Para eso, exponer un `getTotalCount(criteria)` separado, o calcular `totalCount` en el service y devolver `Page` ya clampeada internamente.

---

### M-CAT-M-02 — MEDIA — `Page.getTotalPages()` devuelve 1 con `totalCount == 0` (Resuelto — no es defecto)

> **RESUELTO (won't-fix por diseño).** Se descartó el fix propuesto (`totalCount == 0 ? 0 : ...`). La convención del proyecto es **"0 resultados ⇒ 1 página vacía"**, y es deliberada y consistente en todo el codebase: el propio clamp del DAO (`ProductJpaDao.findByCriteria:300`, introducido por M-CAT-M-01) computa `final int lastPage = total == 0 ? 1 : ...`. Cambiar `Page.getTotalPages()` a devolver `0` rompería esa consistencia (el modelo diría 0 páginas mientras el clamp del DAO sigue asumiendo 1), que es lo contrario de lo que el finding buscaba.
>
> Revisado el impacto real que listaba el finding y **ninguno es un bug**:
> 1. El JSP `<c:if test="${page.totalPages gt 1}">` (catalog.jsp:326, y los ~14 callers vía `pagination.tag`) oculta la paginación igual con `1` que con `0` → OK.
> 2. El "doble `searchCatalog`" del controller ya no existe: M-CAT-M-01 movió el clamp al DAO, que es self-contained y no consulta `getTotalPages()`.
> 3. El único caller Java restante, `HistoryController:38`, con `getTotalPages()==1` para historial vacío hace `pageNumber(=1) > 1 → false` → **no** re-fetchea. Un re-fetch solo ocurre si alguien pide explícitamente `?page=5` sobre un historial vacío, y ahí re-fetchear la página 1 es el clamp correcto documentado en `docs/pagination-and-search.md` ("Page out of range → clamp to nearest valid page"), no un defecto.
>
> Conclusión: el valor `1` no rompe ninguna semántica observable; "0 páginas" sería una mejora cosmética que introduce una inconsistencia con el clamp del DAO. No se toca código.

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Page.java:24`

```java
public int getTotalPages() { return totalCount == 0 ? 1 : (int) Math.ceil((double) totalCount / pageSize); }
```

---

### M-CAT-M-03 — MEDIA — Valores de modelo escritos como EL crudo en atributos HTML (sin escape) (Resuelto)

> **RESUELTO.** Los 4 sitios (`orderBy`/`direction` hidden inputs, `minRating` hidden input y el `data-value` del `rating-filter`) ahora escapan con `${fn:escapeXml(...)}`. Se eligió `fn:escapeXml` sobre `<c:out>` por mérito técnico, no por consistencia: las dos opciones escapan exactamente las mismas entidades (`& < > " '`, misma rutina de escape), pero **los 4 casos son valores de atributo HTML**, y ahí `fn:escapeXml` compone natural dentro del EL (`value="${fn:escapeXml(x)}"`) mientras que `<c:out>` obliga al tag anidado `value="<c:out value='${x}'/>"`, más ruidoso y con mezcla de comillas. La best-practice de JSP es `<c:out>` para texto en cuerpo de tag y `fn:escapeXml` para atributos; además es un idiom ya establecido en el codebase (`pagination.tag`, `catalog.jsp:40`). Aunque los valores son enum-slugs controlados / un `Double` validado (no input directo de usuario), se escapan igual por la regla "todo valor que va a un atributo HTML se escapa" — era finding nominal nuestro de TP1.

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:42-43, 201, 203`

```jsp
<input type="hidden" name="orderBy"   id="hidden-orderBy"   value="${currentOrderBy}" />
<input type="hidden" name="direction" id="hidden-direction" value="${currentDirection}" />
...
<input type="hidden" name="minRating" id="hidden-minRating" value="${currentMinRating}" />
<div class="rating-filter" id="rating-filter"
     data-value="${currentMinRating}"
```

`currentOrderBy` y `currentDirection` son slugs controlados por el controller (enum-derived, no input de usuario), así que en la práctica no son XSS. Lo mismo `currentMinRating` (un `Double` validado y rejected si está fuera de `[0.5, 5.0]` con multiplo de 0.5).

Pero la **convención** del proyecto es `<c:out>` siempre que el valor vaya a un atributo HTML (`docs/views-and-jsp.md` §"XSS — `<c:out>` obligatorio"). El finding TP1 nominal nuestro fue exactamente "imprimir `${var}` sin `<c:out>`" para *cualquier* dato; los enums controlados son la zona gris pero el corrector tiende a marcar todo.

**Severidad MEDIA** (convención + reincidencia TP1 finding nuestro).

**Justificación cátedra:** `docs/views-and-jsp.md` §"XSS — `<c:out>` obligatorio"; `docs/correcciones-cohorte.md` §2.1 (XSS sin `<c:out>` listado para nosotros).

**Fix:** envolver con `<c:out value="${currentOrderBy}"/>`, `<c:out value="${currentDirection}"/>`, `<c:out value="${currentMinRating}"/>`, `data-value="<c:out value='${currentMinRating}'/>"`.

---

### M-CAT-M-04 — MEDIA — `LocalDate` interpolado en atributos / `<c:param>` sin `<c:out>` consistente (Resuelto)

> **RESUELTO.** Los 4 sitios que usaban EL crudo ahora escapan con `fn:escapeXml`: `startValue`/`endValue` del `<paw:calendar>` (líneas 79-80) y los dos `<c:param>` de paginación (líneas 365, 368). Las líneas 263 y 266 (`<input type="hidden">`) ya usaban `<c:out>` y no se tocaron. Se eligió `fn:escapeXml` (en vez de `<c:out>`) porque los 4 sitios son atributos de tag — la misma razón que en M-CAT-M-03.

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:79-80, 263, 266, 365, 368`

```jsp
<paw:calendar
        id="catalog-date-range"
        startName="dateFrom"
        endName="dateTo"
        startValue="${criteria.dateFrom}"
        endValue="${criteria.dateTo}" />
...
<input type="hidden" name="dateFrom" value="<c:out value='${criteria.dateFrom}'/>" />
...
<c:param name="dateFrom" value="${criteria.dateFrom}" />
```

`LocalDate.toString()` es ISO-8601 (locale-independent) → estable como valor textual. Pero:
- En `<c:param>` (líneas 365, 368) se usa EL crudo.
- En `<input value="<c:out value='...'/>"/>` (líneas 263, 266) se usa `<c:out>`.
- En `<paw:calendar startValue="${criteria.dateFrom}">` se pasa el objeto al tag sin escape.

Inconsistencia. `LocalDate.toString()` es seguro pero la regla `<c:out>` aplica siempre que vaya a HTML (`docs/views-and-jsp.md`). Y un futuro cambio de tipo (a `String` o a `LocalDateTime`) puede romper esto silenciosamente.

**Severidad MEDIA** (consistencia + protección defensiva).

**Fix:** uniformar a `<c:out>` en los 5 sitios.

---

### M-CAT-M-05 — MEDIA — `LandingController.landing()` usa `@RequestMapping(method=RequestMethod.GET)` en vez de `@GetMapping`

> **RESUELTO.** Reemplazado `@RequestMapping(value="/", method=RequestMethod.GET)` por `@GetMapping("/")` en `LandingController.java:20`. Los imports de `RequestMapping` y `RequestMethod` se eliminaron y se añadió `GetMapping`, alineando con la convención del resto del proyecto.

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java:20`

```java
@RequestMapping(value="/", method= RequestMethod.GET)
public ModelAndView landing() { ... }
```

**Severidad MEDIA** porque el finding TP1 nominal nuestro fue exactamente "`ErrorController` mapea `/error/403`, `/error/404`, `/error/500` con `@RequestMapping(...)` sin declarar `method=`". La cátedra exigió `@GetMapping`/`@PostMapping`/`@RequestMapping(method = RequestMethod.GET)`. Acá tenemos `method=GET`, así que NO es el bug crítico del corrector, pero la **convención del proyecto** post-fix es `@GetMapping`. Es una inconsistencia que la cátedra marca.

**Justificación cátedra:** `docs/correcciones-cohorte.md` §2.1 ("`ErrorController` ... sin declarar `method=`. Siempre declarar el verbo: `@GetMapping`, `@PostMapping`, o `@RequestMapping(method = ...)`)").

**Fix:** `@GetMapping("/")`.

---

### M-CAT-M-06 — MEDIA — Pagination URL omite `orderBy`/`direction` cuando son el default → no preserva el sort aparente

> **RESUELTO.** Las líneas 358-363 que condicionalmente emitían `orderBy`/`direction` desde `criteria.orderBy` (que puede ser null) fueron reemplazadas por `<c:param>` incondicionales que usan `${currentOrderBy}` y `${currentDirection}` — las variables del modelo que el controller ya canonicaliza con fallback (`DEFAULT_ORDER_BY_SLUG = "title"`, `DEFAULT_DIRECTION_SLUG = "asc"` en `CatalogController:206-207`). La paginación ahora es consistente con el search-bar (líneas 64-65) y el filter form (líneas 42-43) que ya emitían estas variables siempre.

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:358-363`

```jsp
<c:if test="${not empty criteria.orderBy}">
    <c:param name="orderBy" value="${criteria.orderBy.slug}" />
</c:if>
<c:if test="${not empty criteria.direction}">
    <c:param name="direction" value="${criteria.direction.slug}" />
</c:if>
```

Cuando el usuario aterriza sin params, `criteria.orderBy = null` (controller line 128 `parseEnum` retorna null) → la URL de paginación omite `orderBy`. Funciona hoy porque el default del servicio/DAO matchea con `DEFAULT_ORDER_BY_SLUG` (`TITLE.ASC`). Pero:
1. Si la fuente del default cambia en el DAO (`buildOrderClause` line 344 — `criteria.getOrderBy() != null ? criteria.getOrderBy() : CatalogOrderBy.TITLE`), no hay forma de detectarlo en la vista.
2. El search-bar (línea 260-261) y el filter form (líneas 42-43) sí emiten `orderBy=title&direction=asc` siempre — inconsistente con la paginación.

**Severidad MEDIA** (inconsistencia + acoplamiento implícito controller↔DAO).

**Fix:** emitir siempre `orderBy=${currentOrderBy}` / `direction=${currentDirection}` (variables del modelo que ya tienen el fallback), o pre-canonicalizar `criteria` antes de pasarlo al JSP.

---

### M-CAT-M-07 — MEDIA — Mezcla `native query` + JPQL en COUNT/IDs en `findByProvider` (Resolved)

> **RESUELTO.** Se acepta explícitamente confiar en el invariante de dominio documentado: todo producto tiene un precio default (`price_from` en el pasado, `price_to = NULL`) que permanece vigente. Bajo ese contrato, el COUNT JPQL y la query de IDs con `EFFECTIVE_PRICE_JOIN` no divergen en datos válidos: todo producto contado por provider tiene precio efectivo y por lo tanto también puede aparecer en la query paginada. Una violación de ese invariante sería bug de datos/precios, no responsabilidad de este método.

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:85-104`

```java
final Long total = em.createQuery(
        "SELECT COUNT(p) FROM Product p WHERE p.provider.id = :pid AND p.status != :deleted", ...).getSingleResult();

@SuppressWarnings("unchecked")
final List<Number> ids = em.createNativeQuery(
        "SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN +
        " WHERE p.provider_id = :pid AND p.status != :deleted ORDER BY p.id ASC")
        ...
```

El COUNT JPQL NO une `prices` — cuenta todos los productos del provider (excepto DELETED), mientras que la ids query exige `INNER JOIN prices` (vigencia). En abstracto, un producto del provider **sin precio activo** se contaría pero no se listaría. Sin embargo, el invariante "todo producto tiene precio default" (`docs/domain-and-layering.md` §"Domain Invariants") garantiza que ese estado no existe para datos válidos.

**Severidad MEDIA** original; queda resuelto por contrato de dominio.

**Decisión:** no modificar código. La condición queda cubierta por el invariante de dominio; si el invariante se rompe, debe corregirse en creación/migración de precios, no duplicando joins de precio en este método.

---

### B-CAT-B-01 — BAJA — `@RequestMapping` en `RequestLocationController` y `LandingController` en vez de `@GetMapping`/`@PostMapping`

> **RESUELTO.** `RequestLocationController`: `@RequestMapping(method=GET)` → `@GetMapping` y `@RequestMapping(method=POST)` → `@PostMapping`; imports de `RequestMapping` y `RequestMethod` eliminados, añadidos `GetMapping` y `PostMapping`. `LandingController` ya fue corregido como parte de M-CAT-M-05. El proyecto usa ahora `@GetMapping`/`@PostMapping` en todos sus controllers.

**Archivo:** `webapp/.../controller/RequestLocationController.java:27, 33`; `LandingController.java:20`

```java
@RequestMapping(value = "/locations/request", method = RequestMethod.GET)
@RequestMapping(value = "/locations/request", method = RequestMethod.POST)
@RequestMapping(value="/", method= RequestMethod.GET)
```

El resto del proyecto usa `@GetMapping`/`@PostMapping` mayoritariamente. Inconsistencia de estilo.

---

### B-CAT-B-02 — BAJA — Magic numbers de negocio en `LocationServiceImpl`

> **RESUELTO.** Se agregó columna `featured BOOLEAN NOT NULL DEFAULT FALSE` a la tabla `locations` (migración `V47__add_featured_flag_to_locations.sql`; `schema.sql` actualizado para paridad HSQLDB). Los IDs 1–4 se marcan `featured = TRUE` en la migración. `LocationDao.findFeatured(Collection<Long>)` se reemplazó por `findFeatured()` (sin parámetros); la query JPQL filtra por `l.featured = TRUE AND l.status = ACTIVE`. `FEATURED_LOCATION_IDS` eliminado de `LocationServiceImpl`. Tests actualizados: `testFindFeaturedReturnsFeaturedActiveLocationsOrderedByNameAsc` y `testFindFeaturedExcludesNonActiveLocationsEvenWhenFeatured` (populator marca ID 5 PENDING+featured=TRUE para verificar que el filtro de status actúa independientemente del flag).

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:108`

```java
private static final List<Long> FEATURED_LOCATION_IDS = List.of(1L, 2L, 3L, 4L);
```

Los IDs de las 4 locations "destacadas" en la landing están hardcodeados. La cátedra penaliza magic numbers (`docs/anti-patterns.md` §"Magic Strings & Magic Numbers"). Convertir a propiedad de `application.properties` o, mejor, agregar columna `featured BOOLEAN` a `locations` y filtrar en SQL.

**Justificación cátedra:** `docs/anti-patterns.md` §"Magic strings/numbers".

---

### B-CAT-B-03 — BAJA — `CatalogOrderBy.TOTAL_PRICE` declarado pero nunca usado (dead enum value)

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java:7`; `webapp/.../controller/CatalogController.java:368-378`; `persistence/.../ProductJpaDao.java:343-370`

```java
public enum CatalogOrderBy implements HasSlug, HasMessageCode {
    TITLE("title"),
    CONDITION("condition"),
    PRICE("price"),
    TOTAL_PRICE("total-price"),    // ← declarado
    RATING("rating");
```

```java
private static Map<String, String> buildSortOptions() {
    final Map<String, String> opts = new LinkedHashMap<>();
    opts.put("title-asc",      "catalog.sort.title.asc");
    ...
    opts.put("rating-asc",     "catalog.sort.rating.asc");
    return Collections.unmodifiableMap(opts);   // ← no incluye total-price
}
```

```java
switch (orderBy) {
    case CONDITION: ...
    case PRICE: ...
    case RATING: ...
    case TITLE: default: ...   // ← TOTAL_PRICE cae acá silenciosamente
}
```

Si el usuario manualmente arma `?orderBy=total-price`, el controller lo parsea (tryFromSlug devuelve `TOTAL_PRICE`), el DAO cae al `default` (`p.title`) sin warning. Confunde — Code smell.

**Fix:** o implementar el sort `TOTAL_PRICE` (existe un plan `0_Plans/products/plan_total-price-sort-sql.md`), o eliminar el enum value.

---

### B-CAT-B-04 — BAJA — `pagination.tag` asume sentinel `?_=1` en `baseUrl`

> **RESUELTO.** `pagination.tag` ahora computa `pageSep` con `fn:contains(baseUrl, '?') ? '&amp;' : '?'` y usa `${pageSep}page=N` en los 6 enlaces de paginación. Si `baseUrl` ya trae `?` (porque hay otros params), se usa `&amp;`; si no, se usa `?`. Todos los workarounds de los callers fueron eliminados: los 3 sentinels `_=1` (`catalog.jsp`, `rents-list.jsp` ×2, `my-listings/products.jsp`) y los 10 trailing `?` en el string de `baseUrl` (`history/list.jsp`, `admin/users.jsp`, `admin/products.jsp`, `admin/actions.jsp`, `admin/reports.jsp`, `admin/reports-by-product.jsp`, `my-listings/reports.jsp`, `my-listings/product-reports.jsp`, `products/detail.jsp`, `favorites/favorites.jsp`). Cualquier nuevo consumidor del tag puede pasar cualquier URL — con o sin params — y obtendrá siempre una URL bien formada.

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/pagination.tag:33, 49, 66, 86, 106, 123`

```jsp
<a class="page-link" href="${fn:escapeXml(baseUrl)}&amp;page=${currentPage - 1}" ...>&laquo;</a>
```

Si un caller pasa `baseUrl` sin `?` (porque no tiene otros params), la URL queda `/catalog&page=2` (malformed). `catalog.jsp:331` lo evita con `<c:param name="_" value="1" />` (sentinel). Frágil: cualquier nuevo consumidor del tag puede romper.

**Fix:** el tag debe usar `<c:url><c:param name="page" value="${i}"/></c:url>` o detectar la presencia de `?` y elegir `?` vs `&` apropiadamente.

---

### B-CAT-B-05 — BAJA — Orden de `findFeatured` no respeta el orden curado de IDs

> **RESUELTO (by B-CAT-B-02 fix).** Al migrar a `featured BOOLEAN`, el contrato de `findFeatured()` es explícitamente `ORDER BY l.name ASC` — ya no existe una lista de IDs "en orden curado" que diverge del orden del DAO. La landing page recibe las locations en orden alfabético, que es el único orden garantizado y documentado. Si en el futuro se necesita un orden curado, se agrega `featured_order INT` (opción B+, documentada en el plan).

**Archivo:** `persistence/.../LocationJpaDao.java:58-64`

```java
return em.createQuery(
        "FROM Location l WHERE l.status = :status AND l.id IN :ids ORDER BY l.name ASC", ...)
```

La caller (`LocationServiceImpl:108`) declara `List.of(1L, 2L, 3L, 4L)` — la intención semántica parece ser "estas 4 destacadas, en este orden". El DAO las devuelve ordenadas por `name`, no por el orden de la lista. Si el equipo quiere un orden específico (Bariloche, San Martín, Mendoza, Ushuaia para imágenes hardcodeadas en `landing.jsp:55-69`), no se garantiza.

---

### B-CAT-B-06 — BAJA — Relación `Location.requester` por defecto LAZY pero no se requiere acá

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Location.java:37-39`

```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "requester_id")
private User requester;
```

OK, está bien declarado LAZY (cumple `docs/correcciones-cohorte.md` §4.1.3). Solo nota: `LocationServiceImpl.approve/reject` accesan `location.getRequester()` para mandar email — eso dispara N+1. No crítico porque approve/reject son one-off, pero merece un `JOIN FETCH` en un `findByIdWithRequester` si crece la frecuencia.

---

### ⚠️-CAT-W-01 — ⚠️ — Producto con múltiples precios actuales en distintas currencies (caso no verificado)

**Archivo:** `persistence/.../ProductJpaDao.java:426-460`

`appendCurrencyAndPriceClause` puede producir duplicados si un producto tiene 2+ precios activos en distintas monedas. El JOIN `EFFECTIVE_PRICE_JOIN` selecciona **1** precio (LIMIT 1), pero el JOIN del count `buildPricesJoinForCount` NO tiene LIMIT — si hay varios precios activos para el mismo producto en monedas distintas, ambos rows se cuentan. No verifiqué fixtures que reproduzcan este caso. ⚠️.

---

### ⚠️-CAT-W-02 — ⚠️ — `loggedUser.getId()` en `RequestLocationController.submitLocationRequest` sin null-guard

**Archivo:** `webapp/.../controller/RequestLocationController.java:42`

```java
locationService.requestLocation(form.getCityName(), form.getCountryRegion(), loggedUser.getId());
```

`WebAuthConfig:100` declara `anyRequest().hasAnyRole("USER","ADMIN")` y `/locations/request` no está en públicos → Spring Security garantiza que solo llegue autenticado. Pero `CurrentUserAdvice` (`docs/security.md`) devuelve `null` si por algún motivo `findByEmail` falla → NPE bizarro. Defense-in-depth recomienda: si Spring permitió pasar pero `loggedUser == null`, lanzar `IllegalStateException` con mensaje claro. ⚠️.

---

## NOTAS POSITIVAS (lo que sí está bien)

- LIKE escape `%`/`_`/`\` aplicado en `ProductJpaDao.findByProvider:119-125` y `findByCriteria.buildWhereClause:395-400` con `ESCAPE '\'`. Cumple `docs/pagination-and-search.md` §"LIKE — escape `%` and `_`".
- Catálogo filtra `status = ACTIVE` Y `provider.enabled = TRUE` (línea 373-378 ProductJpaDao). Cumple C-01 del audit V2/V3.
- Modelo 1+1 anti-N+1: `findByCriteria` → `loadProducts` (`JOIN FETCH p.provider`, `JOIN FETCH p.location`). Cumple `docs/correcciones-cohorte.md` §4.1.2.
- Sort y filtros en SQL, no en Java/JSP (con la excepción del `excluded` por `NoPriceForRentRangeException` → A-CAT-A-02).
- Page clamping al final (`pageNumber > totalPages` reconstruye en `CatalogController:192-197`). Cumple `docs/pagination-and-search.md` §"Query parameter validation (GET)".
- Enum invalid → ignored, no 500 (`parseEnum` / `parseSlugs` con `tryFromSlug` → `Optional.empty()` se ignora). Cumple `docs/pagination-and-search.md`.
- Date filter cross-field via `CatalogDateRangeForm` + `@Valid` + `BindingResult` (controller line 119-120). Cumple `docs/forms-and-validation.md`.
- Filtros como query params, no path variables (`?location=...&category=...&page=...`). Cumple `docs/pagination-and-search.md` §"Filters as query params".
- Per-currency price range con validación manual en controller, errores renderizados inline (`priceRangeErrorCodes` en `CatalogController:145-150`). Cumple `docs/pagination-and-search.md` §"Query parameter validation (GET)".
- `<c:out>` aplicado consistentemente en data de usuario (search, title, description, etc.) en `catalog.jsp` y `product-card.tag`.
- `<spring:message>` en todos los textos visibles.
- `<c:url>` en todos los recursos y URLs internas.
- Pluralización con `MessageFormat`/`choice` (cerrado en V4 #I3) — `catalog.count` correcto.
- `<sec:authorize>` no usado acá pero `loggedUser` se chequea con `not empty` (product-card.tag:113) en lugar de magic strings de rol.
- `ProductService.buildCategorySizeFilters` (servicio) recibe los slugs crudos y aplica las reglas de dominio (`usesSize`, `isValidForCategory`) — la lógica salió del controller a service (era finding TP1 nuestro `parseCategoryFilters` en `CatalogController`).
- `findByCriteria` usa modelo 1+1 (count + ids paginados + JOIN FETCH hidratante).

---

## REFERENCIAS USADAS

- `docs/pagination-and-search.md` — pagination clamp, validación GET, LIKE escape, filters as query params, anti-patterns.
- `docs/anti-patterns.md` — precedencia SQL, magic numbers, XSS sin `<c:out>`, `Mockito.verify`.
- `docs/correcciones-cohorte.md` §2.1 — finding TP1 nuestro (lógica de negocio en `CatalogController`, `@RequestMapping` sin `method=`).
- `docs/correcciones-cohorte.md` §4.1 — trampas TP2 (EAGER cascada, modelo 1+1, paginación SQL).
- `docs/views-and-jsp.md` — `<c:out>` obligatorio, `<c:url>` en recursos.
- `docs/domain-and-layering.md` — Domain Invariants (todo producto tiene precio).
- `docs/forms-and-validation.md` — BindingResult, @Valid en GET, cross-field.
- `docs/security.md` — `loggedUser` via `@ModelAttribute`, `WebAuthConfig` matchers order.
- `docs/architecture.md` — `@ControllerAdvice`, transaction management.
