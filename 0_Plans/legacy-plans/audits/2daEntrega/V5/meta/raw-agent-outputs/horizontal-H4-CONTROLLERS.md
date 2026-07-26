# H4-CONTROLLERS · Horizontal Audit (V5)

**Scope:** `webapp/src/main/java/ar/edu/itba/paw/webapp/` — 33 controllers + 2 controller advices, 1 global handler, 8 auth beans, 2 config classes, 1 interceptor, 36 forms, 24 validators, 4 dtos, 2 utils, 4 validation groups.

**Branch / Commit:** `main` / `d005ce61`
**Total LOC scanned:** 3531 LOC controllers + ~2k LOC auth/forms/validators/config.

---

## RESUMEN EJECUTIVO

| ID | Sev | Categoría | Archivo:línea | Estado |
|---|---|---|---|---|
| C-H4-01 | ALTO | Acoplamiento controller↔dominio | `ProductControllerAdvice.java:32-40` | OPEN |
| C-H4-02 | ALTO | Lógica de negocio en controller (orquestación de N+1 / decisión de dominio) | `MyListingsController.java:78-99` · `AdminController.java:236-256, 295-326` | OPEN |
| C-H4-03 | ALTO | Try-catch de excepción de negocio en controller | `ProductController.java:122-127` | OPEN |
| C-H4-04 | ALTO | `@PreAuthorize` SpEL `#id` sin `@P` y sin flag `-parameters` | 14 controllers, ~25 endpoints | FIXED (`<parameters>true</parameters>`) |
| C-H4-05 | ALTO | `accessDeniedPage` duplica `@ExceptionHandler(AccessDeniedException)` | `WebAuthConfig.java:121` + `GlobalExceptionHandler.java:105-110` | OPEN |
| M-H4-06 | MEDIO | `@PathVariable` sin nombre explícito (TP1 reincidente) | `FavoritesController.java:45, 56` | OPEN (B-06) |
| M-H4-07 | MEDIO | `@RequestParam` sin nombre explícito | `ProductController.java:70` | OPEN |
| M-H4-08 | MEDIO | Mensajes hardcodeados en `GlobalExceptionHandler` (logs, no vista) | `GlobalExceptionHandler.java:67, 94, 101…` | INFO (no van a UI) |
| M-H4-09 | MEDIO | Lógica de presentación duplicada/N+1 mitigado en controller | `AdminController.listReports:236-256` | OPEN |
| M-H4-10 | MEDIO | Self-route service-call repetida (`hasActiveRents`) | `ProfileController.java:203, 247` | OPEN |
| M-H4-11 | MEDIO | DTO con lógica de presentación en controller | `ProductAvailabilityController.DateRangeDto` (inner) :82-96 | OPEN |
| M-H4-12 | MEDIO | Acceso a `getProductDetail`/`getProductById` desde view-render path | `RentRequestController.java:117-122, 136-141, 171-173` | OPEN |
| M-H4-13 | MEDIO | `IllegalStateException` para invariante de dominio en super-class | `BaseProductFormController.java:28-30` | OPEN |
| M-H4-14 | MEDIO | Logger en `WARN` por flujo de UX (Forbidden) | `ProductAccessHandler.java:31, 36` ×4 handlers | INFO |
| B-H4-15 | BAJO | Validator no `@Component` (sin DI) — funciona pero atípico | `PasswordsMatchValidator.java` (sin `@Component`) | OPEN |
| B-H4-16 | BAJO | `@ControllerAdvice` global sin scope (`GlobalExceptionHandler`) | `GlobalExceptionHandler.java:35` | INFO |
| B-H4-17 | BAJO | Hardcoded inner class `DateRangeDto` con `name=null` mágico | `ProductAvailabilityController.java:78` | OPEN |
| B-H4-18 | BAJO | `@PreAuthorize` falta en `MyListingsReportsController.listAwaiting` | `MyListingsReportsController.java:43-53` | OPEN (defensa profunda) |
| B-H4-19 | BAJO | `parseEnumOrNull` y `parseSlugs` duplicados cross-controller | `AdminController:429` · `CatalogController:353,363` · `MyListingsController:103-124` | OPEN |
| B-H4-20 | BAJO | Mensaje hardcoded en `ImageProcessingException` (form) | `PublishProductForm.java:214` | OPEN |
| B-H4-21 | BAJO | `LOGGER` en exception handler con stacktrace pero status `500` no diferencia dominio vs infra | `GlobalExceptionHandler.handle500:180-185` | OPEN |
| I-H4-22 | INFO | `CurrentUserAdvice` recarga el user por id en cada request (potencial N+1 en panel admin con muchos requests) | `CurrentUserAdvice.java:47` | INFO |
| I-H4-23 | INFO | `replaceHistorySuccessHandler` inline HTML+JS en `WebAuthConfig` | `WebAuthConfig.java:149-176` | INFO |

