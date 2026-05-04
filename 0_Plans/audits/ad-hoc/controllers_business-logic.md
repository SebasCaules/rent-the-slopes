# Audit — Lógica de Negocio en Controllers + Condiciones Delegables al JSP

**Fecha:** 2026-05-03
**Alcance:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/` (todos los controllers)
**Modo:** Corrector Eyes (paranoico, exhaustivo)

## Foco

1. ¿Hay lógica de negocio que debería estar en un service?
2. ¿Hay condiciones evaluadas en el controller que podrían delegarse al JSP?

## Fuentes aplicadas

- `docs/domain-and-layering.md` — regla canónica del proyecto sobre layering
- `docs/guidelines.md` — N+1, error handling
- `docs/forms-and-validation.md` — dónde validar
- `PAW_Obsidian/wiki/sources/devolucion-tp1.md` — feedback del corrector
- `PAW_Obsidian/wiki/sources/sprint-2-indicaciones.md` — sólo sección de validaciones / controller advice (no roadmap)

## Resumen ejecutivo

| Severidad | Hallazgos |
|-----------|-----------|
| 🔴 Graves (lógica de negocio en controller) | 9 |
| 🟠 Código (defensivo / N+1 / orquestación) | 5 |
| 🟡 Advertencias (condiciones delegables al JSP) | 5 |

Top 3 a arreglar primero:

1. **Ownership en dos pasos** en `RentRequestController` (4 endpoints) — patrón que el corrector marcó como grave en TP1.
2. **Decisión de "qué precio aplica"** en `EditProductController` — listado explícitamente como prohibido en `docs/domain-and-layering.md`.
3. **Filtros / agrupaciones / sort** de domain data en `DashboardController` y `CatalogController` — también prohibidos por `domain-and-layering.md`.

---

## 🔴 GRAVES — Lógica de negocio en controller

### [G1] EditProductController.saveEdit — decide qué precio aplica hoy

**Archivo:** `webapp/.../controller/EditProductController.java:67-68`

```java
final Price currentPrice = product.getEffectivePriceAt(java.time.LocalDate.now());
final Currency currency  = currentPrice != null ? currentPrice.getCurrency() : form.getCurrency();
```

**Problema:** el controller resuelve "qué precio aplica hoy" y "qué currency persistir". `docs/domain-and-layering.md` lista textualmente como ejemplos prohibidos:

> "deciding which price is effective for a date"
> "selecting the default price"

Además mete `LocalDate.now()` en el controller, atando la decisión al reloj del request en vez del service.

**Fix:** mover al service. El controller sólo pasa `form.getPrice()` y `form.getCurrency()`. Dentro de `ProductServiceImpl.updateProduct(...)` se decide si reutilizar la currency vigente cuando el form no la trae.

---

### [G2] EditProductController.buildFormFromProduct — resolución + transformación de domain data

**Archivo:** `EditProductController.java:108-138`

```java
final Price currentPrice = product.getEffectivePriceAt(java.time.LocalDate.now());
...
final List<PublishProductForm.SpecialPrice> specials =
    priceService.findActiveSpecialPrices(product.getId())
        .stream()
        .map(p -> { ... })
        .collect(Collectors.toList());
form.setSpecialPrices(specials);
```

**Problema:** mismo error que G1 (resuelve precio efectivo) **y** transforma una lista de domain objects a DTOs en pleno controller. `docs/domain-and-layering.md`:

> "Controllers must not perform complex data transformations. They must not filter / sort / deduplicate / resolve conflicts."

**Fix:** crear `productService.buildEditFormSnapshot(productId, userId)` que devuelva un DTO listo (`EditProductFormDto`) con precio actual + specials activos ya mapeados. El controller carga el DTO al `ModelAndView`.

---

### [G3] DashboardController — qué statuses cuentan, en qué orden, cómo se agrupan

**Archivo:** `DashboardController.java:29-30, 102-127`

```java
private static final List<RentStatus> ACTIVE_ROW_ORDER = Arrays.asList(
        RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING);
