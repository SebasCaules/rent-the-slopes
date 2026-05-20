# AUDITORÍA VERTICAL — CATALOG (búsqueda + filtros + paginación + landing)

Prefijo: `C`

---

## HALLAZGO [C1] — `LandingController.landing()` deja código de debug commented-in (excepción de prueba) en producción

Severidad: BAJA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java:13-14`

Código actual:
```java
@RequestMapping(value="/", method= RequestMethod.GET)
public ModelAndView landing() {
//        PARA PROBAR PAGINA DE ERROR 500
//        throw new RuntimeException("test");
     return new ModelAndView("landing/landing");
}
```

Problema: comentario y código de testeo en el controller que renderiza la landing pública. Es ruido y un anti-patrón de repo hygiene listado en `docs/guidelines.md`.

Fix propuesto:
```java
@RequestMapping(value="/", method = RequestMethod.GET)
public ModelAndView landing() {
    return new ModelAndView("landing/landing");
}
```

Justificación:
- `docs/guidelines.md` §"Repository hygiene" — "These should never be committed: ... Tests commented out (delete them or fix them)." y la regla general de "Empty configuration files added by accident" / código muerto.
- `docs/anti-patterns.md` — bajo "estilo / mejorable": pushear archivos / configs vacíos / artifacts ("tests comentados").

---

## HALLAZGO [C2] — `ProductJdbcDao.java` (351 líneas) y `PriceJdbcDao.java` (155 líneas) son archivos enteramente comentados

Severidad: BAJA
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java:1-351`
Archivo: `persistence/src/main/java/ar/edu.itba/paw/persistence/PriceJdbcDao.java:1-155`

Código actual:
```java
// package ar.edu.itba.paw.persistence;
//
// import ar.edu.itba.paw.models.CatalogCriteria;
// ...
// public class ProductJdbcDao implements ProductDao { ... }
```

Problema: ambos archivos quedaron como restos de la migración JDBC → JPA. El package está commented, no se compilan, no se usan. La cátedra penaliza tests/código comentados como `error grave de repo hygiene` y como ruido.

Fix propuesto: eliminar ambos archivos (`git rm`). Si hace falta historial, el commit anterior lo conserva.

Justificación:
- `docs/anti-patterns.md` §"Severidad: error grave" — "Pushear archivos de IDE / configs vacíos / artifacts" y bajo "estilo / mejorable" → "tests comentados".
- `docs/guidelines.md` §"Repository hygiene" — "Tests commented out (delete them or fix them)."

---

## HALLAZGO [C3] — `CatalogController.catalog` no clampa `page` cuando excede `totalPages`

Severidad: MEDIA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:84-132`

Código actual:
```java
@RequestParam(value = "page", defaultValue = "1") final int pageNumber,
...
final CatalogCriteria criteria = new CatalogCriteria(
        locations, categoryFilters, genders, conditions, currencies,
        query, pageNumber, orderBy, direction
);
final Page<Product> resultPage = productService.searchCatalog(criteria);
```

`ProductServiceImpl.normalizePageNumber` solo clampa hacia abajo (`pageNumber >= 1 ? pageNumber : 1`, línea 459-461). Si el usuario pide `?page=999` con `totalPages=3`, la query corre con `OFFSET 999*12-12` y devuelve content vacío, mostrando el estado "empty catalog" aunque haya productos en página 1.

Problema: el controller debería detectar `pageNumber > totalPages` y redirigir o clamping a `totalPages`. La cátedra explicita el contrato:

> "Page out of range → clamp to nearest valid page (1 or `totalPages`)."

Fix propuesto: dentro del service (o controller) calcular total y redirigir/clampear:
```java
final Page<Product> resultPage = productService.searchCatalog(criteria);
if (resultPage.getContent().isEmpty() && resultPage.getTotalCount() > 0
        && pageNumber > resultPage.getTotalPages()) {
    // Redirigir a la última página válida preservando filtros (PRG)
    return new ModelAndView("redirect:/catalog?" + filterQueryString
            + "&page=" + resultPage.getTotalPages());
}
```
(o, mejor, hacer el clamp dentro del service antes de pegarle al DAO).

Justificación:
- `docs/pagination-and-search.md` §"Query parameter validation (GET)" — "Page out of range → clamp to nearest valid page (1 or `totalPages`). Page negative or non-numeric → fall back to page 1 (do not 500)."
- `docs/anti-patterns.md` (anti-patterns flagged): "`pag=999` shows page 7 with empty results instead of clamping or redirecting to 1."

---

## HALLAZGO [C4] — `CatalogController.appendParam` NO URL-encodea valores; el query del usuario rompe la querystring de paginación

Severidad: ALTA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:184, 195-198`

Código actual:
```java
if (query != null && !query.isBlank()) appendParam(sb, "search", query);
...
private void appendParam(final StringBuilder sb, final String name, final String value) {
    if (sb.length() > 0) sb.append('&');
    sb.append(name).append('=').append(value);
}
```

