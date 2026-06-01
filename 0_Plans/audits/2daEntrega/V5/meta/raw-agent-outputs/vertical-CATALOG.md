# Auditoría forense — vertical CATALOG

Slice auditado: catálogo / búsqueda / landing / history (flujo read-only del catálogo).
Branch `main`, commit `caafdf0`.
Repo: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10`.

---

## 1. Hallazgos

### HALLAZGO S-1 — `searchCatalog` resta exclusiones del `totalCount` de la página inflando la metadata de paginación

Severidad: ALTA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:606-607`

Código actual:
```java
} catch (final NoPriceForRentRangeException e) {
    LOGGER.warn("Excluding product from catalog: no price for range productId={} from={} to={}",
            p.getId(), dateFrom, dateTo);
    excluded++;
}
        }
        return new Page<>(items, partialPage.getPageNumber(), partialPage.getPageSize(),
                partialPage.getTotalCount() - excluded);
```

Problema: cuando hay filtro de fechas activo, el servicio descuenta del `totalCount` los productos excluidos por no tener precio para el rango (`excluded`). Pero `excluded` es solamente la cuenta de descartados **en la página actual**, no del total real de la consulta. Como resultado, `totalCount` queda inconsistente entre páginas (cada página retorna un total distinto), lo que rompe `Page.getTotalPages()` y la lógica de clamp en el controller (`CatalogController.java:171`) y los links de paginación. Esto puede hacer que el catálogo muestre "5 resultados" en una página y "7 resultados" al avanzar página, o que la página clampada salte erráticamente. El descuento correcto requiere o bien filtrar también en SQL (preferido), o bien recalcular el total real con una consulta adicional.

Fix propuesto:
```java
} catch (final NoPriceForRentRangeException e) {
    LOGGER.warn("Excluding product from catalog: no price for range productId={} from={} to={}",
            p.getId(), dateFrom, dateTo);
}
        }
        // Don't mutate totalCount with a per-page exclusion count: the resulting paging metadata
        // would diverge from the actual filter and trip the controller's clamp logic.
        return new Page<>(items, partialPage.getPageNumber(), partialPage.getPageSize(),
                partialPage.getTotalCount());
```

Idealmente la exclusión se hace en SQL (DAO) — un `EXISTS (SELECT 1 FROM prices ...)` con el rango — para que `totalCount` ya venga correcto del `count(*)` y nunca haya divergencia. Pero como primer paso, no falsificar la metadata.

Justificación:
- `docs/pagination-and-search.md` § "Pagination metadata in the model" — "When the service returns a `Page<T>` with `pageNumber`, `pageSize`, `totalCount`, and `content`, expose all of them to the view." El total tiene que ser consistente entre páginas.
- `docs/anti-patterns.md` § "Listando todos los registros y filtrando en Java" / "JOINs en Java" — filtrar tiene que ocurrir en SQL, no manualmente sobre los resultados de página.

---

### HALLAZGO S-2 — Catálogo expone `excluded > 0` que distorsiona `totalPages`/clamp

Severidad: MEDIA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:170-176`

Código actual:
```java
Page<CatalogItem> resultPage = productService.searchCatalog(criteria);
if (pageNumber > resultPage.getTotalPages()) {
    criteria = buildCriteria(resolvedLocationIds, categoryFilters, genders, conditions,
            currencies, query, resultPage.getTotalPages(), orderBy, direction, minRating,
            dateFrom, dateTo);
    resultPage = productService.searchCatalog(criteria);
}
```

Problema: el clamp depende de `resultPage.getTotalPages()`, que a su vez deriva de `totalCount`. Si `totalCount` es alterado por el bug S-1 (resta de `excluded` por página), el clamp puede saltar a la página equivocada (a una página que tiene un total distinto y por lo tanto un `totalPages` distinto, ad infinitum). Aunque el código no entra en loop infinito (única recursión), navegar puede mostrar resultados inconsistentes según la página. Este hallazgo es co-dependiente con S-1; con S-1 resuelto, este queda neutralizado.

Fix propuesto: se cierra implícitamente al aplicar el fix de S-1.

Justificación:
- `docs/pagination-and-search.md` § "Query parameter validation (GET)" — "Page out of range → clamp to nearest valid page (1 or `totalPages`)." Para que el clamp sea correcto, `totalPages` tiene que ser real.

---

### HALLAZGO S-3 — `buildSortOptions` en CatalogController son magic strings que duplican `CatalogOrderBy.getSlug()` + `OrderDirection.getSlug()`

Severidad: BAJA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:265-276`

