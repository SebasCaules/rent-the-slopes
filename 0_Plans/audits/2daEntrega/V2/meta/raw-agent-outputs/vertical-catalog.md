# Vertical CATALOG — Raw audit output

Branch `main` · commit `38f6d5f` · feature **CATALOG** (catálogo público, landing, búsqueda, filtros, paginación, vista detalle pública).

Restricciones aplicadas: NO se reporta CSRF disabled · NO se leyó `webapp/src/main/resources/application.properties`.

---

## RESUMEN

| # | Sev | Prefix | Hallazgo (resumen 1 línea) | Archivo |
|---|---|---|---|---|
| 1 | ALTA | V | Pagination no clamp a `totalPages`: `page=999` muestra página vacía en lugar de redirigir a `totalPages` | `webapp/.../CatalogController.java:99,124` + `services/.../ProductServiceImpl.java:470-472` |
| 2 | ALTA | C | N+1 en controller: `resolveLocationSlugs` invoca `locationService.findBySlug` una vez por slug en loop | `webapp/.../CatalogController.java:145-153` |
| 3 | MEDIA | T | Magic numbers: `FEATURED_IDS = {1L, 2L, 3L, 4L}` hardcodeados como IDs DB en service | `services/.../LocationServiceImpl.java:104-105` |
| 4 | MEDIA | V | `page=abc` → `MethodArgumentTypeMismatchException` → 404, debería fallback a page=1 (clamp) | `webapp/.../CatalogController.java:99` |
| 5 | MEDIA | T | `LocationServiceImpl.findFeatured` filtra colección entera en Java en lugar de SQL `WHERE id IN (...)` | `services/.../LocationServiceImpl.java:115-119` |
| 6 | MEDIA | V | `query` sin URL-encoding al armar `filterQueryString` — un `&` o `=` en la búsqueda rompe la query string de paginación | `webapp/.../CatalogController.java:207, 218-220` |
| 7 | MEDIA | V | Texto hardcodeado en `alt` de fallback de imagen ("Imagen del producto:") — debe ir por `<spring:message>` | `webapp/.../tags/product-card.tag:70` |
| 8 | MEDIA | V | CSS inline en JSP vía JS (`iconBg.style.background = '#fef3c7'`, `iconEl.style.color`, `iconEl.style.fontSize`) — viola `docs/guidelines.md` "Do NOT write CSS inside JSP files" | `webapp/.../views/products/detail.jsp:530-533, 553-556` |
| 9 | MEDIA | V | Bloque comentado con strings en español hardcodeados ("productos disponibles", "Ver catálogo") | `webapp/.../tags/location-card.tag:32-46` |
| 10 | MEDIA | V | Landing.jsp: `c:choose` por `loc.slug == 'bariloche' / 'san-martin' / 'mendoza' / 'ushuaia'` — magic strings duplicados en JSP | `webapp/.../views/landing/landing.jsp:48-64` |
| 11 | BAJA | V | `h1` tag recibe `color="#ffffff"` literal — termina como class `text-color-#ffffff` (no rompe nada pero es un hack vs design tokens) | `webapp/.../views/landing/landing.jsp:32` |
| 12 | BAJA | T | Constructores duplicados en `CatalogCriteria` (3 sobrecargas), redundancia en `searchCatalog` que reconstruye el mismo objeto | `models/.../CatalogCriteria.java:33-69` + `services/.../ProductServiceImpl.java:431-436` |
| 13 | BAJA | V | `<paw:button onclick="history.back(); return false;">` — JS inline (acoplamiento) en lugar de form/link | `webapp/.../views/location/requestLocation.jsp:78` |
| 14 | OBS ⚠️ | T | `criteria.getPageSize()` hardcodea constante `CatalogCriteria.PAGE_SIZE = 12` — debería externalizarse o configurarse | `models/.../CatalogCriteria.java:20` |
| 15 | OBS ⚠️ | T | El comentario "Ownership intentionally NOT checked" en `adminForce*` no afecta CATALOG pero está en `ProductServiceImpl` que sí lo afecta — no se reporta como hallazgo de catalog | `services/.../ProductServiceImpl.java:286-336` |

Severidades: **0 críticas**, **2 altas**, **8 medias**, **3 bajas**, **2 observaciones**.