---

## DETALLE DE HALLAZGOS

### C-H4-01 — ALTO · `ProductControllerAdvice` parsea path manualmente

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java:32-40`
```
private static String extractProductId(final String uri) {
    final String[] parts = uri.split("/");
    for (int i = 0; i < parts.length - 1; i++) {
        if ("products".equals(parts[i])) {
            return parts[i + 1];
        }
    }
    return "";
}
```
**Diagnóstico:** El advice extrae el `productId` parseando manualmente la URI. Rompe ante cambios de rutas, no respeta context-path/encoding, y produce `"redirect:/products/"` (URL inválida) si no encuentra. Debería resolverse via `HandlerMethod` o `RequestAttributes` (URI template variables ya están en `HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE`).
**Fuente:** `docs/anti-patterns.md` (Lógica de negocio en controllers — incluye parsing manual de path).

### C-H4-02 — ALTO · Lógica de orquestación de dominio en `MyListingsController` y `AdminController`

**`MyListingsController.java:78-99`** filtra publications ACTIVE en Java, computa staleProductIds, computa selectedSlugs en `LinkedHashSet`s. La decisión "qué publicaciones merecen el badge stale" sale como una composición service+stream en el controller — debería ser una sola llamada `productService.findMyListingsWithStaleFlag(...)`.

**`AdminController.listReports:236-256`** y `reportDetail:295-326` agregan datos cross-DAO (`coverImageByProductId`, `profilePictureByUserId`, `reportActions`, `productActions`, `userActions`) directamente desde 3-4 services. Es **ensamblar resultado de múltiples services** = error grave TP1 (docs/domain-and-layering.md `Controllers`).
**Fix:** introducir DTOs `ReportListView` / `ReportDetailView` armados por `ReportService`.
**Fuente:** `docs/correcciones-cohorte.md §2.1` ("Lógica de negocio en controllers"), `docs/domain-and-layering.md`.

### C-H4-03 — ALTO · Try-catch de `NoPriceForRentRangeException` en `ProductController.quote`

**`ProductController.java:122-127`:**
```
try {
    final RentPriceResult result = productService.computeRentPrice(id, from, to);
    return ResponseEntity.ok(QuoteResponse.from(result));
} catch (NoPriceForRentRangeException e) {
    return ResponseEntity.unprocessableEntity().build();
}
```
**Diagnóstico:** Controller maneja excepción de negocio. `GlobalExceptionHandler:91-96` ya mapea `NoPriceForRentRangeException → 409` para flujos JSP. Para el endpoint JSON `/quote` necesita 422; agregar un `@ExceptionHandler` por-controller (`ProductControllerAdvice` o nuevo `QuoteControllerAdvice`) que distinga por `Accept` o por `@ResponseBody`. Hoy duplica intención (handler para JSP vs catch para JSON) y el método queda con un branch que viola la regla TP1 §3 "no try-catch de excepciones de negocio en controllers".
**Fuente:** `docs/guidelines.md` (Error Handling).

### C-H4-04 — ALTO · `@PreAuthorize` con SpEL `#id` sin `@P` y sin `-parameters`

