# Vertical Audit — PROFILE-FAVS

**Slice:** profile management (`ProfileController`), favorites (`FavoritesController` + `FavoriteService` + `FavoriteJpaDao`), my-listings products listing (`MyListingsController` + `ProductService.findByProvider`).
**Branch:** `main` · **Commit:** `caafdf0` · **Repo:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10`.

Prefijos de hallazgos: **S**=seguridad · **L**=layering · **A**=anti-pattern · **M**=models · **V**=views · **T**=tests · **B**=bug · **C**=consistencia · **I**=i18n.

---

## CRÍTICAS

**Ninguna.**

Toda la superficie cubre las defensas mínimas:
- `<c:out>` aplicado a `loggedUser.name/surname/email/address/cbu` en `profile/index.jsp:128,131,170 (via fn:escapeXml),189,219,412` (XSS defense-in-depth · `docs/views-and-jsp.md` §XSS y `docs/correcciones-cohorte.md` §3.1 punto 3).
- `<c:url>` en todos los `action=`, hrefs e imágenes (`docs/views-and-jsp.md` §«`<c:url>` para todos los recursos»).
- `BindingResult` inmediatamente después de cada `@Valid` (`ProfileController.java:85-86, 99-100, 113-114, 127-128, 141-142, 155-156, 169-170` · `docs/forms-and-validation.md` §«Controller-side rules for forms» regla 1).
- PRG correcto: errores → re-render; éxito → `redirect:/profile` (`ProfileController.java:91-95, 119-123,...` · `docs/forms-and-validation.md` regla 3).
- Cero `SecurityContextHolder` en los 3 controllers (`docs/security.md` §«strict placement rule»).
- Cero `Mockito.verify`/`spy` en `FavoriteServiceImplTest`, `UserServiceImplTest` (parte profile) ni `FavoriteJpaDaoTest` (`docs/testing.md` §«Why no Mockito.verify»).
- Cero `@Transactional` en `UserJpaDao` / `FavoriteJpaDao` (`docs/architecture.md` §Transaction).
- Ownership en `FavoriteService.addFavorite` (`FavoriteServiceImpl.java:36-39`) cierra el ciclo "no favoritear propio" (`docs/security.md`).
- `LIKE` escaping en `UserJpaDao.searchPaginated` (línea 136) — no aplica directamente al slice de profile, pero es positivo.

---

## ALTAS

### A-01 — `FavoritesController.addFavorite`/`removeFavorite`: `@PathVariable` sin nombre explícito (reincidente B-06 V4)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:45, 56`
```java
public String addFavorite(@PathVariable final Long productId, ...)
public String removeFavorite(@PathVariable final Long productId, ...)
```
**Por qué:** depende de que el compilador preserve nombres de parámetro (`-parameters` o debug info no optimizado), fallback documentado por la cátedra como frágil. El resto del slice ya tiene la forma explícita correcta — esto queda como ÚNICA inconsistencia.
**Refs:**
- `docs/guidelines.md` §«`@PathVariable` / `@RequestParam` — name your parameters»: *"WRONG — relies on -parameters compilation flag … RIGHT: `@PathVariable("id") final Long id`"*.
- `docs/anti-patterns.md` §«`@PathVariable` sin nombre explícito» — grupo 7 castigado.
- `docs/correcciones-cohorte.md` §3.2: «`@PathVariable` sin nombre explícito — grupo 7».
**Reincidencia:** finding catalogado como B-06 V4 según la directiva del audit; reincide en TP2 = penalización doble (`docs/correcciones-cohorte.md` §intro).
**Fix:** `@PathVariable("productId") final Long productId`.