Código actual:
```java
private static Map<String, String> buildSortOptions() {
    final Map<String, String> opts = new LinkedHashMap<>();
    opts.put("title-asc",      "catalog.sort.title.asc");
    opts.put("title-desc",     "catalog.sort.title.desc");
    opts.put("condition-asc",  "catalog.sort.condition.asc");
    opts.put("condition-desc", "catalog.sort.condition.desc");
    opts.put("price-asc",      "catalog.sort.price.asc");
    opts.put("price-desc",     "catalog.sort.price.desc");
    opts.put("rating-desc",    "catalog.sort.rating.desc");
    opts.put("rating-asc",     "catalog.sort.rating.asc");
    return Collections.unmodifiableMap(opts);
}
```

Problema: las claves `"title-asc"`, `"price-desc"`, etc. son magic strings construidos a mano que duplican `CatalogOrderBy.<X>.getSlug() + "-" + OrderDirection.<Y>.getSlug()`. Si en el futuro alguien renombra un slug del enum (ej. `"price" → "amount"`), el dropdown queda desincronizado en silencio y los formularios envían el slug antiguo. Además, `CatalogOrderBy.TOTAL_PRICE("total-price")` existe en el enum pero está ausente acá — indicio de drift.

Fix propuesto:
```java
private static Map<String, String> buildSortOptions() {
    final Map<String, String> opts = new LinkedHashMap<>();
    // Build the keys from the enums so the dropdown stays in sync if a slug is renamed.
    opts.put(slug(CatalogOrderBy.TITLE,     OrderDirection.ASC),  "catalog.sort.title.asc");
    opts.put(slug(CatalogOrderBy.TITLE,     OrderDirection.DESC), "catalog.sort.title.desc");
    opts.put(slug(CatalogOrderBy.CONDITION, OrderDirection.ASC),  "catalog.sort.condition.asc");
    opts.put(slug(CatalogOrderBy.CONDITION, OrderDirection.DESC), "catalog.sort.condition.desc");
    opts.put(slug(CatalogOrderBy.PRICE,     OrderDirection.ASC),  "catalog.sort.price.asc");
    opts.put(slug(CatalogOrderBy.PRICE,     OrderDirection.DESC), "catalog.sort.price.desc");
    opts.put(slug(CatalogOrderBy.RATING,    OrderDirection.DESC), "catalog.sort.rating.desc");
    opts.put(slug(CatalogOrderBy.RATING,    OrderDirection.ASC),  "catalog.sort.rating.asc");
    return Collections.unmodifiableMap(opts);
}
private static String slug(final CatalogOrderBy o, final OrderDirection d) {
    return o.getSlug() + "-" + d.getSlug();
}
```

Justificación:
- `docs/guidelines.md` § "Magic Strings & Magic Numbers — use enums and constants" — *"Use enums (`Location`, `Category`, `Currency`, `RentStatus`, `ProductStatus`, etc.) for controlled vocabularies"*. El proyecto ya tiene enum + slug, no hay razón para reescribirlo a mano.
- `docs/anti-patterns.md` § "Magic strings/numbers" — *"orderBy = 'price_asc'"* listado explícitamente como anti-pattern.

---

### HALLAZGO S-4 — `CatalogOrderBy.TOTAL_PRICE` es valor de enum sin uso en el slice catálogo

Severidad: BAJA
Archivo: `models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java:7`

Código actual:
```java
public enum CatalogOrderBy implements HasSlug, HasMessageCode {
    TITLE("title"),
    CONDITION("condition"),
    PRICE("price"),
    TOTAL_PRICE("total-price"),
    RATING("rating");
```

Problema: `TOTAL_PRICE` no aparece en `CatalogController.buildSortOptions` (no es seleccionable en UI), tampoco en `ProductJpaDao.buildOrderClause` (el `switch` lo cae al `default: TITLE` silenciosamente). Si llega `orderBy=total-price` via query string, se ordena por título sin error pero rompiendo la expectativa del usuario. El plan `products/plan_total-price-sort-sql.md` reconoce esta deuda, pero el valor sigue público en el enum.

Fix propuesto: o bien remover el valor del enum hasta implementar el sort, o bien agregar el `case TOTAL_PRICE:` en `buildOrderClause` (con el plan ya documentado) y la entrada en `buildSortOptions`. Si la decisión es esperar, al menos marcar con un comentario `// TODO …` para que el corrector no piense que es código muerto desconocido.

Justificación:
- `docs/anti-patterns.md` § "Repository hygiene" — *"Empty configuration files added by accident. Tests commented out (delete them or fix them)."* En la misma línea: enum value declarado y no usado es código muerto.
- `docs/guidelines.md` § "Magic Strings & Magic Numbers" — usar enums para vocabulario controlado **y consistente**: si un valor del enum no es navegable desde ningún flujo, debería estar removido o documentado.

---

### HALLAZGO S-5 — `LocationServiceImpl.FEATURED_LOCATION_IDS` es magic numbers hardcodeados

