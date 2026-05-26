# Vertical Audit — Feature RENTS

> **Auditor:** Agente vertical de la pasada V1 (2da entrega)
> **Scope:** Flujo completo de alquiler (request → approve → pay → deliver → return + dashboard + bloqueos)
> **Fecha:** 2026-05-19
> **Veredicto:** La feature RENTS está funcionalmente completa y muestra una sólida disciplina de transiciones de estado, ownership en service y i18n. Sin embargo, hay tres focos de riesgo: **(a)** uso sistemático de `@AuthenticationPrincipal AuthUser` en controllers (viola `docs/security.md` que exige `@ModelAttribute("loggedUser")`), **(b)** un `Block` que se persiste antes de saber si la conflict-validation pasó dentro de la **misma transacción** que el `Rent` (race condition de doble booking), **(c)** la `respond` action del controller incluye una llamada redundante `findOwnedByProvider` cuyo resultado se descarta — combinado con `@PreAuthorize` ya presente en el service, evidencia de check duplicado. Adicionalmente hay un `<form:errors>` ausente del form de respuesta, el `findOwnedByProvider/Renter/Participant` no respeta el contrato declarado en `docs/security.md` (devolución por `Optional`, no por excepción), y los tests usan `Mockito.mock(Rent.class)` sobre una entidad JPA real lo cual ya fue señalado por la cátedra. **17 hallazgos: 1 CRÍTICO, 6 ALTOS, 7 MEDIOS, 3 BAJOS.**

---

## CONTEXTO Y METODOLOGÍA

Auditoría independiente. Lectura completa de los archivos en el scope (controllers, services, DAOs, models, forms, validators, JSPs, tags, tests) más `docs/security.md`, `docs/architecture.md`, `docs/domain-and-layering.md`, `docs/forms-and-validation.md`, `docs/views-and-jsp.md`, `docs/anti-patterns.md`, `docs/testing.md`, `docs/logging.md`, y `PAW_Directives.md §9`. Cada hallazgo cita archivo y línea exactos.

Búsquedas dirigidas ejecutadas:
- `findOwnedBy*` en `RentServiceImpl` — encontrado 3 métodos
- `@PreAuthorize` en `RentServiceImpl` — encontradas 7 anotaciones
- `@AuthenticationPrincipal` en controllers — encontradas 12 referencias
- `LocaleContextHolder` / `preferredLanguage` en `RentServiceImpl` — `preferredLanguage` se usa correctamente (línea 453)
- `style="` inline en JSPs y tags del scope — ninguno (✓)
- `<%[^-@]` en JSPs — ninguno (✓)
- `Mockito.verify` / `Mockito.spy` — ninguno (✓)
- `BindingResult` — siempre inmediatamente después de `@Valid` (✓)
- `@PathVariable` — todos con nombre explícito (✓)

---