**Evidencia previa:** `pom.xml` no configuraba `maven-compiler-plugin` ni `<parameters>true</parameters>`. JDK 21 + `<maven.compiler.release>21</maven.compiler.release>`. `grep -rn '@P\b'` en `webapp/src/main/java/` → **0 ocurrencias**.
**Endpoints afectados:** todos los `@PreAuthorize("@xxxAccessHandler.foo(authentication, #rentId/#id/#productId/#reportId)")`. Inventario rápido:
- `ProductController.java:99` (`#id`)
- `EditProductController.java:36, 46, 82` (`#id`)
- `ReplicateProductController.java:31, 41` (`#id`)
- `ProductStatisticsController.java:25` (`#id`)
- `ProductAvailabilityController.java:44` (`#id`)
- `PausesController.java:45, 54, 68` (`#productId`)
- `MyListingsProductReportsController.java:49` (`#productId`)
- `MyListingsReportsController.java:55, 67` (`#reportId`)
- `RentRequestController.java:62, 90, 108, 128, 147, 164, 191, 198, 206, 213, 220` (`#rentId`)
- Plus `WebAuthConfig.java:31` `@EnableMethodSecurity(prePostEnabled = true)`

**Diagnóstico:** Spring Security 5.8 normalmente resuelve `#paramName` via `LocalVariableTableParameterNameDiscoverer` (lee debug info, requiere `<debug>true</debug>` o sin optimizar). `maven-compiler-plugin` por defecto compila con `<debug>true</debug>`, **así que probablemente funciona en local**, pero la cohorte TP1 lo marcó como "robust always" requiere `@P("id")` explícito o `-parameters`. Riesgo si algún build futuro setea `<debug>false</debug>` o `<parameters>false</parameters>` → todos los `@PreAuthorize` empezarían a tirar `SpelEvaluationException` y dar 403 silencioso.
**Fix aplicado:** se agregó `<parameters>true</parameters>` al `maven-compiler-plugin` del parent `pom.xml` y a las declaraciones locales de módulos que redefinen el plugin (`models`, `persistence`, `persistence-contracts`, `service-contracts`, `services`). Spring Security ahora puede resolver `#id`, `#productId`, `#reportId` y `#rentId` desde metadatos de parámetros de bytecode, sin depender de debug info.
**Fuente:** `docs/security.md` (Ownership — declarativo), `docs/correcciones-cohorte.md §2.1` ("nota explícita Spring Security 5.8").

### C-H4-05 — ALTO · `accessDeniedPage` + `@ExceptionHandler(AccessDeniedException)` colisionan

**`WebAuthConfig.java:121`:** `.accessDeniedPage("/error/403")` envía 302 → `/error/403`.
**`GlobalExceptionHandler.java:105-110`:** maneja `AccessDeniedException` y devuelve `error/403` con status 403.
**`ProductControllerAdvice.java:16-22`:** ALSO maneja `AccessDeniedException` para producto-detalle (flash + redirect).

**Diagnóstico:** El handler local del advice de Product gana sobre el global, OK; pero la combinación `accessDeniedPage` + global handler significa que para un `@PreAuthorize` denegado fuera del producto, Spring Security envía un redirect a `/error/403` mientras GlobalExceptionHandler hubiera querido renderizar la vista directamente. Resultado: doble redirect; el browser ve `302 → /error/403`. Tampoco respeta `RedirectAttributes`. Ver doc cátedra: "elegir UNO de los dos canales".
**Fix:** quitar `.accessDeniedPage("/error/403")`. El `@ExceptionHandler(AccessDeniedException)` del GlobalExceptionHandler ya cubre la regla (devuelve la vista directamente con 403).
**Fuente:** `docs/security.md` ("ACL — donde vive cada regla" — pick one per endpoint).

### M-H4-06 — MEDIO · `@PathVariable` sin nombre explícito (TP1 §B-06 reincidente)

**`FavoritesController.java:45`** `public String addFavorite(@PathVariable final Long productId, …)`
**`FavoritesController.java:56`** `public String removeFavorite(@PathVariable final Long productId, …)`

**Diagnóstico:** Confirmado: **únicas dos** ocurrencias en todo el proyecto. Resto usa `@PathVariable("id")` correctamente. Aunque C-H4-04 quedó cubierto por `<parameters>true</parameters>`, la cohorte lo marca como "siempre nombre explícito".
**Fix trivial:** agregar `("productId")`.
**Fuente:** `docs/anti-patterns.md` (`@PathVariable` sin nombre explícito), `audits/2daEntrega/ESTADO.md` B-06.

### M-H4-07 — MEDIO · `@RequestParam` sin nombre explícito