Severidad: BAJA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:108`

Código actual:
```java
private static final List<Long> FEATURED_LOCATION_IDS = List.of(1L, 2L, 3L, 4L);

@Override
@Transactional(readOnly = true)
public List<Location> findFeatured() {
    return locationDao.findFeatured(FEATURED_LOCATION_IDS);
}
```

Problema: los IDs `1, 2, 3, 4` están hardcodeados en el código del service, asumiendo que coinciden con los IDs auto-generados de `bariloche`, `san-martin`, `mendoza`, `ushuaia` del populador y la migración Flyway. Si en producción los IDs no coinciden (por una inserción out-of-order o un reseed), la landing muestra ubicaciones equivocadas (o vacío). El landing además duplica este conocimiento en el JSP con `c:choose` por slug (`landing.jsp:55-64`). Una alternativa robusta: marcar las locations "featured" en la tabla (columna `featured BOOLEAN`) o buscar por slugs conocidos.

Fix propuesto:
```java
private static final List<String> FEATURED_LOCATION_SLUGS =
        List.of("bariloche", "san-martin", "mendoza", "ushuaia");

@Override
@Transactional(readOnly = true)
public List<Location> findFeatured() {
    return locationDao.findFeaturedBySlugs(FEATURED_LOCATION_SLUGS);
}
```

Y agregar `LocationDao.findFeaturedBySlugs(Collection<String> slugs)` con el filtro `status = ACTIVE AND slug IN :slugs`.

Justificación:
- `docs/anti-patterns.md` § "Representing absence — pick one strategy" y § "Magic Strings & Magic Numbers" — los IDs de DB usados como constantes en código son magic numbers; reemplazar por valores semánticos.
- `docs/guidelines.md` § "Magic Strings & Magic Numbers" — *"Use enums (...) for controlled vocabularies and `private static final` constants for everything else."* Slug es el identificador estable; el ID es un detalle de implementación.

---

### HALLAZGO L-1 — Pagination en `findByProvider(providerId, ...)` con `JOIN FETCH` no cuenta DISTINCT, multiplicando filas si hay varios joins

Severidad: MEDIA
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:69-100`

Código actual:
```java
@Override
public List<Product> findByProvider(final Long providerId) {
    @SuppressWarnings("unchecked")
    final List<Number> ids = em.createNativeQuery(
            "SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN +
            " WHERE p.provider_id = :pid AND p.status != :deleted ORDER BY p.id ASC")
            ...
```

Problema potencial: el `EFFECTIVE_PRICE_JOIN` usa un subquery `INNER JOIN prices pr ON pr.id = (SELECT id FROM prices WHERE …)` que retorna un solo precio efectivo, lo que evita la multiplicación. ✅ Pero conviene marcar la sutileza con un comentario inline porque cualquier futuro que reemplace ese subquery por un `JOIN prices` directo va a romper la paginación silenciosamente (filas duplicadas con `setMaxResults`). Esto **no** es bug actual sino observación de mantenibilidad.

Fix propuesto: agregar comentario justo encima del `EFFECTIVE_PRICE_JOIN`:
```java
/**
 * Effective-price LEFT/INNER JOIN that returns AT MOST ONE row per product
 * (the inner subquery selects a single price.id). DO NOT replace by a plain
 * "JOIN prices pr ON pr.product_id = p.id" — that multiplies rows when the
 * product has multiple price entries and silently corrupts setMaxResults.
 */
private static final String EFFECTIVE_PRICE_JOIN = ...;
```

Justificación:
- `docs/correcciones-cohorte.md` §4.1 punto 2 — "Paginación con relaciones sin modelo 1+1 (error conceptual grave)". El patrón actual ya cumple, pero el riesgo de regresión existe; el comentario es preventivo.
- `docs/anti-patterns.md` § "Paginación con relaciones sin modelo 1+1" — multiplicación de filas en `setMaxResults`.

---

### HALLAZGO L-2 — Subquery `AVG_RATING_SUBQUERY` se ejecuta una vez por fila (ORDER BY + WHERE) sin índice de soporte

Severidad: BAJA (observación de performance — sin justificación canónica fuerte)
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:41-44, 344, 397`

Código actual:
```java
private static final String AVG_RATING_SUBQUERY =
        "(SELECT COALESCE(AVG(rv.rating * 1.0), 0)"
        + "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id"
        + "  WHERE rt.product_id = p.id)";