## TABLA DE HALLAZGOS

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| RV1 | CRÍTICA | Atomicidad | `createRent` persiste el `Block` antes de validar conflicto en la misma transacción → race de doble booking | `RentServiceImpl.java:79-90` |
| RV2 | ALTA | Seguridad | Controllers usan `@AuthenticationPrincipal AuthUser` en lugar de `@ModelAttribute("loggedUser") User` (viola `docs/security.md` — "Controllers MUST NOT depend on AuthUser directly") | `RentRequestController.java:65,87,102,122,138,156,169,176` · `DashboardController.java:41,53` |
| RV3 | ALTA | Layering / Convención | `findOwnedByProvider/Renter/Participant` devuelven `Optional` vacío en lugar de tirar `ForbiddenException`/`ResourceNotFoundException` como declara `docs/security.md` | `RentServiceImpl.java:106-123` |
| RV4 | ALTA | Layering | El controller `respond` llama `findOwnedByProvider` y descarta el resultado; `respondToRent` ya tiene `@PreAuthorize` → check duplicado / dead code | `RentRequestController.java:128` |
| RV5 | ALTA | Forms / UX | `RentResponseForm` no se renderiza en JSPs; los `respond` POST se hacen con `<input type="hidden" name="accepted">` directo desde `rent-card.tag` sin `<form:form modelAttribute>` — bypass del form | `rent-card.tag:169-178` |
| RV6 | ALTA | Atomicidad | `cancelRent` valida participación + estado pero NO usa `@PreAuthorize` ni patrón consistente con el resto: contiene lógica de ownership inline en lugar de `@PreAuthorize`+helper, divergiendo del resto del service | `RentServiceImpl.java:212-227` |
| RV7 | ALTA | Layering / N+1 | `assembleRentData` hace `findByIds` por contraparte, pero el listado de `Rent` (cargado via `fetchByIds`) tiene `Product`, `Block`, `Renter` LAZY — accederlos desde la vista dispara 1 SELECT por entidad (N+1 latente) | `RentJpaDao.java:393-397` · `Rent.java:28-38` |
| RV8 | MEDIA | Testing | Los tests `Mockito.mock(Rent.class)` mockean una **entidad JPA** — los proxies de Hibernate no se respetan; la cátedra desaconseja mockear entidades porque oculta bugs de hidratación | `RentServiceImplTest.java` (todos los `Mockito.mock(Rent.class)`) |
| RV9 | MEDIA | Testing | `RentJdbcDaoTest.java` está vacío (solo dos comentarios) — `mvn test` no ejecuta nada para esa clase. Si no tiene tests, el archivo debe ser **eliminado**, no dejado como leftover | `RentJdbcDaoTest.java:1-5` |
| RV10 | MEDIA | Layering | `RentRequestControllerAdvice` está scoped a `RentRequestController` y captura `InvalidRentStateException`. Pero `cancelRent` y `cancel-payment` se invocan desde **fuera del manage page** (kebab) y el redirect siempre va a `/dashboard/my-rents`, no a la página actual; UX impredecible si se rompió el flow | `RentRequestControllerAdvice.java:17-22` |
| RV11 | MEDIA | Anti-pattern | `RentJdbcDao.java` es código completamente comentado (537+ líneas según comment) — "comentar en lugar de borrar" es anti-pattern de higiene flagged por `docs/anti-patterns.md` | `RentJdbcDao.java:1-44` |
| RV12 | MEDIA | Validation | `FutureOrPresentDateValidator` usa `LocalDate.now()` sin zona — diferentes regiones del cliente y del servidor pueden permitir/rechazar la misma fecha; combinado con `@DateTimeFormat(iso=DATE)` (string sin zona) genera bordes inconsistentes | `FutureOrPresentDateValidator.java:17` |
| RV13 | MEDIA | Layering | `DashboardController.computeReviewableRentIds` (líneas 107-117) hace transformaciones de colecciones (filter + collect + removeAll) en el controller; pertenece al service | `DashboardController.java:107-117` |
| RV14 | MEDIA | Naming | `DateRange.java` está en `webapp.validation` (root level) en lugar de `webapp.validation.annotations` o un subpaquete dedicado a contratos — `docs/forms-and-validation.md` propone organizar en subdirectorios | `webapp/validation/DateRange.java` |
| RV15 | BAJA | Naming | `BlockService` interfaz declara métodos con `public` redundante (interfaces son public por default) | `BlockService.java:11-14` |
| RV16 | BAJA | Style | `RentServiceImpl` mezcla imports con FQN (`java.util.Arrays.asList(...)`, `java.util.stream.Collectors.toSet()`) cuando podrían simplificarse con un import | `RentServiceImpl.java:270,402` |
| RV17 | BAJA | Convención | El `respond` controller usa `redirectAttrs.addFlashAttribute("responseError", true)` cuando `errors.hasErrors()` pero `RentResponseForm` solo valida `@NotNull Boolean accepted` y el formulario ni siquiera renderiza `<form:errors>` — flujo de error muerto | `RentRequestController.java:123-126` |

---

## DETALLE POR HALLAZGO

### RV1 — `createRent` no es atómico respecto al conflict-check