El `filterQueryString` resultante se inyecta tal cual en la URL base de paginación (`catalog.jsp:218`: `value="${catalogPaginationBase}?${filterQueryString}"`). Como `query` es input del usuario, si el usuario busca `foo&page=99` o `bar=baz` el resultado es:
- `filterQueryString = "search=foo&page=99"` → la URL de paginación incluye dos `page=` y el parser usa el primero / último según orden, corrompiendo la navegación.
- Caracteres especiales (`&`, `=`, `+`, ` `, UTF-8) no se escapan → el browser puede interpretarlos diferente al backend.

Problema: pérdida de estado al paginar — al pegarle a `?search=foo%26page=99`, el siguiente click de paginación se rompe. Adicionalmente, viola la regla "Pagination links — preserve filters + query" porque la preservación se corrompe con input del usuario.

Fix propuesto:
```java
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

private void appendParam(final StringBuilder sb, final String name, final String value) {
    if (sb.length() > 0) sb.append('&');
    sb.append(name).append('=')
      .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
}
```

O, mejor, dejar de construir querystring a mano y delegar a JSTL `<c:url>` con `<c:param>` (que ya escapa correctamente, como sí hace el clear-filters-chip en `catalog.jsp:53-59`).

Justificación:
- `docs/pagination-and-search.md` §"Recommended approach: hidden fields in each form" — el ejemplo canónico usa `<c:url>` con `<c:param>` precisamente para que el encoding sea correcto.
- `docs/views-and-jsp.md` §"`<c:url>` para todos los recursos y URLs" — "`<c:url>` aplica el context path correcto y encoda parámetros."
- `docs/pagination-and-search.md` §"Anti-patterns" — "Search input is unescaped → injects `%`/`_` into `LIKE`." (la familia de problemas de no-escape de input de usuario).

---

## HALLAZGO [C5] — `pagination.tag` concatena `&amp;page=N` sin verificar si `baseUrl` ya termina con `?` o `&`

Severidad: MEDIA
Archivo: `webapp/src/main/webapp/WEB-INF/tags/pagination.tag:33, 49, 66, 86, 106, 123`
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:215-222`

Código actual (JSP):
```jsp
<c:url var="catalogPaginationBase" value="/catalog"/>
<c:set var="paginationBaseUrl"
       value="${catalogPaginationBase}?${filterQueryString}" />
<paw:pagination
        currentPage="${page.pageNumber}"
        totalPages="${page.totalPages}"
        baseUrl="${paginationBaseUrl}" />
```

Código actual (tag):
```jsp
<a class="page-link" href="${fn:escapeXml(baseUrl)}&amp;page=${i}">
```

Problema: cuando `filterQueryString` está vacío (catálogo sin filtros ni búsqueda ni sort, e.g. primera carga), `paginationBaseUrl = "/catalog?"` y el link queda como `/catalog?&amp;page=2` — funciona pero es feo. Más serio: el tag asume *siempre* que `baseUrl` ya tiene un `?` y al menos un parámetro, y concatena directamente `&amp;page=`. Si alguien usa el tag con una `baseUrl` sin `?` (e.g. `/my-listings`), los links son inválidos.

Fix propuesto: usar `<c:url>` + `<c:param>` dentro del tag, o pasar la querystring base limpia y construir el `?` / `&` condicionalmente:
```jsp
<%@ attribute name="baseUrl" required="true" type="java.lang.String" %>
<%@ attribute name="extraParams" required="false" type="java.util.Map" %>
...
<c:url var="pageUrl" value="${baseUrl}">
    <c:forEach var="kv" items="${extraParams}">
        <c:param name="${kv.key}" value="${kv.value}"/>
    </c:forEach>
    <c:param name="page" value="${i}"/>
</c:url>
<a class="page-link" href="${pageUrl}">...</a>
```

Justificación:
- `docs/pagination-and-search.md` §"Recommended approach: hidden fields in each form" — el ejemplo canónico usa `<c:url>` + `<c:param>` para los links de paginación.
- `docs/views-and-jsp.md` §"`<c:url>` para todos los recursos y URLs" — "`<c:url>` aplica el context path correcto y encoda parámetros."

---

## HALLAZGO [C6] — `CatalogController` ignora silenciosamente slugs inválidos en filtros (no clamping documentado)

Severidad: BAJA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:215-223`

Código actual:
```java
private <E> List<E> parseSlugs(final List<String> slugs,
                               final Function<String, Optional<E>> parser) {
    if (slugs == null || slugs.isEmpty()) return Collections.emptyList();
    final List<E> result = new ArrayList<>();
    for (final String slug : slugs) {
        parser.apply(slug).ifPresent(result::add);
    }
    return result;
}
```

Comportamiento: si el usuario pide `?location=bariloche&location=ATLANTIS`, "ATLANTIS" se descarta silenciosamente y el filtro aplica solo `BARILOCHE`. Esto es **correcto** y alinea con la regla de la cátedra ("Filter value not in the enum → ignore the filter (do not 500)"), pero no hay logging ni comentario que documente la decisión.

Problema: comportamiento correcto, pero sin trazabilidad. Como observación, no como hallazgo grave. ⚠️