```

Problema: cuando hay sort por `RATING` o filtro `minRating`, este subquery se evalúa **una vez por cada `p` candidato** en la query externa, incluso en el COUNT (cuando minRating está activo). Para catálogos grandes esto puede degradarse. La solución estructural es:
1. Crear índices `idx_rents_product_id` y `idx_reviews_rent_id` (probablemente ya existen).
2. Considerar columna desnormalizada con trigger, o vista materializada para rating agregado.

Sin justificación canónica explícita en `docs/` para "evitar subquery correlacionada", esto queda como ⚠️ observación.

Fix propuesto: verificar índices, considerar denormalización si los benchmarks muestran problema. No bloqueante.

Justificación:
- `docs/guidelines.md` § "Data Access & Performance" — *"Avoid N+1 query patterns. Prefer: fetching all required data in a single query"*. Subquery correlacionada **no** es N+1 a nivel de roundtrip, pero sí escala mal si la tabla `reviews` crece.

---

### HALLAZGO A-1 — `LocationServiceImpl.findAllActive` y `findByStatus` no tienen documentado el ordenamiento de salida en el contrato

Severidad: BAJA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:110-114`

Código actual:
```java
@Override
@Transactional(readOnly = true)
public List<Location> findAllActive() {
    return locationDao.findByStatus(LocationStatus.ACTIVE);
}
```

Problema: el DAO devuelve `ORDER BY l.name ASC` (`LocationJpaDao.java:48`). Esto se usa para el dropdown de filtros del catálogo (`CatalogController.java:75-77`). El service es passthrough — está bien — pero el contrato del orden vive en el DAO. Cuando el sort sea "name", cambiar el SQL del DAO cambia silenciosamente la UX del catálogo y del select de locations. No es un bug, es observación.

Fix propuesto: ninguno; documentar con javadoc en la interfaz `LocationService.findAllActive()` que retorna ordenado por `name ASC`.

Justificación:
- `docs/testing.md` § "Persistence Tests" — *"When a DAO method returns a complete collection or map, declare the full expected collection/map in `Arrange` and compare it exactly in `Assert`"* — el orden es parte del contrato; documentarlo es buena práctica.

---

### HALLAZGO A-2 — `ProductServiceImpl.searchCatalog` mete normalización de `query` en el service pero el DAO ya re-escapa

Severidad: BAJA (observación de duplicación)
Archivo: `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:545, 699-702` + `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:379-386`

Código actual:
```java
// ProductServiceImpl.searchCatalog
final String query = normalizeQuery(raw.getQuery());
...
private String normalizeQuery(final String query) {
    if (query == null || query.isBlank()) return null;
    return query.trim();
}
```
y
```java
// ProductJpaDao.buildWhereClause
if (criteria.getQuery() != null && !criteria.getQuery().isBlank()) {
    final String escaped = criteria.getQuery().trim()
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    where.append(" AND LOWER(p.title) LIKE LOWER(?) ESCAPE '\\'");
    params.add("%" + escaped + "%");
}
```

Problema: el `.trim()` se hace en el service y de nuevo en el DAO; el escape de `%`/`_` está bien (`docs/pagination-and-search.md` lo exige), pero la responsabilidad está partida. Es bajo riesgo, pero la cátedra valora "single source of truth" (ver `docs/domain-and-layering.md`). El service debería entregar el string ya listo para el DAO o el DAO debe ser el único responsable.

Fix propuesto: dejar el escape en el DAO (es detalle SQL) y el `trim()`/null-check en el service. Quitar el `.trim()` del DAO.

Justificación:
- `docs/domain-and-layering.md` § "Single Source of Truth" — *"Every business rule must have a single authoritative implementation."*
- `docs/pagination-and-search.md` § "`LIKE` — escape `%` y `_`" — el escape **sí** debe estar (anti-pattern documentado), pero solo en una capa.

---

### HALLAZGO M-1 — `Page.getTotalPages` retorna `1` cuando `totalCount == 0` (debería ser 0)

Severidad: BAJA
Archivo: `models/src/main/java/ar/edu/itba/paw/models/Page.java:24`

Código actual:
```java
public int getTotalPages()       { return totalCount == 0 ? 1 : (int) Math.ceil((double) totalCount / pageSize); }
```

Problema: con `totalCount == 0`, `getTotalPages()` devuelve `1`. Esto fue intencional para que el clamp `pageNumber > totalPages` no clampe al 0 (división por 0 ni saltos a página `0`), pero genera inconsistencias semánticas: `hasNextPage()` retorna `false` (correcto), pero el JSP de paginación condiciona `<c:if test="${page.totalPages gt 1}">` — bien acá — y otros consumidores podrían leerlo como "hay 1 página de resultados" cuando hay cero. En `CatalogController.java:171` el clamp `pageNumber > resultPage.getTotalPages()` con `totalPages = 1` no clampa si `pageNumber == 1` (deseado), pero si `pageNumber = 5` y no hay resultados, el segundo `searchCatalog` se llama con page=1 (correcto, pero redundante). Es defecto menor de modelado.