**Severidad:** CRÍTICA
**Estado:** ⬜ pendiente
**Localización:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:79-90`

**Problema:**
El validator `RentAvailabilityValidator` chequea `hasConflictingRent` durante el `@Valid` del form. Pero entre ese chequeo y la persistencia del `Block` + `Rent` dentro de `createRent` pueden pasar milisegundos en los que otro usuario reserva el mismo intervalo:

```java
// RentServiceImpl.java:79-90
@Transactional
@PreAuthorize(...)
public Rent createRent(final LocalDate startDate, final LocalDate endDate, final Long productId, final Long renterId) {
    final RentPriceResult priceResult = productService.computeRentPrice(productId, startDate, endDate);

    final Block block = blockService.createBlock(startDate, endDate, productId);
    final Rent created = rentDao.createRent(productId, block.getId(), renterId,
            priceResult.getTotal(), priceResult.getCurrency());
    ...
}
```

El `@Transactional` cubre la operación pero **no incluye un re-check de conflict adentro de la misma TX**. Dos requests simultáneos del usuario A y B pueden ambos pasar la validación, ambos abrir TX, ambos insertar `Block` + `Rent` PENDING, y el `hasConflictingRent` ya ejecutado en la validation phase no protege.

**Vector de ataque:** dos navegadores en paralelo apuntando al mismo producto y mismo rango. Ambos POSTs llegan al mismo tiempo, ambos pasan el validator, ambos se persisten. Quedan dos `Rent` PENDING superpuestos para el mismo producto.

**Fix propuesto:**
Re-validar `hasConflictingRent` dentro de la transacción de `createRent` antes del insert, con `SERIALIZABLE` o una unique constraint `(product_id, block_from, block_to, status NOT IN (CANCELLED, PAYMENT_CANCELLED))`. Idealmente: constraint en BD que el DAO traduce a una `RentConflictException` que el form-error muestra al usuario.

```java
@Transactional
public Rent createRent(...) {
    if (rentDao.hasConflictingRent(productId, startDate, endDate)) {
        throw new RentConflictException(productId, startDate, endDate);
    }
    // ... resto del flujo
}
```

**Justificación:**
- **PAW_Directives.md §9 — Sprint 2 — Validaciones:** *"Los errores deben existir en client-side Y en Spring. (...) la validación encodea una business rule (...) la lógica de negocio pertenece al service como un método dedicado"* — re-check en la misma TX es la única forma robusta.
- **`docs/forms-and-validation.md` — Service-thrown business exceptions in lieu of validator:** *"If a flow cannot be expressed as a constraint (e.g., concurrent state-machine race), the service throws a domain exception."*
- **`docs/architecture.md` — Transaction management:** *"@Transactional lives only on service classes."*

---

### RV2 — Controllers usan `@AuthenticationPrincipal AuthUser` (viola convención)

**Severidad:** ALTA
**Estado:** ⬜ pendiente
**Localización:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:65, 87, 102, 122, 138, 156, 169, 176`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:41, 53`

**Problema:**
El proyecto fijó como convención que **los controllers deben recibir el usuario logueado vía `@ModelAttribute("loggedUser") User`** (resuelto una sola vez por `CurrentUserAdvice`), y **`AuthUser` es un detalle de implementación interno del paquete `webapp.auth`** que los controllers no deben conocer.

`RentRequestController` y `DashboardController` incumplen sistemáticamente:

```java
// RentRequestController.java:62-66
@GetMapping("/rents/{rentId}")
public ModelAndView manage(@PathVariable("rentId") final Long rentId,
                           @RequestParam(required = false) final String reviewSent,
                           @AuthenticationPrincipal final AuthUser authUser) {
    final Long userId = authUser.getUser().getId();
```

Lo mismo en `DashboardController.java:41` y `:53`.

**Fix propuesto:**
Recibir `@ModelAttribute("loggedUser") final User loggedUser` y eliminar la dependencia con `AuthUser`. `CurrentUserAdvice` (declarado en `docs/security.md`) ya resuelve el usuario para todo el package `webapp.controller`.

**Justificación:**
- **`docs/security.md` — Accessing the logged-in user from controllers:** *"Convention: use `@ModelAttribute("loggedUser") final User loggedUser`. **Do NOT use `@AuthenticationPrincipal`**, do NOT call `SecurityContextHolder` from controllers."*
- **`docs/security.md` — `UserDetailsService` + `AuthUser`:** *"**Controllers MUST NOT depend on `AuthUser` directly.** They receive the domain `User` via `@ModelAttribute("loggedUser")`."*
- **`docs/anti-patterns.md` — `SecurityContextHolder` en controllers:** *"`if (loggedUser != null)` everywhere instead of letting the matchers in WebAuthConfig enforce authentication."* (corolario: la convención de usuario va por `loggedUser` exclusivamente).

---

### RV3 — `findOwnedBy*` devuelve Optional en lugar de tirar excepción

**Severidad:** ALTA
**Estado:** ⬜ pendiente
**Localización:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:106-123`

**Problema:**
`docs/security.md` establece el patrón canónico:

> Pattern: a `findOwnedByX(resourceId, userId)` method in the service that throws `ResourceNotFoundException` or `ForbiddenException`.

Pero la implementación devuelve `Optional<Rent>`:

```java
// RentServiceImpl.java:106-109
@Transactional(readOnly = true)
public Optional<Rent> findOwnedByProvider(final Long rentId, final Long providerId) {
    return rentDao.findById(rentId)
            .filter(r -> r.getProduct() != null && providerId.equals(r.getProduct().getProviderId()));
}
```

Y el javadoc de la interfaz (`RentService.java:23-28`) lo declara: *"Indistinguishability is intentional: the controller emits the same 403 for both cases — no info leak"*. **Pero esa "indistinguishability" en realidad necesita que el caller convierta el `Optional.empty()` en 403** y solo un caller lo hace (`respond`, RV4). El controller `manage` (`:62-75`) **no chequea ownership** — la protección viene de `WebAuthConfig.filterChain` (línea 84) que invoca `rentAccessHandler.canAccessAsParticipant` antes de llegar al controller.

Eso es un esquema híbrido que viola el principio de "single source of truth" para ACL (`docs/security.md`).

**Fix propuesto:**
Hacer que los tres métodos sigan el contrato declarado en `docs/security.md`:

```java
public Rent findOwnedByProvider(final Long rentId, final Long providerId) {
    final Rent rent = rentDao.findById(rentId)
            .orElseThrow(() -> new ResourceNotFoundException("Rent not found: " + rentId));
    if (rent.getProduct() == null || !providerId.equals(rent.getProduct().getProviderId())) {
        throw new ForbiddenException("User " + providerId + " is not provider of rent " + rentId);
    }
    return rent;
}
```

**Justificación:**
- **`docs/security.md` — Ownership service-level pattern:** *"a `findOwnedByX(resourceId, userId)` method in the service that throws `ResourceNotFoundException` or `ForbiddenException`."* (cita textual)
- **`docs/security.md` — Anti-patterns flagged by the cátedra:** *"Returning 404 for forbidden resources (and 403 for not-found ones)."* — la asimetría es exactamente lo que el patrón canónico previene.
- **`docs/anti-patterns.md` — "Uso inconsistente de no existe":** *"Mezclar `null`, `Optional.empty()`, excepciones (...) Elegir una sola convención y mantenerla"*. Mixed convention aquí.

---

### RV4 — `respond` controller llama `findOwnedByProvider` y descarta el resultado

**Severidad:** ALTA
**Estado:** ⬜ pendiente
**Localización:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:128`

**Problema:**
```java
// RentRequestController.java:117-132
@PostMapping("/rents/{rentId}/respond")
public ModelAndView respond(@PathVariable("rentId") final Long rentId,
                            @Valid @ModelAttribute("rentResponseForm") final RentResponseForm form,
                            final BindingResult errors,
                            final RedirectAttributes redirectAttrs,
                            @AuthenticationPrincipal final AuthUser authUser) {
    if (errors.hasErrors()) {
        redirectAttrs.addFlashAttribute("responseError", true);
        return new ModelAndView("redirect:/rents/" + rentId);
    }
    final boolean accepted = Boolean.TRUE.equals(form.getAccepted());
    rentService.findOwnedByProvider(rentId, authUser.getUser().getId());   // ← resultado descartado
    rentService.respondToRent(rentId, accepted);
    ...
}
```

`findOwnedByProvider` devuelve `Optional<Rent>` (RV3) y aquí se ignora completamente. La call inmediata `respondToRent` ya tiene `@PreAuthorize("@rentAccessHandler.canAccessAsProvider(...)")` (`RentServiceImpl.java:148`). Es **doble check**.

Existe un plan registrado en `0_Plans/CATALOG.md` (`rents/plan_rent-controller-preauthorize-cleanup.md`) — "Quitar checks de ownership a nivel controller que duplican `@PreAuthorize` del service" — que **aún no se aplicó a este endpoint**.

**Fix propuesto:** Borrar la línea 128. `respondToRent` ya está protegido por `@PreAuthorize`.

**Justificación:**
- **`docs/security.md` — Anti-patterns flagged by the cátedra:** *"Manual ownership checks in controllers"*.
- **`docs/domain-and-layering.md` — Controllers:** *"Controllers must not contain business logic. Any rule about (...) permissions (...) belongs in the service layer."*
- **`docs/security.md` — ACL — single source of truth:** *"All access rules live in **one** place"* — duplicar el check rompe esa garantía.

---

### RV5 — Forms POST sin `<form:form modelAttribute>`; `RentResponseForm` es dead form

**Severidad:** ALTA
**Estado:** ⬜ pendiente
**Localización:**
- `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:169-178`
- `webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag:530-538`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentResponseForm.java`

**Problema:**
El controller `respond` declara `@Valid @ModelAttribute("rentResponseForm") final RentResponseForm form` y espera un binding con un form. Pero **ningún JSP usa `<form:form modelAttribute="rentResponseForm">`**. El POST se hace con HTML plano:

```jsp
<%-- rent-card.tag:169-173 --%>
<form action="<c:url value='/rents/${rentData.rentId}/respond'/>" method="post"
      onsubmit="this.querySelector('[type=submit]').disabled=true">
    <input type="hidden" name="accepted" value="false"/>
    <paw:button text="${rcReject}" variant="danger-soft" type="submit" cssClass="w-100"></paw:button>
</form>
```

Y en `rent-action-panel.tag:530-532`:
```jsp
<form id="respond-form" method="post" action="${respondUrl}">
    <input type="hidden" name="accepted" id="respond-accepted">
</form>
```

Spring liga `name="accepted"` con `form.getAccepted()` por convención, pero:
1. **`<form:errors>` nunca se renderiza** — los errores de validación no se muestran al usuario.
2. **No hay `<form:hidden>` para el CSRF** — el form pasa porque Spring Security está configurado en `WebAuthConfig` pero por convención `<form:form>` añade el token automáticamente. Si el equipo activara CSRF posteriormente sin actualizar estos forms, romperían silenciosamente.
3. **El `responseError` flash attribute** (`RentRequestController.java:124`) se setea pero ningún JSP lo lee (verificado con grep en `rents-list.jsp` y `manage.jsp`).

**Fix propuesto:** Usar `<form:form modelAttribute="rentResponseForm">` con `<form:hidden path="accepted">` y renderizar `<form:errors path="accepted">`. O bien, sacar el form y hacer el POST con `@RequestParam("accepted") boolean accepted` (más simple para 2 valores).

**Justificación:**
- **`docs/forms-and-validation.md` — Controller-side rules for forms:** *"On validation errors → return the form view (NOT redirect — a redirect drops the model, including the errors)."* — pero acá hace `redirect:/rents/...` con flash, y el flash no se lee.
- **`docs/views-and-jsp.md` — Forms con Spring Form Taglib:** ejemplo canónico usa `<form:form modelAttribute="...">` y `<form:errors path="...">`.
- **`PAW_Directives.md §6 — Formularios:** *"El `modelAttribute` de `<form:form>` debe coincidir exactamente con el `@ModelAttribute` del controller."*

---

### RV6 — `cancelRent` mezcla check de ownership inline con check de estado (divergencia)

**Severidad:** ALTA
**Estado:** ⬜ pendiente
**Localización:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:212-227`

**Problema:**
Casi todas las acciones de transición usan `@PreAuthorize("@rentAccessHandler.canAccessAsX(...)")` + `transition(...)`. Pero `cancelRent` (al ser "either participant") rompe el patrón y hace el check inline:

```java
// RentServiceImpl.java:212-227
@Transactional
public Rent cancelRent(final Long rentId, final Long userId) {
    final Rent rent = rentDao.findById(rentId)
            .filter(r -> isParticipant(r, userId))
            .orElseThrow(() -> new ForbiddenException("rent not accessible"));
    if (rent.getStatus() != RentStatus.APPROVED) {
        throw new InvalidRentStateException(rent.getStatus());
    }
    ...
}
```

Diferencias problemáticas:
1. Las demás acciones reciben `Long rentId` solamente; aquí también `userId`, que es lo que `@PreAuthorize` normalmente provee a través del handler. Inconsistencia.
2. Si el rent no existe, devuelve `ForbiddenException` — lo cual está bien para no leak (consistente con la regla 404 vs 403), pero al hacerlo a mano el caller (controller) no puede saber si el ID era válido o no.
3. `cancelRent` **no tiene `@PreAuthorize`** mientras que `cancelPayment` (también either participant) **sí lo tiene** (`:230-236`). Patrón roto.

**Fix propuesto:**
```java
@Transactional
@PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId.toString())")
public Rent cancelRent(final Long rentId, final Long userId) {
    final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    if (rent.getStatus() != RentStatus.APPROVED) throw new InvalidRentStateException(rent.getStatus());
    // ...
}
```

**Justificación:**
- **`docs/security.md` — Ownership pattern:** la consistencia entre acciones es crítica para evitar olvidos.
- **`docs/anti-patterns.md` — Validación de ownership manual en controllers y services:** *"Mover a un método del service que tira `ForbiddenException`"* — pero entonces debería ser **el mismo handler** que el resto, no una variante inline.

---

### RV7 — N+1 potencial en assembleRentData con lazy Product/Block/Renter

**Severidad:** ALTA
**Estado:** ⬜ pendiente
**Localización:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:393-397` · `models/src/main/java/ar/edu/itba/paw/models/Rent.java:28-38`

**Problema:**
`Rent` declara todas sus asociaciones (`Product`, `Block`, `Renter`) con `FetchType.LAZY`:

```java
// Rent.java:28-38
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "product_id")
private Product product;