Fix propuesto: opcional, agregar comentario:
```java
// Invalid slugs are silently ignored (per docs/pagination-and-search.md):
// "Filter value not in the enum → ignore the filter (do not 500)."
```

Justificación:
- `docs/pagination-and-search.md` §"Query parameter validation (GET)" — "Filter value not in the enum → ignore the filter (do not 500)." — el código actual ya cumple. ⚠️ Observación, no defect.

---

## HALLAZGO [C7] — `criteria.query` en `catalog.jsp:36` usa `fn:escapeXml`, no `<c:out>` ni Spring form taglib

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:35-36`

Código actual:
```jsp
<c:if test="${not empty criteria.query}">
    <input type="hidden" name="search" value="${fn:escapeXml(criteria.query)}" />
</c:if>
```

Problema: la cátedra canoniza `<c:out>` para texto. Para atributos HTML, `fn:escapeXml` funciona equivalente — no es XSS (escapa `<`, `>`, `&`, `"`, `'`), pero el equipo es inconsistente con el patrón: en `search-bar.tag:26` también usa `fn:escapeXml`. En `landing.jsp:41` se usa `<c:out>` dentro de un atributo `alt='${heroImageAlt}'` (correcto, pero con sintaxis diferente). El docs canónico es `<c:out>` para contenido de elemento; para atributo, ambos son válidos pero conviene unificar.

Fix propuesto: dejar `fn:escapeXml` para atributos `value=` y `alt=` (válido y compacto), o adoptar `<c:out value="${...}" />` y meterlo en el atributo. La inconsistencia es menor.

Justificación:
- `docs/views-and-jsp.md` §"XSS — `<c:out>` obligatorio" — el escape canónico recomendado es `<c:out>`; `fn:escapeXml` no está prohibido y produce el mismo resultado para atributos.
- ⚠️ Observación de estilo / consistencia, no XSS.

---

## HALLAZGO [C8] — `landing.jsp` hardcodea slugs de locations como strings literales en URLs en lugar de iterar la enum

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp:9-16, 34-37, 57-76`

Código actual:
```jsp
<c:url var="barilocheUrl" value="/catalog?location=bariloche" />
<c:url var="lasLenasUrl"  value="/catalog?location=mendoza" />
<c:url var="sanMartinUrl" value="/catalog?location=san-martin" />
<c:url var="ushuaiaUrl"   value="/catalog?location=ushuaia" />
...
<spring:message code="enum.location.bariloche"  var="locNameBariloche"/>
<spring:message code="enum.location.san-martin" var="locNameSanMartin"/>
<spring:message code="enum.location.mendoza"    var="locNameMendoza"/>
<spring:message code="enum.location.ushuaia"    var="locNameUshuaia"/>
```

Problema: los slugs `"bariloche"`, `"mendoza"`, `"san-martin"`, `"ushuaia"` son magic strings duplicados de `Location.slug`. Si la enum cambia un slug, este JSP se rompe silenciosamente (el link 404ea o filtra mal). La cátedra penaliza magic strings que duplican controlled vocabularies.

Fix propuesto: pasar las locations destacadas desde un controller / `@ModelAttribute` y iterar:
```jsp
<%-- En LandingController.java --%>
@ModelAttribute("featuredLocations")
public Location[] featuredLocations() {
    return new Location[]{ Location.BARILOCHE, Location.SAN_MARTIN, Location.MENDOZA, Location.USHUAIA };
}

<%-- En landing.jsp --%>
<c:forEach var="loc" items="${featuredLocations}">
    <c:url var="locUrl" value="/catalog">
        <c:param name="location" value="${loc.slug}"/>
    </c:url>
    <c:url var="locImg" value="/assets/images/locations/${loc.slug}.jpg"/>
    <spring:message code="enum.location.${loc.slug}" var="locName"/>
    <paw:location-card name="${locName}" imageUrl="${locImg}" href="${locUrl}" />
</c:forEach>
```

Justificación:
- `docs/guidelines.md` §"Magic Strings & Magic Numbers — use enums and constants" — "Usar enums (`Location`, `Category`, `Currency`, ...) para controlled vocabularies y `private static final` para todo lo demás."
- `docs/anti-patterns.md` §"Severidad: error grave" — "Magic strings/numbers — Días de la semana como `String[]`, `orderBy = \"price_asc\"`, MIME types como literales, tamaños de página hardcodeados, 'secciones' como strings."

---

## HALLAZGO [C9] — `landing.jsp:9-16` usa `<c:url>` solo para los paths de imagen / catálogo, pero los slugs viajan duplicados en literal en cada URL (mismo problema que C8 desde otro ángulo)

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp:9-12`

Código actual:
```jsp
<c:url var="barilocheUrl" value="/catalog?location=bariloche" />
```

Problema: el querystring `location=bariloche` está embebido literalmente dentro del `value` de `<c:url>`. La forma canónica del docs es separar con `<c:param>` para que el encoding sea consistente:
```jsp
<c:url var="barilocheUrl" value="/catalog">
    <c:param name="location" value="bariloche"/>