**`ProductController.java:70`:** `@RequestParam(required = false) final String rentSent`. Único caso de `@RequestParam` sin `value=`/explicit name en webapp/controller. Ya no depende de debug-info por el fix de `<parameters>true</parameters>`, pero sigue siendo inconsistente con la regla de nombres explícitos.

### M-H4-08 — MEDIO · `GlobalExceptionHandler` LOGGER.warn con mensajes hardcoded (no UI)

**`GlobalExceptionHandler.java:67, 94, 101, 108, 115, 122, 129, 136, 143, 150, 157, 164, 171, 183`.**
**Diagnóstico:** El cohort-doc finding ("mensajes hardcoded en GlobalExceptionHandler") apunta a textos que terminan en la UI (no a logs). Acá los mensajes son sólo para SLF4J — no se envían al cliente. Las vistas (`error/403`, `error/404`, etc.) sí usan `<spring:message>`. **NO es finding cátedra**, pero documentado para evitar confusión con la transcripción del TP2 grupo 7/10.
**Status:** INFO.

### M-H4-09 — MEDIO · `listReports` arma `coverImageByProductId` + `profilePictureByUserId` desde 2 services para evitar N+1

**`AdminController.java:236-256`:** controller orquesta 3 services (`reportService`, `productImageService`, `userService`) y mapea ids para evitar N+1. Es lógica de presentación + decisión de qué columnas pre-cargar, debería estar en un `ReportListView` armado por `ReportService` (que ya lo hace para `RepeatedReportsView:279-290` — ¡buen patrón!). Replicar.

### M-H4-10 — MEDIO · `rentService.hasActiveRents` llamado dos veces

**`ProfileController.java:203` (handler de deactivate) y `247` (render del danger zone).** Ambos llaman `rentService.hasActiveRents(loggedUser.getId())`. En el flujo POST→render-form-on-error son 2 queries innecesarias.
**Fix:** cachear en el método handler como `final boolean hasActiveRents` y pasarlo al render.

### M-H4-11 — MEDIO · DTO inline con lógica + nullable en `ProductAvailabilityController`

**`ProductAvailabilityController.java:82-96` `DateRangeDto`:** clase estática inline con 3 strings, `renter` puede ser `null` (caso pause). Es DTO con semántica condicional. Debería vivir bajo `webapp/dto/` y separar dos tipos: `RentedDateRangeDto` y `PausedDateRangeDto`.

### M-H4-12 — MEDIO · `RentRequestController` ejecuta `buildRentManageView` 4× en cada path error

**`RentRequestController.java:117, 137, 172`** — cada `BindingResult.hasErrors()` path llama `rentService.buildRentManageView(rentId, loggedUser.getId())` para repintar. Esto es OK semánticamente pero significa que el path-error rinde 2× lo mismo si hay reintento (un POST inválido + GET subsiguiente). No es bug, sólo coste.

### M-H4-13 — MEDIO · `IllegalStateException` para invariante de modelo en `BaseProductFormController`

**`BaseProductFormController.java:28-30`:** lanza `IllegalStateException` si `product.getDefaultPrice() == null`. La domain-invariant dice "todo product tiene price". Si se viola, el response es 500 sin contexto. Mejor `UnexpectedDomainStateException` mapeado a 500 con log de severidad ERROR (similar a `EmailTemplateLoadException`).

### M-H4-14 — MEDIO · `LOGGER.warn` en handlers de acceso (`*AccessHandler`)

Los handlers loguean `WARN` ante cada `false`. Si un user no autenticado o sin permisos navega a `/products/X/edit`, se loguean 2 WARNs (`isOwner` + `canCreateRent` chain). Reducir a `DEBUG` salvo casos sospechosos (provider intentando rentar propio producto, etc.).

### B-H4-15 — BAJO · `PasswordsMatchValidator` sin `@Component`

**`PasswordsMatchValidator.java:9`:** clase sin `@Component`. Otros validators sí lo tienen. Funciona porque no inyecta nada y Spring instancia validadores via `LocalValidatorFactoryBean`. No es bug.

### B-H4-16 — BAJO · `GlobalExceptionHandler` global sin scope