### A-02 — `User`: setters genéricos sin justificación (M-13 V4 incompleto)
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:332-338`
```java
// Kept setters — retained for callers outside the persistence-update path that the
// intention-revealing methods above do not model (e.g. service-test fixtures that build
// CBU-bearing User instances).
public void setCbu(final String cbu) { this.cbu = cbu; }
public void setEnabled(final boolean enabled) { this.enabled = enabled; }
public void setInvitedAsAdmin(final boolean invitedAsAdmin) { this.invitedAsAdmin = invitedAsAdmin; }
public void setRole(final UserRole role) { this.role = role; }
```
**Hallazgo doble:**
1. **`setRole` NO está justificado por el comentario** (habla solo de fixtures CBU) y **no tiene callers** en el código de producción ni tests (`grep -rn "\.setRole" webapp services persistence --include="*.java"` → 0 resultados). El único cambio de rol legítimo en la app pasa por `changeRole` (usado en `UserJpaDao.java:346`). `setRole` queda como mutación libre del rol = vector de escalamiento de privilegios si algún `@ModelAttribute` o binder accidentalmente lo expone. **Eliminar.**
2. **`setEnabled` y `setInvitedAsAdmin` tampoco tienen callers** en producción ni tests (`grep -rn "\.setEnabled\|\.setInvitedAsAdmin"` → 0 resultados). El cambio de `enabled` pasa por `deactivate()` / `reactivate()` (líneas 317/325). El cambio de `invitedAsAdmin` pasa por `acceptAdminInvite()` (línea 306). Son dead code que abren mutación libre de banderas de seguridad. **Eliminar.**
3. **`setCbu`** sí tiene un único caller en tests (`RentServiceImplTest.java:86, 327`) — está justificado pero idealmente se reemplaza por `User.builder().cbu(...)` para consistencia.
**Refs:**
- Directive del agente: *"post-M-13 quedaban solo 3 setters justificados: enabled/cbu/invitedAsAdmin. Reportar setters nuevos no justificados."* — `setRole` NO está en la lista justificada original, así que aplica como **finding M-13 V4 abierto** (reincidente).
- `docs/architecture.md` §«Coding Style» (Models): *"La mutación surface debe quedar en la capa de service; controllers y views no modifican entity state directly."* Setters libres son justamente "mutation surface" mal cerrada.
- `docs/correcciones-cohorte.md` §3.2: *"Modelos del dominio mutables / con setters … Sin setters."* (TP1 finding).
**Severidad ALTA:** porque `setRole` permite escalamiento silencioso del rol y `setEnabled` permite bypass del soft-lock — ambos son superficie de seguridad.

### A-03 — Lógica de prepoblación de form en `ProfileController.renderProfileView` (lógica de negocio en controller)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java:186-219`
```java
if (nameForm != null && nameForm.getName() == null) {
    nameForm.setName(loggedUser.getName());
}
...
if (availabilityForm != null && availabilityForm.isUntouched()) {
    availabilityForm.populateDefaultsFor(loggedUser.getAvailabilityFrom(), loggedUser.getAvailabilityTo());
}
...
final Set<PublishPrerequisite> missingPublish = userService.getMissingPublishPrerequisites(loggedUser);
mav.addObject("missingPublishAddress", missingPublish.contains(PublishPrerequisite.ADDRESS));
mav.addObject("missingPublishAvailability", missingPublish.contains(PublishPrerequisite.AVAILABILITY));
mav.addObject("missingPublishCbu", missingPublish.contains(PublishPrerequisite.CBU));
mav.addObject("publishIntent", publishIntent && !missingPublish.isEmpty());
```
**Por qué:**
- Decidir **cuándo** un form se prepobla con los datos del usuario y **qué defaults** se usan es **lógica de presentación que el controller orquesta a mano**. La parte específica de `availabilityForm.populateDefaultsFor(...)` ya está bien encapsulada en el form (línea 207). Pero los 5 `if (formX != null && formX.getY() == null) formX.setY(loggedUser.getY())` (líneas 197-211) deciden la regla "vacío → seed con el valor del usuario", que es una **convención repetida 5 veces inline en el controller**.
- Marcar `publishIntent` con `publishIntent && !missingPublish.isEmpty()` (línea 217) es **una regla de UX/negocio** ("solo activar el banner si efectivamente falta algo") que vive en el controller.
**Refs:**
- `docs/domain-and-layering.md` §Controllers: *"Controllers must only orchestrate the HTTP flow … Controllers must not contain business logic."*
- `docs/correcciones-cohorte.md` §2.1 «Lógica de negocio en controllers (error conceptual grave)» — casos nominales del TP1 incluyen `CatalogController.parseCategoryFilters` con un patrón análogo de "preprocesar y armar el modelo en el controller".
**Severidad ALTA:** porque es exactamente el patrón que la cátedra ya marcó nominalmente en TP1 con nota 6, y reincidencia = penalización doble.
**Fix sugerido:** mover la prepoblación al ModelAttribute factory de cada form (recibiendo el `User` por inyección o resolviéndolo desde un componente helper), o concentrar las 5 ramas + el cómputo de `publishIntent` en un método del `UserService` que devuelva un `ProfileViewModel`.

