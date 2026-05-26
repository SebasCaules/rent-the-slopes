# Auditoría horizontal — Capa WEBAPP/Controllers (2daEntrega/V2)

Branch: `main` · Commit: `38f6d5f` · Fecha: 2026-05-24
Scope: `webapp/src/main/java/ar/edu/itba/paw/webapp/{controller,auth,config,interceptor,form,dto,util,validation,binding,exception}` + `webapp/src/main/webapp/WEB-INF/web.xml`

---

## Resumen ejecutivo

- 28 controllers, 4 `@ControllerAdvice` (`GlobalExceptionHandler`, `CurrentUserAdvice`, `LoginControllerAdvice`, `RentRequestControllerAdvice`, `ProductControllerAdvice`).
- 2 advices están **scoped por `assignableTypes`** (RentRequest, Product, Login) — correcto. `CurrentUserAdvice` está scoped por `basePackages` — correcto.
- `WebAuthConfig` usa el patrón moderno `SecurityFilterChain` y `@EnableMethodSecurity` está habilitado (es necesario porque `ImageController` usa `@PreAuthorize`).
- `GlobalExceptionHandler` cubre 13 tipos de exception + catch-all `Exception` → 500. Cobertura amplia, alineada con `docs/architecture.md`.
- 4 forms `try/catch` en controllers: 2 son aceptables (controlados, no de negocio) y 2 son violaciones.

Prefijo de severidad: **C** crítico · **A** alto · **M** medio · **B** bajo · **I** info.

---

## HALLAZGOS

### C1 · `@AuthenticationPrincipal AuthUser` en 2 controllers — viola convención del proyecto

**Severidad:** Crítico (regresión del V1; ya estaba marcado y el equipo arregló parte, pero quedaron 2 controllers).

**Archivos / líneas:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` — líneas 65, 87, 102, 122, 138, 156, 169, 176 (8 handlers).
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java` — líneas 41, 53 (2 handlers).

**Detalle:** `docs/security.md` (sección "Accessing the logged-in user from controllers") dice textualmente:

> **Convention: use `@ModelAttribute("loggedUser") final User loggedUser`.** Do NOT use `@AuthenticationPrincipal`, do NOT call `SecurityContextHolder` from controllers, do NOT call it from services.

El resto del proyecto sigue la convención (`AdminController`, `EditProductController`, `CatalogController`, `ProfileController`, `MyListingsController`, `PausesController`, `ProductController`, `PublishProductController`, `FavoritesController`, `AdminLocationController`, `ReportController`, `HistoryController`, `RequestLocationController`, `ProductStatisticsController` — todos usan `@ModelAttribute(value = "loggedUser", binding = false) final User loggedUser`).

Estos 2 controllers son la regresión que el V1 ya marcó (10 controllers en V1 → solo 2 quedan, pero todavía no se completó la migración).

**Impacto:**
- Inconsistencia entre controllers.
- `AuthUser` (clase del paquete `webapp.auth`) se filtra a la capa controller, violando la separación `controller → domain User`.
- El `User` resuelto por `@ModelAttribute("loggedUser")` en `CurrentUserAdvice` puede tener atributos refrescados de la DB; `authUser.getUser()` retorna el snapshot que se cargó en login (potencialmente stale).

**Fix:**
- Reemplazar `@AuthenticationPrincipal final AuthUser authUser` por `@ModelAttribute(value = "loggedUser", binding = false) final User loggedUser` en los 10 handlers de RentRequestController y los 2 de DashboardController.
- Reemplazar `authUser.getUser().getId()` y `authUser.getUserId()` por `loggedUser.getId()`.

---

### A1 · `@PathVariable` sin nombre explícito en FavoritesController

**Severidad:** Alto (anti-pattern explícito en `docs/guidelines.md` y `docs/anti-patterns.md`).

**Archivos / líneas:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:45` — `@PathVariable final Long productId`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:56` — `@PathVariable final Long productId`.

**Detalle:** `docs/guidelines.md` dice:

> ```java
> // RIGHT — robust, no compile-flag dependency
> public void m(@PathVariable("id") final Long id) { ... }
> ```
> Spring tiene un fallback que mira el debug info, pero no se garantiza con cualquier setup de compilación.

Todos los otros controllers del proyecto declaran nombre explícito (`@PathVariable("productId")`, `@PathVariable("rentId")`, etc.). FavoritesController es el único que rompe la convención.

**Fix:** `@PathVariable("productId") final Long productId` en ambos handlers.