**`GlobalExceptionHandler.java:35`:** `@ControllerAdvice` sin `basePackages`. Captura excepciones de TODO el classpath (incluido async, scheduled, etc.). Aceptable y deliberado, pero contrasta con `CurrentUserAdvice` que sí scopea a `ar.edu.itba.paw.webapp.controller`.

### B-H4-18 — BAJO · `MyListingsReportsController.listAwaiting` sin `@PreAuthorize`

**`MyListingsReportsController.java:43-53`:** lista reports del provider. La seguridad fluye por `loggedUser.getId()` en el service. Funciona, pero defensa en profundidad sugiere también un `@PreAuthorize("isAuthenticated()")` para que un futuro change en `WebAuthConfig` no exponga el endpoint.

### B-H4-19 — BAJO · `parseEnumOrNull` / `parseSlugs` duplicado

`AdminController.java:429-436` · `CatalogController.java:353-366` · `MyListingsController.java:103-124`. Mismo helper repetido. Extraer a `webapp/util/EnumParse.java`.

### B-H4-20 — BAJO · `PublishProductForm.extractImages` lanza `ImageProcessingException("Ocurrio un error...")`

**`PublishProductForm.java:214`:** mensaje hardcoded en español ("Ocurrió un error al procesar las imagenes, intenta de nuevo."). Si la excepción se renderiza en alguna vista (no encontré handler específico), va sin i18n. Mover el mensaje a `messages.properties` y resolverlo desde el handler.

### B-H4-21 — BAJO · `handle500` y `handleInternalDomainError` agrupan sin diferenciar origen

`GlobalExceptionHandler:168-173` mapea `EmailTemplateLoadException` y `UnexpectedRentStateException` (dominio) al mismo `error/500`. Difícil de distinguir en logs si convergen. Aceptable.

### I-H4-22 — INFO · `CurrentUserAdvice.loggedUser` recarga el usuario cada request

**`CurrentUserAdvice.java:47`:** `userService.findById(authUser.getUserId()).orElse(authUser.getUser())`. Cada request HTTP hace una query a `users`. Aceptable mientras esté en `@Transactional(readOnly=true)` del service. Si se cachea (`@Cacheable` o atributo de sesión) hay que cuidar la consistencia de `isVerified` / `role`.

### I-H4-23 — INFO · `replaceHistorySuccessHandler` inline HTML

`WebAuthConfig.java:149-176` escribe `<!DOCTYPE…>` con JS inline para sustituir `/login` en el history del browser. Funciona y está bien comentado (`AuthSupport.sanitizeInternalUrl` previene XSS). Aceptable pero conceptualmente raro tener HTML+JS dentro de un `@Configuration`.

---

## PATRONES (≥3 archivos)

### P1 · `@PreAuthorize` con `#id` sin `@P` (C-H4-04)
**FIXED por build config:** ~25 endpoints en 14 controllers quedan cubiertos por `<parameters>true</parameters>` en `maven-compiler-plugin`. Detalle en C-H4-04.

### P2 · `@RequestMapping(value=…, method=RequestMethod.X)` en lugar de `@GetMapping`/`@PostMapping`
Inventario rápido — controllers que aún usan `@RequestMapping(method=)` en handlers (TP1 verifica el `method=`, no que se use shortcut):
- `ProfileController.java` (10× endpoints `@RequestMapping(method=...)`)
- `PublishProductController.java` (2×)
- `PasswordResetController.java` (3×)
- `AdminLocationController.java` (5×)
- `RequestLocationController.java` (2×)
- `LandingController.java` (1×)
- `ProductAvailabilityController.java` (1×)
- `ProductStatisticsController.java` (1×)
- `MyListingsReportsController.java` (3×)
- `MyListingsProductReportsController.java` (1×)
- (todos ya declaran `method=` → cumplen reincidencia A-02 fixed)

**Diagnóstico:** No es finding cátedra (mientras `method=` esté presente), pero la inconsistencia con `@GetMapping`/`@PostMapping` de los otros controllers (LoginController, ImageController, ErrorController, FavoritesController, HistoryController, etc.) hace que el corrector pueda señalar code-style. **Recomendación menor:** unificar todos a `@GetMapping`/`@PostMapping`.