### A-04 — `FavoritesController.safeRedirect`: lógica de seguridad / parseo de URLs en el controller
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:66-92`
```java
private String safeRedirect(final String referer, final HttpServletRequest request, final String fallback) {
    if (referer == null) { return fallback; }
    try {
        final URI uri = URI.create(referer);
        if (uri.getHost() != null && !uri.getHost().equalsIgnoreCase(request.getServerName())) {
            return fallback;
        }
        ...
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
            ...
        }
        return path + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
    } catch (final IllegalArgumentException e) {
        return fallback;
    }
}
```
**Por qué:**
- La función mezcla **3 responsabilidades**: (a) validar que el `Referer` es same-origin (protección open-redirect — **regla de seguridad**), (b) descontar el `contextPath` (regla de routing), (c) reconstruir path+query. Eso es **lógica reutilizable de seguridad** que termina escondida en un controller. Si mañana se añade el mismo "volver a la página anterior" en otros controllers (rents, reviews, etc.), el patrón se replica copiado.
- Más sutil: el chequeo `uri.getHost() != null && !uri.getHost().equalsIgnoreCase(request.getServerName())` deja pasar `referer` sin host (relative) y referers con el mismo `serverName` pero distinto `scheme`/`port` (no se valida `getPort()` ni `getScheme()`), lo cual es **defecto de la regla de seguridad** — un atacante con un subdominio del mismo host podría hacer phishing. No es CRÍTICA porque requiere control de subdominio, pero la lógica del check está sub-especificada.
**Refs:**
- `docs/domain-and-layering.md` §Controllers: *"Controllers must not perform complex data transformations. They must not: filter collections; sort domain data; deduplicate entities; resolve conflicts."* — parsear URLs y aplicar reglas de seguridad cae en el espíritu de la regla.
- `docs/correcciones-cohorte.md` §2.1: cita nominal `CatalogController.buildFilterQueryString` que «Serializa query string con `StringBuilder` y `appendMulti`/`appendParam` **sin `URLEncoder.encode`**» como ejemplo del antipatrón. Acá no es serializar sino parsear, pero el espíritu es el mismo: trabajo de URL en el controller que el corrector va a marcar.
**Fix sugerido:** extraer a `@Component RefererResolver` (o utility con `private` constructor en `webapp.util`), o usar el approach declarativo de Spring (`RedirectAttributes` + flash + nombrar el redirect en el HTML del form como `<input type="hidden" name="returnTo" value="...">` validado por un `@URL` constraint con dominio whitelistado).

---

## MEDIAS

### M-01 — `ProfileController`: lógica de re-render con `model.asMap().get("...")` y casts (smell de orquestación frágil)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java:191-211`
```java
final UpdateNameForm nameForm = (UpdateNameForm) model.asMap().get("updateNameForm");
final UpdateSurnameForm surnameForm = (UpdateSurnameForm) model.asMap().get("updateSurnameForm");
final UpdateAddressForm addressForm = (UpdateAddressForm) model.asMap().get("updateAddressForm");
...
```
**Por qué:** el controller depende de strings (`"updateNameForm"`) y casts que pueden fallar silenciosamente si alguien renombra la `@ModelAttribute`. Es código frágil y debug-pesado. No es ALTA porque no hay regla de la cátedra explícita contra esto, pero es **smell de orquestación complicada** y a la vez **convive con el A-03** (la prepoblación) — son el mismo problema arquitectónico.
**Refs:** `docs/forms-and-validation.md` §«Controller-side rules for forms» punto 6: *"El string en `@ModelAttribute("formName")` must match the `modelAttribute` of `<form:form>` in the JSP."* — la cadena `"updateNameForm"` queda duplicada entre 3 lugares (factory, JSP, este lookup), aumentando la chance de drift.
**Fix:** inyectar cada form como parámetro del handler `GET /profile` (Spring rebobina al request scope automáticamente) en vez de leerlo del `Model`.

### M-02 — `MyListingsController.parseSlugs` / `tryParseStatusForFilter`: transformación de slugs en el controller
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java:88-109`
```java
private static <E> List<E> parseSlugs(final List<String> slugs,
                                      final Function<String, Optional<E>> parser) { ... }
private static Optional<ProductStatus> tryParseStatusForFilter(final String slug) {
    if (slug == null) return Optional.empty();
    for (final ProductStatus s : FILTERABLE_STATUSES) {
        if (s.getSlug().equalsIgnoreCase(slug)) {
            return Optional.of(s);
        }
    }
    return Optional.empty();
}
```
**Por qué:** decidir **qué `ProductStatus`** es "filtrable desde el panel de proveedor" (`ACTIVE`, `PAUSED`, no `DELETED`, no `UNDER_REVIEW`) es **regla de dominio**. Que `tryParseStatusForFilter` mantenga la decisión en el controller (`FILTERABLE_STATUSES` lista estática) es **conocimiento del dominio expuesto en la capa web**. Si mañana el provider puede filtrar también `UNDER_REVIEW`, la regla cambia en dos lugares (DAO + este enum local).
- **Atenuante:** el comentario reconoce defense-in-depth (línea 89-91) y el DAO ya filtra `DELETED` server-side. Por eso es MEDIA y no ALTA.
**Refs:**
- `docs/domain-and-layering.md` §Controllers: *"Controllers must NOT contain business logic. Any rule about … publication states … belongs in the service layer."*
- `docs/correcciones-cohorte.md` §2.1: `CatalogController.parseCategoryFilters` migrado a `CatalogService` — caso análogo de TP1.
**Fix:** mover `FILTERABLE_STATUSES` y `tryParseStatusForFilter` a `ProductService` (o un `MyListingsFilterService`), y dejar al controller llamando `productService.parseProviderStatusFilters(slugs)`.

### M-03 — `MyListingsController`: stream + `LinkedHashSet` para construir `selectedStatusSlugs` (transformación de colecciones en controller)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java:71-76`
```java
final Set<String> selectedStatusSlugs = statuses.stream()
        .map(ProductStatus::getSlug)
        .collect(Collectors.toCollection(LinkedHashSet::new));
final Set<String> selectedCategorySlugs = categories.stream()
        .map(Category::getSlug)
        .collect(Collectors.toCollection(LinkedHashSet::new));
```
**Por qué:** mapeo enum→slug repetido para 2 estructuras + decisión de ordering con `LinkedHashSet`. No es lógica de negocio per se, pero `docs/domain-and-layering.md` §Controllers prohíbe explícitamente: *"Controllers must not perform complex data transformations. They must not: filter collections; sort domain data; deduplicate entities; resolve conflicts."* — armar `Set<String>` desde un `List<Enum>` es una transformación que la vista podría hacer (`<c:forEach var="status" items="${statuses}">${status.slug}</c:forEach>`) o que un DTO podría exponer ya armado.
**Severidad MEDIA:** el código es legible y mínimo; el corrector puede pasarlo por alto, pero si lo lee atentamente cae bajo la regla citada.