</c:url>
```

Fix propuesto: ver C8 (mismo fix elimina ambos issues).

Justificación:
- `docs/views-and-jsp.md` §"`<c:url>` con parámetros" — ejemplo canónico:
  ```jsp
  <c:url value="/catalog" var="catalogUrl">
      <c:param name="location" value="${location}" />
      <c:param name="page" value="${p}" />
  </c:url>
  ```

---

## HALLAZGO [C10] — `landing.jsp:78` deja JSP comments con código de producción comentado (`paw:button text="Ver todo el catálogo"`)

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp:78`
Archivo: `webapp/src/main/webapp/WEB-INF/tags/location-card.tag:32-46`

Código actual (`landing.jsp`):
```jsp
<%--                <paw:button text="Ver todo el catálogo" variant="primary" size="lg" href="${catalogUrl}"></paw:button>--%>
```

Código actual (`location-card.tag`):
```jsp
<%--        <p class="location-card__subtitle">--%>
<%--            <c:choose>--%>
<%--                <c:when test="${not empty productCount}">--%>
<%--                    <c:out value="${productCount}" /> productos disponibles--%>
<%--                </c:when>--%>
<%--                <c:otherwise>--%>
<%--                    Productos disponibles--%>
<%--                </c:otherwise>--%>
<%--            </c:choose>--%>
<%--        </p>--%>
...
<%--            <a href="${href}" class="location-card__cta">--%>
<%--                Ver catálogo--%>
<%--            </a>--%>
```

Problema: bloques de UI comentados que arrastran texto hardcodeado en español (no i18n), violando la regla del corrector "tests comentados" / "código comentado".

Fix propuesto: eliminar los comentarios. Si el feature reaparece, recuperarlo de git.

Justificación:
- `docs/guidelines.md` §"Repository hygiene" — "Tests commented out (delete them or fix them)."
- `docs/anti-patterns.md` §"estilo / mejorable" — "Pushear archivos de IDE / configs vacíos / artifacts ... tests comentados."

---

## HALLAZGO [C11] — `product-card.tag` accede a `publication.size.displayName` sin null-check; productos sin size (ACCESSORIES/EQUIPMENT) deberían tener `size = null`

Severidad: ALTA
Archivo: `webapp/src/main/webapp/WEB-INF/tags/product-card.tag:32`

Código actual:
```jsp
<c:set var="resolvedSize" value="${publication.size.displayName}" />
```

Problema: por invariante de dominio (`docs/domain-and-layering.md`), `EQUIPMENT` y `ACCESSORIES` tienen `size = null`. Para esos productos, `publication.size.displayName` accede a `null.displayName` → en JSP EL eso se resuelve a `null` silenciosamente, así que el `resolvedSize` queda `null`. El `<c:if test="${not empty resolvedSize}">` lo filtra y no rompe. Sin embargo, el patrón es frágil — un futuro cambio de EL parser podría tirar excepción.

⚠️ Observación: el comportamiento actual es benigno por EL nullable navigation. Pero la documentación explicita que el invariante debe respetarse en *todas las capas*. Lo correcto es:
```jsp
<c:set var="resolvedSize" value="${publication.size != null ? publication.size.displayName : ''}" />
```

Justificación:
- `docs/domain-and-layering.md` §"Domain Invariants" — "If a `Category` does NOT admit size ... the size is **always** `null`. ... Helmet/goggles/skis with a non-null size is an impossible state."
- ⚠️ Observación: el código actual NO crashea por gracia de EL; pero el contrato de null-safety merece explicitarse. No es un bug ejecutable hoy.

---

## HALLAZGO [C12] — `product-card.tag:91` calcula la condición-class con `fn:replace(fn:replace(fn:toLowerCase(resolvedConditionCode), '_', '-'), ' ', '-')` en la vista; es lógica de transformación que pertenece al modelo

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/tags/product-card.tag:91`

Código actual:
```jsp
<span class="product-card__condition product-card__condition--${fn:replace(fn:replace(fn:toLowerCase(resolvedConditionCode), '_', '-'), ' ', '-')}">
```

Problema: deriva el slug de `Condition` a partir del `name()` en JSP. El enum YA tiene `Condition.getSlug()` (implementa `HasSlug`, como Location/Category/Gender). El JSP duplica esa transformación.

Fix propuesto:
```jsp
<span class="product-card__condition product-card__condition--${publication.condition.slug}">
```

Justificación:
- `docs/views-and-jsp.md` §"Antipatterns en JSP que el corrector castiga" — "Concatenar valores en JSP ... en lugar de interpolar con un mensaje i18n parametrizado." y la familia general de "lógica en JSP".
- `docs/domain-and-layering.md` §"Views (JSP) & JavaScript" — "Views and JavaScript must NOT contain business logic. ... simple UI transformations (formatting, filtering already resolved data)." Aunque acá la transformación es "simple", duplicar lo que ya hace el enum es código muerto.

---

## HALLAZGO [C13] — Pagination "links to disabled pages" — el `&amp;` literal en el `href` del prev/next sigue presente aunque el `<li>` esté `disabled`

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/tags/pagination.tag:26-30, 116-120`