---

### A2 · Lógica de negocio en `DashboardController` (`computeReviewableRentIds`)

**Severidad:** Alto (anti-pattern `docs/domain-and-layering.md` — "Controllers must NOT contain business logic").

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:107-117`

**Detalle:** El controller filtra rents finished, llama al service y arma un set diff:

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

Esto responde a la pregunta de negocio "¿qué rents de la lista son review-eligibles?". `docs/domain-and-layering.md` dice:

> **Bad examples in controllers:** filter collections; sort domain data; deduplicate entities; resolve conflicts. These transformations belong to the service layer.

**Fix:** Mover el método al `ReviewService` como `findReviewableRentIds(userId, List<Rent>)` y que el controller llame `reviewService.findReviewableRentIds(userId, rents)`.

---

### A3 · `try/catch (ResourceNotFoundException)` en AdminController (negocio capturado en controller)

**Severidad:** Alto.

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:334-339`

```java
Product reportedProduct = null;
if (productId != null) {
    try {
        reportedProduct = productService.getProductById(productId);
    } catch (final ResourceNotFoundException ex) {
        reportedProduct = null;
    }
}
```

**Detalle:** `docs/guidelines.md` dice "Controllers must not use try-catch for business errors". Aunque el comportamiento es defensivo (mostrar la página de detail aunque el producto haya sido eliminado del catálogo), `getProductById` lanza una excepción tipada **de negocio** (`ResourceNotFoundException` de `service-contracts`) y se la come en el controller.

**Fix opciones:**
1. Cambiar a `Optional<Product> findProductById(id)` en `ProductService` y usar `.orElse(null)`. Esta es la convención (ver `RentService.findById` que devuelve `Optional`).
2. Si el método estricto es necesario, agregar al `ProductService` un `findByIdOptional(Long)` que devuelva `Optional<Product>`.

---

### A4 · `try/catch (NoPriceForRentRangeException)` en ProductController para devolver 422

**Severidad:** Media (es un endpoint REST `@ResponseBody`, no una vista; aceptable pero podría delegar al handler global).

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:116-121`

```java
try {
    final RentPriceResult result = productService.computeRentPrice(id, from, to);
    return ResponseEntity.ok(QuoteResponse.from(result));
} catch (NoPriceForRentRangeException e) {
    return ResponseEntity.unprocessableEntity().build();
}
```

**Detalle:** El controller maneja explícitamente una excepción de negocio. `GlobalExceptionHandler:68-73` ya tiene `@ExceptionHandler(NoPriceForRentRangeException.class)` que mapea a **500** + `error/500`. Aquí el controller la pisa para devolver **422** (Unprocessable Entity) — esa es la respuesta correcta para un endpoint JSON, pero el handler global pierde sentido si el controller la captura primero.

**Fix opciones:**
1. Cambiar el handler global a `@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)` y dejar que la excepción propague.
2. Sub-tipo de `NoPriceForRentRangeException` que el handler global mapee distinto según el endpoint (overkill).
3. Mantener el try/catch documentando que el endpoint REST necesita un código específico distinto al de las vistas.

Recomendado: opción 1 (centralizar el mapping). Si la página de detail HTML necesita 500, agregar un handler distinto que devuelva ese view.

---

### A5 · `try/catch (IllegalArgumentException)` en FavoritesController + AdminController.parseEnumOrNull

**Severidad:** Bajo (defensiva, no es negocio crítico) → reclasificado como **B1** abajo.

(Movido a B1).

---

### M1 · `AuthSupport` vive en paquete `controller` pero hace gestión de `SecurityContextHolder`

**Severidad:** Medio (violación leve de capa).

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java`

**Detalle:** La clase contiene `autoLogin(...)` que setea `SecurityContextHolder`. Según `docs/security.md`:

> | Layer | Allowed? |
> | controllers | NO — receive the user as `@ModelAttribute` parameter |
> | `webapp.auth` package | YES (e.g., the success handler, custom filters) |

`AuthSupport` no es un controller en sí, pero **está en el package `webapp.controller`**. La búsqueda `grep -rn "SecurityContextHolder" webapp/src/main/java | grep -v webapp/auth | grep -v CurrentUserAdvice` lo lista como uno de los positivos.

**Fix:** Mover `AuthSupport.java` al package `webapp.auth` (donde semánticamente pertenece). Es una clase de soporte de auth, no de orchestration HTTP.

---

### M2 · WebAuthConfig usa `SecurityContextHolder` directamente fuera de webapp.auth/CurrentUserAdvice