### M-04 — `MyListingsController`: `search == null ? "" : search.trim()` en línea 84 (string manipulation en controller)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java:84`
```java
mav.addObject("searchQuery", search == null ? "" : search.trim());
```
**Por qué:** el comentario de la línea 65 dice *"Service normalizes the query (trim + null-on-empty)"* — la normalización está repetida acá (otra vez en el controller) para alimentar el modelo. Si el service trimea, exponer el mismo trim en el controller es duplicación; si lo que se quiere mostrar al usuario es exactamente lo que tipeó, debería ser `search == null ? "" : search` (sin trim) para no engañar al UI cuando el usuario escribe `" foo "`. Es **smell de single source of truth roto**.
**Refs:** `docs/domain-and-layering.md` §«Single Source of Truth»: *"Every business rule must have a single authoritative implementation."*
**Fix:** que el service devuelva el query normalizado como parte del `Page` (o un wrapper DTO) y el controller solo lo lea.

### M-05 — `UpdateCbuForm`: `@Pattern(regexp = "^$|^\\d{22}$")` permite explícitamente `""` (consistencia con `UserService.updateCbu`)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateCbuForm.java:9`
```java
@Pattern(regexp = "^$|^\\d{22}$", message = "{cbu.invalid}")
private String cbu;
```
**Por qué:** el form acepta `""` o `null` (no hay `@NotBlank`) y el service normaliza con `normalizeNullable` (`UserServiceImpl.java:211, 520-524`) — es internamente consistente. **Sin embargo**, la regla de negocio "CBU es obligatoria para publicar" vive en `getMissingPublishPrerequisites` (`UserServiceImpl.java:218-233`), mientras que el form la trata como opcional. Esa **divergencia entre validación de form y validación de negocio** es correcta (form = edit field, negocio = invariante de publicación), pero **no está documentada en el form ni en el service como decisión deliberada** — un dev nuevo puede leer `@Pattern(regexp = "^$|...")` y asumir que el campo es opcional en todo el flujo.
**Refs:** `docs/forms-and-validation.md` §«Business-rule validation»: *"When validation encodes a business rule (e.g. size/category compatibility), the logic belongs in the Service as a dedicated method."*
**Severidad MEDIA:** no hay bug; solo claridad. Agregar un Javadoc al campo explicando *"empty is allowed here; publication-time invariant is enforced by `UserService.getMissingPublishPrerequisites`"*.

### M-06 — `UpdateAvailabilityForm.populateDefaultsFor`: lógica de defaults UX dentro del form
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java:118-139`
```java
public void populateDefaultsFor(final LocalTime userFrom, final LocalTime userTo) {
    final UpdateAvailabilityForm prepopulated = fromLocalTimes(userFrom, userTo);
    setHourFrom(prepopulated.getHourFrom() != null ? prepopulated.getHourFrom() : DEFAULT_HOUR_FROM);
    ...
    final LocalTime fromT = toLocalTimeFrom();
    final LocalTime toT = toLocalTimeTo();
    if (fromT != null && toT != null && !fromT.isBefore(toT)) {
        LocalTime newTo = fromT.plusHours(1);
        if (!newTo.isAfter(fromT)) {
            newTo = END_OF_DAY_FALLBACK;
        }
        ...
    }
}
```
**Por qué:** el comentario (línea 116) dice *"Encapsulates the prepopulation logic that previously lived in ProfileController"* — bien, ya se sacó del controller. Pero el form ahora carga **regla de auto-corrección de rangos inválidos** (líneas 129-138: "si `to ≤ from`, mover `to` una hora más adelante, con tope 23:59"). Esa regla es **UX, no validación**, y queda en una capa de "form-data" — corrige inputs silenciosamente. Si el corrector mira esto pensando en *"datos que el usuario espera ver tal cual los tipeó"*, puede objetar.
**Atenuante:** la función solo se llama desde `renderProfileView` cuando el form está `isUntouched()` (línea 206), o sea solo en GET inicial → no corrige inputs del usuario, solo prepobla la UI con un valor consistente. Eso debería estar **explicito en el Javadoc** (no solo en el comentario del controller). Es MEDIA por claridad.

### M-07 — `MyListingsController.myListings` mezcla 2 services (`productService.getProductsByProvider` + `reportService.countReportsAwaitingProviderResponse`) en el mismo handler
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java:66-69`
```java
final Page<Product> page = productService.getProductsByProvider(
        loggedUser.getId(), statuses, categories, search, pageNumber);
final List<Product> publications = page.getContent();
final long reportsAwaitingCount = reportService.countReportsAwaitingProviderResponse(loggedUser.getId());
```
**Por qué:** un handler que arma una vista llamando a **2 services independientes** y ensamblando el modelo es exactamente el patrón que `docs/correcciones-cohorte.md` §2.1 marca como antipattern: *"llamar a múltiples services para ensamblar un resultado (mover la orquestación al service)"*.
- **Atenuante:** los dos services son ortogonales (productos vs. reportes), y un service "MyListings" que llame a ambos es overkill. Por eso es MEDIA y no ALTA.
**Refs:** `docs/correcciones-cohorte.md` §2.1, `docs/anti-patterns.md` §«Lógica de negocio en controllers».
**Sugerencia:** dejar como está y documentar en un comentario que es orquestación de pura presentación; o mover a `MyListingsService` si crece.