### P3 · DTO/View ensamblado en controller (no en service)
- `AdminController.java:236-256` (`listReports` + `coverImageByProductId` + `profilePictureByUserId`)
- `AdminController.java:295-326` (`reportDetail` + `reportActions` + `productActions` + `userActions`)
- `MyListingsController.java:78-99` (filtrar ACTIVE + `staleProductIds` + slugs)
- `MyListingsProductReportsController.java:60-71` (`actionsByReportId` ordenado)
- `DashboardController.java:39-44` (`reviewableRentIds` + `view`)

**Fix uniforme:** crear DTO `XxxListView` / `XxxDetailView` armado por el service. El proyecto YA tiene precedente bueno (`RepeatedReportsView`, `RentDashboardView`).

### P4 · Helpers de parsing duplicados (B-H4-19)
3 controllers re-implementan `parseSlugs` / `parseEnumOrNull`. Extraer.

### P5 · Method-level `@ModelAttribute` factories (≥4 archivos — buen patrón)
- `ProfileController.java:46-84` (8 factories)
- `ProductController.java:139-152` (3 factories)
- `RentRequestController.java:47-60` (3 factories)
- `LoginController` y demás usan parámetro-level

Aceptable y consistente.

---

## RECHEQUEO OBLIGATORIO

| Item | Estado | Evidencia |
|---|---|---|
| **B-06** `@PathVariable` sin nombre en `FavoritesController` (addFavorite ~:45, removeFavorite ~:56) | **PRESENT** | `FavoritesController.java:45, 56` — `@PathVariable final Long productId` (sin `("productId")`). Confirmado por grep: únicas 2 ocurrencias en todo `webapp/controller/`. |
| **M-05** clamp `page>totalPages` en HistoryController + CatalogController (no 500 en `?page=999`) | **FIXED ambos** | `HistoryController.java:36-40` clamp explícito; `CatalogController.java:185-197` clamp explícito + comentario inline. Ambos re-piden la última página y devuelven contenido en lugar de 500. |
| **A-02** `ErrorController` usa `@GetMapping` (no `@RequestMapping` sin `method=`) | **FIXED** | `ErrorController.java:12, 18, 24` todos con `@GetMapping("/error/403\|404\|500")` + `@ResponseStatus`. |
| **Lógica de dominio en controllers (reinc TP1)** | | |
| · `DashboardController` (orquesta rent+review) | **PARCIAL** | `DashboardController.java:39-44`: `reviewableRentIds = reviewService.findReviewableRentIds(userId, view.getRents())` — la regla "qué rent es reviewable" YA está en `ReviewService` (correcto), pero el controller orquesta dos services (`rentService.buildRenterDashboardView` + `reviewService.findReviewableRentIds`). Es una composición ligera; ideal sería que `rentService.buildRenterDashboardView` reciba un flag o que `RentDashboardView` traiga `reviewableRentIds` precomputados. **Score:** mejor que TP1, no perfecto. |
| · `buildFilterQueryString` / `parseCategoryFilters` en `CatalogController` | **FIXED** | `parseCategoryFilters` ya **no existe** en el controller. `productService.buildCategorySizeFilters(categories, extractSizeFilters(allParams))` (`CatalogController.java:139-140`) — la regla está en el service. `extractSizeFilters` queda en controller pero es presentación pura (param-name → `Map`), no decide. **No hay `buildFilterQueryString`** — la búsqueda usa `<form method="get">` con hidden inputs (fix correcto). |
| · `detectContentType` en `ImageController` | **FIXED** | `ImageController.java:39` — `imageService.detectContentType(bytes)`. Migrado al service. |
| **GlobalExceptionHandler: mensajes hardcoded vs MessageSource (corrector B TP2)** | **N/A** | Los strings hardcodeados son **logs SLF4J** (`LOGGER.warn(...)`), no contenido enviado a vista. Las vistas `error/403`, `404`, `400`, `413`, `500`, `auth/reset-password-invalid`, `auth/verify-email-invalid`, `auth/admin-invite-invalid` SÍ usan `<spring:message>`. **No hay finding cátedra acá.** |
| **`@PreAuthorize` backing handlers con `@P` para SpEL `#id`** | **FIXED** | `grep '@P\b' webapp/src/main/java/` → 0 hits, pero ahora el build declara `<parameters>true</parameters>` en `maven-compiler-plugin`. Los SpEL `#id`/`#productId`/`#reportId`/`#rentId` ya no dependen de debug-info. |