...
private static Map<String, Long> computeTabCounts(final Map<RentStatus, Long> counts) {
    for (final RentFilterTab tab : RentFilterTab.values()) {
        long total = 0L;
        for (final RentStatus s : tab.getStatuses()) total += counts.getOrDefault(s, 0L);
        result.put(tab.getSlug(), total);
    }
    ...
}

private static Map<String, List<RentData>> groupForActiveRows(final List<RentData> rents) { ... }
```

**Problema:** el controller decide:
- qué statuses pertenecen a cada tab,
- qué statuses se muestran en la fila "ACTIVAS" y en qué orden,
- cómo se agrupan los rents.

Eso es lógica de dominio (qué significa "activa", qué statuses cuentan, cómo se ordenan). `docs/domain-and-layering.md` lista "filter collections; sort domain data" como prohibido en controller.

**Fix:** mover ambos métodos al service:

```java
rentService.getDashboardSummary(userId, role, filter, page)
```

devolviendo un DTO `{ tabCounts, activeRows o rows, totalCount, page }` ya calculado. El controller queda en ~5 líneas.

---

### [G4] CatalogController.buildApplicableSizesByCategory — conocimiento de dominio en controller

**Archivo:** `CatalogController.java:206-219`

```java
private static Map<Category, List<Size>> buildApplicableSizesByCategory() {
    final Map<Category, List<Size>> result = new EnumMap<>(Category.class);
    for (final Category category : Category.values()) {
        if (!category.usesSize()) continue;
        ...
        for (final Size size : Size.values()) {
            if (size.isValidForCategory(category)) sizes.add(size);
        }
        ...
    }
    return Collections.unmodifiableMap(result);
}
```

**Problema:** materializa "qué sizes aplican a qué category" en el controller. Aunque hoy lo deriva de los enums, el mapa vive en el web layer, manchando la regla "single source of truth" de `domain-and-layering.md`.

**Fix:** exponerlo desde un helper de dominio (`Category.applicableSizes()`) o desde un método en `ProductService`. Las reglas (`category.usesSize()`, `size.isValidForCategory(category)`) ya viven en los enums; el mapa también debería.

---

### [G5] CatalogController.parseCategoryFilters — drop silencioso de combinaciones inválidas

**Archivo:** `CatalogController.java:165`

```java
if (!size.isValidForCategory(category)) continue;   // ← decisión de dominio
```

**Problema:** aplica una regla de negocio ("size X no es válido para category Y") en pleno controller, y la decide silenciosamente con `continue`. Es exactamente el tipo de validación que el corrector exige en service o en custom validator.

**Fix:** delegar el filtrado al service (`productService.normalizeCategoryFilters(filters)`) o a un custom validator sobre el query. El controller no debe decidir qué combinaciones `(Category, Size)` son válidas.

---

### [G6] RentRequestController.buildManageView — decisión de dominio compuesta en controller

**Archivo:** `RentRequestController.java:117-130`

```java
private RentManageView buildManageView(final Long rentId, final Long viewerUserId) {
    final Rent rent = rentService.findById(rentId)
            .orElseThrow(() -> new RentNotFoundException(rentId));
    final Product product = rent.getProduct();
    final User renter   = userService.findById(rent.getRenterId()).orElse(null);
    final User provider = product != null
            ? userService.findById(product.getProviderId()).orElse(null) : null;
    final Block block = rent.getBlock();
    final boolean hasMultiplePricePeriods = product != null && block != null
            && priceService.hasMultiplePriceSegments(product.getId(),
                    block.getBlockFrom(), block.getBlockTo());
    return RentManageView.of(rent, renter, provider, viewerUserId, hasMultiplePricePeriods);
}
```

**Problema:** el controller compone un boolean (`hasMultiplePricePeriods`) que la JSP usa para renderizar. La decisión depende del dominio (¿el período del rent cruza varios price segments?) y se calcula a partir de tres entidades. Es trabajo del service.

**Fix:** `rentService.buildManageView(rentId, viewerUserId)` devuelve un `RentManageView` completo con `hasMultiplePricePeriods` ya resuelto. Bonus: une las queries (ver O4 — N+1).

---

### [G7] RentRequestController — ownership en dos pasos (TP1: error grave)

**Archivos:** `RentRequestController.java:69-71, 86-88, 95-97, 111-113`

Patrón repetido en 4 endpoints:

```java
rentService.findOwnedByProvider(rentId, authUser.getUser().getId())
        .orElseThrow(() -> new ForbiddenException("rent not accessible"));