@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "block_id")
private Block block;

@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "renter_id")
private User renter;
```

`fetchByIds` carga los Rents sin `JOIN FETCH`:

```java
// RentJpaDao.java:393-397
private List<Rent> fetchByIds(final List<Long> ids) {
    return em.createQuery("FROM Rent r WHERE r.id IN :ids ORDER BY r.id DESC", Rent.class)
            .setParameter("ids", ids)
            .getResultList();
}
```

`assembleRentData` (`RentServiceImpl.java:397-417`) accede a `r.getProduct()`, `r.getProduct().getTitle()`, `r.getBlock().getBlockFrom()`, `r.getRenter().getId()` — cada uno dispara una query separada por rent. Para una página de 12 rents son **48 queries** adicionales como mínimo (1 por entity por rent), más las imágenes del producto. El dashboard puede ser muy lento.

**Fix propuesto:** Usar `JOIN FETCH` en `fetchByIds`:

```java
private List<Rent> fetchByIds(final List<Long> ids) {
    return em.createQuery(
        "SELECT DISTINCT r FROM Rent r " +
        "LEFT JOIN FETCH r.product p LEFT JOIN FETCH p.images " +
        "LEFT JOIN FETCH r.block " +
        "LEFT JOIN FETCH r.renter " +
        "WHERE r.id IN :ids ORDER BY r.id DESC", Rent.class)
        .setParameter("ids", ids)
        .getResultList();
}
```

**Justificación:**
- **`docs/guidelines.md` — Data Access & Performance:** *"Avoid N+1 query patterns. (...) Prefer: fetching all required data in a single query; joining necessary tables."*
- **`docs/anti-patterns.md` — N+1 queries / JOINs en Java:** marcado como **error conceptual grave** por la cátedra.
- **`docs/pagination-and-search.md` — Anti-patterns:** *"Doing JOINs in Java (`for` loop calling `findById`) — N+1 queries."*

---

### RV8 — Tests mockean `Rent.class` (entidad JPA)

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Localización:** `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java` (todos los `Mockito.mock(Rent.class)`)

**Problema:**
`Rent` es una entidad JPA real con campos `final`-equivalentes vía constructor + setters generados por Hibernate. Cuando los tests hacen `Mockito.mock(Rent.class)`:

```java
final Rent pending = Mockito.mock(Rent.class);
Mockito.when(pending.getStatus()).thenReturn(RentStatus.PENDING);
```

ocultan:
1. **Bugs de hidratación**: una entidad real lanzaría `LazyInitializationException` fuera de TX; el mock devuelve mansamente el valor stubeado.
2. **Pasos de comportamiento**: si el equipo agrega lógica en getters (`getEffectivePrice` en Product es un caso similar), los mocks no la ejercitan.
3. **Brittleness**: cada test queda acoplado a la implementación interna.

La cátedra (PAW_Directives §8) prohíbe `Mockito.verify` y `Mockito.spy` por validar implementación; mockear el SUT-adjacent entity es la misma categoría — testea el mock, no el behavior.

**Fix propuesto:** Construir `Rent` real con el constructor public (`new Rent(product, block, renter, totalPrice, currency)`). Si hace falta forzar el `status` para testear transiciones, agregar un constructor de testing o usar reflection para setear el campo en `@BeforeEach`.

**Justificación:**
- **`docs/testing.md` — `assertEquals` on domain objects requires `equals()`:** asume entidades reales. La discusión sobre `equals` es moot si todo es mock.
- **`docs/testing.md` — Why no `Mockito.verify` / `Mockito.spy`:** *"Testing the implementation, not the observable behavior."* — mockear la entity de retorno aplica la misma crítica.
- **`docs/anti-patterns.md` — Tests sin mockear las llamadas al DAO en services:** *"Si no mockeás los DAOs, no es un test de service unitario."* — pero al mockear la propia entity también: el test deja de ser unitario en sentido útil.

---

### RV9 — `RentJdbcDaoTest.java` está vacío

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Localización:** `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java:1-5`

**Problema:**
```java
package ar.edu.itba.paw.persistence;

