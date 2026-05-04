# Corrector Eyes — TP1 — Capa: webapp · backend

## Fuentes consultadas
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/index.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1-referencia-15-grupos.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/controllers-and-validation.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/spring-configuration.md` (lectura previa)
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/.claude/skills/corrector-eyes/SKILL.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/docs/architecture.md`, `docs/forms-and-validation.md`, `docs/domain-and-layering.md`, `docs/guidelines.md`, `docs/setup.md`, `docs/logging.md`

Archivos auditados (todo el scope `webapp · backend` — controllers, validation, config, exception handlers, security, pom, web.xml, properties, logback):
- `webapp/pom.xml`
- `webapp/src/main/webapp/WEB-INF/web.xml`
- `webapp/src/main/resources/application.properties`
- `webapp/src/main/resources/logback.xml`, `logback-test.xml`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/{AuthUser,ImageAccessHandler,RentAccessHandler,UserDetailsService}.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditor.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/{WebAuthConfig,WebConfig}.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/*.java` (18 archivos)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/*.java` (6 archivos)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/exception/ImageProcessingException.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/*.java` (18 archivos)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/util/{JsonUtils,PublicationFormOptionsHelper}.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/**` (anotaciones + validators + groups)
- `webapp/src/main/webapp/controller/ProductController.java` (archivo huérfano)

Notas:
- Se excluyen JSPs y tag files (otra capa).
- NO se aplican checks específicos de Sprint 2 ("filtro `ACTIVE`", "9 valores de `RentStatus`", flujo de pago, payment_image_id, custom validators de Sprint 2). Si aparecen menciones, son sólo descriptivas.

---

## 🔴 GRAVES (8 hallazgos)

[1] Archivo Java fuera de `src/main/java/`, dentro del WAR · `webapp/src/main/webapp/controller/ProductController.java:1`
    Código:
    ```java
    // ...existing code...
    ```
    Problema: hay un `ProductController.java` *vacío/stub* dentro de `src/main/webapp/controller/`. Eso no es un classpath de Java — `src/main/webapp/` es el contenido estático del WAR. El archivo se empaqueta como recurso accesible bajo `/controller/ProductController.java`, exponiendo lo que parezca código fuente al cliente y, si alguien copia código real ahí, además duplica la clase del paquete real (`webapp/src/main/java/.../controller/ProductController.java`). Es exactamente el patrón "archivos basura en el repo" que la cátedra penaliza (Devolución TP1 — 15 grupos, §20 "Archivos basura: carpetas de IDE, configs vacíos, tests comentados").
    Cita: `devolucion-tp1-referencia-15-grupos.md` §20; `docs/setup.md` (§Ubicación de archivos: solo JSP/CSS/JS/WEB-INF en `src/main/webapp/`).
    Fix: borrar `webapp/src/main/webapp/controller/` enterito (es basura del repo).

[2] Credenciales hardcodeadas y trackeadas en git · `webapp/src/main/resources/application.properties:15-17`
    Código:
    ```properties
    mail.username=smtppaw2026a10@gmail.com
    mail.password=qkwp rzln babs mrcm
    ```
    Problema: la app-password de Gmail está commiteada al repositorio. La cátedra lo califica explícitamente como **error grave** ("Tienen credenciales … en el repositorio", grupos 5, 9, 10 de la 2da devolución). También están ahí la URL/usuario/contraseña de la BD productiva (comentadas pero igual visibles en historia de git). Comprometido: cualquiera que clone el repo puede mandar mails como la cuenta del grupo y, si descomentan las prod creds, también acceder a la BD.
    Cita: `devolucion-tp1-referencia-15-grupos.md` Grupo 5 ("Tienen credenciales (mailing, db) en el repositorio"), Grupo 9 ("Tienen credenciales en el repositorio"), Grupo 10 ("Credenciales de Gmail hardcodeadas y trackeadas en git"); `errores-comunes-tp1.md` §"URL de la app como variable de entorno".
    Fix: mover estas claves a un `application-local.properties` git-ignored o a variables de entorno (`@Value("${MAIL_PASSWORD:}")` etc.); rotar la contraseña de Gmail (la actual quedó expuesta en la historia); regenerar la `rememberme.key`. Documentar en README cómo setearlas.

[3] `rememberme.key` débil/no rotada (commiteada) · `webapp/src/main/resources/application.properties:24`
    Código:
    ```properties
    rememberme.key=rts-rememberme-2026a10-secret
    ```
    Problema: la clave de remember-me está en el repositorio y es trivial — patrón idéntico al penalizado en grupos 4, 6, 8, 10 y 11 de la 2da devolución TP1. Quien conozca la key puede forjar tokens "Recordarme" y autenticarse como cualquier usuario. La inyección por `@Value` (vista en `WebAuthConfig.java:48`) está bien hecha, pero el valor de la property la anula como medida.
    Cita: `devolucion-tp1-referencia-15-grupos.md` §21 "rememberme key hardcodeada / débil"; Grupo 10 ("Compromete la seguridad de 'recordarme'"); Grupo 8 ("podría ser un `@Value` … delegando la deserialización a Spring" — ya hecho, falta el dato robusto).
    Fix: poner una clave aleatoria de ≥32 bytes (`openssl rand -base64 48`) en un properties no commiteado o en `${REMEMBERME_KEY}` y dejar el property con default vacío que falle el arranque si no se setea.

[4] Lógica de negocio en `EditProductController.saveEdit` (resolución de currency) · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:67-68`
    Código:
    ```java
    final Price currentPrice = product.getEffectivePriceAt(java.time.LocalDate.now());
    final Currency currency = currentPrice != null ? currentPrice.getCurrency() : form.getCurrency();
    ```
    Problema: el controller decide **qué moneda usar** consultando el "precio efectivo de hoy". Eso es regla de negocio pura ("selecting the default price / deciding which price is effective for a date") y `docs/domain-and-layering.md` la lista textualmente como ejemplo prohibido en controllers. El hecho de que `Product#getEffectivePriceAt` exista en el modelo no lo redime: la decisión ("para editar, la currency vigente es la del precio efectivo de hoy, si no la del form") es del service.
    Cita: `docs/domain-and-layering.md` (Controllers — "Bad examples: deciding which price is effective for a date; selecting the default price"); `errores-comunes-tp1.md` §2 "Lógica de negocio en controllers"; `devolucion-tp1.md` §"Lógica de negocio en controllers (grupos 3, 4, 8)".
    Fix: agregar `productService.updateProduct(...)` con sobrecarga que reciba sólo lo del form y resuelva la currency adentro del service (con `priceService.findEffectiveDefaultPrice(productId)`), o pasar `form.getCurrency()` y que el service decida.

[5] Lógica de negocio en `ProductController.productDetail` (decidir favorito + buscar rent elegible) · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:90-94`
    Código:
    ```java
    if (loggedUser != null && !product.getProviderId().equals(loggedUser.getId())) {
        mav.addObject("isFavorite", favoriteService.isFavorite(loggedUser.getId(), id));
        reviewService.findEligibleRentForReview(loggedUser.getId(), id)
                .ifPresent(rentId -> mav.addObject("eligibleRentId", rentId));
    }
    ```
    Problema: el controller aplica una regla de dominio ("si el usuario logueado NO es el provider → mostrar 'isFavorite' y buscar rent elegible para reseñar"). Eso es un *if* que decide visibilidad/comportamiento basado en ownership y rol — exactamente la categoría que la cátedra trata como "lógica de negocio en controllers" / "ownership manual" (grupos 1, 5, 8, 9, 10, 11 de la 2da devolución). El service debe exponer una operación que devuelva el view-model ya resuelto (con `isFavorite` y `eligibleRentId` precomputados o `null`).
    Cita: `errores-comunes-tp1.md` §2 y §"Control de acceso por ownership"; `devolucion-tp1-referencia-15-grupos.md` §1 "Lógica de negocio en controllers".
    Fix: introducir un service que devuelva un `ProductDetailView` con todo ya resuelto (favorito + rent elegible + reviews + averageRating + blocked dates + special prices + default amount). El controller queda limitado a `mav.addObject("view", productService.getDetailFor(id, userId))`.

[6] Controllers transforman colecciones en streams (filter/map → DTOs y "JSON listo para la vista") · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:130-132,176-179,182-188,201-206`; `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:124,126-135`
    Código:
    ```java
    return blockService.getBlocksByProductId(id).stream()
            .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
            .collect(Collectors.toList());
    ...
    final List<BlockedDateRange> ranges = blockService.getBlocksByProductId(productId).stream()
            .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
            .collect(Collectors.toList());
    return JsonUtils.writeOrFallback(objectMapper, ranges, "[]");
    ...
    final List<SpecialPriceView> views = priceService.findCurrentEffectiveSpecialPrices(productId)
            .stream()
            .map(SpecialPriceView::new)
            .collect(Collectors.toList());
    ...
    final List<ReviewView> views = page.getContent().stream()
            .map(ReviewView::new).collect(Collectors.toList());
    ```
    Y en `EditProductController`:
    ```java
    product.getImages().stream().map(Image::getId).collect(Collectors.toList())
    ...
    priceService.findActiveSpecialPrices(product.getId()).stream()
            .map(p -> { final PublishProductForm.SpecialPrice sp = new PublishProductForm.SpecialPrice();
                        sp.setPriceFrom(p.getPriceFrom()); sp.setPriceTo(p.getPriceTo()); sp.setAmount(p.getAmount());
                        return sp; }).collect(Collectors.toList());
    ```
    Problema: los controllers están haciendo "complex data transformations" — mapeos de modelo → DTO, conversión a Form objects, serialización a JSON. `docs/domain-and-layering.md` §Controllers lo prohíbe explícitamente: "Controllers must not perform complex data transformations. They must not: filter collections; sort domain data; deduplicate entities; resolve conflicts. These transformations belong to the service layer." Y §DTOs: "DTOs must be fully ready to be consumed by the view. … All computations must be done before constructing the DTO." En la práctica, esto se acumula con el hallazgo [5]: el service debería devolver el `ProductDetailView` con `blockedDatesJson`, `productSpecialPricesJson`, `productDefaultAmount`, `reviews` (ya como `Page<ReviewView>`) y `averageRating` ya armados.
    Cita: `docs/domain-and-layering.md` (Controllers + DTOs / View Models); `errores-comunes-tp1.md` §2; `devolucion-tp1.md` §"Lógica de negocio en controllers (grupos 3, 4, 8)".
    Fix: subir el ensamblado a `ProductService.getDetailFor(...)` y `ProductService.getEditFor(...)`. Los DTOs viven igual en `webapp/dto`, pero el `.stream().map(...)` lo hace el service.

[7] `ProductController.handleSelfProvider/handleReviewError` parsean la URI y deciden dominio · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:135-162`
    Código:
    ```java
    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleSelfProvider(... HttpServletRequest request, RedirectAttributes ra) {
        ra.addFlashAttribute("selfProviderError", true);
        final String productId = extractProductId(request.getRequestURI());
        return new ModelAndView("redirect:/products/" + productId);
    }

    @ExceptionHandler({ForbiddenException.class, AlreadyReviewedException.class, InvalidRentStateException.class})
    public ModelAndView handleReviewError(...) { ... }

    private String extractProductId(final String uri) {
        final String[] parts = uri.split("/");
        for (int i = 0; i < parts.length - 1; i++) {
            if ("products".equals(parts[i])) return parts[i + 1];
        }
        return "";
    }
    ```
    Problema: dos cosas mal a la vez:
    a) el controller intercepta `ForbiddenException` localmente y la reescribe a un redirect con flash en vez de dejar que `GlobalExceptionHandler` mande a `error/403`. Eso rompe la regla "todo bubbling al `@ControllerAdvice`" y genera dos comportamientos distintos para la misma excepción según el endpoint que la dispare ("Controllers must not use try-catch for business errors. All exceptions must be handled via @ControllerAdvice / centralized exception handlers" — `docs/guidelines.md`).
    b) `extractProductId` parsea manualmente el `requestURI` con `split("/")`. Eso es lógica de routing en el controller. Si la URL cambia, todo se rompe en silencio.
    Cita: `docs/guidelines.md` §Error Handling; `controllers-and-validation.md` §Exception Handling ("Never do try-catch in controllers. All business exceptions should bubble up to GlobalExceptionHandler"); `devolucion-tp1.md` §"Controladores hacen try-catch de excepciones — deben usar `@ControllerAdvice` + `@ExceptionHandler`".
    Fix: remover ambos `@ExceptionHandler` locales. La validación "no podés rentar tu propio producto" ya se hace con `@NotSelfProvider` en `RentForm` → si igual viene un `AccessDeniedException` debería ser 403 global. Las `ForbiddenException` van al `GlobalExceptionHandler`. Los flujos que necesitaban flash (review/rent denegado) deberían validarse en el form (custom validator) o devolver una vista con errores binding.

[8] `RentRequestController.respond` recibe `boolean accepted` por `@RequestParam` sin form ni `@Valid` · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:70-80`
    Código:
    ```java
    @PostMapping("/rents/{rentId}/respond")
    public ModelAndView respond(@PathVariable final Long rentId,
                                @RequestParam final boolean accepted,
                                final RedirectAttributes redirectAttrs,
                                @AuthenticationPrincipal final AuthUser authUser) {
        rentService.findOwnedByProvider(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        rentService.respondToRent(rentId, accepted);
        ...
    }
    ```
    Problema: para una operación de cambio de estado del recurso ("aceptar o rechazar la reserva"), no hay form, no hay `@Valid`, no hay validación de query param. La cátedra lo califica como error en TP1 (Devolución TP1 §"No validar `@RequestParam` / query parameters", grupos 3 y 5; "magic strings para setear y comparar ciertos request params" Grupo 5). Existe la convención `RentResponseForm` con `@NotNull Boolean accepted` pero el controller no la usa.
    Cita: `devolucion-tp1.md` §"No validar `@RequestParam` / query parameters (ej: `pag=-1`)"; `controllers-and-validation.md` §RentResponseForm (decisión del equipo: "reemplaza los `@RequestParam` sueltos en POST /rent/respond"); `forms-and-validation.md` §"Controllers must rely on @Valid".
    Fix: usar `@Valid @ModelAttribute("rentResponseForm") RentResponseForm form, BindingResult errors`. Ya está creado el form; sólo hay que usarlo.

---

## 🟠 CÓDIGO (12 hallazgos)

[1] `WebConfig` mezcla muchas responsabilidades + componentScan a `services` violando split de capas conceptual · `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:49`
    Código:
    ```java
    @ComponentScan({"ar.edu.itba.paw.webapp.controller", "ar.edu.itba.paw.webapp.auth",
                    "ar.edu.itba.paw.webapp.util", "ar.edu.itba.paw.services",
                    "ar.edu.itba.paw.persistence"})
    ```
    Problema: faltan en el scan algunos packages que sí se usan (`ar.edu.itba.paw.webapp.binding`, `ar.edu.itba.paw.webapp.interceptor`, `ar.edu.itba.paw.webapp.validation.validators`). Hoy el interceptor/binding se instancian a mano en `addInterceptors` y los validators son construidos por Hibernate Validator (no por Spring); funcionan, pero el `@Autowired` de fields de validators (`NewUserValidator.userService`, etc.) depende del `LocalValidatorFactoryBean` y, si alguien escanea sólo `controller` mañana, deja de andar. Además, escanear `ar.edu.itba.paw.persistence` desde el WebConfig duplica el scan de `services`. Es el patrón "Se configura para escanear múltiples veces los mismos paquetes en forma innecesaria" (Devolución 15 grupos, Grupo 13).
    Cita: `devolucion-tp1-referencia-15-grupos.md` Grupo 13 ("se configura para escanear múltiples veces los mismos paquetes"); `spring-configuration.md` §ComponentScan.
    Fix: que cada módulo tenga su propio `@Configuration` con `@ComponentScan` de su package raíz; en `WebConfig` dejar sólo `webapp.controller` + `webapp.auth` + `webapp.util` + ImportS de `ServicesConfig` y `PersistenceConfig`.

[2] `WebConfig` define `Flyway` + `DataSource` + `DataSourceTransactionManager` en webapp en vez de en `persistence` · `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:103-127`
    Código:
    ```java
    @Bean(initMethod = "migrate")
    public Flyway flyway(final DataSource ds) { ... }

    @Bean public DataSource dataSource() { ... }
    @Bean public PlatformTransactionManager transactionManager(final DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }
    ```
    Problema: el wiring de la BD pertenece al módulo `persistence`. La cátedra penaliza directamente "schema.sql en el módulo `webapp` en lugar de en `persistence`" (Devolución TP1 grupos 1, 4, 9). Acá no es el `schema.sql`, pero sí lo más infra (Flyway, DataSource, TxManager) — mismo principio: la capa web no debería conocer detalles de la BD.
    Cita: `devolucion-tp1.md` §"schema.sql en el módulo `webapp` en lugar de en `persistence`"; `docs/architecture.md` §"Persistence: DAOs use JdbcTemplate" + multimodulo; `docs/setup.md` §"persistence-contracts/persistence vs services/webapp".
    Fix: mover `dataSource()`, `transactionManager(DataSource)` y `flyway(DataSource)` a un `PersistenceConfig` en `persistence/src/main/java/.../config/`. El `WebConfig` lo importa con `@Import(PersistenceConfig.class)`.

[3] `WebConfig` inyecta `UserService` por field y a media-config (no constructor) · `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:182-194`
    Código:
    ```java
    @Autowired
    private ar.edu.itba.paw.services.UserService userService;
    @Value("${app.supported-langs}")
    private String supportedLangsProperty;
    ```
    Problema: campo `@Autowired` declarado al final del archivo, mezclado entre beans, además de los `@Value` por field. `docs/guidelines.md` §"Code Style → Access Modifiers" + el patrón canónico del curso (`PAW_Directives.md` §3) preferiría constructor injection. El uso del FQN `ar.edu.itba.paw.services.UserService` también es mala forma de saltar el import.
    Cita: `docs/guidelines.md` §Code Style; `PAW_Directives.md` §3 "regla fundamental"; `errores-comunes-tp1.md` (consistencia de DI).
    Fix: importar `UserService`, declarar `final` y recibirlo + `supportedLangsProperty` por constructor del `@Configuration`.

[4] Try-catch dentro de un controller (CatalogController) — parser silencioso de slugs · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:147,160,226,237`
    Código:
    ```java
    try { category = Category.fromSlug(catSlug); }
    catch (final IllegalArgumentException e) { continue; }
    ...
    try { return parser.apply(slug); }
    catch (final IllegalArgumentException e) { return null; }
    ```
    Problema: el controller atrapa excepciones de dominio para "ignorar valores inválidos" en filtros — además hay un comentario `// TODO: manejar excepciones fuera del controller`. El equipo ya sabe que está mal. Más allá del TODO, esto es exactamente "controllers must not use try-catch for business errors" (`docs/guidelines.md`). En este caso particular el try-catch hace además de **lógica de filtrado** ("ignore invalid filter values silently"), que `docs/domain-and-layering.md` proscribe en controllers ("Controllers must not perform complex data transformations: filter collections; …").
    Cita: `docs/guidelines.md` §Error Handling; `controllers-and-validation.md` §Exception Handling; `devolucion-tp1.md` §"Controladores hacen try-catch de excepciones".
    Fix: mover el parsing de slugs a un service (o a un parser estático bajo `webapp/util`) y que sólo devuelva los enums válidos; el controller llama `productService.parseCriteria(allParams, page)` y obtiene un `CatalogCriteria` ya construido.

[5] `CatalogController.catalog` >100 líneas útiles + 8 helpers privados · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:83-253`
    Código: el controller tiene 254 líneas, con `parseCategoryFilters`, `buildFilterQueryString`, `appendMulti`, `appendParam`, `buildApplicableSizesByCategory`, `parseSlugs`, `parseEnum`, `buildSortOptions` — todos privados, varios estáticos. Casi todo el archivo es transformación de input → criteria + serialización del query string.
    Problema: la regla del corrector es "controllers >20 líneas útiles → revisar". `CatalogController.catalog` solo (sin contar helpers) tiene ~50 líneas, y el archivo total 254. La construcción de `CatalogCriteria` (parsing de filtros, lookup de tallas por categoría, query string) es ensamblado de criterio de búsqueda — eso es `productService.searchCatalog` setup, debería estar en el service o en un componente dedicado (`CatalogCriteriaParser` en `webapp/util`). El `buildFilterQueryString` arma URLs concatenando params: ya hay alternativas (`UriComponentsBuilder`).
    Cita: `errores-comunes-tp1.md` §2; `controllers-and-validation.md` (Controller Rules); `docs/domain-and-layering.md` §Controllers.
    Fix: extraer un `@Component CatalogParamsResolver` con métodos `parseCriteria(...)` y `buildFilterQueryString(...)`, dejar el controller con ~20 líneas: parsea → busca → arma view.

[6] `DashboardController` con lógica de presentación pesada en `groupForActiveRows` y `computeTabCounts` · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:102-127`
    Código:
    ```java
    private static Map<String, Long> computeTabCounts(final Map<RentStatus, Long> counts) { ... }
    private static Map<String, List<RentData>> groupForActiveRows(final List<RentData> rents) {
        final Map<RentStatus, List<RentData>> bucket = new EnumMap<>(RentStatus.class);
        for (final RentStatus s : ACTIVE_ROW_ORDER) bucket.put(s, new ArrayList<>());
        for (final RentData r : rents) {
            final List<RentData> list = bucket.get(r.getRentStatus());
            if (list != null) list.add(r);
        }
        ...
    }
    ```
    Problema: agrupar resultados por estado y armar un mapa ordenado por filas son "complex data transformations" — `docs/domain-and-layering.md` §Controllers las prohíbe. Además mezcla `RentStatus` específico de Sprint 2 (`PAYMENT_PENDING`, `PAYMENT_ACCEPTED`, …); se ignora para este TP1, pero el patrón de transformación va a chequearse.
    Cita: `docs/domain-and-layering.md` §Controllers ("filter collections; sort domain data; deduplicate entities; resolve conflicts"); `errores-comunes-tp1.md` §2.
    Fix: que `RentService` exponga métodos `getDashboardForRenter(userId, filterTab, page)` y `getDashboardForProvider(...)` que devuelvan un `RentDashboardView` ya con `tabCounts`, `selectedTab`, `activeRowsByStatus`, `rents` y la `Page` de paginación.

[7] `FavoritesController.safeRedirect` parsea URI a mano y decide redirect (lógica de routing) · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:64-90`
    Código: ~25 líneas con `URI.create`, `getHost`, `getPath`, manejo de `contextPath`, `try { } catch (IllegalArgumentException)`.
    Problema: try/catch en controller + lógica de seguridad anti-open-redirect que pertenece a un util (no a un controller) o a un `Spring Security RedirectStrategy`. El mismo código casi-idéntico vive en `AuthSupport.sanitizeInternalUrl(...)` (controller package). Lógica duplicada en dos lugares: `FavoritesController.safeRedirect` y `AuthSupport.sanitizeInternalUrl` — viola "Single Source of Truth" (`docs/domain-and-layering.md`).
    Cita: `docs/domain-and-layering.md` §Single Source of Truth; `devolucion-tp1.md` §"controladores hacen try-catch".
    Fix: sacar `safeRedirect` del controller y delegar a `AuthSupport.sanitizeInternalUrl(referer, request)` (o moverlo a `webapp/util/Redirects.java`).

[8] Validators dependen de `@Autowired` por field (no constructor) · `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/{NewUserValidator,ExistingProductIdValidator,RentAvailabilityValidator,CurrentPasswordMatchesValidator,ProductSizeForCategoryValidator,NotSelfProviderValidator}.java`
    Código (ejemplo `NewUserValidator.java:12-13`):
    ```java
    @Autowired
    private UserService userService;
    ```
    Problema: la cátedra prefiere constructor injection y deja `@Autowired` por field como excepción justificada (`PAW_Directives.md` §3, `docs/guidelines.md`). Los `ConstraintValidator` no obligan a field injection: Spring soporta perfectamente constructor injection sobre validators creados por `LocalValidatorFactoryBean`. La consistencia es importante porque controllers ya usan constructor.
    Cita: `docs/architecture.md` §"Coding Style → Dependency Injection"; `PAW_Directives.md` §3.
    Fix: refactorear cada validator a `private final XxxService service; @Autowired public XxxValidator(...) { ... }`.

[9] Validators sin access modifier explícito en class declaration y métodos · `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java:10`
    Código:
    ```java
    public class NewUserValidator implements ConstraintValidator<NewUser, String> { ... }
    ```
    Aquí está bien. Pero por ejemplo `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java:226-234`:
    ```java
    private static final class ProgressResult {
        final List<String> nodes;            // package-private
        final List<String> connectors;       // package-private
        private ProgressResult(...) { ... }
    }
    ```
    Problema: campos sin modificador explícito. `docs/guidelines.md` §Code Style: "Do not omit access modifiers (public, private, protected). Every class, method, and field must explicitly declare its visibility." Aplica también si dentro de validators algunos métodos quedan package-private por descuido.
    Cita: `docs/guidelines.md` §Code Style.
    Fix: declarar `private` (o `final` + `private`) en cada field/método explícitamente.

[10] `ProductController` declara dependencia a `ObjectMapper` para serializar JSON inline · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:54,63,70,179,187`
    Código: el controller recibe `ObjectMapper` y llama `JsonUtils.writeOrFallback(objectMapper, ranges, "[]")` directamente. Lo mismo hace `EditProductController` vía `PublicationFormOptionsHelper` (que sí está bien, vive en `webapp.util`).
    Problema: armar JSON dentro del controller es "complex data transformation" + el controller acumula 7 dependencias (`productService, blockService, priceService, rentService, favoriteService, reviewService, objectMapper`). La cátedra señala como anti-patrón "lógica de negocio en controllers" cuando el controller orquesta más de lo necesario (Devolución 15 grupos, Grupo 11 — "MUCHA lógica de negocio en los controllers, los controllers no son verdaderos facades").
    Cita: `docs/domain-and-layering.md` §Controllers + §DTOs/View Models ("DTOs must be fully ready to be consumed by the view"); `devolucion-tp1-referencia-15-grupos.md` Grupo 11.
    Fix: mover la serialización JSON al service (devolver `String blockedDatesJson` como parte del view-model) o a `PublicationFormOptionsHelper` / un nuevo `ProductDetailViewBuilder` en `webapp.util`. El controller deja de conocer `ObjectMapper`.

[11] `web.xml` declara `version="3.0"` con XSD JEE 3.0 — válido pero hay una regla del cuerpo del documento que conviene actualizar a 3.1/4.0 · `webapp/src/main/webapp/WEB-INF/web.xml:2-7`
    Código:
    ```xml
    <web-app version="3.0" id="PAW"
        xmlns="http://java.sun.com/xml/ns/javaee"
        xsi:schemaLocation="http://java.sun.com/xml/ns/javaee http://java.sun.com/xml/ns/javaee/web-app_3_0.xsd">
    ```
    Problema: técnicamente OK (la cátedra aceptó Servlet 3.0+ con schemas XSD). Igual hay una **menor**: `<servlet>` no declara `<servlet-name>`-mapping para multipart-config, y como en webapp se inyecta `MultipartFilter` antes de Spring Security, conviene migrar a 3.1/4.0 si se quiere usar `<multipart-config>` declarativo (lo del wiki: límite duro en `web.xml` = 50 MB). No es bloqueante para TP1.
    Cita: `docs/setup.md` §"web.xml versión 2.4 con XML Schema"; `controllers-and-validation.md` §"File Upload — Límites de tamaño"; SKILL note: "schemas 2.4/3.0/3.1/4.0 todos OK".
    Fix: opcionalmente subir a `web-app_4_0.xsd` y agregar `<multipart-config>` en el `<servlet>` para que el límite de 50 MB sea declarativo.

[12] Lógica de presentación de fechas en DTOs (formateo + acceso a `LocalDate.now()`) · `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java:108,113-117,177-220`
    Código:
    ```java
    final Price currentPrice = product != null ? product.getEffectivePriceAt(java.time.LocalDate.now()) : null;
    ...
    pricePerDay = rentTotal.divide(BigDecimal.valueOf(totalDays), 2, java.math.RoundingMode.HALF_UP).toPlainString();
    ...
    private static ProgressResult computeProgress(final RentStatus status) { switch (status) { ... } }
    ```
    Problema:
    a) el DTO llama `LocalDate.now()`. Eso es entrada de tiempo no controlada por la capa de service y rompe testabilidad determinística — `RentService` debería pasar la `LocalDate` (o el `Price` ya resuelto).
    b) el cálculo `pricePerDay = rentTotal/totalDays` es business logic ("decide cómo se prorratea el monto cuando hay un solo período de precio") — `docs/domain-and-layering.md` §DTOs lo prohíbe: "DTOs must NOT: contain business logic; compute values; apply rules".
    c) `computeProgress(RentStatus status)` mapea estado del dominio a un grafo de presentación — "DTOs must NOT … apply rules" (idem). Aunque la salida sea labels CSS, está clasificando estados terminales (`REJECTED → error en n2`, `EXPIRED → error en n4`, etc.) que es decisión de dominio.
    Cita: `docs/domain-and-layering.md` §DTOs / View Models; `errores-comunes-tp1.md` §2.
    Fix: el `RentManageView.of(...)` debería recibir `Price currentPrice`, `BigDecimal pricePerDay` y `List<String> progressNodes/connectors` ya calculados por `RentService`. El DTO se queda como bag de strings pre-formateados.

---

## 🟡 ADVERTENCIAS (15 hallazgos)

[1] `web.xml` mezcla `version="3.0"` con namespace J2EE legacy `http://java.sun.com/xml/ns/javaee` (SKILL note dice schemas 2.4/3.0/3.1/4.0 todos OK; sólo recordatorio: si pasan a 3.1 deben cambiar el namespace a `http://xmlns.jcp.org/xml/ns/javaee`).

[2] `webapp/pom.xml:91-93` declara `commons-fileupload` con `<version>1.5</version>` en hijo (el resto usa BOM padre): mover la versión al parent `<dependencyManagement>`.
   Cita: `devolucion-tp1-referencia-15-grupos.md` §11 "Versiones en poms hijos".

[3] `webapp/pom.xml:185-186` jetty-maven-plugin con `<version>10.0.24</version>` en hijo (en setup.md se menciona "Jetty 9.x"). Subirlo al padre.

[4] `webapp/pom.xml` no declara explícitamente `<scope>test</scope>` para `junit-jupiter-api/engine` … ya hereda del BOM (sí está). OK. Sólo verificar que `mvn test` pasa.

[5] `webapp/pom.xml` falta `services` con `<scope>runtime</scope>` ⇒ revisar: línea 64 lo declara correctamente (`<scope>runtime</scope>`). OK.

[6] `webapp/pom.xml` declara `org.flywaydb` con `<version>` heredada (OK), pero como ya se observó en [Código #2], `Flyway` no debería ser dependencia de `webapp` sino de `persistence`.

[7] `webapp/src/main/resources/logback.xml` el root está en `WARN` (correcto, no DEBUG), pero el `defaultPattern` queda con `${defaultPattern:-}` que en Logback no resuelve property correctamente si no está seteada → mejor usar `<pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} ...</pattern>` directo. No bloqueante.

[8] `LandingController.java:13-14` — comentario muerto:
```java
//        PARA PROBAR PAGINA DE ERROR 500
//        throw new RuntimeException("test");
```
Borrarlo. Patrón "código comentado/dead code" (Devolución TP1 §"tests comentados", Grupo 15).

[9] `ProductController.handleSelfProvider` y `handleReviewError` (ya marcado en Graves [7]) — usan `RedirectAttributes` para "flash" en error handling. No es horrible pero es consistente con el anti-pattern de exception handling distribuido. Ya está cubierto.

[10] `LoginController.register:84-88` — try/catch alrededor de `emailVerificationService.issueToken(user.getId())` para "el usuario puede pedir resend". Es una excepción para mantener el happy-path andando aún si SMTP falla; aceptable con justificación (logueado a `ERROR` correctamente, sin PII). Sólo dejarlo documentado: si el corrector lo cuestiona, mostrar el log/comportamiento.

[11] `PublishProductForm.java:160` usa `productImages.stream().filter(f -> f != null && !f.isEmpty()).toList()` — Java 16+ `Stream.toList()` está OK con Java 21, pero la lectura es menor (el resto del proyecto usa `Collectors.toList()`).

[12] `WebAuthConfig.replaceHistorySuccessHandler` arma HTML inline con escapes manuales:
```java
response.getWriter().write("<!DOCTYPE html><html><body><script>" +
        "window.location.replace('" + escaped + "');" +
        "</script></body></html>");
```
Aunque escapa `\\`, `'` y `<`, mezclar HTML/JS escaping a mano es frágil. Preferir un `redirect:` directo o setear `Location` header (302). Posible regresión XSS si alguien rompe el escape.
Cita: `errores-comunes-tp1.md` §1 (XSS).

[13] `RentRequestController.buildManageView` (`:131-144`) hace 4 llamadas a services para armar el view model (`rentService.findById`, `userService.findById x2`, `priceService.hasMultiplePriceSegments`) + `RentManageView.of(...)`. Es exactamente el ensamblado que `docs/domain-and-layering.md` §Controllers reprocha: "calling múltiples services para ensamblar un resultado" → debe vivir en un service.

[14] `EditProductController.editForm` y `EditProductController.saveEdit` llaman cada uno a `productService.getOwnedProduct(id, loggedUser.getId())` (capa de service hace ownership check correctamente, ✅). Igual el controller hace `buildFormFromProduct(product)` (53 líneas, mappings de domain → form) — debería estar en un util o en el service.

[15] El proyecto importa `ProductStatus` y enums Sprint 2 desde `EditProductController` (ej. `import ar.edu.itba.paw.models.enums.ProductStatus;`); fuera del scope TP1 — sólo registrar.

---

## Resumen del corrector — webapp · backend

  🔴 Graves:        8
  🟠 Código:        12
  🟡 Advertencias:  15

### Top 5 a arreglar YA (prioridad descontable)

1. **Borrar `webapp/src/main/webapp/controller/ProductController.java`** (basura del WAR) — Graves [1]. Trivial, 1 segundo.
2. **Sacar credenciales del repo** (Gmail + remember-me + DB) → properties/env vars — Graves [2] y [3]. Rotar la contraseña de Gmail (ya quedó expuesta).
3. **Eliminar lógica de negocio y transformaciones de los controllers** (`ProductController.productDetail`, `EditProductController.saveEdit`, `DashboardController.groupForActiveRows`, `CatalogController.parseCategoryFilters`, `RentRequestController.buildManageView`) — Graves [4][5][6] y Código [4][5][6][13]. Es lo más castigado por el corrector según `devolucion-tp1.md` y `devolucion-tp1-referencia-15-grupos.md` (lógica en controllers + complex data transformations).
4. **Quitar `@ExceptionHandler` locales del `ProductController`** y dejar todo el manejo en `GlobalExceptionHandler` — Graves [7]. Además sacar el `extractProductId(URI)` parser manual.
5. **Usar `@Valid @ModelAttribute RentResponseForm`** en `POST /rents/{rentId}/respond` en lugar del `@RequestParam boolean accepted` — Graves [8]. El form ya existe.

### Estimación de descuento

Si entregás así el TP1, el corrector probablemente descuente ~3-5 pts sobre 10:
- ~2 pts por credenciales en repo + remember-me trivial.
- ~1.5 pts por lógica/transformaciones en controllers (5 lugares distintos).
- ~0.5-1 pt por exception handling distribuido + try-catch en controllers + archivo basura.
Si arreglás los 5 del Top 5: descuento estimado 1 pt como mucho.

### Notas

- `GlobalExceptionHandler` está bien armado (404 / 403 / 413 / 500) — ✅.
- `CurrentUserAdvice` con `basePackages = "ar.edu.itba.paw.webapp.controller"` y check de `AuthUser`/`anonymousUser` — ✅.
- `WebConfig.multipartResolver()` con 10 MB/file y 30 MB total — ✅, alineado con PAW Directives.
- `LocalValidatorFactoryBean.setValidationMessageSource(messageSource())` — ✅, mensajes i18n para validators.
- Ownership en services (`productService.getOwnedProduct`, `rentService.findOwnedByProvider`, `findOwnedByRenter`, `findOwnedByParticipant`) — ✅.
- `@Valid` correctamente colocado en POSTs con `BindingResult` inmediatamente después en todos los handlers (excepto el caso reportado en Graves [8]).
- No hay scriptlets, ni `@Transactional` en controllers, ni `import java.sql.*` en webapp, ni `Optional` como field/parámetro, ni `System.out.println`/`printStackTrace`, ni instanciación de modelos del dominio en controllers — ✅.
- Custom validators viven en `webapp/validation/annotations` + `webapp/validation/validators` — ✅, alineados con `controllers-and-validation.md`.
- Form classes usan `javax.validation` (no `jakarta.validation`) — ✅.
- Interfaces sin prefijo `I` — ✅.
- Controllers dependen de service interfaces (`ar.edu.itba.paw.services.*` de `service-contracts`), no de `*Impl` — ✅.