### M-08 — `User`: `setCbu` mantenido «para tests» — alternativa `User.builder().cbu(...)` ya existe
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:335`
```java
public void setCbu(final String cbu) { this.cbu = cbu; }
```
**Caller:** `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java:86, 327`
**Por qué:** el setter existe **solo** porque un test arma un `User` con `User.withCredentials(...)` (que no toma CBU) y después lo mutamos con `setCbu`. La alternativa con `User.builder()...cbu("[CBU]").build()` cubre el caso sin ampliar la superficie de mutación. Es MEDIA porque no hay vector de seguridad inmediato (CBU no es campo de auth), pero el corrector va a marcar setters en domain entities como antipattern.
**Refs:** `docs/correcciones-cohorte.md` §3.2: *"Modelos del dominio mutables / con setters"* — grupo 10 fue castigado.

### M-09 — `User.equals` por `id` cuando `id` es `null` (entidades nuevas todas equals())
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:341-351`
```java
@Override
public boolean equals(final Object o) {
    if (this == o) return true;
    if (!(o instanceof User)) return false;
    final User other = (User) o;
    return Objects.equals(id, other.id);
}

@Override
public int hashCode() {
    return Objects.hashCode(id);
}
```
**Por qué:** dos `User` recién instanciados (antes del `persist`) tienen `id == null` → `equals` devuelve `true` y `hashCode` devuelve `0`. Si se mete en un `Set<User>` o `Map<User, X>` antes del flush, se pisan entre sí.
- **Atenuante:** Hibernate persiste `User` antes de ponerlo en colecciones (el flow del proyecto es `em.persist(user)` y devolver con ID), por lo que el riesgo real es bajo. Pero `docs/testing.md` §«`assertEquals` on domain objects requires `equals()`» lo describe como un *gotcha* conocido — la cátedra puede objetar la implementación.
**Severidad MEDIA**: documentar que solo se usa después de persistir, o usar UUID natural.

---

## BAJAS

### B-01 — `FavoritesController.addFavorite`/`removeFavorite`: `RedirectAttributes ra` agregado pero el redirect va a la URL del referer (flash funciona)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:49-53, 60-63`
```java
ra.addFlashAttribute("favoriteAdded", true);
return "redirect:" + safeRedirect(referer, request, "/products/" + productId);
```
**Por qué:** funciona pero el corrector puede preguntar por qué el método handler devuelve `String` (forma cruda) en vez de `ModelAndView("redirect:...")` — el resto del slice usa `ModelAndView`. Consistencia menor (BAJA).
**Refs:** `docs/forms-and-validation.md` regla 3.

### B-02 — `FavoritesController`: usa `@RequestHeader("Referer")` para decidir la URL de retorno (mejor que un hidden field, pero confiar en el Referer es frágil)
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:47, 58`
```java
@RequestHeader(value = "Referer", required = false) final String referer,
```
**Por qué:** algunos navegadores y proxies omiten `Referer` por privacy. La alternativa robusta es un `<input type="hidden" name="returnTo" value="${pageContext.request.requestURI}">` en el form de favorite-toggle. No es bug, es robustez. BAJA porque `safeRedirect` ya hace fallback a `/products/{id}` o `/favorites`.

### B-03 — `ProfileController.updatePhoto` declara `throws IOException` pero no lo maneja en `@ControllerAdvice`
**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java:89`
```java
public ModelAndView updatePhoto(... final RedirectAttributes ra) throws IOException {
    if (errors.hasErrors()) { return renderProfileView(loggedUser, model); }
    userService.updateProfilePicture(loggedUser.getId(), form.getPicture().getBytes());
    ...
}
```
**Por qué:** `MultipartFile.getBytes()` lanza `IOException` (chequeada). Si llega a tirar, cae al handler genérico `Exception.class` → 500. La cátedra ha objetado catch-all `Exception` y prefiere mapeos específicos. **Atenuante:** la lectura desde memoria de `MultipartFile` rara vez falla con `IOException` en Servlet 3. BAJA.
**Refs:** `docs/guidelines.md` §«Exception handling — pick the specific exception type».

### B-04 — `ProfileController`: `final Model model` parameter en GET y todos los POSTs — inyectado pero solo se lee asMap (smell)
Ya cubierto en M-01.

### B-05 — `UpdateNameForm` / `UpdateSurnameForm`: `@Size(max = 80)` mientras la columna en `User.java:35` es `length = 255`
**Archivos:** `webapp/.../form/UpdateNameForm.java:9` y `models/.../User.java:35`
```java
// form
@Size(max = 80)
// model
@Column(name = "name", length = 255, nullable = false)
```
**Por qué:** discrepancia entre la cota del form (80) y la cota del schema (255). Las dos son válidas (el form puede ser más restrictivo que la DB), pero la diferencia no está documentada y el corrector puede preguntar "¿por qué 80?".
**Severidad BAJA.**

### B-06 — `UpdateProfilePictureForm`: `@ValidProfilePicture` con `maxSizeMb = 10` (default) pero el `WebConfig.commonsMultipartResolver` permite 30 MB total (límites independientes — documentado en `docs/forms-and-validation.md`)
**Archivo:** `webapp/.../form/UpdateProfilePictureForm.java:8` y `webapp/.../validation/annotations/ValidProfilePicture.java:25`
**Por qué:** correcto según `docs/forms-and-validation.md` §«File upload — two layers of size limits» pero `maxSizeMb` no está externalizado en `application.properties` (el doc menciona externalizar config). Sin embargo, las decisiones de upload por field son aceptables. BAJA.