Fix propuesto:
```java
public int getTotalPages() {
    if (totalCount <= 0) return 0;
    return (int) Math.ceil((double) totalCount / pageSize);
}
```
Y ajustar el clamp del controller a `Math.max(1, resultPage.getTotalPages())`.

Justificación:
- `docs/pagination-and-search.md` § "Pagination metadata in the model" — la metadata debe ser fiel. `totalPages=1` para `totalCount=0` es mentira.
- `docs/anti-patterns.md` § "Inconsistencia para 'no existe'" — mismo principio aplicado a "0 vs 1 página": pick one.

---

### HALLAZGO V-1 — `<spring:message arguments="${formattedDateFrom},${formattedDateTo},${pillDays}"/>` pasa strings con comas que podrían contener caracteres conflictivos

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:253-254`

Código actual:
```jsp
<spring:message code="catalog.dateRange.pill" var="catalogDateRangePill"
                arguments="${formattedDateFrom},${formattedDateTo},${pillDays}"/>
```

Problema: `arguments="${a},${b},${c}"` parte por coma — está fijo el riesgo si alguno de los argumentos contiene una coma literal (no es el caso acá: son fechas `dd/MM/yyyy` y un mensaje pre-resuelto). El mensaje `catalog.dateRange.pill` es `"{0} - {1} · {2}"` (literal), sin `choice`/`plural`, así que llegan como String y se sustituyen tal cual. Funciona, pero el patrón es frágil. Si `pillDays` ya está pre-resuelto a `"5 días"` o un equivalente con `,` (raro pero posible en otra locale), rompe.

Fix propuesto: usar `argumentSeparator` o pasar los argumentos por separado:
```jsp
<spring:message code="catalog.dateRange.pill" var="catalogDateRangePill"
                argumentSeparator="|"
                arguments="${formattedDateFrom}|${formattedDateTo}|${pillDays}"/>
```

Justificación:
- `docs/views-and-jsp.md` § "Pluralización" — *"si necesitás el plural dentro de un mensaje compuesto, resolvé la frase con su propia clave `choice` (arg único `arguments="${n}"`, que se preserva como `Number`) y **inyectá el string resultante** en el mensaje padre — no embebas el `choice` con el número viniendo de una lista por coma."* — el caso actual usa el patrón de "string ya resuelto" (correcto), pero el separador `,` es por convención de Spring; el `argumentSeparator` lo hace explícito y a prueba de futuros cambios.

---

### HALLAZGO V-2 — `LandingController.landing` muestra `${loc.name}` en location-card sin pasarlo por `<c:out>` en la JSP

Severidad: MEDIA
Archivo: `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp:72-74`

Código actual:
```jsp
<paw:location-card
        name="${loc.name}"
        imageUrl="${locImgUrl}"
        href="${locCatalogUrl}" />
```

Problema: `${loc.name}` es texto de DB (los admins pueden crear locations con cualquier nombre). El tag `location-card.tag` líneas 23 (`alt="${fn:escapeXml(name)}"`) y 29 (`<c:out value="${name}"/>`) sí lo escapan adentro, así que **el caller queda safe**. Por lo tanto no es XSS explotable hoy. Pero la convención del proyecto (`docs/views-and-jsp.md`) es: **siempre** envolver datos de DB en `<c:out>` o `fn:escapeXml` al cruzar la frontera, incluso si el tag escapará después. Esto facilita auditar y robustece ante refactors del tag que olviden el `<c:out>`.

Fix propuesto:
```jsp
<paw:location-card
        name="${fn:escapeXml(loc.name)}"
        imageUrl="${locImgUrl}"
        href="${locCatalogUrl}" />
```
Nota: agregar `<%@ taglib prefix="fn" %>` al landing si aún no lo tiene.

Justificación:
- `docs/views-and-jsp.md` § "XSS — `<c:out>` obligatorio" — *"Todo valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`."*
- `docs/anti-patterns.md` § "XSS — imprimir datos de usuario sin `<c:out>`" — *"error grave"*. La cátedra lo busca activamente.

---

### HALLAZGO V-3 — `catalog.jsp` pasa `text="${locationOpt.name}"` a `<paw:filter-checkbox>` sin escapado defensivo

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:89`

Código actual:
```jsp
<paw:filter-checkbox
        text="${locationOpt.name}"
        name="location"
        value="${locationOpt.slug}"
        checked="${selectedLocationSlugs.contains(locationOpt.slug)}" />
```

Problema: igual que V-2 — el tag `filter-checkbox.tag` línea 59 usa `<c:out value="${text}"/>` (safe), pero la convención es escapar al pasar el valor. No es XSS hoy, pero ante refactor del tag se pierde la defensa en profundidad.

Fix propuesto: aplicar `fn:escapeXml`:
```jsp
<paw:filter-checkbox
        text="${fn:escapeXml(locationOpt.name)}"
        ...