Código actual:
```jsp
<c:when test="${currentPage eq 1}">
    <li class="page-item disabled">
        <span class="page-link" aria-hidden="true">&laquo;</span>
    </li>
</c:when>
```

Comportamiento: correcto (usa `<span>` no `<a>` cuando está disabled, evita confundir crawlers). ⚠️ no es un defect — solo verifico que el tag respeta el contrato de accesibilidad.

Justificación: ⚠️ Observación: el código está bien. (Verificado: usa `<span>` para items disabled, no `<a>` con `href` sin sentido.)

---

## HALLAZGO [C14] — `CatalogController` no expone el `pageSize` (constante `CatalogCriteria.PAGE_SIZE`); la JSP confía en el valor que viene en `page.pageSize`

Severidad: BAJA
Archivo: `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java:21`
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:215-222`

Código actual:
```java
public static final int PAGE_SIZE = 12;
```

Problema: `PAGE_SIZE = 12` está como constante pública en `CatalogCriteria`, lo cual está bien. La JSP no la hardcodea — usa `page.pageSize`. Sin embargo, en `ProductServiceImpl.java:121, 138` hay TAMBIÉN constantes `MY_LISTINGS_PAGE_SIZE = 12` y `ADMIN_PRODUCTS_PAGE_SIZE = 12` duplicadas. Tres constantes con el mismo valor y semánticamente distintas → tolerable. Si el equipo unifica `12` como "default catalog page size", debería vivir en un solo lugar.

⚠️ Observación: no es un defect del slice catalog. Solo señalo la duplicación de la constante 12.

Justificación:
- `docs/pagination-and-search.md` §"Anti-patterns flagged by the cátedra" — "Magic numbers for page size hardcoded across DAOs / controllers / JSPs (use a `private static final int DEFAULT_PAGE_SIZE = ...` in the service or a `@Value`)." El proyecto YA tiene la constante; el comentario es de unificación.

---

## HALLAZGO [C15] — `ProductJpaDao.findByCriteria` filtra por `ACTIVE` solo en el WHERE de `findByCriteria`, pero `findAllPaginated` (usado por admin) y `findByIds` filtran `status != DELETED` — la disparidad de status no es del slice catalog pero merece verificación

Severidad: BAJA
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:96, 247, 158`

Código actual:
```java
// findByCriteria — solo ACTIVE
final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
params.add(ProductStatus.ACTIVE.name());

// findAllPaginated — sin filtro de status (admin lo quiere todo)
final Long total = em.createQuery("SELECT COUNT(p) FROM Product p", Long.class).getSingleResult();

// findByIds — solo descarta DELETED
"FROM Product p WHERE p.id IN :ids AND p.status != :deleted"
```

⚠️ Observación: la regla de catálogo "solo `ACTIVE`" se cumple en `findByCriteria` (línea 247). Las otras lecturas tienen reglas distintas por design (admin necesita ver todo, listings tienen sus propios filtros). El slice catalog está correcto.

Justificación:
- `docs/pagination-and-search.md` §"Catalog visibility — only `ACTIVE` products" — "El DAO que powers el catalog **must filter by `status = 'ACTIVE'`**. Paused/deleted products are not listed even if they still exist in the table."
- ✅ Cumplido en `findByCriteria` (línea 247).

---

## HALLAZGO [C16] — `ProductJpaDao.findByCriteria` escapa `%` y `_` correctamente — verificación positiva

Severidad: N/A
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:266-273`

Código actual:
```java
if (criteria.getQuery() != null && !criteria.getQuery().isBlank()) {
    final String escaped = criteria.getQuery().trim()
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    where.append(" AND LOWER(p.title) LIKE LOWER(?) ESCAPE '\\'");
    params.add("%" + escaped + "%");
}
```

✅ Cumple con la regla del docs. Escapa `\`, `%`, `_` y declara `ESCAPE '\'`. **No es un hallazgo** — confirmación de buena práctica.

Justificación:
- `docs/pagination-and-search.md` §"`LIKE` — escape `%` and `_`" — "Un canonical escape: `value.replace(\"\\\\\", \"\\\\\\\\\").replace(\"%\", \"\\\\%\").replace(\"_\", \"\\\\_\")` and append `ESCAPE '\\\\'` to the SQL." ✅

---

## HALLAZGO [C17] — `ProductJpaDao.findByCriteria` ejecuta 3 queries por catálogo (count + ids + load); el patrón "1 + 1 query" es el canónico del wiki — verificación positiva

Severidad: N/A
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:165-201`

Código actual: count + select ids + load by ids. ✅ Tres queries fijas, **no N+1**. El service tira otras dos queries para hidratar precios e imágenes (`getEffectivePricesMap`, `findByProductIds`) — también con `IN` clauses (no N+1).

Justificación:
- `docs/guidelines.md` §"Data Access & Performance" — "Avoid N+1 query patterns." ✅ Cumplido.
- `docs/anti-patterns.md` §"N+1 queries / JOINs en Java" — flag explícito; el catalog NO lo viola.

---

## HALLAZGO [C18] — `LandingController.landing()` no expone `verifySuccess` al modelo, pero `landing.jsp:134` lo usa con `${verifySuccess}` — flash attribute proveniente de auth flow

Severidad: BAJA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java:11-16`