### B-07 — `FavoriteJpaDao.addFavorite` usa `INSERT … WHERE NOT EXISTS` (no usa unique constraint)
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java:21-30`
```java
em.createNativeQuery(
        "INSERT INTO user_favorites (user_id, product_id) " +
        "SELECT :uid, :pid FROM (VALUES(0)) AS dual(x) " +
        "WHERE NOT EXISTS (" +
        "  SELECT 1 FROM user_favorites WHERE user_id = :uid AND product_id = :pid)")
```
**Por qué:** este idiom anti-duplicado funciona en HSQLDB/PostgreSQL pero **no es atómico** ante concurrencia (race entre el `NOT EXISTS` y el `INSERT`). El path correcto sería un `UNIQUE (user_id, product_id)` en el schema + `ON CONFLICT DO NOTHING` (PostgreSQL) o swallowear `DataIntegrityViolationException`. Si la tabla tiene PK compuesta, este SELECT es overhead innecesario.
- **Sin verificar el schema**, dejo BAJA como ⚠️ observación: depende de cómo está definida `user_favorites`. Si tiene UNIQUE/PK compuesta sobre `(user_id, product_id)`, el `WHERE NOT EXISTS` es redundante (no agrega seguridad, agrega round-trip). Si NO la tiene, hay un bug de concurrencia.
**Refs:** plan `0_Plans/persistence/plan_migracion-favorite-hibernate.md` (no leído acá, ahí debería estar el schema).

### B-08 — `FavoriteJpaDao.isFavorite` usa `SELECT COUNT(p)` cuando bastaría un `EXISTS` / `SELECT 1`
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java:43-50`
```java
final Long count = em.createQuery(
        "SELECT COUNT(p) FROM User u JOIN u.favorites p " +
        "WHERE u.id = :uid AND p.id = :pid", Long.class)...
return count != null && count > 0;
```
**Por qué:** semántica idéntica a `SELECT CASE WHEN EXISTS(...) THEN TRUE ELSE FALSE END`. `COUNT` recorre cualquier match (en este caso a lo sumo 1 si hay UNIQUE), no es problema, pero el patrón canónico es `EXISTS`. BAJA.

### B-09 — `FavoriteJpaDao.findProductIdsByUser(userId)` ordena por `p.id ASC` (alfabético sin sentido de negocio)
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java:53-60`
```java
"SELECT p.id FROM User u JOIN u.favorites p " +
"WHERE u.id = :uid ORDER BY p.id ASC", Long.class)
```
**Por qué:** los favoritos típicamente se quieren ver por **orden de agregado** (más reciente primero). Hoy se ordena por `product_id ASC`, lo que es estable pero no útil para el usuario. Sin un campo `added_at` en `user_favorites` no se puede cambiar, así que esto es una observación de domain modeling. ⚠️ BAJA.

### B-10 — `UserServiceImpl.completeGuestRegistration` es `void` — antipattern explícito de `docs/testing.md`
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:128-133`
**Por qué:** `docs/testing.md` §«Métodos `void` son los más difíciles de testear»: *"casi siempre conviene cambiar la firma a `boolean` (o devolver el objeto creado / un resultado más rico) para poder assertar el retorno"*. `completeGuestRegistration` actualiza el user — podría devolver `User`. BAJA (no en el path principal de profile, pero es del UserService).

### B-11 — `ProfileController.changePassword` retorna `User` desde `userService.changePassword` pero descarta el valor (línea 107)
**Archivo:** `webapp/.../controller/ProfileController.java:107`
```java
userService.changePassword(loggedUser.getId(), form.getNewPassword());
```
**Por qué:** se descarta el retorno, no hay invariante observable verificada al retorno. Funciona, pero pierde la chance de validar el cambio (ej. forzar logout o re-autenticar). BAJA.

---

## CONSISTENCIA / OBSERVACIONES

### C-01 — `ProfileController` usa `@RequestMapping(method = ...)` mientras `MyListingsController` usa `@GetMapping` (estilo mixto)
**Archivos:**
- `ProfileController.java:77, 84, 98, 112, 126, 140, 154, 168` — `@RequestMapping(value="/...", method=RequestMethod.GET/POST)`
- `MyListingsController.java:54` — `@GetMapping("/my-listings")`

**Por qué:** la cátedra (TP1, nuestro G10 §2.1) marcó **explícitamente** que **`@RequestMapping` sin `method=` es error**. Acá los dos estilos son válidos, pero la mezcla en el mismo slice rompe consistencia.
**Refs:** `docs/correcciones-cohorte.md` §2.1 «`ErrorController` mapea con `@RequestMapping(...)` sin declarar `method=`». OBS.

### C-02 — `FavoritesController.addFavorite/removeFavorite` devuelven `String` literal con `"redirect:"` (vs ModelAndView en el resto)
Ya cubierto en B-01.

### C-03 — `ProfileController` usa `model.asMap()` para leer forms del scope (M-01)
Ya cubierto.

### C-04 — `MyListingsController.parseSlugs` se beneficia de la versión genérica, pero no la usa para `Category` (en `ProductStatus` SI)
**Archivo:** `MyListingsController.java:62-63`
```java
final List<ProductStatus> statuses = parseSlugs(statusSlugs, MyListingsController::tryParseStatusForFilter);
final List<Category>      categories = parseSlugs(categorySlugs, Category::tryFromSlug);
```
OK, sí la usa para ambos. Falsa observación; descartar.