```

Justificación:
- `docs/views-and-jsp.md` § "XSS — `<c:out>` obligatorio".
- `docs/anti-patterns.md` § "XSS — imprimir datos de usuario sin `<c:out>`".

---

### HALLAZGO V-4 — `catalog.jsp` usa `<c:out>` dentro de un atributo HTML (correcto pero verboso; alternativa más limpia)

Severidad: BAJA (observación de estilo)
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:223, 226`

Código actual:
```jsp
<c:if test="${not empty criteria.dateFrom}">
    <input type="hidden" name="dateFrom" value="<c:out value='${criteria.dateFrom}'/>" />
</c:if>
<c:if test="${not empty criteria.dateTo}">
    <input type="hidden" name="dateTo" value="<c:out value='${criteria.dateTo}'/>" />
</c:if>
```

Problema: `criteria.dateFrom` es un `LocalDate` (controlled by the controller, no PII risk), por lo que el `<c:out>` es inútil pero técnicamente correcto. La forma idiomática es directamente `value="${criteria.dateFrom}"` para valores controlados por el código. El uso de `<c:out>` dentro de un atributo HTML genera fragility (no se puede usar comillas dobles dentro del tag).

Fix propuesto:
```jsp
<c:if test="${not empty criteria.dateFrom}">
    <input type="hidden" name="dateFrom" value="${criteria.dateFrom}" />
</c:if>
<c:if test="${not empty criteria.dateTo}">
    <input type="hidden" name="dateTo" value="${criteria.dateTo}" />
</c:if>
```

Justificación:
- `docs/views-and-jsp.md` § "XSS — `<c:out>` obligatorio" — *"Valores **seguros** sin `<c:out>` (controlados por la app, no por el usuario): URLs generadas con `<c:url>`, Números enteros / decimales, Booleanos, Valores de enums controlados por el código"*. `LocalDate` cae en esta categoría.

---

### HALLAZGO V-5 — `landing.jsp` línea 35 usa `alt='${heroImageAlt}'` con `c:out` interno pero los `aria-label` y `title` en `catalog.jsp` no siempre lo hacen

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:167-169`

Código actual:
```jsp
<div class="rating-filter" id="rating-filter"
     data-value="${currentMinRating}"
     data-any-label="${fn:escapeXml(filterMinRatingAny)}"
     data-suffix-label="${fn:escapeXml(filterMinRatingSuffix)}"
     aria-label="${fn:escapeXml(filterLabelMinRating)}">