Bien hechos (no son hallazgos, son aspectos a destacar):
- `ProductJpaDao.buildWhereClause` (línea 271-278): `LIKE` con `replace("\\","\\\\").replace("%","\\%").replace("_","\\_")` y `ESCAPE '\\'`. Bien.
- `ProductJpaDao.buildWhereClause` (línea 251-252): `WHERE p.status = ?` con `ProductStatus.ACTIVE.name()`. Catálogo filtra solo activos. Bien.
- Filtros inválidos → ignorados (parseSlugs descarta lo que no matchea). Bien.
- Query vacía → `normalizeQuery` devuelve `null` y la cláusula no se agrega. Bien.
- Pagination con LIMIT/OFFSET vía JPA `setFirstResult/setMaxResults`. Bien.
- Patrón "IDs primero, full entity después" en `findByCriteria` + `loadProducts` — evita N+1. Bien.
- 3 forms separados (filter + search-bar + pagination links) que se preservan vía hidden inputs y query string. Bien.
- `<c:out>` aplicado en todos los lugares donde se muestra texto de usuario (title, location.name, brand, description). Bien.
- `<c:url>` aplicado en todos los hrefs/srcs. Bien.
- `<sec:authorize>` usado correctamente para gates por rol/URL. Bien.
- No hay scriptlets en JSPs de catalog/landing.
- No hay `!important` en JSPs.
- `@PathVariable("id")` siempre con nombre explícito.

---

## HALLAZGOS DETALLADOS

---

### #1 — ALTA — V — `CatalogController.catalog` no clampea `page` a `totalPages`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:99,124` + `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:470-472`

**Detalle:**
- `CatalogController` línea 99: `@RequestParam(value = "page", defaultValue = "1") final int pageNumber`.
- `ProductServiceImpl.normalizePageNumber` (línea 470-472) sólo corrige hacia abajo: `return pageNumber >= 1 ? pageNumber : 1;`.
- No hay clamp contra `totalPages`. Si el usuario navega a `/catalog?page=999` con sólo 3 páginas, `findByCriteria` aplica `OFFSET (999-1)*12 = 11976` y devuelve `content = []`. La vista renderiza el **empty state** ("publica el tuyo") aunque haya productos en el catálogo.

**Por qué importa:**
`docs/pagination-and-search.md`, "Query parameter validation (GET)":
> Page out of range → clamp to nearest valid page (1 or `totalPages`).
> ...
> `pag=999 shows page 7 with empty results instead of clamping or redirecting to 1.`

`docs/anti-patterns.md` ("pagination — anti-patterns flagged"): `pag=999 shows page 7 with empty results instead of clamping or redirecting to 1` está listado como anti-patrón explícito.

**Fix:**
Después de `productService.searchCatalog(criteria)`, leer `resultPage.getTotalPages()` y si `pageNumber > totalPages`, re-ejecutar con `pageNumber = totalPages` (o `redirect:` con la página correcta). Alternativamente: clampear en el service.

---

### #2 — ALTA — C — N+1 al resolver location slugs

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:145-153`

**Detalle:**
```java
private List<Location> resolveLocationSlugs(final List<String> slugs) {
    if (slugs == null || slugs.isEmpty()) return Collections.emptyList();
    final List<Location> result = new ArrayList<>();
    for (final String slug : slugs) {
        if (slug == null || slug.isBlank()) continue;
        locationService.findBySlug(slug).ifPresent(result::add);   // ← 1 query por slug
    }
    return result;
}
```
Si el usuario selecciona 4 locations (`?location=bariloche&location=mendoza&location=ushuaia&location=san-martin`), se ejecutan **4 SELECTs** secuenciales contra `locations`. Patrón N+1 clásico en controller.

**Por qué importa:**
`docs/anti-patterns.md`: **"N+1 queries / JOINs en Java"** está marcado como **error conceptual grave**:
> Iterar `productIds.stream().map(id -> dao.findById(id))` en un loop, o pedir 1000 registros y filtrar en memoria. Resolver en una única consulta SQL con `JOIN` o `WHERE id IN (...)`.

`docs/guidelines.md` (Data Access & Performance):
> Avoid N+1 query patterns. Do not: fetch entities in a loop calling the DAO multiple times. Prefer: fetching all required data in a single query.

Además el patrón está en el **controller**, lo que también viola layering (`docs/domain-and-layering.md` — controllers deben "elegir la vista, llamar al service" y nada más; orquestar agregaciones es trabajo del service).

**Fix:**
Agregar `LocationService.findBySlugs(Collection<String> slugs)` que hace `WHERE slug IN (...)` y devuelve `List<Location>` filtrando los ausentes. Controller queda con una sola línea: `locationService.findBySlugs(locationSlugs)`.

---

### #3 — MEDIA — T — Magic numbers: `FEATURED_IDS` hardcodeados como IDs de DB

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:104-105`