// Tests de la implementación legacy JDBC reemplazada por RentJpaDao.
// Ver RentJpaDaoTest para la suite activa.
```

Es un archivo Java sin `class` declaration. **Compila** porque solo tiene `package` + comments, pero:
- Aparece en el reporte de `mvn test` como "0 tests, 0 failures" para la clase fantasma.
- Confunde al lector: ¿es un test placeholder? ¿error de borrado?

**Fix propuesto:** Borrar el archivo. `RentJpaDaoTest.java` ya cubre el contrato.

**Justificación:**
- **`docs/anti-patterns.md` — Repository hygiene:** *"Tests comentados (delete them or fix them)."*
- **`docs/guidelines.md` — Repository hygiene:** mismo punto.

---

### RV10 — `RentRequestControllerAdvice` redirige a `/dashboard/my-rents` siempre

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Localización:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestControllerAdvice.java:17-22`

**Problema:**
```java
@ExceptionHandler(InvalidRentStateException.class)
public ModelAndView handleInvalidRentState(final InvalidRentStateException ex, final RedirectAttributes ra) {
    LOGGER.warn("Invalid rent state transition attempted: {}", ex.getMessage());
    ra.addFlashAttribute("rentStateError", true);
    return new ModelAndView("redirect:/dashboard/my-rents");
}
```