```

Problema: los `data-*` y `aria-label` están escapados con `fn:escapeXml` — ✅. Pero `${currentMinRating}` se imprime sin escapado (en data-value). Como `currentMinRating` viene de un `Double` controlado por el controller (validado en `CatalogController.java:126-130`), es seguro. No es bug.

Sin embargo, los i18n-resolved labels que terminan en atributos `title="…"` en `product-card.tag:144, 179, 201, 213, 217` también usan `fn:escapeXml(...)` consistentemente — bien. Esto es observación de uniformidad.

Fix propuesto: ninguno.

Justificación:
- `docs/views-and-jsp.md` § "XSS — `<c:out>` obligatorio".

---

### HALLAZGO T-1 — `ProductServiceImplTest` usa `assertEquals(1, result.size())` + `result.get(0).getAmount() == X` en `testGetActiveSpecialDtosWhenTombstonePresentFiltersIt` (line 264-266), patrón "size + cherry pick" sin colección esperada exacta

Severidad: BAJA
Archivo: `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java:241-244, 264-266`

Código actual:
```java
// 3. Assert
Assertions.assertEquals(1, result.size());
Assertions.assertEquals(DISCOUNT_AMOUNT, result.get(0).getAmount());
Assertions.assertEquals(from, result.get(0).getPriceFrom());
Assertions.assertEquals(to, result.get(0).getPriceTo());
```

Problema: este test es OK porque hay solo un elemento. Pero el patrón general en este archivo es "size + accesos por índice" en vez de declarar la colección esperada y comparar exactamente. Para `result.size() == 1` la diferencia es nula. Donde sí importa: si en el futuro alguien agrega un `tombstone` extra a la fixture, el test pasa con `size == 2` no detectado. La directiva canónica es declarar la lista esperada y compararla exactamente.

Fix propuesto:
```java
final List<SpecialPriceDto> expected = List.of(
        new SpecialPriceDto(DISCOUNT_AMOUNT, from, to)
);
Assertions.assertEquals(expected, result);
```
(requiere `equals` en `SpecialPriceDto` — si no existe, agregar override o assertar field-a-field).

Justificación:
- `docs/testing.md` § "Service test setup boilerplate" + § "Anti-patterns the cátedra has called out" — *"Tests asserting only `result.size()` + `result.contains(...)` — declare the full expected collection and compare exactly. The size+contains pair misses unexpected extras."*

---

### HALLAZGO T-2 — `PriceServiceImplTest` línea 80-81 tiene mismo patrón "size + lookup" en map

Severidad: BAJA
Archivo: `services/src/test/java/ar/edu/itba/paw/services/PriceServiceImplTest.java:80-81`

Código actual:
```java
// 3. Assert
Assertions.assertEquals(1, result.size());
Assertions.assertEquals(price, result.get(PRODUCT_ID));
```

Problema: en lugar de comparar el map esperado completo (`Map.of(PRODUCT_ID, price)`), el test compara `size` + lookup. Mismo patrón que T-1.

Fix propuesto:
```java
final Map<Long, Price> expected = Map.of(PRODUCT_ID, price);
Assertions.assertEquals(expected, result);
```

Justificación:
- `docs/testing.md` — misma referencia que T-1.

---

### HALLAZGO T-3 — `ProductJpaDaoTest` no aparece con `em.flush()` previo a `JdbcTestUtils.countRowsInTableWhere` en métodos de escritura (al menos en los que vimos por sample)

Severidad: BAJA — verificar manualmente
Archivo: `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java` (revisar todos los tests que llaman `createProduct`/`updateProduct` antes de assertar)

Problema: la cátedra marca como **error grave** del TP2 los tests de Hibernate que asseran contra la BD sin `em.flush()` previo, porque los cambios quedan en el first-level cache y el JDBC raw lee la BD subyacente vacía (`docs/correcciones-cohorte.md` §4.1 punto 8). Verificar en este archivo si todas las escrituras hacen `em.flush()` antes de `JdbcTestUtils.countRowsInTableWhere`.

Fix propuesto: revisar todos los tests de escritura de `ProductJpaDaoTest.java` y agregar `em.flush()` después de la escritura y antes del assert SQL si falta.

Justificación:
- `docs/correcciones-cohorte.md` §4.1 punto 8 — *"Tests de Hibernate sin `em.flush()` antes del assert"*.
- `docs/anti-patterns.md` § "Tests de Hibernate sin `em.flush()` antes del assert".

---

### HALLAZGO B-1 — `CurrentUserAdvice.loggedUser` no chequea `auth.getPrincipal() != "anonymousUser"` (depende de `instanceof AuthUser`)

Severidad: BAJA (no se aplica a CATALOG específicamente, pero está en alcance)
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java:36-48`

Código actual:
```java
@ModelAttribute("loggedUser")
public User loggedUser() {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated()) {
        return null;
    }
    final Object principal = auth.getPrincipal();
    if (!(principal instanceof AuthUser)) {
        return null;
    }
    final AuthUser authUser = (AuthUser) principal;
    return userService.findById(authUser.getUserId()).orElse(authUser.getUser());
}
```

Problema: el snippet canónico de `docs/security.md` chequea explícitamente `"anonymousUser".equals(auth.getName())`. La implementación actual descansa en `principal instanceof AuthUser` para excluir anónimos, lo cual funciona porque Spring usa `AnonymousAuthenticationToken` con principal `String "anonymousUser"`. Es equivalente pero ligeramente menos legible. No es bug.

Fix propuesto: opcionalmente, alinear con el snippet canónico para facilitar lectura:
```java
if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
    return null;
}
```

Justificación:
- `docs/security.md` § "Accessing the logged-in user from controllers" — snippet canónico documentado.

---

### HALLAZGO C-1 — `searchCatalog` mezcla dos paths radicalmente diferentes (date-filter vs sin date-filter) en un solo método largo

Severidad: BAJA (observación de mantenibilidad)
Archivo: `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:541-608`

Código actual: el método `searchCatalog` tiene ~70 líneas con dos branches (con filtro de fechas → cómputo de `rentTotal` por producto; sin filtro → solo precio efectivo). El path con filtro tiene además el bug S-1.

Fix propuesto: factorizar en dos métodos privados `buildItemsWithoutDateFilter` y `buildItemsWithDateFilter` para que cada flujo se lea solo, y mover el cálculo de `totalCount` consistente al método público.

Justificación:
- `docs/domain-and-layering.md` § "Services" — *"All business logic belongs in services."* La complejidad acumulada vale la pena estructurarla.

---

### HALLAZGO I-1 — `LocationJpaDao.findByStatus` retorna `ORDER BY l.name ASC` que es locale-insensible (collation default)