Código actual (controller):
```java
@RequestMapping(value="/", method= RequestMethod.GET)
public ModelAndView landing() {
    return new ModelAndView("landing/landing");
}
```

Código actual (JSP):
```jsp
<c:if test="${verifySuccess}">
    ...feedback-modal...
</c:if>
```

⚠️ Observación: `verifySuccess` es un `FlashAttribute` puesto por el flujo de verificación de email (`docs/auth/plan_auth-recovery-verification.md`). Cuando llega por flash, Spring lo hidrata automáticamente en el model. **No es un bug**, pero el binding implícito es frágil — un futuro lector no sabe de dónde sale. Documentar con comentario o consumir explícitamente en el controller resolvería ambigüedad.

Justificación:
- ⚠️ No hay regla específica que prohíba flash attributes implícitos en el modelo. Es claridad de código, no defect.

---

## HALLAZGO [C19] — JS auto-submit en `catalog.jsp:229-258` está dentro del `<body>` pero antes del `<paw:footer>`; debería estar al final del body

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:229-258`

Código actual:
```jsp
    </section>
    <script>
        (function () { ... }());
    </script>
    <paw:footer></paw:footer>
</body>
```

Problema: el script está entre `</section>` y `<paw:footer>`. Para mantener el patrón de "load JS at the end of body" (mejora de FCP), conviene moverlo después del footer:
```jsp
    </section>
    <paw:footer></paw:footer>
    <script>
        (function () { ... }());
    </script>
</body>
```

⚠️ Observación de performance / estilo, no defect funcional.

Justificación: ⚠️ No hay regla específica en `docs/` que lo prohíba — observación de pulcritud.

---

## HALLAZGO [C20] — `criteria.categories` (Set) vs `criteria.locations`/`criteria.genders`/etc (List): inconsistencia de tipo en `CatalogCriteria` API

Severidad: BAJA
Archivo: `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java:88-101`

Código actual:
```java
public List<Location>              getLocations()       { return locations; }
public Map<Category, Set<Size>>    getCategoryFilters() { return categoryFilters; }
public List<Gender>                getGenders()         { return genders; }
public List<Condition>             getConditions()      { return conditions; }
public List<Currency>              getCurrencies()      { return currencies; }
...
public Set<Category> getCategories() {
    return categoryFilters.keySet();
}
```

Problema: las locations / genders / conditions / currencies son `List<>`; las categorías se exponen como `Set<>`. Internamente la categoría vive como `keySet` de un `LinkedHashMap`, por lo que `Set` preserva orden de inserción — la inconsistencia es solo de tipo declarado. En JSP, `.contains()` funciona tanto en `List` como en `Set`, por lo que no rompe nada. Sin embargo, la inconsistencia confunde y obliga al usuario del API a recordar qué endpoint devuelve qué.

⚠️ Observación de API design, no defect.

Justificación: ⚠️ No hay docs específico que mande uniformar, pero `docs/guidelines.md` §"Naming conventions" insta a "Pick one ... and stick to it" — aplica análogamente a tipos de colecciones por consistencia.

---

## HALLAZGO [C21] — `CatalogController` mezcla idiomas en logs / comentarios — no aplica directamente porque no hay logs en este controller

Severidad: N/A

Verificación: `CatalogController.java` no tiene `LOGGER` ni declarado. Para un endpoint público de lectura, esto está bien (`docs/logging.md` §"When to add a logger" — "Pure read methods generally do not need logs unless they implement non-trivial logic"). El catalog es read-only, sin business decision interesante → no necesita logs. ✅

Justificación:
- `docs/logging.md` §"When to add a logger" — "Pure read methods (`findById`, `getX`, etc.) generally do not need logs unless they implement non-trivial logic worth tracing."
- ✅ Sin findings.

---

## HALLAZGO [C22] — `catalog.jsp:78, 105, 116, 127` hace `<spring:message code="enum.category.${categoryOpt.slug}" var="catText" text="${categoryOpt.displayName}"/>` — la propia enum ya tiene `getDisplayName()`, lo cual duplica el contrato

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:78, 105, 116, 127`

Código actual:
```jsp
<spring:message code="enum.category.${categoryOpt.slug}" var="catText" text="${categoryOpt.displayName}"/>
<paw:filter-checkbox text="${catText}" .../>
```

⚠️ Observación: el patrón es correcto y consistente con `docs/views-and-jsp.md` (i18n via `<spring:message>`, fallback a `displayName`). El `text="..."` provee fallback si la clave i18n no existe. **No es un defect**.

Justificación:
- `docs/views-and-jsp.md` §"i18n — `<spring:message>`" — "el texto visible debe vivir en `messages*.properties`." ✅ Cumplido.

---