### C-05 — `UserServiceImpl.updateAvailability` no valida el rango aunque el form sí
**Archivo:** `services/.../UserServiceImpl.java:181-185` vs `AvailabilityRangeValidator`
**Por qué:** el service recibe `LocalTime` libres. Si alguien lo llama directamente sin pasar por el form (ej. otro service o REST handler), no hay defensa. La cátedra no obliga doble validación, pero `docs/forms-and-validation.md` aclara que *"when a business rule is critical for domain consistency, the rule lives in the service as a dedicated method"* — para availability **no es crítico** (no rompe nada catastrófico). OBS.

### C-06 — `FavoriteServiceImpl.FAVORITES_PAGE_SIZE` (12) declarado a media clase (línea 68), no al inicio
**Archivo:** `services/.../FavoriteServiceImpl.java:68`
**Por qué:** estilo. Las constantes suelen ir al tope de la clase. OBS.

---

## INTERNACIONALIZACIÓN (I)

### I-01 — `<form:option value="AM">AM</form:option>` y `<form:option value="PM">PM</form:option>` (`profile/index.jsp:296-297, 361-362`)
**Por qué:** `AM`/`PM` son visibles al usuario. Aunque son siglas universalmente reconocidas, en culturas que usan reloj de 24h (gran parte de Europa) la representación no es la esperada. Es OBS, no error.

### I-02 — Símbolo `→` hardcodeado (`profile/index.jsp:315`)
```jsp
<span class="profile-time-range__arrow">→</span>
```
**Por qué:** glifo visual de UI, no traducible. Aceptable. OBS.

### I-03 — `:` hardcodeado entre hora y minuto (`profile/index.jsp:269, 334`)
Aceptable. OBS.

### I-04 — `inputmode="numeric"` y `pattern="\d{22}"` en el input de CBU (`profile/index.jsp:414`)
No es i18n, es HTML5. Correcto.

---

## TESTS (T)

### T-01 — `FavoriteJpaDaoTest.testAddFavoriteWhenAlreadyFavoritedReturnsSingleFavorite` no asserta unicidad de la fila — solo cuenta 1
**Archivo:** `persistence/.../FavoriteJpaDaoTest.java:64-75`
```java
@Test
public void testAddFavoriteWhenAlreadyFavoritedReturnsSingleFavorite() {
    // ... favoriteDao.addFavorite(userId, productId);
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
            "user_id = " + userId + " AND product_id = " + productId));
}
```
**Por qué:** OK — verifica que después de re-agregar, sigue habiendo exactamente 1 row, lo que cubre el idempotente. Buen test. Pero **no** asserta el total de la tabla antes y después (que no creció), por lo que un bug donde `addFavorite` también borra otras filas pasaría. ⚠️ OBS.
**Refs:** `docs/testing.md` §«when a DAO write method (create or update) persists multiple columns, every test for that method must assert all persisted columns» — acá son 2 columnas y SI están las dos. OK.

### T-02 — `FavoriteServiceImplTest` usa `Mockito.mock(Product.class)` (mock de un domain class)
**Archivo:** `services/.../FavoriteServiceImplTest.java:37, 54, 118, 167, 183, 200`
**Por qué:** mockear domain objects es estilo cuestionable (preferible usar `Product.builder()` o factory). No es `Mockito.verify` ni `spy` (que serían CRÍTICAS), pero la cátedra puede objetar que se mocke una entidad simple. OBS — no hay regla explícita en `docs/testing.md` contra esto.

### T-03 — `FavoriteServiceImplTest` no tiene test para `getFavoriteProductIds` (método del service)
**Archivo:** `services/.../FavoriteServiceImpl.java:84-86`
```java
public Set<Long> getFavoriteProductIds(final Long userId) {
    return favoriteDao.findProductIdsByUser(userId);
}
```
**Atenuante:** es passthrough literal al DAO → según `docs/testing.md` §«What to test in services» — *"Single-line return dao.findById(id); → no service test needed (the DAO test covers it)"*. Cumple regla. No es un finding, es confirmación positiva.

### T-04 — `FavoriteJpaDaoTest` interpola IDs directamente en SQL con concat (no usa `sqlString` helper documentado)
**Archivo:** `persistence/.../FavoriteJpaDaoTest.java:60, 74, 88, 102`
```java
"user_id = " + userId + " AND product_id = " + productId
```
**Por qué:** los IDs son `Long` (no String), por lo que no hay riesgo de SQL injection. La regla `sqlString` aplica a strings (`docs/testing.md` §«Persistence tests que build SQL conditions with string literals must use a local helper»). Los Long son seguros. OK.

### T-05 — `UserServiceImplTest.testUpdateAvailabilityWhenValidRangeThenReturnsUpdatedUser` solo cubre el happy path
**Archivo:** `services/.../UserServiceImplTest.java:304-321`
**Por qué:** no hay test del unhappy path (ej. `to ≤ from`) — la responsabilidad está en el form validator, no en el service, así que está bien según `docs/forms-and-validation.md`. **Verificación positiva.** No es finding.