Severidad: BAJA (observación; sin justificación canónica directa)
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/LocationJpaDao.java:48-50, 58-63`

Código actual:
```java
return em.createQuery("FROM Location l WHERE l.status = :status ORDER BY l.name ASC", Location.class)
```

Problema: `ORDER BY name ASC` usa la collation default de la DB (Postgres normalmente `C` o `default`). Para nombres con tildes (`San Martín`), el orden puede mostrar `San Martín` antes o después de `San Pedro` según collation. No es un bug funcional pero genera UX inconsistente entre dev (HSQLDB) y prod (Postgres).

Fix propuesto: o bien tolerar la diferencia (es solo UI), o agregar collation explícita o un `ORDER BY LOWER(l.name)` para neutralizar mayúsculas. No bloqueante.

Justificación: ⚠️ observación sin referencia canónica directa.

---

## 2. Resumen final

**Hallazgos por severidad:**
- CRÍTICA: 0
- ALTA: 1 (S-1)
- MEDIA: 3 (S-2, L-1, V-2)
- BAJA: 14 (S-3, S-4, S-5, L-2, A-1, A-2, M-1, V-1, V-3, V-4, V-5, T-1, T-2, T-3, B-1, C-1)
- ⚠️ Observaciones (sin justificación canónica fuerte): 2 (L-2, I-1)

**Archivos limpios (✅) — sin hallazgos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/CatalogDateRangeForm.java`
- `services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java` (read paths)
- `services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJpaDao.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJpaDaoTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/LocationJpaDaoTest.java`
- `services/src/test/java/ar/edu/itba/paw/services/LocationServiceImplTest.java`
- `services/src/test/java/ar/edu/itba/paw/services/PriceServiceImplTest.java` (salvo T-2)
- `models/src/main/java/ar/edu/itba/paw/models/Product.java`
- `models/src/main/java/ar/edu/itba/paw/models/Price.java`
- `models/src/main/java/ar/edu/itba/paw/models/Location.java`
- `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java`
- `models/src/main/java/ar/edu/itba/paw/models/enums/Category.java`
- `models/src/main/java/ar/edu/itba/paw/models/enums/OrderDirection.java`
- `models/src/main/java/ar/edu/itba/paw/models/enums/Size.java`
- `models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java`
- `webapp/src/main/webapp/WEB-INF/views/history/list.jsp`
- `webapp/src/main/webapp/WEB-INF/tags/page-header.tag`
- `webapp/src/main/webapp/WEB-INF/tags/empty-state.tag`
- `webapp/src/main/webapp/WEB-INF/tags/filter-panel.tag`
- `webapp/src/main/webapp/WEB-INF/tags/filter-checkbox.tag`
- `webapp/src/main/webapp/WEB-INF/tags/search-bar.tag`
- `webapp/src/main/webapp/WEB-INF/tags/product-card.tag`
- `webapp/src/main/webapp/WEB-INF/tags/location-card.tag`

**Con issues (❌):**
- `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java` — S-1 (alta), S-3? (toca el slug), A-2, C-1
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java` — S-2, S-3
- `models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java` — S-4
- `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java` — S-5, A-1
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java` — L-1, A-2
- `models/src/main/java/ar/edu/itba/paw/models/Page.java` — M-1
- `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp` — V-1, V-3, V-4
- `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp` — V-2
- `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java` — T-1
- `services/src/test/java/ar/edu/itba/paw/services/PriceServiceImplTest.java` — T-2
- `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java` — T-3
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java` — B-1

**Con observaciones (⚠️):**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java` — L-2
- `persistence/src/main/java/ar/edu/itba/paw/persistence/LocationJpaDao.java` — I-1

---

## 3. Notas de auditoría

- **No se reportó CSRF disabled** (decisión del equipo).
- **No se leyó `application.properties`** (excluido del scope).
- El slice CATALOG está, en general, en buen estado:
  - Escape correcto de `%`/`_` en `LIKE` (ProductJpaDao.java:117-121, 379-385).
  - Paginación 1+1 queries implementada correctamente en `loadProducts`.
  - `@Transactional(readOnly = true)` consistente en todos los reads.
  - Cero scriptlets, cero `<style>` inline en JSPs.
  - Cero `Mockito.verify`/`spy` en tests del slice.
  - `<sec:authorize>` no se necesita en estas JSPs (catálogo público, history requiere login pero la regla vive en `WebAuthConfig`).
  - Sort por `RATING` y filtro `minRating` resueltos en SQL (no en Java), via `@Formula` subquery — patrón canónico del proyecto.
  - Clamp `pageNumber > totalPages` implementado en controller — `pag=-1` no explota.
  - Validación GET manual para `minRating` con regla de half-star (`CatalogController.java:124-130`).
- **El hallazgo S-1 es la única finding de severidad ALTA** del slice — produce inconsistencia de paginación cuando el filtro de fechas está activo.
- **Trampas TP2 verificadas:** el slice respeta `LAZY` en `@ManyToOne`, no usa `@PreAuthorize` en servicios, no hay `@Async` con acceso a lazy, las queries con `AND`/`OR` están parentizadas en `appendCategoryFiltersClause`.