## HALLAZGO [C23] — `<c:url var="catalogUrl" value="/catalog"/>` se declara dentro del `<div class="row g-4 align-items-start">` pero también más abajo se requiere para `paw:search-bar action="${catalogUrl}"` — ámbito de variable

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:32, 144, 216`

Código actual:
```jsp
<div class="row g-4 align-items-start">
    <div class="col-12 col-lg-3">
        <c:url var="catalogUrl" value="/catalog"/>      <!-- línea 32 -->
        <form ...>
...
    <div class="col-12 col-lg-9">
        ...
        <paw:search-bar action="${catalogUrl}" ... />   <!-- línea 144 — usa catalogUrl declarada arriba -->
...
        <c:url var="catalogPaginationBase" value="/catalog"/>   <!-- línea 216 — REDECLARADA -->
```

Problema: `catalogUrl` y `catalogPaginationBase` son la misma URL `/catalog`, declaradas en momentos distintos. La segunda `<c:url>` (línea 216) repite la misma resolución. Funciona, pero es duplicación.

Fix propuesto: declarar `<c:url var="catalogUrl" value="/catalog"/>` una sola vez al inicio del scope (fuera del `row`), y reusar.

⚠️ Observación de DRY, no defect.

Justificación: ⚠️ Sin regla específica; observación de mantenibilidad.

---

## HALLAZGO [C24] — `search-bar.tag:7-8` declara los attributes con `required="false"` pero usa `${empty action ? defaultCatalogUrl : action}` (línea 11) — correcto

Severidad: N/A
Archivo: `webapp/src/main/webapp/WEB-INF/tags/search-bar.tag:7-15`

Verificación: la tag acepta `action` y `searchValue` como opcionales y aplica defaults. Patrón sólido. ✅

Justificación:
- `docs/views-and-jsp.md` §"Custom tag files" — el patrón es canónico. ✅

---

## HALLAZGO [C25] — `pagination.tag:9` declara `baseUrl` como `required="true"`, pero el contrato no documenta que debe terminar con `?<queryString>` (problema relacionado a C5)

Severidad: BAJA
Archivo: `webapp/src/main/webapp/WEB-INF/tags/pagination.tag:9`

Código actual:
```jsp
<%@ attribute name="baseUrl" required="true" type="java.lang.String" %>
```

Problema: contrato implícito (debe contener `?` y al menos 0+ parámetros, porque el tag concatena `&amp;page=`). Si alguien usa `baseUrl="/foo"` sin querystring, los links son inválidos.

Fix propuesto: ver C5. Documentar el contrato en un comentario, o (mejor) refactorizar la tag para aceptar params como `Map` y construir la URL con `<c:url>`.

Justificación:
- `docs/views-and-jsp.md` §"`<c:url>` con parámetros" — el patrón canónico para preservar querystring + agregar params es `<c:url>` con múltiples `<c:param>`.

---

## HALLAZGO [C26] — `ProductServiceImpl.searchCatalog` reconstruye un `CatalogCriteria` con sus mismos campos en lugar de mutar — verificación de patrón inmutable

Severidad: N/A
Archivo: `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:416-444`

Verificación: `CatalogCriteria` es inmutable (todos los campos `final`, copias defensivas en el ctor). El service crea uno nuevo con valores normalizados. ✅ Buen patrón.

Justificación:
- `docs/guidelines.md` §"Modelos del dominio mutables / con setters" — "Los modelos viven en `models` con constructor-only. Sin setters. Si una operación cambia el modelo, devuelve uno nuevo." ✅

---

## HALLAZGO [C27] — Verificación de carga de "logged user" en catalog: usa `@ModelAttribute("loggedUser")` correctamente, no `SecurityContextHolder`

Severidad: N/A
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:96`

Código actual:
```java
@ModelAttribute("loggedUser") final User loggedUser
```

✅ Sigue el patrón canónico de `docs/security.md`. No usa `SecurityContextHolder` ni `@AuthenticationPrincipal`.

Justificación:
- `docs/security.md` §"Accessing the logged-in user from controllers" — "Convention: use `@ModelAttribute(\"loggedUser\") final User loggedUser`."  ✅

---

## HALLAZGO [C28] — Tests de catálogo: hay 22 tests `testFindByCriteria*` en `ProductJpaDaoTest` y 4 tests `testSearchCatalog*` en `ProductServiceImplTest` — cobertura amplia

Severidad: N/A
Archivo: `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java:471-770+`
Archivo: `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java:645-740+`

Verificación: cobertura existe para los happy paths (no filtros, filtros por location/gender/condition/currency/category/size, búsqueda case-insensitive, espacios circundantes, paginación). ✅

Justificación:
- `docs/testing.md` §"Cátedra directives — testing checklist" — "Hay que tener tests unitarios en services y DAOs. Cobertura suficiente en los tests complejos." ✅ Cumplido para este slice.

---

## HALLAZGO [C29] — `criteria.locations.contains(locationOpt)` y similares en JSP — verificación de equals/hashCode en enums