rentService.respondToRent(rentId, accepted);
```

**Problema:** el ownership se enforce **en el controller** (un `findOwned…` antes de la acción). Es lo que `devolucion-tp1.md` marcó como error grave: la lógica "este recurso es del usuario X" debe estar dentro del propio método del service que ejecuta la acción, en una única llamada transaccional. Además, no es atómico — entre el check y la acción el estado puede cambiar.

`cancelRent(rentId, userId)` (línea 104) ya está bien: ese es el modelo a copiar.

**Fix:** firmar los métodos del service con `userId` y borrar las llamadas previas:

```java
rentService.respondToRent(rentId, providerUserId, accepted)
rentService.acceptPayment(rentId, providerUserId)
rentService.cancelPayment(rentId, participantUserId)
rentService.initiatePayment(rentId, renterUserId, paymentBytes)
```

El service tira `ForbiddenException` si el viewer no es dueño.

---

### [G8] ProductController.productDetail — pregunta de ownership en controller

**Archivo:** `ProductController.java:88-92`

```java
if (loggedUser != null && !product.getProviderId().equals(loggedUser.getId())) {
    mav.addObject("isFavorite", favoriteService.isFavorite(loggedUser.getId(), id));
    reviewService.findEligibleRentForReview(loggedUser.getId(), id)
            .ifPresent(rentId -> mav.addObject("eligibleRentId", rentId));
}
```

**Problema:** el controller pregunta "¿el viewer es el provider?" para decidir qué cargar. Esa pregunta es dominio. `domain-and-layering.md`:

> "If a piece of code answers a business question, it belongs in the service layer."

El fetch en sí es legítimo, pero la condición debería estar encapsulada (`product.isOwnedBy(userId)`) o decidirse en un assembler del service.

**Fix:** opción mínima — agregar `product.isOwnedBy(loggedUser)` al modelo y dejar la guarda en una línea. Opción mejor — `productService.buildDetailViewModel(productId, viewer)` devuelve `isFavorite` / `eligibleRentId` ya calculados.

---

### [G9] ProductController.hasSelfProviderError — escarbando BindingResult para un flag

**Archivo:** `ProductController.java:168-179`

```java
private boolean hasSelfProviderError(final BindingResult errors) {
    for (final ObjectError error : errors.getAllErrors()) {
        final String[] codes = error.getCodes();
        if (codes == null) continue;
        for (final String code : codes) {
            if (code != null && code.startsWith("NotSelfProvider")) return true;
        }
    }
    return false;
}
```

**Problema:** el controller introspecciona códigos de error para setear un flag (`selfProviderError`) que la JSP consume. Eso es lógica de presentación que debería resolverse en la vista vía `<form:errors path="…" code="NotSelfProvider">` o, si necesitás un flag global, que el validator lo exponga vía un property node específico del form.

**Fix:** reemplazar el flag por un `<form:errors>` con código en la JSP, o constraint a nivel de form que escriba el error en un property node dedicado. Eliminar el método del controller.

---

## 🟠 CÓDIGO

### [O1] ProductController.productDefaultAmount — fallback para estado imposible

**Archivo:** `ProductController.java:196-200`

```java
return priceService.findEffectiveDefaultPrice(productId)
        .map(p -> p.getAmount().toPlainString())
        .orElse("0");