Pero el atacante puede ser un provider (cuya página de dashboard es `/dashboard/my-products-rents`), o un usuario gestionando un rent específico (`/rents/{rentId}`). Redirigir todo a `/dashboard/my-rents` siempre lleva al provider a la página equivocada y deshace el progreso de la conversación.

Además, el flash `rentStateError` solo se lee en `dashboard/rents-list.jsp:37` — si el usuario está en otra vista nunca se entera del error.

**Fix propuesto:** Redirigir al referer o al `/rents/{rentId}` que se infiere de la URL del request. Mejor: re-renderizar la vista actual con el error inline.

**Justificación:**
- **`docs/architecture.md` — `@ControllerAdvice`:** la convención del proyecto es mapear excepciones a status + error view, no a redirects ciegos.
- **UX:** redirigir al provider a la página del renter es confuso y rompe el flow.

---

### RV11 — `RentJdbcDao.java` con 544+ líneas comentadas

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Localización:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java:1-44`

**Problema:**
El archivo entero está como comentario (`// import ...`, `// @Repository`, etc.) con la nota *"Comentada en lugar de borrada para conservar referencia histórica."* El git history ya es la referencia histórica — no hace falta dejar 540 líneas de código zombi en el repo.

**Fix propuesto:** Borrar el archivo. Si alguien necesita la implementación legacy, `git log --diff-filter=D --` la recupera.

**Justificación:**
- **`docs/anti-patterns.md` — Repository hygiene:** *"Tests comentados (delete them or fix them)."* — aplica a cualquier código comentado.
- **`docs/guidelines.md` — Repository hygiene:** mismo punto.

---

### RV12 — `FutureOrPresentDateValidator` usa `LocalDate.now()` sin zona

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Localización:** `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/FutureOrPresentDateValidator.java:17`

**Problema:**
```java
return !value.isBefore(LocalDate.now());
```

`LocalDate.now()` usa la zona horaria del JVM (UTC en muchos containers). Un usuario en GMT-3 que reserva para "hoy" a las 21:30 hora local va a fallar la validation si el JVM está en UTC (donde ya es "mañana"). Y al revés: hasta las 3:00 AM en UTC, "hoy local" es "ayer UTC".

**Fix propuesto:** Usar la zona horaria del proyecto explícita: `LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"))` o exponer un `Clock` por configuration y inyectarlo.

**Justificación:**
- **`docs/anti-patterns.md` — Boxed primitives sin necesidad / Auto-unboxing peligroso:** mentalidad similar (asumir el default es peligroso).
- **`docs/architecture.md` — `@Async` and `ThreadLocal` pitfalls:** problema análogo con `LocaleContextHolder.getLocale()`; la lección general es **no depender de defaults globales**.

---