Severidad: N/A
Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:72, 83, 110, 121, 132`

Verificación: las enums (`Location`, `Category`, `Gender`, `Condition`, `Currency`, `Size`) heredan `equals` de `java.lang.Enum` (identity-based, pero correcto por singleton). `.contains()` en `List<Location>` funciona correctamente. ✅

Justificación:
- `docs/testing.md` §"`assertEquals` on domain objects requires `equals()`" — para enums el contrato lo provee `Enum`. ✅

---

# RESUMEN CATALOG

Total: 29 entradas (0 CRÍTICOS, 1 ALTO real + 1 ALTO observacional, 2 MEDIOS, 12 BAJOS, 11 observaciones / verificaciones positivas)

Concretas con severidad accionable:

- **ALTA (1)**: C4 — `appendParam` no URL-encodea el query del usuario, corrompe pagination state.
- **MEDIA (2)**: C3 — no clamping de `page > totalPages`. C5 — `pagination.tag` asume baseUrl con `?`.
- **BAJA (10 accionables)**: C1, C2, C6 (doc), C7 (estilo), C8, C9, C10, C12, C19, C23, C25.
- **N/A verificaciones (11)**: C13, C14, C15, C16, C17, C18, C21, C22, C24, C26, C27, C28, C29.

Observaciones (⚠️): C6, C7, C11, C13, C14, C15, C18, C19, C20, C23.

Archivos limpios (sin findings accionables):
- `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/PriceService.java`
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java`
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PriceDao.java`
- `services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java` (slice lectura)
- `persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJpaDao.java`
- `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java` (observación menor C20)
- `models/src/main/java/ar/edu/itba/paw/models/Page.java`
- `models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java`
- `models/src/main/java/ar/edu/itba/paw/models/enums/OrderDirection.java`
- `webapp/src/main/webapp/WEB-INF/tags/filter-panel.tag`
- `webapp/src/main/webapp/WEB-INF/tags/filter-section.tag`
- `webapp/src/main/webapp/WEB-INF/tags/filter-checkbox.tag`
- `webapp/src/main/webapp/WEB-INF/tags/search-bar.tag`
- `webapp/src/main/webapp/WEB-INF/tags/location-card.tag` (excepto comentarios — ver C10)
- `webapp/src/main/webapp/css/catalog.css`
- `webapp/src/main/webapp/css/landing.css`
- `webapp/src/main/webapp/css/filters.css`
- `webapp/src/main/webapp/css/search-bar.css`
- `webapp/src/main/webapp/css/pagination.css`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java` (no relevante para catalog)
- `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java` (slice lectura)
- `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java` (slice lectura)

Archivos con issues (accionables):
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java` (C3, C4, C6)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java` (C1)
- `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp` (C5, C7, C19, C23)
- `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp` (C8, C9, C10)
- `webapp/src/main/webapp/WEB-INF/tags/pagination.tag` (C5, C25)
- `webapp/src/main/webapp/WEB-INF/tags/product-card.tag` (C11, C12) — uso en catálogo
- `webapp/src/main/webapp/WEB-INF/tags/location-card.tag` (C10 — comentarios)
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java` (C2 — borrar)
- `persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java` (C2 — borrar)

Archivos con observaciones (⚠️):
- `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java` (C3 origen del clamp)
- `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java` (C20)

---

## FOCO ESPECIAL DE CATALOG — VEREDICTOS

| Regla | Estado |
|---|---|
| Filtrado por `ProductStatus.ACTIVE` en queries de catálogo | ✅ Cumplido (`ProductJpaDao.findByCriteria` línea 247) |
| N+1 queries | ✅ No detectado — patrón 1+1 (count + ids + load) |
| 3 forms con hidden fields | ✅ Implementado en `catalog.jsp` — search-bar form preserva filters como hidden inputs, filter form preserva search como hidden, paginación preserva todo via `filterQueryString` |
| Clampeo de páginas fuera de rango | ⚠️ Solo clampea hacia abajo (page<1→1). No clampea hacia arriba (page>totalPages). Empty results pero sin 500. **MEDIO** (C3) |
| Validación manual de query params en GET | ✅ `parseSlugs` ignora slugs inválidos (C6) |
| `LIKE` con escape de `%` y `_` | ✅ `ProductJpaDao` línea 266-273 |
| XSS en outputs (`<c:out>`, etc.) | ✅ Todo escapado (`<c:out>`, `fn:escapeXml`, `<c:param>`). Consistencia menor (C7) |
| `<c:url>` en todos los `href/src/action` | ⚠️ Mayormente cumplido. Algunos `<c:url value="/catalog?location=bariloche"/>` con querystring inline en `landing.jsp` (C8, C9) |
| Lógica de negocio en JSP / JS | ✅ No detectada. JS solo auto-submits — no decide lógica. UI transformation menor (C12) |
| Filtros como query params, no path | ✅ Cumplido — `?location=BARILOCHE` |
| Paginación SIEMPRE en URL | ✅ Cumplido — URL contiene `?page=N` |
| Múltiples paginaciones comparten `page` | N/A — catalog tiene una sola lista paginada |
| URL-encoding de input de usuario en querystring | ❌ **ALTA** (C4) — `appendParam` no encodea, query del usuario rompe pagination URL |