---

## VERIFICACIONES POSITIVAS (no findings)

- `CurrentUserAdvice` correcto: `@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")`, `loggedUser` resuelto vía `SecurityContextHolder` UNA sola vez (única excepción tolerada por `docs/security.md`). Controllers consumen via `@ModelAttribute("loggedUser") final User loggedUser`.
- `BindingResult` **inmediatamente** tras `@Valid` en TODOS los 25+ handlers (verificado por grep).
- PRG aplicado consistentemente: error → return view; éxito POST → `new ModelAndView("redirect:/...")`.
- `WebAuthConfig` orden de matchers correcto: public matchers ANTES de `/admin/**` ANTES de `anyRequest().hasAnyRole("USER","ADMIN")`.
- `formLogin.usernameParameter("email").passwordParameter("password")` declarados explícitamente.
- `rememberMeKey` externalizada vía `@Value("${rememberme.key}")` + assertion ≥32 chars en constructor (excelente).
- Logout no manual — manejado por Spring Security (`.logout(...)`).
- Auth beans con `@Component` (no `@Service`): `LoginFailureHandler`, `AuthenticationFacade`, `RentAccessHandler`, `ProductAccessHandler`, `UserDetailsService`, `ReportAccessHandler` — todos correctos (`docs/anti-patterns.md` "Stereotype incorrecto" no aplica).
- `web.xml` sin `CharacterEncodingFilter` duplicado (declarado UNA vez en `web.xml:47-58`; no hay bean redundante en `WebConfig`).
- `multipartResolver` definido en `WebConfig.java:87-95` con límites explícitos (10MB/file, 30MB total) + `MultipartFilter` declarado en `web.xml:85-96` ANTES de Spring Security (correcto comment inline).
- Validators (`NewUserValidator`, `ExistingProductIdValidator`) inyectan **services** vía `@Autowired UserService/ProductService` — no DAOs (correcto).
- `PasswordsMatchValidator` desacoplado del form concreto via reflexión (`BeanWrapperImpl` + `password()/confirmPassword()` annotation params) — fix de TP1 finding "validator acoplado a form específico" aplicado correctamente.
- `WebSecurityCustomizer` ignora `/css/**`, `/js/**`, `/assets/**`, `/favicon.ico` — correcto para no procesar estáticos en filter chain.
- `@PreAuthorize` SIEMPRE en controllers, NUNCA en services (verificado por grep) — cumple `docs/security.md`.
- IDs en path / filtros en query: `/admin/users/{userId}/promote`, `/products/{id}/edit`, `/catalog?location=...&page=N` — convención respetada.

---

## RESUMEN

**Total findings:** 23 (5 ALTOS · 9 MEDIOS · 7 BAJOS · 2 INFO).

**TP1 reincidentes vivos:**
- B-06 (`@PathVariable` sin nombre, 2 endpoints en FavoritesController).
- C-H4-02 (lógica de orquestación en controller, AdminController + MyListingsController).

**TP1 fixed correctamente:** A-02, `parseCategoryFilters`, `buildFilterQueryString`, `detectContentType`, `M-05` clamp, ownership via `@PreAuthorize` declarativo, rememberMe key externalizada, validators desacoplados, BindingResult inmediatamente tras @Valid, locale handling en mails.

**Nuevos riesgos altos no documentados antes:**
- `@PreAuthorize` SpEL sin `@P`/`-parameters` — **FIXED** con `<parameters>true</parameters>` en `maven-compiler-plugin`.
- `accessDeniedPage` + `@ExceptionHandler(AccessDeniedException)` doble canal de 403.
- Try-catch de business exception en `ProductController.quote` (impedancia JSP vs JSON).

**Patrones que cruzan ≥3 archivos:**
- P1 SpEL sin @P (25 endpoints) — **FIXED** por `-parameters`.
- P2 `@RequestMapping(method=...)` vs `@GetMapping`/`@PostMapping` (inconsistencia estilística cross-controller).
- P3 DTO/View ensamblado en controller en lugar del service (5 controllers).
- P4 helpers de parsing duplicados.
- P5 method-level `@ModelAttribute` factories (buen patrón, ≥4 archivos).