### T-06 — `UserServiceImplTest.testUpdateProfilePictureWhenValidBytesThenReturnsImageId` no valida que `userDao.updateProfilePicture` fue llamado correctamente — solo el retorno
**Archivo:** `services/.../UserServiceImplTest.java:324-335`
```java
Mockito.when(imageService.createImage(bytes)).thenReturn(image);
final Long result = userService.updateProfilePicture(11L, bytes);
Assertions.assertEquals(55L, result);
```
**Por qué:** correcto según `docs/testing.md` §«Why no Mockito.verify» — el contrato observable es el retorno (`imageId`). No verifica que se persistió, pero el método retorna `Long` con el `imageId`, así que el contrato externo está cubierto. **Verificación positiva.**

---

## RESUMEN

| Severidad | Cantidad | Notas |
|---|---|---|
| CRÍTICA | 0 | Las defensas básicas están todas en pie. |
| ALTA | 4 | A-01 (`@PathVariable` sin nombre — reincidente B-06 V4), A-02 (setters libres en User: `setRole`, `setEnabled`, `setInvitedAsAdmin` sin justificación documentada ni caller — vector de seguridad), A-03 (lógica de prepoblación de forms + `publishIntent` decidido en controller), A-04 (`safeRedirect` con parseo de URL y regla de seguridad en el controller). |
| MEDIA | 9 | M-01..M-09. |
| BAJA | 11 | B-01..B-11. |
| OBS | 12 | C-01..C-06 + I-01..I-04 + T-01..T-06 (varios son verificaciones positivas). |

### Top-3 a accionar antes de la entrega

1. **A-01** — Reincidencia abierta TP1→V4→V5; el corrector va a buscarla activamente. Fix triv ial: agregar `("productId")` a los 2 `@PathVariable` en `FavoritesController`.
2. **A-02** — Eliminar `setRole`, `setEnabled`, `setInvitedAsAdmin` de `User`. Son dead code que abren mutación libre de banderas de seguridad y rol. Solo dejar `setCbu` (con comentario justificando el caller único en test) o migrar el test a `User.builder().cbu(...)`.
3. **A-03** — Mover la prepoblación de forms y el cálculo de `publishIntent` fuera de `ProfileController.renderProfileView` (es exactamente el patrón nominal del finding TP1 G10).

### Top-3 a documentar (no fix, evitar objeción)

- **A-04** — Si no se refactoriza `safeRedirect`, agregar al menos `getPort()` y `getScheme()` al check de same-origin.
- **B-07** — Verificar que `user_favorites` tiene `UNIQUE (user_id, product_id)` en `persistence/src/main/resources/db/migration/` y `persistence/src/test/resources/schema.sql`; documentar la decisión del `NOT EXISTS` (defensa adicional con FK-locking, o redundante con la UNIQUE).
- **M-05** — Documentar en `UpdateCbuForm` con Javadoc por qué `@Pattern` acepta `""` (validación de form ≠ invariante de publicación).

### Verificaciones positivas destacadas

- **Cero `SecurityContextHolder` en controllers.** `ProfileController`, `FavoritesController` y `MyListingsController` reciben `loggedUser` vía `@ModelAttribute` siempre (`docs/security.md` cumplido).
- **Cero `Mockito.verify` / `Mockito.spy` en los tests del slice.** Patrón limpio (`docs/testing.md` cumplido).
- **Cero `@Transactional` en DAOs** (`UserJpaDao`, `FavoriteJpaDao`). Está en services como manda `docs/architecture.md`.
- **Ownership en `FavoriteServiceImpl.addFavorite`** (`ForbiddenException` si el user es el provider del producto). Closes-the-loop.
- **`FavoriteServiceImpl.getFavorites` normaliza el page** (clamp ≥1) y los tests cubren `page=0` y `page=-7` — exactly the catalog clamp rule del `docs/pagination-and-search.md`.
- **`UserJpaDao.searchPaginated` usa patrón 1+1** (count + native query de IDs + JPQL fetch) — alineado con `wiki/concepts/hibernate-jpa.md` §6 (Hibernate JPA pagination).
- **`UserJpaDao` rutea writes a métodos de dominio** (`changeName`, `changeSurname`, `changeAddress`, `changeAvailability`, `changeProfilePicture`, `changeCbu`, `changeRole`, etc.) — alineado con M-13 V4 spec.
- **`FavoriteJpaDao` no expone `@Transactional`** ni opera con setters libres. Writes via native SQL para no cargar la colección lazy `User.favorites` (correcto según `0_Plans/persistence/plan_migracion-favorite-hibernate.md`).
- **`<c:out>` y `<c:url>` aplicados en todo el JSP** del slice (4 vistas auditadas). Defense-in-depth XSS está cubierta para `loggedUser.{name,surname,email,address,cbu}`.
- **`UpdateCbuForm.@Pattern` valida exactamente 22 dígitos** con escape correcto (`^$|^\\d{22}$`).
- **`AvailabilityRangeValidator` ata el error al campo `hourTo`** con `addPropertyNode` — exactly como `docs/forms-and-validation.md` §«Cross-field validation» indica.
- **`ProfilePictureValidator` valida MIME por content-type + size limit + required flag** (`png/jpeg/jpg`) — correcto.
- **`AvailabilityRange` y `ValidProfilePicture` annotations** correctamente con `Class<?>[] groups()` y `Class<? extends Payload>[] payload()`.

---

*Fin del dictamen vertical PROFILE-FAVS.*