**Severidad:** Medio (técnicamente la regla habla de "controllers y services"; `WebAuthConfig` es config no controller, pero el grep lo detectó).

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:115`

```java
.authenticationEntryPoint((request, response, authException) -> {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
        response.sendRedirect(request.getContextPath() + "/error/403");
    } else {
        response.sendRedirect(request.getContextPath() + "/login");
    }
})
```

**Detalle:** Esto está dentro de un `authenticationEntryPoint` (callback de Spring Security). No es controller ni service, está en `config`. Argumentablemente está bien (es código de seguridad), pero la regla "fuera de webapp.auth/CurrentUserAdvice = bug" lo flaggea.

**Fix:** Aceptable, pero por higiene se podría mover la lambda a un bean en `webapp.auth` (`CustomAuthenticationEntryPoint extends DelegatingAuthenticationEntryPoint`) o documentar en `docs/security.md` que `WebAuthConfig` es una excepción permitida.

---

### M3 · WebAuthConfig — orden de matchers: `/admin/**` después de `/rents/{rentId}/**`

**Severidad:** Medio (verificar que no hay overlap; en este caso no hay porque los paths no se solapan, pero la práctica recomendada por la cátedra es declarar primero los matchers más restrictivos).

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:69-93`

**Detalle:** El orden actual:

```java
.requestMatchers("/rents/{rentId}", "/rents/{rentId}/**").access(... rentAccessHandler ...)
.requestMatchers("/admin/**").hasRole("ADMIN")
.anyRequest().hasAnyRole("USER", "ADMIN")
```

`/admin/**` y `/rents/...` no se solapan, así que first-match-wins funciona. **Pero** el orden recomendado por `docs/anti-patterns.md`:

> Spring Security con orden de matchers incorrecto: `anyRequest().authenticated()` antes que rutas más restrictivas → las rutas restrictivas quedan apenas autenticadas. **First match wins**. Las rutas públicas se declaran primero, las protegidas después, y `anyRequest()` siempre al final.

En este caso `anyRequest()` está al final correctamente. El orden actual es **válido**. Marcado como **info / cosmético**: por consistencia, los matchers de admin podrían ir antes de los de rents (más restrictivo primero). No es un fix obligatorio.

---

### M4 · Logout custom-disabled CSRF afecta `POST /logout`

**Severidad:** No aplica (CSRF excluido del scope).

(Restricción del audit: CSRF está fuera del scope.)

---

### M5 · `RentRequestController.respond` llama `findOwnedByProvider` y luego `respondToRent` por separado — ownership chequea fuera de service de transición

**Severidad:** Medio.

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:117-132`

```java
rentService.findOwnedByProvider(rentId, authUser.getUser().getId());
rentService.respondToRent(rentId, accepted);
```

**Detalle:** Dos llamadas al service: la primera valida ownership, la segunda hace la transición. Esto es lógica de orquestación en el controller — debería resolverse en una sola llamada del service `respondToRent(rentId, providerId, accepted)` que internamente chequea ownership (que es lo que el patrón `findOwnedByX` exactamente debería hacer).

Compare con `cancelRent(rentId, userId)` que ya recibe el userId. La asimetría sugiere refactor.

**Fix:** Que `respondToRent` reciba `providerId` y haga el ownership check internamente. Eliminar la llamada explícita a `findOwnedByProvider`.

---

### M6 · UserDetailsService de auth shadow al de Spring (nombres iguales)

**Severidad:** Bajo (estilo) → reclasificado a B2 abajo.

(Movido a B2).

---

### M7 · `ProductController.productDetail` usa `getProductDetailAndRecordView` — view tracking dentro del read

**Severidad:** Info (no es bug, mencionado en V1 audit como cleanup positivo). El controller pasa correctamente el `loggedUser.getId()` como parámetro (no usa `SecurityContextHolder` ni `LocaleContextHolder` dentro del service `@Async`).

---

### B1 · `try/catch (IllegalArgumentException)` en FavoritesController.safeRedirect + AdminController.parseEnumOrNull

**Severidad:** Bajo (defensivo, no negocio).

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:70-91`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:393-400`

**Detalle:** Estos try/catch capturan `IllegalArgumentException` por parsing (URI inválida en `Referer`, enum value inválido). No son excepciones de negocio. Aceptables.

**Fix:** Sin acción. Documentación clara del intent en un comentario (ya hay un comentario en AdminController).

---

### B2 · `UserDetailsService` propia tiene mismo nombre que `org.springframework.security.core.userdetails.UserDetailsService`

**Severidad:** Bajo (estilo).

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java:18`

```java
public class UserDetailsService implements org.springframework.security.core.userdetails.UserDetailsService {
```

**Detalle:** La clase del proyecto se llama igual que la interfaz de Spring. Funciona porque la clase usa el FQN de la interfaz, pero confunde la lectura. Convención típica: `PawUserDetailsService` o `AppUserDetailsService`.

**Fix:** Renombrar a `PawUserDetailsService`. Update injection points (es `@Component`, lo inyectan por interface).

---

### B3 · `@PreAuthorize` solo en `ImageController` — mixing strategies con `WebAuthConfig.requestMatchers`

**Severidad:** Bajo.

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java:27`

```java
@PreAuthorize("@imageAccessHandler.canViewImage(authentication, #id)")
```

**Detalle:** `docs/security.md` dice:

> Do **NOT** mix `requestMatchers` in `WebAuthConfig` with `@PreAuthorize` annotations on controllers/services. Pick one. The team standardizes on the matchers in `WebAuthConfig` — only enable `@EnableGlobalMethodSecurity(prePostEnabled = true)` if there is a justified reason to use `@PreAuthorize`, and document why.

El proyecto activa `@EnableMethodSecurity` y usa `@PreAuthorize` en un solo endpoint (image access con dual public/protected behavior). La excepción está justificada (imágenes protegidas chequean propiedad granular, `requestMatchers` no puede expresarlo). Pero falta documentación en `docs/security.md` (o un comentario en `ImageController`).

**Fix:** Agregar un comentario en `ImageController` explicando por qué este endpoint usa `@PreAuthorize` (control granular por imagen, dual public/protected). Opcional: actualizar `docs/security.md` con la excepción documentada.

---

### B4 · `web.xml` declara `<servlet>` sin nombrar el `contextConfigLocation` del dispatcher (default a `/WEB-INF/<servlet>-servlet.xml` si no se setea)

**Severidad:** Info — funcional, no es bug.

**Archivo:** `webapp/src/main/webapp/WEB-INF/web.xml:94-107`

**Detalle:** El `DispatcherServlet` no recibe `contextConfigLocation` por init-param. Como el `contextClass` está seteado a `AnnotationConfigWebApplicationContext` pero no se le pasa `contextConfigLocation`, Spring usa el `ContextLoaderListener` global. Funciona porque `ContextLoaderListener` ya carga `WebConfig + WebAuthConfig`. No es un bug — solo info.

---

### I1 · `GlobalExceptionHandler.handle500` re-throw `AccessDeniedException`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java:109-112`

```java
@ExceptionHandler(Exception.class)
public ModelAndView handle500(final Exception ex) throws Exception {
    if (ex instanceof AccessDeniedException) throw ex;
    LOGGER.error("Unhandled exception", ex);
    return new ModelAndView("error/500");
}
```

**Detalle:** Re-throw para que Spring Security lo capture y aplique `accessDeniedPage`. Correcto pero frágil — si alguien declara un `@ExceptionHandler(AccessDeniedException.class)` propio rompe la cadena. **Mejor:** declarar `@ExceptionHandler(AccessDeniedException.class)` que retorne `null` o que invoque el flujo de Spring Security explícitamente. Aceptable actualmente.

---

### I2 · `ProductControllerAdvice.extractProductId(uri)` — extrae el id parseando la URI manualmente

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java:33-41`

**Detalle:** El handler de `AccessDeniedException` reconstruye el `productId` parseando `request.getRequestURI()`. Frágil. Alternativa: en lugar de `redirect`, hacer `forward` o usar `request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE)` que tiene los path-vars ya extraídos.

**Fix:** opcional. Funcional pero mejorable.

---

### I3 · `EmailService.@Async` & `@Transactional` — verificado fuera del scope (no es controller)

**Detalle:** El check se hizo en la capa de services. No aplica a este audit.

---

### I4 · `WebConfig` import de `OpenEntityManagerInViewFilter` en `web.xml`

**Archivo:** `webapp/src/main/webapp/WEB-INF/web.xml:38-45`

**Detalle:** Patrón "Open Session in View" — funciona pero hide N+1 queries de JPA. La cátedra no lo prohíbe explícitamente pero el corrector puede marcarlo. Es un trade-off de Hibernate lazy-loading vs N+1. Documentar o asumir conscientemente.

---

## Tabla resumen

| ID | Severidad | Categoría | Archivo |
|----|-----------|-----------|---------|
| C1 | Crítico | Convención `@ModelAttribute("loggedUser")` | RentRequestController + DashboardController |
| A1 | Alto | `@PathVariable` sin nombre explícito | FavoritesController |
| A2 | Alto | Business logic en controller | DashboardController.computeReviewableRentIds |
| A3 | Alto | try/catch de business exception | AdminController.reportDetail |
| A4 | Medio | try/catch de business exception (REST) | ProductController.quote |
| M1 | Medio | AuthSupport en paquete controller | controller/AuthSupport.java |
| M2 | Medio | SecurityContextHolder en WebAuthConfig | WebAuthConfig.authenticationEntryPoint |
| M3 | Medio | Orden de matchers (cosmético) | WebAuthConfig |
| M5 | Medio | Ownership check fuera del service de transición | RentRequestController.respond |
| B1 | Bajo | try/catch IllegalArgumentException defensivo | FavoritesController.safeRedirect, AdminController.parseEnumOrNull |
| B2 | Bajo | UserDetailsService shadow naming | auth/UserDetailsService.java |
| B3 | Bajo | `@PreAuthorize` mixing strategies (justificado, sin doc) | ImageController |
| B4 | Info | DispatcherServlet sin contextConfigLocation | web.xml |
| I1 | Info | GlobalExceptionHandler.handle500 re-throw | GlobalExceptionHandler |
| I2 | Info | ProductControllerAdvice parsea URI manualmente | ProductControllerAdvice |
| I4 | Info | OpenEntityManagerInViewFilter | web.xml |

---

## Lo que está BIEN (validation pass)

- 38+ usos de `@ModelAttribute("loggedUser")` correctos.
- 0 inyecciones de `Dao` en webapp (controllers, validators, forms, dto, util — todos limpios).
- 0 `@Transactional` en controllers.
- 0 `POST /logout` custom — gestión nativa de Spring Security.
- `BindingResult` siempre inmediatamente después de `@Valid @ModelAttribute(...)` (verificado en todos los handlers POST).
- PRG (`return new ModelAndView("redirect:/...")`) aplicado consistentemente en todos los POST handlers.
- 95% de los `@PathVariable` declaran nombre explícito (`@PathVariable("rentId") final Long rentId`) — solo FavoritesController es la excepción.
- IDs siempre en path (`/products/5/edit`, `/rents/{rentId}/respond`), filtros en query (`?location=...`).
- `GlobalExceptionHandler` cubre todas las exceptions del servicio + `MethodArgumentTypeMismatchException` + `MaxUploadSizeExceededException` + `MultipartException` + catch-all.
- `formLogin` configurado con `usernameParameter("email")` y `passwordParameter("password")`.
- `accessDeniedPage("/error/403")` configurado.
- Custom validators inyectan **Services**, nunca DAOs (validado contra `webapp/validation/validators/`).
- `CurrentUserAdvice` único usuario de `SecurityContextHolder` (más `WebAuthConfig.authenticationEntryPoint`, `AuthSupport.autoLogin`, `PersistingLocaleChangeInterceptor`, `NotSelfProviderValidator`, `CurrentPasswordMatchesValidator` — todos justificados, casi todos están en `webapp.auth` o son interceptors/validators).
- `multipartResolver` configurado con límites razonables (10 MB/file, 30 MB/request).
- `messages_es.properties` existe (no verificado en este pass).
- `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` siempre presente en fechas de forms.
- DTOs (`RentManageView`, `RentFilterTab`, `QuoteResponse`, `RentData`, `NavbarCounters`) sin lógica de negocio ni inyección de services.
- Forms en `webapp/form/` sin reusar modelos del dominio.

---

## Para el plan de remediation

Prioridades en orden:
1. **C1** — migrar los 10 handlers restantes a `@ModelAttribute("loggedUser")` (RentRequestController.java + DashboardController.java).
2. **A1** — declarar `@PathVariable("productId")` en FavoritesController (2 líneas).
3. **A2** — mover `computeReviewableRentIds` de DashboardController a ReviewService.
4. **A3** — reemplazar try/catch de ResourceNotFoundException en AdminController.reportDetail por `ProductService.findById(...).orElse(null)`.
5. **M1** — mover `AuthSupport` de `controller` a `webapp.auth`.
6. **M5** — refactor de `RentRequestController.respond` para que ownership viaje al service en una sola llamada.
7. Resto: bajo y opcional.