### RV13 — `DashboardController.computeReviewableRentIds` con lógica en controller

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Localización:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:107-117`

**Problema:**
```java
private Set<Long> computeReviewableRentIds(final Long userId, final List<RentData> rents) {
    final List<Long> finishedRentIds = new ArrayList<>();
    for (final RentData r : rents) {
        if (r.isFinished()) finishedRentIds.add(r.getRentId());
    }
    if (finishedRentIds.isEmpty()) return Collections.emptySet();
    final Set<Long> reviewed = reviewService.findReviewedRentIds(userId, finishedRentIds);
    final Set<Long> reviewable = new HashSet<>(finishedRentIds);
    reviewable.removeAll(reviewed);
    return reviewable;
}
```

Esto es **filtrar + collect + set-difference**, exactamente lo que `docs/domain-and-layering.md` prohíbe en controllers:

> Bad examples in controllers: filter collections; sort domain data; deduplicate entities; resolve conflicts.

**Fix propuesto:** Mover a `ReviewService.computeReviewableRentIds(userId, rents)`.

**Justificación:**
- **`docs/domain-and-layering.md` — Controllers:** *"Controllers must NOT perform complex data transformations. They must not: filter collections; (...) deduplicate entities; resolve conflicts. These transformations belong to the service layer."*

---

### RV14 — `DateRange.java` en root de `webapp.validation`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Localización:** `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/DateRange.java`

**Problema:**
La pregunta del scope ("¿está bien que sea root level?") es legítima. La estructura del package es:

```
webapp/validation/
├── annotations/  ← @ValidDateRange, @AvailabilityRange, etc.
├── validators/   ← DateRangeValidator, AvailabilityRangeValidator, etc.
├── groups/       ← grupos de validación
└── DateRange.java  ← contrato sin subdirectorio
```

`DateRange` es una interface-contract que las forms implementan (`RentForm`, otras). No es annotation ni validator. Pero al estar suelta queda fuera de cualquier subdirectorio coherente.

**Fix propuesto:** Crear `webapp/validation/contracts/` (o `interfaces/`) y mover `DateRange` ahí. O, alternativamente, dejarlo en root pero documentar la decisión.

**Justificación:**
- **`docs/forms-and-validation.md` — Folder layout for custom validators:** *"The current convention is to split annotations and validator implementations into two subdirectories"*. `DateRange` no encaja en ninguno y la decisión no está documentada.

---

### RV15 — `BlockService` interfaz declara `public` redundante

**Severidad:** BAJA
**Estado:** ⬜ pendiente
**Localización:** `service-contracts/src/main/java/ar/edu/itba/paw/services/BlockService.java:11-14`

**Problema:**
```java
public interface BlockService {
    public Block createBlock(...);   // 'public' es redundante
    public Optional<Block> findById(...);
    public List<Block> getBlocksByProduct(...);
    public List<BlockedDateRange> getBlockedDateRanges(...);
}
```

Los métodos de una interface son siempre public por default.

**Justificación:**
- **`docs/anti-patterns.md` — Métodos de interfaz con `public`:** *"Las interfaces ya son public por definición; declarar los métodos con `public` es ruido. Importante por estilo, no por corrección."*

---

### RV16 — Imports con FQN en lugar de import normal

**Severidad:** BAJA
**Estado:** ⬜ pendiente
**Localización:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:270, 402`

**Problema:**
```java
// línea 270
final List<RentStatus> nonFinal = java.util.Arrays.asList(...);

// línea 402
.collect(java.util.stream.Collectors.toSet());
```

`Arrays` y `Collectors` deberían estar importados al tope. El estilo del resto del archivo es importar todo (ver imports 33-46).

**Fix propuesto:** Mover a imports.

**Justificación:**
- **`docs/guidelines.md` — Code Style:** *"Pick one language for identifiers (...) and stick to it"*. Por analogía: estilo consistente de imports.

---

### RV17 — `responseError` flash sin destino de renderizado real