```

**Problema:** `.orElse("0")` es código defensivo para un estado imposible. `docs/domain-and-layering.md` líneas 8-9:

> "Every Product always has a current Price."
> "Don't add fallbacks, null checks, or test cases for states that the form makes unreachable."

**Fix:** llamar `.get()` y dejar que el `Optional` empty bubble como excepción si pasa.

---

### [O2] CatalogController — try/catch silencioso en controller (4 sitios)

**Archivos:** `CatalogController.java:147-151, 160-163, 226-230, 236-241`

Cuatro `try/catch (IllegalArgumentException e)` tragándose excepciones para "ignore invalid filter values silently". Ningún error sube al `GlobalExceptionHandler`. Hay un TODO en línea 146 confirmando que sabés que esto está mal:

```java
// TODO: manejar excepciones fuera del controller
```

**Fix:** registrar `PropertyEditor` / `Converter` para los enums (`Category`, `Size`, `Location`, `Gender`, `Condition`, `Currency`, `CatalogOrderBy`, `OrderDirection`) y hacer el clamp/redirect explícito. El controller pierde 30 líneas.

---

### [O3] EditProductController — `LocalDate.now()` en controller

**Archivos:** `EditProductController.java:67, 109`

**Problema:** `java.time.LocalDate.now()` en controller hace que la decisión dependa del reloj del request y no se pueda testear determinísticamente. Sumado al [G1], otro motivo más para mover la lógica al service.

**Fix:** pasar la decisión al service. Si querés testearla determinísticamente, inyectar un `Clock` en `ProductServiceImpl`.

---

### [O4] RentRequestController.buildManageView — N+1 latente

**Archivo:** `RentRequestController.java:118-124`

```java
final Rent rent = rentService.findById(rentId)…
final User renter   = userService.findById(rent.getRenterId())…
final User provider = userService.findById(product.getProviderId())…
```

**Problema:** tres queries para una sola vista. `docs/guidelines.md`:

> "Avoid N+1 query patterns. Prefer fetching all required data in a single query; joining necessary tables; returning fully usable data for the use case."

**Fix:** `rentService.findManageData(rentId, viewerUserId)` con un único JOIN a users y product. Coincide con el fix de [G6].

---

### [O5] LoginController.register — orquestación de side effects en controller

**Archivo:** `LoginController.java:93-100`

```java
if (result.getStatus() == RegistrationResult.Status.CREATED) {
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    try { emailVerificationService.issueToken(user.getId()); }
    catch (RuntimeException ex) { ... }
}
```

**Problema:** tres operaciones de dominio (registrar / setear idioma / emitir token) orquestadas en el controller, con un try/catch para una de ellas. Eso es una transacción de negocio.

**Fix:** consolidar en un único `userService.completeRegistration(form, locale)` que haga las tres dentro de la misma transacción. El service maneja el fallo de `issueToken` con su logger ERROR (ya está en `docs/logging.md`).

---

## 🟡 ADVERTENCIAS — Condiciones delegables al JSP

### [A1] CatalogController — ternario para defaults

**Archivo:** `CatalogController.java:128-129`

```java
mav.addObject("currentOrderBy",   orderBy   != null ? orderBy.getSlug()   : DEFAULT_ORDER_BY_SLUG);
mav.addObject("currentDirection", direction != null ? direction.getSlug() : DEFAULT_DIRECTION_SLUG);
```

**Problema:** el controller calcula el default cuando el query param es null. La JSP ya recibe `criteria`. Más limpio: que el constructor de `CatalogCriteria` normalice los nulls a default y la JSP lea directamente `criteria.orderBy.slug`.

---

### [A2] DashboardController.buildFilterQueryString — querystring trivial

**Archivo:** `DashboardController.java:97-100`

```java
private static String buildFilterQueryString(final String filterParam) {
    if (filterParam == null || filterParam.isEmpty()) return "";
    return "filter=" + filterParam;
}
```

**Problema:** tres líneas serializando un único query param. La JSP ya tiene `selectedTab.slug` en el modelo; el querystring puede armarse en JSP con `?filter=${selectedTab.slug}` o un tag custom de paginación.

---

### [A3] ProductController.productDetail — flags en query string

**Archivo:** `ProductController.java:75-87`

```java
@RequestParam(required = false) final String rentSent,
@RequestParam(required = false) final String reviewSent,
...
mav.addObject("rentSent", rentSent);
mav.addObject("reviewSent", reviewSent);
```

**Problema:** paso directo del query string a la JSP. Mejor `RedirectAttributes.addFlashAttribute(...)` — no quedan en la URL después de un refresh y la JSP no necesita verificar la string.

---

### [A4] PublishProductController + EditProductController — duplicación de view-builder

Ambos construyen un `ModelAndView` casi idéntico (form + `formOptions` + `publishFormConfigJson`) en métodos separados (`publishView` / `editView`). No es business logic, sí oportunidad de un único helper. Ya existe `PublicationFormOptionsHelper`; mover ahí también la fábrica del `ModelAndView` base.

---

### [A5] ProductController — JSON serialization inline

**Archivo:** `ProductController.java:181-200`

`blockedDatesJson`, `productSpecialPricesJson`, `productDefaultAmount` serializan manualmente JSON para inyectarlo en la JSP como string. Es presentación, está OK en controller — pero ya hay un endpoint `@ResponseBody` en línea 136 (`/blocked-dates`). Conviene exponer los otros dos también como endpoints REST y consumirlos por `fetch()` desde JS. Reduce el footprint del controller.

---

## Tabla resumen de fix prioritizado

| # | Archivo:línea | Fix mínimo | Esfuerzo |
|---|---------------|-----------|----------|
| G1 | EditProductController.java:67-68 | Mover `getEffectivePriceAt(now)` + currency-fallback al service | ~30 min |
| G2 | EditProductController.java:108-138 | `productService.buildEditFormSnapshot` | ~1 h |
| G3 | DashboardController.java:29-127 | `rentService.getDashboardSummary` (DTO) | ~1.5 h |
| G4 | CatalogController.java:206-219 | Mover map a `Category.applicableSizes()` o ProductService | ~30 min |
| G5 | CatalogController.java:165 | Custom validator o normalización en service | ~45 min |
| G6 | RentRequestController.java:117-130 | `rentService.buildManageView` | ~45 min |
| G7 | RentRequestController.java:69, 86, 95, 111 | Pasar `userId` a service methods, eliminar `findOwned…` previo | ~1 h |
| G8 | ProductController.java:88-92 | `productService.buildDetailViewModel` | ~45 min |
| G9 | ProductController.java:168-179 | `<form:errors code="…">` en JSP | ~20 min |
| O1 | ProductController.java:200 | `.get()` en lugar de `.orElse("0")` | ~5 min |
| O2 | CatalogController.java (4 sitios) | Spring `Converter` para enums | ~1 h |
| O3 | EditProductController.java:67, 109 | Encadenado con G1 | — |
| O4 | RentRequestController.java:118-124 | Encadenado con G6 | — |
| O5 | LoginController.java:93-100 | `userService.completeRegistration` | ~30 min |

## Controllers que pasan limpios

- `LandingController` — 18 líneas, sin lógica.
- `ErrorController` — sólo mappea paths a vistas.
- `MyListingsController` — orquestación pura.
- `FavoritesController` — orquestación pura (el `safeRedirect` es seguridad de URL, no negocio).
- `PublishProductController` — orquestación pura.
- `ImageController` — `detectContentType` es presentación técnica, no dominio.
- `GlobalExceptionHandler` — bien.
- `CurrentUserAdvice` — bien.
- `VerifyEmailController` — bien.
- `PasswordResetController` — bien.
- `ProfileController` — repetición de pattern (8 endpoints idénticos), pero cada handler es orquestación pura. El único punto blando es `renderProfileView` (línea 177-204), que **prepopula los forms con valores del user** — eso es presentación legítima, no business logic.

## Conclusión

El patrón sistémico que el corrector va a marcar es: los controllers están haciendo **resolución y composición de domain data** (precios efectivos, statuses agrupados, ownership previo, validez de combinaciones). Hay 9 hallazgos graves y todos siguen el mismo guión: **hay que mover la pregunta al service y devolver al controller un DTO listo para renderizar**.

Si arreglás G1+G2+G3+G7 ya cubrís el ~70% del riesgo de descuento del corrector en este eje específico.