**Detalle:**
```java
private static final java.util.Set<Long> FEATURED_IDS = new java.util.HashSet<>(
        java.util.Arrays.asList(1L, 2L, 3L, 4L));
```
- IDs hardcodeados como literales (`1L, 2L, 3L, 4L`) acoplan el service a un orden de inserción concreto de `populator.sql` / Flyway.
- Si se borra o renumera una location, "featured" se rompe silenciosamente (filtra por IDs que pueden no existir → lista vacía en la landing).

**Por qué importa:**
`docs/guidelines.md` (Magic Strings & Magic Numbers):
> Use enums (`Location`, `Category`, `Currency`, ...) for controlled vocabularies and `private static final` constants for everything else.
> Days of the week as `String[]`, `orderBy = "price_asc"`, MIME types as literals → use enums or constants declared in the right place.

`docs/anti-patterns.md`: "Magic strings/numbers — usar enums o constantes con `private static final` declarado en el lugar correcto (no replicado por DAO/controller/JSP)".

Acá hay constante, pero está acoplada a IDs primarios de la DB, lo cual es una variante del antipatrón: un cambio de DB rompe el code.

**Fix:**
Añadir columna `featured BOOLEAN` (o `priority INT`) a `locations` y consultar `WHERE featured = TRUE AND status = 'ACTIVE'`. Alternativamente, mover a un `application.properties` con `app.featured-location-slugs=bariloche,san-martin,mendoza,ushuaia`. Ambas opciones desacoplan del orden de inserción.

---

### #4 — MEDIA — V — Type mismatch en `page` devuelve 404 en vez de clamp

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:99`

**Detalle:**
- `page` viene como `int` primitivo: `@RequestParam(value = "page", defaultValue = "1") final int pageNumber`.
- `/catalog?page=abc` → Spring lanza `MethodArgumentTypeMismatchException` → mapeado por `GlobalExceptionHandler.handleTypeMismatch` a `error/404`.

**Por qué importa:**
`docs/pagination-and-search.md`:
> - Page out of range → clamp to nearest valid page (1 or totalPages).
> - **Page negative or non-numeric → fall back to page 1 (do not 500).**
> - Filter value not in the enum → ignore the filter (do not 500).
> - Empty / missing query → treat as no search.

Returning 404 técnicamente "no es 500", pero el comportamiento esperado es "fall back to page 1" — un usuario con un link viejo o copy-pasted no debería ver una pantalla de error 404 por una mala query, debería ver la página 1 del catálogo.

**Fix:**
Cambiar el tipo a `String page` y parsear manualmente (`Integer.parseInt` envuelto en try/catch → 1 en caso de error). O hacer un handler específico de `MethodArgumentTypeMismatchException` solo para el endpoint `/catalog` que redireccione a `/catalog` sin el param malformado.

---

### #5 — MEDIA — T — `LocationServiceImpl.findFeatured` filtra en Java en vez de en SQL

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:115-119`

**Detalle:**
```java
public List<Location> findFeatured() {
    return locationDao.findByStatus(LocationStatus.ACTIVE).stream()
            .filter(l -> FEATURED_IDS.contains(l.getId()))   // ← filter en memoria
            .collect(Collectors.toList());
}
```
Trae **todas** las locations activas (potencialmente cientos si el equipo aprueba muchas) y filtra 4 en Java. Antipatrón.

**Por qué importa:**
`docs/anti-patterns.md`, "Listing all 1000 records and filtering in Java instead of in SQL":
> N+1 queries / JOINs en Java — Iterar `productIds.stream().map(id -> dao.findById(id))` en un loop, **o pedir 1000 registros y filtrar en memoria**. Resolver en una única consulta SQL.

Hoy con pocas locations es invisible, mañana con 50 ó 200 (las locations son DB-driven, los usuarios pueden requestear nuevas) escala mal.