**Severidad:** BAJA
**Estado:** ⬜ pendiente
**Localización:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:123-126`

**Problema:**
```java
if (errors.hasErrors()) {
    redirectAttrs.addFlashAttribute("responseError", true);
    return new ModelAndView("redirect:/rents/" + rentId);
}
```

`rent/manage.jsp` no lee `responseError` (verificado con grep). El único `rentStateError` que `rents-list.jsp` lee es otro flash distinto. Flow muerto.

**Fix propuesto:** Eliminar el set del flash o agregar un `<c:if test="${responseError}">` en `manage.jsp` que muestre algo significativo. Combinado con RV5 — `RentResponseForm` solo valida `@NotNull` sobre `Boolean accepted`, y el `<input type="hidden" name="accepted" value="true|false">` siempre llena ese campo → `errors.hasErrors()` jamás se cumple para casos no maliciosos.

**Justificación:**
- **`docs/anti-patterns.md` — Anti-patterns con flow:** dead code de error-handling es desorden.

---

## TREE DEL SCOPE

<pre>
paw-2026a-10/
├── webapp/src/main/java/ar/edu/itba/paw/webapp/
│   ├── controller/
│   │   ├── RentRequestController.java                 ❌ RV2, RV4, RV17
│   │   ├── RentRequestControllerAdvice.java           ❌ RV10
│   │   └── DashboardController.java                   ❌ RV2, RV13
│   ├── form/
│   │   ├── RentForm.java                              ✅
│   │   ├── RentResponseForm.java                      ❌ RV5
│   │   └── InitiatePaymentForm.java                   ✅
│   └── validation/
│       ├── DateRange.java                             ⚠️ RV14
│       ├── annotations/
│       │   ├── ValidDateRange.java                    ✅
│       │   ├── AvailabilityRange.java                 ✅
│       │   ├── FutureOrPresentDate.java               ✅
│       │   ├── ValidRentAvailability.java             ✅
│       │   ├── ValidPaymentProof.java                 ✅
│       │   └── NotSelfProvider.java                   ✅
│       └── validators/
│           ├── DateRangeValidator.java                ✅
│           ├── AvailabilityRangeValidator.java        ✅
│           ├── FutureOrPresentDateValidator.java      ❌ RV12
│           ├── RentAvailabilityValidator.java         ✅
│           ├── PaymentProofValidator.java             ✅
│           └── NotSelfProviderValidator.java          ✅
├── service-contracts/src/main/java/ar/edu/itba/paw/services/
│   ├── RentService.java                               ❌ RV3 (contract divergent from docs/security)
│   ├── BlockService.java                              ❌ RV15
│   └── dto/
│       ├── RentData.java                              ✅
│       └── RentEmailPayload.java                      ✅
├── services/src/main/java/ar/edu/itba/paw/services/
│   ├── RentServiceImpl.java                           ❌ RV1, RV3, RV6, RV16
│   └── BlockServiceImpl.java                          ✅
├── persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/
│   ├── RentDao.java                                   ✅
│   └── BlockDao.java                                  ✅
├── persistence/src/main/java/ar/edu/itba/paw/persistence/
│   ├── RentJdbcDao.java                               ❌ RV11
│   ├── RentJpaDao.java                                ❌ RV7
│   └── BlockJpaDao.java                               ✅
├── models/src/main/java/ar/edu/itba/paw/models/
│   ├── Rent.java                                      ⚠️ contributes to RV7 (LAZY without JOIN FETCH support)
│   ├── Block.java                                     ✅
│   ├── BlockedDateRange.java                          ✅
│   └── enums/
│       ├── RentStatus.java                            ✅
│       ├── RentDashboardCategory.java                 ✅
│       └── FinishedDashboardRow.java                  ✅
├── webapp/src/main/webapp/WEB-INF/views/
│   ├── rent/manage.jsp                                ✅
│   └── dashboard/rents-list.jsp                       ✅
├── webapp/src/main/webapp/WEB-INF/tags/
│   ├── rent-card.tag                                  ❌ RV5
│   ├── rent-status-badge.tag                          ✅
│   ├── rent-action-panel.tag                          ❌ RV5
│   ├── rent-tabs.tag                                  ✅
│   └── rent-total-price.tag                           ✅
├── services/src/test/java/ar/edu/itba/paw/services/
│   ├── RentServiceImplTest.java                       ❌ RV8
│   └── BlockServiceImplTest.java                      ✅
└── persistence/src/test/java/ar/edu/itba/paw/persistence/
    ├── RentJdbcDaoTest.java                           ❌ RV9
    ├── RentJpaDaoTest.java                            ✅
    └── BlockJpaDaoTest.java                           ✅
</pre>

---

## OBSERVACIONES POSITIVAS (no son hallazgos)

- **`RentStatus` transitions exhaustivas (9+ estados)** con auto-expiración por scheduler — bien diseñado.
- **`@PreAuthorize` + `RentAccessHandler`** centraliza ACL en service layer (`docs/security.md` cumplido para 6 de 7 acciones).
- **Email locale del destinatario** (`RentServiceImpl.java:451-455`) usa `user.getPreferredLanguage()`, no `LocaleContextHolder.getLocale()` — cumple `docs/anti-patterns.md`.
- **`@Async` con try/catch + ERROR log** en `EmailServiceImpl` (línea 1052 menciona el comment, los 22 `@Async` métodos están correctamente protegidos).
- **`@Scheduled cron = "0 0 8 * * *"`** corre el reminder diario; `@EnableScheduling` está en `WebConfig`.
- **`hasConflictingRent`** excluye `CANCELLED` y `PAYMENT_CANCELLED` — testeado (`RentJpaDaoTest.testHasConflictingRentWhenOnlyCancelledRentOverlapsReturnsFalse`).
- **DTO `RentData` se ensambla en service** (`assembleAsRenter` / `assembleAsProvider`), no en controller — `docs/domain-and-layering.md` cumplido.
- **`<c:out>` consistente en JSPs/tags** del scope — XSS bien manejado.
- **No hay `<%`, `<%=`, ni `style=""` inline** en el scope.
- **No hay `Mockito.verify` / `Mockito.spy`** en los tests.
- **`@PathVariable` siempre con nombre explícito**.
- **`BindingResult` siempre inmediatamente después de `@Valid`**.

---

## REFERENCIAS

- `docs/security.md` — sección "Accessing the logged-in user from controllers" (RV2), "Ownership — service-level pattern" (RV3, RV4), "ACL — single source of truth" (RV4), "Anti-patterns flagged by the cátedra" (RV3, RV4, RV6).
- `docs/domain-and-layering.md` — sección "Controllers" (RV13).
- `docs/forms-and-validation.md` — secciones "Folder layout for custom validators" (RV14), "Controller-side rules for forms" (RV5), "Service-thrown business exceptions" (RV1).
- `docs/views-and-jsp.md` — sección "Forms con Spring Form Taglib" (RV5).
- `docs/architecture.md` — sección "Transaction management" (RV1), "@Async and ThreadLocal pitfalls" (RV12).
- `docs/guidelines.md` — sección "Data Access & Performance" (RV7), "Repository hygiene" (RV9, RV11).
- `docs/testing.md` — sección "Why no `Mockito.verify`" (RV8).
- `docs/anti-patterns.md` — Multiple sections (RV2, RV3, RV6, RV7, RV9, RV11, RV15).
- `PAW_Directives.md §9` — RentStatus transitions, Validaciones arquitecturales, Ownership pattern.
