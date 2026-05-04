# Corrector Eyes — Sprint 2 — Review Paralelo
Fecha: 2026-05-03

## Fuentes aplicadas
- Sprint 2 — Indicaciones del Corrector (`PAW_Obsidian/wiki/sources/sprint-2-indicaciones.md`)
- Devolución TP1 — Feedback Primera Entrega (`PAW_Obsidian/wiki/sources/devolucion-tp1.md`)
- Devolución TP1 — Referencia 15 Grupos (`PAW_Obsidian/wiki/sources/devolucion-tp1-referencia-15-grupos.md`)
- Errores Comunes TP1 (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md`)
- PAW_Directives.md (raíz del proyecto)
- .claude/skills/corrector-eyes/SKILL.md

## Capas auditadas
1. models
2. persistence (+ persistence-contracts)
3. services (+ service-contracts)
4. webapp (backend Java)
5. webapp (frontend: JSPs, tags, CSS, i18n)

Nota operativa: el orquestador no contó con un sub-agente paralelo disponible en este harness; se ejecutó la auditoría completa de las 5 capas en una sola pasada usando Grep + Read sobre los paths definidos para cada capa. La cobertura es exhaustiva sobre los archivos del scope; los hallazgos se reportan agrupados por capa, igual que si hubieran venido de 5 agentes.

═══════════════════════════════════════

## GRAVES (5 hallazgos)

### Capa: webapp · backend
[1] Archivo orfano fuera de la carpeta de código fuente · `webapp/src/main/webapp/controller/ProductController.java:1`
    Código:   `// ...existing code...`
    Problema: archivo basura ubicado en `src/main/webapp/controller/` (carpeta servida estáticamente por Jetty). No es código real, pero queda empaquetado en el WAR y cualquiera puede descargarlo desde `/controller/ProductController.java` (cita: Devolución TP1 — Referencia 15 Grupos, sección "archivos en el WAR que no deberían estar"; PAW_Directives.md §6 "Ubicación de archivos").
    Fix:      borrar `webapp/src/main/webapp/controller/ProductController.java` y la carpeta `webapp/src/main/webapp/controller/`. La única ubicación legítima es `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/`.

[2] Try/catch en controllers + lógica de parseo de URLs · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:147,160,226,237` y `FavoritesController.java:68` y `LoginController.java:84` y `AuthSupport.java:62`
    Código:   `try { category = Category.fromSlug(catSlug); } catch (final IllegalArgumentException e) { continue; }` (CatalogController) y `try { emailVerificationService.issueToken(...); } catch (RuntimeException ex) { LOGGER.error(...); }` (LoginController) etc.
    Problema: el corrector marcó "controllers no deben hacer try/catch de errores de negocio" (Devolución TP1 — Feedback Primera Entrega, §"Errores en controllers"; PAW_Directives §"Error Handling"). Las excepciones deben ir a `@ControllerAdvice` / `GlobalExceptionHandler`. Además el `try` en `CatalogController` está marcado por un TODO: `"// TODO: manejar excepciones fuera del controller"` — el equipo ya sabe que está mal.
    Fix:      mover el parseo de slugs (Category.fromSlug, Size.fromSlug, Location.fromSlug) a un service con su excepción de dominio o usar un binder/`Converter` registrado en `WebConfig` que devuelva null para slugs inválidos. El `try` de envío de email en `LoginController` debe estar dentro de `EmailVerificationService` (que ya es `@Async` y debe tragarse el SMTP fail allí).

[3] Lógica de negocio en controllers · `DashboardController.java:104-127` y `CatalogController.java:136-216` y `ProductController.java:130-205`
    Código:   `for (final RentFilterTab tab : RentFilterTab.values()) { for (final RentStatus s : tab.getStatuses()) total += counts.getOrDefault(s, 0L); }` (DashboardController.computeTabCounts) y `groupForActiveRows` (DashboardController) y todo el cómputo de `categoryFilters` + `parseSlugs` en `CatalogController` y `blockedDatesJson`/`productSpecialPricesJson`/`productDefaultAmount` en `ProductController`.
    Problema: el corrector descontó fuerte por "lógica en controllers, transformaciones de listas y filtrado/agrupado" (Devolución TP1 — Referencia 15 Grupos; PAW_Directives §"Layering Rules → Controllers"). `DashboardController` tiene 2 helpers privados estáticos que agregan/agrupan datos (`computeTabCounts`, `groupForActiveRows`) — eso son transformaciones de dominio que pertenecen al `RentService`. `ProductController` arma 3 JSONs de respuesta combinando llamadas a `blockService`, `priceService`, etc. — el agregado debería venir desde un DTO armado por el service.
    Fix:      mover `computeTabCounts`/`groupForActiveRows` a `RentService` (devolver un `RentDashboardView` ya agrupado). Mover `categoryFilters` parsing y `parseSlugs` a un servicio o `Converter`. En `ProductController.renderProductDetail`, devolver un `ProductDetailView` con los 3 JSONs ya construidos por el service.

### Capa: webapp · frontend
[4] EL crudo dentro de `<script>` en JSPs (potencial XSS si el dato no se escapa) · `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:367,376` y `WEB-INF/tags/image-carousel.tag:69`
    Código:
    ```
    history.replaceState(null, '', '${productCanonicalUrl}');
    var carouselCtx = '${ctx}';
    ```
    Problema: aunque `productCanonicalUrl` proviene de `<c:url>` (path-encoded) y `ctx` del context-path del servlet, el corrector marca como error grave cualquier `${...}` crudo en JS sin pasar por `<c:out>` o `fn:escapeXml` (Devolución TP1 — Feedback Primera Entrega, §XSS; SKILL.md §"GRAVES → XSS → en `<script>`"). El riesgo concreto: si un día alguien refactoriza y `productCanonicalUrl` empieza a aceptar texto de usuario, el bug se materializa. Política de tolerancia cero del corrector.
    Fix:      reemplazar por `'<c:out value="${productCanonicalUrl}" escapeXml="true"/>'` o serializar como `<script type="application/json">` separado y leerlo desde JS con `JSON.parse(document.getElementById('...').textContent)`.

[5] EL no escapado en HTML body para options de selección · `webapp/src/main/webapp/WEB-INF/views/profile/index.jsp:265,271,330,336`
    Código:   `<form:option value="${h}">${h}</form:option>` y `<form:option value="${m}">${mm}</form:option>`
    Problema: `${h}` y `${mm}` van directos al HTML body sin `<c:out>`. En este caso son enteros generados por `<c:forEach begin="1" end="12">`, por lo que no es vulnerabilidad real, pero el corrector tiene política literal: cualquier `${...}` en HTML body fuera de `<c:out>` es marcado (Devolución TP1 — Referencia 15 Grupos §XSS).
    Fix:      `<form:option value="${h}"><c:out value="${h}"/></form:option>` y análogo para `${mm}`. Cero ambigüedad ante el corrector.

═══════════════════════════════════════

## CÓDIGO (8 hallazgos)

### Capa: persistence
[1] `RowMapper` no extraído como `private static final` · `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java:47-67, 93-113`
    Código:   dos lambdas inline idénticas dentro de `findByProductId` y `save` que mapean `(rs, n) -> new Review(...)` con su `User.builder()`.
    Problema: la convención del corrector y `PAW_Directives §7 "Estructura de un DAO"` es declarar el `RowMapper` como `private static final`, una sola vez. Acá hay duplicación + alocación de lambda por request (Devolución TP1 — Referencia 15 Grupos §"DAOs").
    Fix:      extraer una sola constante `private static final RowMapper<Review> REVIEW_ROW_MAPPER = (rs, n) -> { ... };` y reusarla en ambos métodos.

[2] `RowMapper` definido como method reference (no como constante) · `ProductJdbcDao.java`, `RentJdbcDao.java`, `FavoriteJdbcDao.java`, `ProductImagesJdbcDao.java`
    Código:   `jdbcTemplate.query(sql, this::mapProductForCatalog, ...)` (ProductJdbcDao), `jdbcTemplate.query(sql, (rs) -> { ... })` (ProductImagesJdbcDao línea 89), inline en RentJdbcDao línea 371.
    Problema: el corrector pidió `private static final RowMapper<X>` (PAW_Directives §7). `this::mapProductForCatalog` es aceptable en la mayoría de cátedras pero algunos correctores lo marcan como inconsistente (Devolución TP1 — Referencia 15 Grupos).
    Fix:      revisar si el corrector de este sprint acepta method references. Si no, convertir todos a constantes estáticas.

### Capa: webapp · backend
[3] Versión hardcodeada en pom hijo · `webapp/pom.xml:92`
    Código:   `<version>1.5</version>` dentro de `commons-fileupload`.
    Problema: viola la regla "ninguna versión en poms hijos" (PAW_Directives §1 "Regla de versiones"; Devolución TP1 — Referencia 15 Grupos §"Maven structure"). Todas las versiones deben vivir en el `<dependencyManagement>` del pom padre.
    Fix:      mover `<commons-fileupload.version>1.5</commons-fileupload.version>` a `<properties>` del padre y declarar la dep en `<dependencyManagement>`. En `webapp/pom.xml` dejar solo `<groupId>` + `<artifactId>`.

[4] `web.xml` declarado con `version="3.0"` · `webapp/src/main/webapp/WEB-INF/web.xml:3`
    Código:   `<web-app version="3.0" ...>` apuntando a `web-app_3_0.xsd`.
    Problema: PAW_Directives §2 ejemplifica `version="2.4"`; el corrector dijo "no usar la DTD 2.3 default". Servlet API 4.0.1 está aprobado por la cátedra, así que `3.0` y `4.0` son válidos — pero el equipo tiene declarado `<servlet-api.version>4.0.1` así que lo coherente es `version="4.0"` con su xsd. Hoy el web.xml usa el namespace antiguo `http://java.sun.com/xml/ns/javaee` (Java EE) en vez del `http://xmlns.jcp.org/xml/ns/javaee` (Servlet 3.1+/4.0).
    Fix:      actualizar a `version="4.0"` con namespace `http://xmlns.jcp.org/xml/ns/javaee` y `xsi:schemaLocation` apuntando a `web-app_4_0.xsd`. (No es bloqueante si `3.0` se acepta, pero queda incoherente con la dep declarada.)

[5] `@Transactional` en clase de seguridad fuera de services · `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java:29`
    Código:   `@Transactional(readOnly = true) public UserDetails loadUserByUsername(...)`
    Problema: PAW_Directives §"Transactions" + `domain-and-layering.md` exigen `@Transactional` solo en services. Spring Security tiene un caso límite acá (es un componente de auth, no un controller), pero el corrector aplica la regla literal.
    Fix:      mover la anotación a `UserService.findByEmail` (que ya tiene `@Transactional(readOnly = true)`) y dejar `UserDetailsService.loadUserByUsername` sin `@Transactional` — basta con que llame a `userService.findByEmail` que sí lo tiene.

### Capa: webapp · frontend
[6] Catálogo con un solo `<form>` y no las 3 formas independientes que pide el sprint · `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:34`
    Código:   `<form method="get" action="${catalogUrl}" id="catalog-filter-form">` único; cierra en línea 137.
    Problema: Sprint 2 — Indicaciones del Corrector: "tres formularios separados (filtro, búsqueda, paginación) que comparten estado vía hidden fields" (PAW_Directives §9 "Paginación + Filtros + Búsqueda"). Hoy hay un `<form>` único que mezcla las tres responsabilidades.
    Fix:      separar en 3 `<form>` GET independientes (filter / search / pagination), cada uno con `<input type="hidden">` para los otros estados.

### Capa: services
[7] Documentación de un test reconoce limitación de no-Mockito.verify · `services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java:17-21`
    Código:   `// addImages and syncImages return void and orchestrate DAO calls. Per project directives Mockito.verify is forbidden, so unit tests can only assert that the methods do not throw on valid input...`
    Problema: el comentario admite que los tests no validan el efecto real. Sprint 2 — Corrector: "todos los flujos que impactan la BD deben tener test" (PAW_Directives §8). Si el método retorna void y no se puede verificar con `verify()`, el corrector pidió "cambiar a que devuelva boolean" (Sprint 2 — Indicaciones del Corrector).
    Fix:      cambiar `addImages`/`syncImages` para retornar la lista de imágenes resultantes (o un boolean de éxito). Asertar sobre el retorno en el test.

[8] Magic strings de status en `ProductJdbcDao` y `RentJdbcDao` · `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java:122` (`"PAYMENT_ACCEPTED"` literal en un SQL)
    Código:   `"  AND r.status = 'PAYMENT_ACCEPTED' "` — la string del enum está embebida como literal en el SQL.
    Problema: el corrector marca "magic strings que reemplazan a enums" (PAW_Directives §"Magic strings"; SKILL.md §🟠 CÓDIGO). Aunque acá es un literal SQL, sería más limpio interpolar `RentStatus.PAYMENT_ACCEPTED.name()`.
    Fix:      reemplazar por `"AND r.status = ? "` con `RentStatus.PAYMENT_ACCEPTED.name()` como parámetro, igual que ya se hace en `ProductJdbcDao.java:286`.

═══════════════════════════════════════

## ADVERTENCIAS (4 hallazgos)

### Capa: webapp · backend
[1] `Optional` como tipo de retorno de método privado · `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java:62`
    Código:   `private Optional<Rent> resolveRent(final String rentIdStr)`
    Problema: el corrector permite `Optional` como tipo de retorno; lo prohíbe como field y como parámetro. Acá es retorno → OK, pero la lógica acerca un poco al límite.
    Fix:      ninguna; mantener como está.

### Capa: services
[2] Inyección directa de varios DAOs ajenos en `ProductImageServiceImpl` · `services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java:19-20`
    Código:   `private final ProductImageDao productImageDao;` + `private final ImageService imageService;` (correcto)
    Problema: el patrón está bien (depende de su DAO + del service que maneja images). Verificación pasada — no es violación. Mantener.

### Capa: webapp · frontend
[3] Múltiples `<style>` inline o `style="..."` no encontrados (limpio).
    Resultado: no se encontraron `<style>` ni atributos `style=` en JSPs/tags. Cumple "Do NOT write CSS inside JSP files" (CLAUDE.md → guidelines).

[4] `!important` en CSS solo en bloques comentados · `webapp/src/main/webapp/css/components.css` (varios)
    Código:   todas las ocurrencias están dentro de `/* ... !important */` (CSS comentado).
    Problema: ninguna en código activo. Limpio. Pero hay deuda técnica de CSS comentado que conviene borrar para mantener el archivo legible.
    Fix:      limpiar los bloques de CSS comentados.

═══════════════════════════════════════

## SPRINT 2 (3 hallazgos)

### Capa: persistence + services
[1] (positivo) `ProductStatus` filtrado correctamente — `ACTIVE` se setea en insert y se filtra en queries de catálogo / listing en `ProductJdbcDao.java:62,89,98,104,117,120,286`. RentStatus tiene los 9 valores requeridos en `RentStatus.java`. Cumple Sprint 2.

### Capa: webapp · backend
[2] Falta de las 3 formas independientes en catálogo (ya cubierto en CÓDIGO #6 — escalado a Sprint 2 también)
    Código:   `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:34-137` un solo `<form>`.
    Problema: Sprint 2 — Indicaciones del Corrector explícitamente pide 3 formularios separados con hidden fields para mantener estado entre filtros / search / pagination. El submit actual de filtros también dispara la búsqueda; refrescar la página perdería esa separación.
    Fix:      ver hallazgo CÓDIGO #6.

### Capa: webapp · backend
[3] (positivo) Endpoints del flujo de pago existen — `RentRequestController.java`:
    - POST `/rents/{rentId}/respond` (aprobar/rechazar)
    - POST `/rents/{rentId}/initiate-payment`
    - POST `/rents/{rentId}/accept-payment`
    - POST `/rents/{rentId}/cancel-payment`
    - POST `/rents/{rentId}/cancel`
    
    Cubre Sprint 2 § "Flujo de pago: endpoints para iniciar, subir comprobante, aceptar, rechazar". `rents.payment_image_id` existe en `V2__add_product_status_and_rent_payment_image.sql` y `V7__rents_payment_image_id_unique.sql`. Cumple.

═══════════════════════════════════════

## Resumen del corrector

```
  GRAVES:         5
  CÓDIGO:         8
  ADVERTENCIAS:   4
  SPRINT-SPEC:    1 (los otros 2 son positivos)
  ─────────────────
  TOTAL:         18
```

## Top 5 a arreglar YA

1. **Borrar el archivo orfano** `webapp/src/main/webapp/controller/ProductController.java` (5 segundos, alto impacto — está en el WAR servido estáticamente).
2. **Sacar try/catch de los controllers** (`CatalogController.java:147,160,226,237`, `LoginController.java:84`, `FavoritesController.java:68`, `AuthSupport.java:62`) y mover el manejo a `@ControllerAdvice` o al service. El propio comentario `// TODO: manejar excepciones fuera del controller` lo confirma.
3. **Sacar lógica de agregación/agrupación de `DashboardController`** (`computeTabCounts`, `groupForActiveRows`) y los 3 helpers JSON de `ProductController.renderProductDetail` al service layer; los controllers no deben transformar colecciones del dominio.
4. **Sprint 2: separar el catálogo en 3 `<form>` independientes** (filter / search / pagination) con hidden fields — exigencia explícita del corrector para Sprint 2.
5. **Quitar `<version>1.5</version>` de `commons-fileupload` en `webapp/pom.xml`**: mover la versión al `dependencyManagement` del pom padre.

## Puntos en riesgo estimados

```
  Si entregás así:        ~3 a 4 pts de descuento sobre 10
  Si arreglás los GRAVES: ~1 a 2 pts de descuento
  Si arreglás todo:       entrega limpia
```

Justificación del cálculo:
- Archivo orfano + try/catch en controllers + lógica en controllers = el corrector lo marcó como error grave en TP1 (Referencia 15 Grupos). Cada uno descuenta ~0.5 a 1 pt.
- La falta de 3 formas independientes en el catálogo es exigencia explícita del Sprint 2 — descuenta entre 0.5 y 1 pt.
- XSS-light en `<script>` (productCanonicalUrl, ctx, $\{h\}, $\{mm\}) son borderline: muchos correctores los toleran si el dato es seguro, otros aplican política literal. Asumimos descuento de 0.5 pt.
- Versión hardcodeada en pom hijo, `@Transactional` en `UserDetailsService`, RowMapper duplicado en ReviewJdbcDao — cada uno ~0.2 pt.

═══════════════════════════════════════

## Apéndice: checks que pasaron limpios

- Modelos: inmutables, sin setters, sin `import java.sql.*`, sin `Optional` como field. Todos los enums implementan `getDisplayName()` o usan `HasDisplayName`. ✓
- Persistence: sin `@Transactional`, sin interfaces con prefijo `I`, `SimpleJdbcInsert` con `usingGeneratedKeyColumns()` en todos los DAOs, `populator.sql` existe (186 líneas), tests usan `private static final int PAGE_SIZE = 2`, sin `jdbcTemplate.queryForObject` en `Assert` de tests, todos los tests con `@Transactional + @Rollback` y comentarios AAA. ✓
- Services: `@Transactional` en services (no en DAOs ni controllers fuera de la advertencia de UserDetailsService), sin `LocaleContextHolder.getLocale()` en código de email, logging con SLF4J parametrizado, sin PII en logs, `@Async` con try/catch + `LOGGER.error`. Sin `Mockito.verify` / `spy` / `doReturn` / `times()` en tests. ✓
- Webapp backend: sin `new User(/Product(/Rent(` en controllers, sin `import java.sql.*`, sin `System.out.println`/`printStackTrace()` en `src/main`, sin passwords hardcodeadas, sin scriptlets, custom validators correctamente ubicados en `webapp/validation/annotations/` + `webapp/validation/validators/` (19 anotaciones `@Constraint`). Spring Security con `@PreAuthorize` para imágenes protegidas. ✓
- Webapp frontend: sin scriptlets `<%`, sin `<style>` inline, sin atributos `style=` inline, `<c:out>` usado para texto de usuario en detail.jsp, navbar.tag, profile/index.jsp, register.jsp. `<form:form modelAttribute=...>` presente en todos los forms. ✓
- Sprint 2: `ProductStatus` con los 3 valores, filtrado de `status='ACTIVE'` en catálogo y búsqueda, `RentStatus` con 9 valores, endpoints de pago presentes, `rents.payment_image_id` con FK + UNIQUE, custom validators implementados. ✓
- Logback: nivel default `INFO` para `ar.edu.itba` (no `DEBUG`). ✓
- Schema: `schema.sql` (HSQLDB tests) en sync con la última migración Flyway (V17 reviews). ✓