**Fix:**
- Si se mantiene `FEATURED_IDS` constantes: `locationDao.findByIdsAndStatus(FEATURED_IDS, LocationStatus.ACTIVE)`.
- Mejor: agregar `featured BOOLEAN` a la tabla (ver Hallazgo #3) y `locationDao.findFeaturedActive()`.

---

### #6 — MEDIA — V — `query` no URL-encoded en `filterQueryString` rompe paginación si contiene `&`, `=`, `+`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:207, 218-220`

**Detalle:**
```java
private void appendParam(final StringBuilder sb, final String name, final String value) {
    if (sb.length() > 0) sb.append('&');
    sb.append(name).append('=').append(value);   // ← sin URLEncoder.encode
}
```
- Si la búsqueda es `"Tom & Jerry"`, el query string queda `search=Tom & Jerry` → al hacer click en la página 2, el navegador interpreta el `&` como separador de params y termina con `search=Tom ` (truncado).
- Lo mismo ocurre con `=` (`search=size=L` se rompe) y con caracteres no-ASCII (acentos).

**Por qué importa:**
- No es XSS porque la pagination tag hace `fn:escapeXml(baseUrl)`. Pero **funcionalmente** la paginación pierde el filtro de búsqueda cuando contiene caracteres especiales.
- `docs/pagination-and-search.md`, sección "State rules": "Changes the page → Keep filters and search". El filtro se rompe silenciosamente.

**Fix:**
Usar `UriComponentsBuilder` o `URLEncoder.encode(value, StandardCharsets.UTF_8)` en `appendParam`. Idealmente armar el query string vía `c:url + c:param` también en pagination (que sí encodea).

---

### #7 — MEDIA — V — Texto hardcodeado en `alt` del fallback de imagen del product-card

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/product-card.tag:70`

**Detalle:**
```jsp
<c:otherwise>
    <c:url var="placeholderUrl" value="/assets/images/product-placeholder.jpg"/>
    <img class="product-card__image product-card__image--active"
         src="${placeholderUrl}"
         alt="Imagen del producto: ${fn:escapeXml(resolvedTitle)}" />   <%-- ← "Imagen del producto:" hardcodeado --%>
</c:otherwise>
```
La rama "con imágenes" (línea 63) usa `<spring:message code='productCard.imageAlt' arguments='...'/>`. La rama fallback (línea 70) escribe "Imagen del producto:" en español inline.

**Por qué importa:**
`docs/views-and-jsp.md`, regla absoluta 4:
> **NUNCA** hardcodear textos visibles al usuario — siempre `<spring:message>`.

Y específicamente:
> NO internacionalizar a medias: símbolos de moneda, atributos `alt` de imágenes, `title` y `aria-label` también requieren clave de mensaje.

Usuario con locale `en` ve "Imagen del producto:" en español.

**Fix:**
Reutilizar la misma key `productCard.imageAlt`:
```jsp
alt="<spring:message code='productCard.imageAlt' arguments='${fn:escapeXml(resolvedTitle)}'/>" />
```

---

### #8 — MEDIA — V — CSS inline en JSP (vía JS) en detail.jsp

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:530-533, 553-556`

**Detalle:**
```javascript
iconBg.style.background = '#fef3c7';      // pause
iconEl.className        = 'bi bi-pause-circle';
iconEl.style.color      = '#d97706';
iconEl.style.fontSize   = '2.5rem';
// ...
iconBg.style.background = '#fee2e2';      // delete
iconEl.className        = 'bi bi-trash';
iconEl.style.color      = '#dc2626';
iconEl.style.fontSize   = '2.5rem';
```
Valores HEX hardcodeados aplicados en runtime desde JS inline embebido en la JSP.

**Por qué importa:**
`docs/guidelines.md` (CSS Guidelines):
> ### Do NOT write CSS inside JSP files
> - Do not include `<style>` tags or inline CSS inside JSPs.
> - All styles must live in dedicated CSS files (e.g., `/css/components.css`, `/css/colors.css`).

Aunque acá es JS-driven, el resultado en el DOM es `style="..."` aplicado por JS — efecto idéntico a un `style="background:#fef3c7"` inline, con los mismos problemas:
1. HEX raw acoplado al markup → imposible de cambiar desde dark mode / themes.
2. Magic numbers para colores → `docs/anti-patterns.md` "magic strings/numbers".
3. Acoplado a `iconEl.className` puesto en JS — la combinación class+inline-style debería vivir en `.confirm-modal--pause-icon { ... }`, `.confirm-modal--delete-icon { ... }`.

**Fix:**
Definir clases `.confirm-modal-icon--pause` y `.confirm-modal-icon--delete` en `/css/components.css` con `background`, `color`, `font-size`. En el JS, sólo togglear la clase: `iconEl.classList.add('confirm-modal-icon--pause')`.

---

### #9 — MEDIA — V — Bloque grande comentado en location-card.tag con strings hardcodeados

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/location-card.tag:32-46`

**Detalle:**
14 líneas de markup comentado con strings en español hardcodeados ("productos disponibles", "Ver catálogo"). Un bloque más pequeño comentado en `landing.jsp:71`.

**Por qué importa:**
`docs/anti-patterns.md`:
> Pushear archivos de IDE / configs vacíos / artifacts ... **tests comentados**. Limpiar el `.gitignore` y revisar antes de cada commit.

Aplicable también a markup comentado: ensucia el archivo, confunde a quien lo lee. La pieza activa ("Ver catálogo") ya está implementada como `<paw:button text="${viewCatalogText}" .../>` con i18n correcta.

**Fix:**
Borrar los bloques `<%-- ... --%>`.

---

### #10 — MEDIA — V — Magic strings `'bariloche' / 'san-martin' / ...` en landing.jsp

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp:48-64`

**Detalle:**
```jsp
<c:choose>
    <c:when test="${loc.slug == 'bariloche'}">
        <c:url var="locImgUrl" value="/assets/images/locations/bariloche.jpg"/>
    </c:when>
    <c:when test="${loc.slug == 'san-martin'}">
        <c:url var="locImgUrl" value="/assets/images/locations/san-martin.jpg"/>
    </c:when>
    <c:when test="${loc.slug == 'mendoza'}">
        <c:url var="locImgUrl" value="/assets/images/locations/mendoza.png"/>
    </c:when>
    <c:when test="${loc.slug == 'ushuaia'}">
        <c:url var="locImgUrl" value="/assets/images/locations/ushuaia.jpg"/>
    </c:when>
    <c:otherwise>
        <c:set var="locImgUrl" value="${defaultLocImg}"/>
    </c:otherwise>
</c:choose>
```
- 4 magic strings de slugs duplicados entre código Java (`FEATURED_IDS`) y JSP.
- Si el admin aprueba una location nueva ("chapelco") la landing nunca muestra su imagen — siempre usa el default.

**Por qué importa:**
`docs/views-and-jsp.md`, regla absoluta 6:
> **NUNCA** poner lógica de negocio en JSP (filtrar, ordenar, deduplicar, decidir precios, resolver fallback, etc.). Ver `docs/domain-and-layering.md`.

`docs/domain-and-layering.md` (Views & JSP):
> They must NOT: ... apply fallback rules; infer business decisions from raw data.
> All such logic must be resolved in the service layer before reaching the view.

Decidir qué imagen va con qué slug es "fallback rule" + magic strings.

**Fix:**
- Opción 1: agregar `imageUrl` (o `imageSlug`) como campo de `Location`, poblar en `populator.sql` / Flyway, exponer en el DTO.
- Opción 2: convención: `/assets/images/locations/${loc.slug}.jpg` — si el archivo no existe, fallback a default. JSP queda con una sola línea.
- Opción 3: mover el switch a un service / DTO computado y pasarlo directo al JSP.

---

### #11 — BAJA — V — `<paw:h1 color="#ffffff" />` literal en lugar de design token

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp:32`

**Detalle:**
```jsp
<paw:h1 text="${heroTitle}" color="#ffffff" cssClass="publish-hero__title mb-2" />
```
- `paw:h1` arma la clase como `text-color-${color}` (h1.tag línea 13). Acá renderiza `class="... text-color-#ffffff ..."` — una clase con `#` no es CSS válido y no aplica estilo.
- Funciona "por accidente" porque el design system usa `text-color-slate-400`, `text-color-cyan-100`, etc. (slugs de tokens). `#ffffff` no es slug.

**Por qué importa:**
- Cosmético. No rompe nada — la regla CSS simplemente no matchea y el color cae al default.
- Mezcla literal HEX con design tokens → inconsistente.

**Fix:**
Definir un token `white` en colors.css y usar `color="white"`, o simplemente quitar el atributo (que el CSS del hero defina el color en `.publish-hero__title` / `.text-color-white` por contexto).

---

### #12 — BAJA — T — `CatalogCriteria` con 3 constructores sobrecargados y reconstrucción redundante en `searchCatalog`

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java:33-69` + `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:431-436`

**Detalle:**
- `CatalogCriteria` tiene 3 constructores que se llaman entre sí (cadena de this(...)). Cada uno se cubre con diferentes valores de defaults.
- `ProductServiceImpl.searchCatalog` recibe un `CatalogCriteria raw` y construye un `CatalogCriteria normalized` con casi los mismos campos sólo para cambiar `pageNumber` y `query` (clamp+trim).

**Por qué importa:**
- No es bug. Es smell: el constructor sobrecargado proliferó porque `pageSize` aparece a veces y a veces no.
- `ProductServiceImpl.normalizePageNumber` y `normalizeQuery` son trivialmente combinables con un constructor "normalize" o un setter (pero el modelo es inmutable, así que mejor un builder o un único constructor con todos los campos).

**Fix:**
- Quedarse con un único constructor canónico (`Builder` pattern) o con dos: el público (sin `pageSize`, default `12`) y el de test (con `pageSize` explícito).
- En `searchCatalog`, mover `normalizePageNumber`/`normalizeQuery` al constructor de `CatalogCriteria` (auto-normalizado en el modelo) y eliminar el `new CatalogCriteria(...)` redundante.

---

### #13 — BAJA — V — JS inline `history.back()` como acción de cancelación

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/location/requestLocation.jsp:78`

**Detalle:**
```jsp
<paw:button text="${btnCancel}" variant="outline" size="lg"
            cssClass="publish-actions__button publish-actions__button--secondary"
            onclick="history.back(); return false;"/>
```
JS inline en lugar de `<a href="${cancelUrl}">`. Si el usuario llega vía link directo (no navegando), `history.back()` los saca de la app (a Google, etc.).

**Por qué importa:**
- Estilo: `docs/views-and-jsp.md` recomienda evitar JS inline.
- UX: comportamiento dependiente de la `history` del navegador.

**Fix:**
Reemplazar por un `<a>` que apunte a `/catalog` (o a la página anterior conocida) usando `<c:url>`.

---

### #14 — OBS ⚠️ — T — `CatalogCriteria.PAGE_SIZE = 12` hardcodeado en el modelo

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java:20`

**Detalle:**
```java
public static final int PAGE_SIZE = 12;
```
- El page size del catálogo público vive en `models/`. Eso obliga a hacer `import ar.edu.itba.paw.models.CatalogCriteria` desde otros lugares para leer el valor.
- `MY_LISTINGS_PAGE_SIZE = 12` y `ADMIN_PRODUCTS_PAGE_SIZE = 12` están duplicados en `ProductServiceImpl.java:131,148`.

**Por qué importa:**
- `docs/anti-patterns.md`: "Magic numbers for page size hardcoded across DAOs / controllers / JSPs (use a `private static final int DEFAULT_PAGE_SIZE = ...` in the service or a `@Value`)."
- Aquí no hay magic number en cada sitio (está como constante), pero las tres constantes (`PAGE_SIZE`, `MY_LISTINGS_PAGE_SIZE`, `ADMIN_PRODUCTS_PAGE_SIZE`) coinciden todas en `12` y viven en archivos distintos.

**Fix:**
- Centralizar en un único lugar (ej. `services` con `@Value("${app.page-size.catalog:12}")`).
- O dejar uno solo `DEFAULT_PAGE_SIZE` si son los tres iguales y nunca van a diverger.

---

### #15 — OBS ⚠️ — T — `ProductServiceImpl.adminForce*` con comentario "ownership intentionally NOT checked"

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:286-336`

**Detalle:**
Métodos `adminForceDelete`, `adminForcePause`, `adminForceResume` documentan explícitamente que **no hacen ownership check**, confiando en que `WebAuthConfig` filtre las rutas `/admin/**` con `hasRole("ADMIN")`.

**Por qué se cita acá pero no se cuenta como hallazgo de CATALOG:**
- Estos métodos no son llamados desde la feature CATALOG. Sí pueden disparar desde `detail.jsp` (vista de detalle, parte admin-only) — pero esa es una vista que el público anónimo no ve.
- Se incluye como observación porque es **adyacente** a la feature: el detail.jsp incluye el dropdown de admin actions que llama estos endpoints. Si el corrector marca "ownership obligatorio en services" como rule (que está en `docs/security.md`), el comentario justifica la excepción correctamente. Sin embargo, sería más seguro tener un `assertAdmin(actorUserId)` chequeando el rol del actor en el service (defensa en profundidad).

**Fix (opcional):**
Agregar `userService.findById(actorUserId).filter(u -> u.hasRole(Role.ADMIN)).orElseThrow(ForbiddenException::new)` al principio de cada método admin. La pérdida de performance es mínima (un join) y elimina la dependencia transversal entre service y `WebAuthConfig`.

---

## CAPA POR CAPA — RESUMEN

### Controllers (S)
- `CatalogController` — bien estructurado, validación de slugs vía enums. **Pero**: N+1 en `resolveLocationSlugs` (#2), no clamp a totalPages (#1), type-mismatch returns 404 (#4), query no URL-encoded (#6).
- `LandingController` — minimal, OK. Indirectamente afectado por `LocationService.findFeatured` (#5).
- `ProductController` (vista detalle pública) — OK.
- `ProductControllerAdvice` — OK.
- `RequestLocationController` — OK, sigue PRG + `@Valid` + `BindingResult`.

### Services (L)
- `ProductServiceImpl.searchCatalog` — bien (clamp `pageNumber >= 1`, normalize query, evita N+1 con `findByProductIds`).
- `LocationServiceImpl` — `findFeatured` filtra en Java (#5), magic IDs hardcodeados (#3).

### DAO (A)
- `ProductJpaDao.findByCriteria` — bien: LIKE escapado (`replace("\\","\\\\").replace("%","\\%").replace("_","\\_")` + `ESCAPE '\\'`), filtra por `status = 'ACTIVE'`, paginación con `setFirstResult/setMaxResults`, no N+1.
- `PriceJpaDao.findEffectiveByProductIds` — bien.

### Models (M)
- `CatalogCriteria` — bien defensivo (copia inmutable). Pequeño smell de sobrecarga de constructores (#12).
- `Page<T>` — bien (totalPages defensivo con `totalCount == 0`).
- `Product` — bien (transient hidratados desde el service, no desde el DAO).

### Views (V)
- `catalog/catalog.jsp` — bien estructurada (3 forms separados, hidden inputs preservando estado, `<c:out>` everywhere, `<c:url>` everywhere, `<spring:message>` everywhere). Sin scriptlets.
- `landing/landing.jsp` — magic strings en `c:when` (#10).
- `products/detail.jsp` — CSS inline vía JS (#8).
- `tags/product-card.tag` — texto hardcodeado en alt fallback (#7).
- `tags/location-card.tag` — bloque comentado (#9).
- `tags/pagination.tag` — usa `fn:escapeXml(baseUrl)` correctamente.

### Tests (T)
- Fuera de scope vertical (no es parte de los archivos pedidos), pero recordatorio: `ProductServiceImpl.searchCatalog` tiene lógica de normalización (#12) que debería tener test unitario en `services/`.

### Bugs (B)
- No se detectaron bugs explotables.

### Críticos (C)
- N+1 en controller (#2) — único hallazgo con prefix C.

### Infra (I)
- `application.properties` excluido del scope por restricción.

---

## CHECKLIST DE DIRECTIVAS (resumen final)

- [x] LIKE con `replace(%/_)` y `ESCAPE`.
- [x] Catálogo filtra `status = 'ACTIVE'`.
- [x] Paginación con LIMIT/OFFSET.
- [x] Cero `${...}` crudo en HTML con datos de BD.
- [x] `<c:url>` en todos los href/src/action.
- [x] `<spring:message>` para textos (excepto #7 — alt hardcodeado).
- [x] `<sec:authorize>` para roles.
- [x] 3 forms separados (filter / search / pagination) compartiendo estado.
- [x] Cero business logic en JSP (excepto #10 — switch de imágenes en landing).
- [x] Sin scriptlets `<% %>`.
- [x] `@PathVariable("id")` con nombre explícito.
- [ ] Clamp de page out of range — **FALTA** (#1, #4).
- [ ] Cero N+1 — **FALTA** en controller (#2) y service (#5).
- [ ] Cero CSS en JSP — **FALTA** (#8).
- [ ] Cero magic strings — **FALTA** (#3, #10).
- [ ] Cero código comentado — **FALTA** (#9).
